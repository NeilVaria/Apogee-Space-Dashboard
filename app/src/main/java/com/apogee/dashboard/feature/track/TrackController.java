package com.apogee.dashboard.feature.track;

import com.apogee.dashboard.core.platform.ScreenRead;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.TextView;
import com.apogee.dashboard.ApogeeApplication;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.domain.IssOrbit;
import com.apogee.dashboard.core.domain.TimeFormatter;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;
import com.apogee.dashboard.core.navigation.ScreenController;
import com.apogee.dashboard.data.OrbitStore;
import com.apogee.dashboard.data.OrbitWorker;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

/**
 * Native 2-column Track section controller (S08: B19A 2D ISS Map, B19B Local Flyovers).
 * Wired directly to Codex's OrbitWorker per docs/EXP_05_07_INTEGRATION.md:
 * - Disk reads stay on apogee-io; SGP4 propagation & 4-pass forecasts run on OrbitWorker.
 * - Cancels pending orbit calculations onPause() and shuts down OrbitWorker on detach().
 */
public final class TrackController implements ScreenController {
    private static final long TICK_INTERVAL_MS = 5000L;
    private static final String PREF_HIGH_WATER = "track_high_water_utc";

    private final ApogeeApplication app;
    private final OrbitStore store;
    private final SharedPreferences prefs;

    private View rootView;
    private IssWorldView worldView;
    private TextView positionText;
    private TextView passesText;
    private EditText latInput;
    private EditText lonInput;
    private Button saveSiteBtn;
    private Button refreshBtn;
    private TextView statusText;

    private OrbitWorker orbitWorker;
    private Path landPath;
    private IssOrbit activeOrbit;
    private IssOrbit.Observer activeObserver;
    private long highWaterUtc;
    private boolean attached;
    private boolean resumed;
    private int generation;
    private final ScreenRead reads = new ScreenRead();

    private final Runnable redrawTick = new Runnable() {
        @Override
        public void run() {
            if (attached && resumed && activeOrbit != null && activeObserver != null) {
                submitOrbitCalculation();
            }
        }
    };

    public TrackController(ApogeeApplication app) {
        this.app = app;
        this.store = new OrbitStore(app);
        this.prefs = app.getSharedPreferences("track_clock", Context.MODE_PRIVATE);
    }

    @Override
    public void attach(ViewGroup container) {
        LayoutInflater inflater = LayoutInflater.from(container.getContext());
        rootView = inflater.inflate(R.layout.view_track, container, false);
        container.removeAllViews();
        container.addView(rootView);
        attached = true;
        resumed = true;

        FrameLayout mapHost = rootView.findViewById(R.id.track_map_host);
        worldView = new IssWorldView(container.getContext());
        mapHost.removeAllViews();
        mapHost.addView(worldView, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));

        positionText = rootView.findViewById(R.id.track_position_text);
        passesText = rootView.findViewById(R.id.track_passes_text);
        latInput = rootView.findViewById(R.id.track_lat_input);
        lonInput = rootView.findViewById(R.id.track_lon_input);
        saveSiteBtn = rootView.findViewById(R.id.track_save_site_button);
        refreshBtn = rootView.findViewById(R.id.track_refresh_button);
        statusText = rootView.findViewById(R.id.track_status_text);

        orbitWorker = new OrbitWorker(app.getExecutors()::runOnMain);

        saveSiteBtn.setOnClickListener(v -> loadFromDisk(false, true));
        refreshBtn.setOnClickListener(v -> loadFromDisk(true, false));

        updateRefreshButtonState();
        loadFromDisk(false, false);
    }

    @Override
    public void detach() {
        attached = false;
        resumed = false;
        generation++;
        reads.cancel();
        app.getExecutors().removeMainCallbacks(redrawTick);
        if (orbitWorker != null) {
            orbitWorker.close();
            orbitWorker = null;
        }
        rootView = null;
        worldView = null;
    }

    @Override
    public void onResume() {
        resumed = true;
        if (attached && reads.resumeCache()) {
            loadFromDisk(false, false);
        } else if (attached && activeOrbit != null && activeObserver != null) {
            submitOrbitCalculation();
        }
    }

    @Override
    public void onPause() {
        resumed = false;
        reads.pause();
        app.getExecutors().removeMainCallbacks(redrawTick);
        if (orbitWorker != null) {
            orbitWorker.cancel();
        }
    }

    @Override
    public boolean onBackPressed() {
        return false;
    }

    private void updateRefreshButtonState() {
        if (refreshBtn == null) {
            return;
        }
        boolean permitted = FeatureFlags.permits(Source.CELESTRAK);
        refreshBtn.setEnabled(permitted);
        refreshBtn.setText(permitted ? R.string.refresh_orbit : R.string.offline_only);
    }

    private void loadFromDisk(boolean fetchElements, boolean saveCoordinates) {
        if (!attached || rootView == null) {
            return;
        }
        final int token = ++generation;
        final int lifeToken = reads.begin();
        final String rawLat = latInput.getText().toString().trim();
        final String rawLon = lonInput.getText().toString().trim();
        final Context ctx = rootView.getContext();
        saveSiteBtn.setEnabled(false);
        refreshBtn.setEnabled(false);

        app.getExecutors().runOnIo(() -> {
            if (!reads.current(lifeToken)) {
                return;
            }
            String note = "";
            if (landPath == null) {
                try {
                    landPath = readLand(app);
                } catch (IOException ignored) {
                    landPath = null;
                }
            }
            if (saveCoordinates) {
                try {
                    float lat = Float.parseFloat(rawLat);
                    float lon = Float.parseFloat(rawLon);
                    new IssOrbit.Observer(lat, lon);
                    store.save(Math.round(lat * 100f) / 100f, Math.round(lon * 100f) / 100f);
                    note = ctx.getString(R.string.track_observer_saved);
                } catch (IllegalArgumentException bad) {
                    note = ctx.getString(R.string.track_observer_invalid);
                } catch (RuntimeException storageFailure) {
                    note = ctx.getString(R.string.track_observer_save_failed);
                }
            }
            float lat = store.coordinate(true);
            float lon = store.coordinate(false);
            if (fetchElements && reads.current(lifeToken)) {
                boolean offline = app.getLaunchDataSource().currentState().isOffline();
                note = offline ? "Offline" : store.refresh(app.getClock().nowUtcMillis());
            }
            IssOrbit loadedOrbit = null;
            try {
                loadedOrbit = store.load();
            } catch (RuntimeException ignored) {
                loadedOrbit = null;
            }
            long now = app.getClock().nowUtcMillis();
            long storedHighWater = prefs.getLong(PREF_HIGH_WATER, 0L);
            if (now > storedHighWater) {
                prefs.edit().putLong(PREF_HIGH_WATER, now).apply();
                storedHighWater = now;
            }

            final IssOrbit finalOrbit = loadedOrbit;
            final IssOrbit.Observer observer = new IssOrbit.Observer(lat, lon);
            final Path finalLand = landPath;
            final long finalHighWater = storedHighWater;
            final String finalNote = note;
            final boolean populateFields = !fetchElements;

            app.getExecutors().runOnMain(() -> {
                if (!attached || rootView == null || token != generation
                        || !reads.current(lifeToken)) {
                    return;
                }
                reads.complete(lifeToken);
                activeOrbit = finalOrbit;
                activeObserver = observer;
                highWaterUtc = finalHighWater;
                saveSiteBtn.setEnabled(true);
                updateRefreshButtonState();

                if (populateFields) {
                    latInput.setText(String.format(Locale.US, "%.2f", lat));
                    lonInput.setText(String.format(Locale.US, "%.2f", lon));
                }
                if (!finalNote.isEmpty()) {
                    statusText.setText(finalNote);
                }
                if (worldView != null) {
                    worldView.setLand(finalLand);
                }

                if (activeOrbit == null) {
                    if (worldView != null) {
                        worldView.clearOrbit();
                    }
                    positionText.setText(R.string.track_no_elements);
                    passesText.setText(R.string.track_no_passes);
                    return;
                }
                submitOrbitCalculation();
            });
        });
    }

    private void submitOrbitCalculation() {
        if (!attached || !resumed || orbitWorker == null || activeOrbit == null || activeObserver == null) {
            return;
        }
        app.getExecutors().removeMainCallbacks(redrawTick);
        final int token = generation;
        final long now = app.getClock().nowUtcMillis();
        if (now > highWaterUtc) {
            highWaterUtc = now;
        }
        final IssOrbit orbitSnapshot = activeOrbit;
        orbitWorker.submit(orbitSnapshot, activeObserver, now, highWaterUtc, new OrbitWorker.Listener() {
            @Override
            public void ready(OrbitWorker.Frame frame) {
                if (!attached || rootView == null || token != generation) {
                    return;
                }
                renderFrame(frame, now);
                if (resumed) {
                    app.getExecutors().postMainDelayed(redrawTick, TICK_INTERVAL_MS);
                }
            }

            @Override
            public void unavailable() {
                if (!attached || rootView == null || token != generation) {
                    return;
                }
                if (worldView != null) {
                    worldView.clearOrbit();
                }
                positionText.setText(rootView.getContext().getString(
                        R.string.track_stale_epoch_format,
                        rootView.getContext().getString(R.string.track_stale_elements),
                        TimeFormatter.formatUtcDateTime(orbitSnapshot.epoch)));
                passesText.setText(R.string.track_no_passes);
            }
        });
    }

    private void renderFrame(OrbitWorker.Frame frame, long now) {
        if (worldView != null) {
            worldView.setTrack(frame.track);
        }
        if (!frame.track.isEmpty()) {
            IssOrbit.Point current = frame.track.get(0);
            positionText.setText(String.format(
                    Locale.UK,
                    "%s · %.2f°, %.2f° · %.0f km · elements %.1f h old",
                    TimeFormatter.formatUtcDateTime(now),
                    current.latitude,
                    current.longitude,
                    current.altitudeKm,
                    (now - frame.epoch) / 3600000.0));
        }
        if (frame.predictions.isEmpty()) {
            passesText.setText(R.string.track_no_passes);
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < frame.predictions.size(); i++) {
            OrbitWorker.Prediction p = frame.predictions.get(i);
            if (i > 0) {
                sb.append('\n');
            }
            sb.append(String.format(
                    Locale.UK,
                    "%s · %d s · peak %.1f° · %.0f° → %.0f°",
                    TimeFormatter.formatLocalDateTimeUk(p.pass.rise),
                    Math.round((p.pass.set - p.pass.rise) / 1000.0),
                    p.pass.peakDegrees,
                    p.riseBearing,
                    p.setBearing));
            if (p.possibleAtPeak) {
                sb.append(" · possible at peak");
            }
        }
        passesText.setText(sb.toString());
    }

    private static Path readLand(Context context) throws IOException {
        Path path = new Path();
        path.setFillType(Path.FillType.EVEN_ODD);
        try (BufferedReader input = new BufferedReader(
                new InputStreamReader(context.getAssets().open("land.txt"), StandardCharsets.UTF_8))) {
            String line;
            while ((line = input.readLine()) != null) {
                String[] coordinates = line.split(" ");
                for (int i = 0; i + 1 < coordinates.length; i += 2) {
                    float x = Integer.parseInt(coordinates[i]) / 10f;
                    float y = -Integer.parseInt(coordinates[i + 1]) / 10f;
                    if (i == 0) {
                        path.moveTo(x, y);
                    } else {
                        path.lineTo(x, y);
                    }
                }
                path.close();
            }
        }
        return path;
    }

    private static final class IssWorldView extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path trackPath = new Path();
        private Path land;
        private IssOrbit.Point current;

        IssWorldView(Context context) {
            super(context);
        }

        void setLand(Path land) {
            this.land = land;
            invalidate();
        }

        void clearOrbit() {
            this.current = null;
            this.trackPath.reset();
            invalidate();
        }

        void setTrack(List<IssOrbit.Point> points) {
            trackPath.reset();
            current = points.isEmpty() ? null : points.get(0);
            IssOrbit.Point prev = null;
            for (IssOrbit.Point point : points) {
                float x = (float) point.longitude;
                float y = (float) -point.latitude;
                if (prev == null || !point.connects(prev)) {
                    trackPath.moveTo(x, y);
                } else {
                    trackPath.lineTo(x, y);
                }
                prev = point;
            }
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            canvas.drawColor(0xFF091825);
            if (land == null || getWidth() <= 0 || getHeight() <= 0) {
                return;
            }
            // Fit 2:1 equirectangular aspect ratio cleanly inside available host bounds
            float w = getWidth();
            float h = getHeight();
            float mapW = Math.min(w, h * 2f);
            float mapH = mapW / 2f;
            float left = (w - mapW) / 2f;
            float top = (h - mapH) / 2f;

            canvas.save();
            canvas.translate(left + mapW / 2f, top + mapH / 2f);
            canvas.scale(mapW / 360f, mapH / 180f);

            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xFF2B465C);
            canvas.drawPath(land, paint);

            if (current != null) {
                paint.setColor(0xFF67E8FF);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.2f);
                canvas.drawPath(trackPath, paint);

                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xFFE6B37D);
                canvas.drawCircle((float) current.longitude, (float) -current.latitude, 3.6f, paint);
            }
            canvas.restore();
        }
    }
}
