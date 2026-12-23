package com.apogee.dashboard.feature;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;


import android.app.*;
import com.apogee.dashboard.R;
import android.graphics.*;
import android.widget.*;
import android.view.View;
import android.text.InputType;
import com.apogee.dashboard.ApogeeApplication;
import com.apogee.dashboard.core.domain.IssOrbit;
import com.apogee.dashboard.core.domain.TimeFormatter;
import com.apogee.dashboard.data.OrbitStore;
import java.util.Locale;
import java.io.*;

/** The worker owns the propagator. The UI schedules only while the dialog is visible. */
public final class TrackDialog {
    private final Activity owner;
    private final ApogeeApplication app;
    private final AlertDialog dialog;
    private final World map;
    private final TextView status, position, passes;
    private final EditText lat, lon;
    private final Button refresh, save;
    private volatile boolean open = true;
    private int generation;
    private IssOrbit orbit;
    private Path land;
    private long computed, highWater, nextRise;
    private String forecast = "";
    private final Runnable tick = () -> update(false,false,false);

    public TrackDialog(Activity activity) {
        owner = activity;
        app = (ApogeeApplication) activity.getApplication();
        ScrollView scroll = new ScrollView(owner);
        LinearLayout body = new LinearLayout(owner);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        status = new TextView(owner);
        body.addView(status);
        position = new TextView(owner);
        body.addView(position);
        map = new World(owner);
        body.addView(map);
        LinearLayout controls = new LinearLayout(owner);
        lat = field("Latitude",controls);
        lon = field("Longitude",controls);
        save = new Button(owner);
        save.setText(R.string.save_site);
        save.setOnClickListener(v -> update(false,true,false));
        controls.addView(save);
        body.addView(controls);
        passes = new TextView(owner);
        body.addView(passes);
        refresh = new Button(owner);
        refresh.setText(R.string.refresh_orbit);
        refresh.setOnClickListener(v -> update(true,false,false));
        body.addView(refresh);
        TextView source = new TextView(owner);
        source.setText(R.string.map_source);
        body.addView(source);
        dialog = new AlertDialog.Builder(owner).setTitle("ISS · Calculated — not live telemetry")
                .setView(scroll).setNegativeButton(android.R.string.cancel,null).create();
        dialog.setOnDismissListener(d -> stop());
        dialog.show();
        update(false,false,true);
    }

    private EditText field(String hint,LinearLayout parent) {
        EditText field = new EditText(owner);
        field.setHint(hint);
        field.setContentDescription(hint);
        field.setSingleLine();
        field.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_SIGNED
                | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        parent.addView(field,new LinearLayout.LayoutParams(0,-2,1));
        return field;
    }

    private void update(boolean fetch,boolean edit,boolean initial) {
        if (!open) return;
        final String a = lat.getText().toString(), b = lon.getText().toString();
        map.removeCallbacks(tick);
        int token = ++generation;
        save.setEnabled(false);
        refresh.setEnabled(false);
        if (fetch || initial) {
            status.setText(fetch ? "Refreshing…" : "Loading saved elements…");
            if (fetch) {
                position.setText("");
                passes.setText("");
                map.point = null;
                map.invalidate();
            }
        }
        app.getExecutors().runOnIo(() -> {
            if (!open) return;
            String note = "", info = "No valid cached elements";
            float latitude = 51.61f, longitude = 0.52f;
            Path track = new Path();
            IssOrbit.Point current = null;
            String prediction = "";
            try {
                if (land==null) land = readLand();
                OrbitStore store = new OrbitStore(app);
                if (edit) {
                    try {
                        float x = Float.parseFloat(a), y = Float.parseFloat(b);
                        new IssOrbit.Observer(x,y);
                        store.save(Math.round(x*100)/100f,Math.round(y*100)/100f);
                        note = "Observer saved";
                    } catch (IllegalArgumentException bad) {
                        note = "Invalid coordinates · previous site retained";
                    }
                }
                latitude = store.coordinate(true);
                longitude = store.coordinate(false);
                if (fetch && open) note = app.getLaunchDataSource().currentState().isOffline()
                        ? "Offline" : store.refresh(System.currentTimeMillis());
                if (initial || fetch || edit) {
                    orbit = store.load();
                    computed = 0;
                }
                long now = System.currentTimeMillis();
                highWater = Math.max(highWater,now);
                if (orbit!=null && orbit.usable(now) && IssOrbit.clockSafe(now,highWater) && open) {
                    current = orbit.position(now);
                    IssOrbit.Point previous = null;
                    for (int i=0;i<=95;i++) {
                        long time = now+i*60000L;
                        if (time>orbit.epoch+604800000L) break;
                        IssOrbit.Point point = orbit.position(time);
                        float x = (float)point.longitude, y = (float)-point.latitude;
                        if (previous==null || !point.connects(previous)) track.moveTo(x,y);
                        else track.lineTo(x,y);
                        previous = point;
                    }
                    info = String.format(Locale.UK,"%s · %.2f°, %.2f° · %.0f km · elements %.1f h old",
                            TimeFormatter.formatUtcDateTime(now),current.latitude,current.longitude,
                            current.altitudeKm,(now-orbit.epoch)/3600000.0);
                    if (now-computed>=60000 || now<computed || now>=nextRise) {
                        forecast = predict(new IssOrbit.Observer(latitude,longitude),now);
                        computed = now;
                    }
                    prediction = forecast;
                } else if (orbit!=null) info = "Stale elements or clock mismatch · epoch "
                        +TimeFormatter.formatUtcDateTime(orbit.epoch);
            } catch (IOException | RuntimeException failure) {
                current = null;
                track.reset();
                info = "Calculation unavailable";
            }
            show(token,note,info,prediction,current,track,latitude,longitude,initial || edit);
        });
    }

    private String predict(IssOrbit.Observer site,long now) {
        StringBuilder result = new StringBuilder("Geometric · London time · bearings from north\nPossible at peak = sunlit, Sun below −6°, elevation ≥10°. Weather and brightness unknown.");
        int count = 0;
        nextRise = Long.MAX_VALUE;
        for (IssOrbit.Pass pass : orbit.geometric(site,now)) {
            result.append(String.format(Locale.UK,"\n%s · %d s · peak ~%.2f° · %.0f° to %.0f°",
                    TimeFormatter.formatLocalDateTimeUk(pass.rise),Math.round((pass.set-pass.rise)/1000.0),
                    pass.peakDegrees,orbit.bearing(site,pass.rise),orbit.bearing(site,pass.set)));
            nextRise = Math.min(nextRise,pass.rise);
            if (orbit.viewingCandidate(site,pass,now)) result.append(" · possible at peak");
            if (++count==4) break;
        }
        if (count==0) result.append("\nNo complete passes predicted before elements expire");
        return result.toString();
    }

    private void show(int token,String note,String info,String prediction,IssOrbit.Point point,Path track,
                      float latitude,float longitude,boolean fill) {
        app.getExecutors().runOnMain(() -> {
            if (!open || owner.isDestroyed() || token!=generation) return;
            if (!note.isEmpty() || fill) status.setText(note);
            if (fill) {
                lat.setText(String.format(Locale.US,"%.2f",latitude));
                lon.setText(String.format(Locale.US,"%.2f",longitude));
            }
            position.setText(info);
            passes.setText(prediction);
            map.land = land;
            map.track = track;
            map.point = point;
            map.invalidate();
            refresh.setEnabled(FeatureFlags.permits(Source.CELESTRAK));
            if (!refresh.isEnabled()) refresh.setText(R.string.offline_only);
            save.setEnabled(true);
            if (orbit!=null) map.postDelayed(tick,5000);
        });
    }

    private Path readLand() throws IOException {
        Path path = new Path();
        path.setFillType(Path.FillType.EVEN_ODD);
        try (BufferedReader input = new BufferedReader(new InputStreamReader(owner.getAssets().open("land.txt"),"UTF-8"))) {
            String line;
            while ((line=input.readLine())!=null) {
                String[] coordinates = line.split(" ");
                for (int i=0;i<coordinates.length;i+=2) {
                    float x = Integer.parseInt(coordinates[i])/10f;
                    float y = -Integer.parseInt(coordinates[i+1])/10f;
                    if (i==0) path.moveTo(x,y);
                    else path.lineTo(x,y);
                }
                path.close();
            }
        }
        return path;
    }

    private static final class World extends View {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path land, track;
        IssOrbit.Point point;
        World(Activity owner) { super(owner); }
        @Override protected void onMeasure(int width,int height) {
            int w = MeasureSpec.getSize(width);
            setMeasuredDimension(w,w/2);
        }
        @Override protected void onDraw(Canvas canvas) {
            canvas.drawColor(0xff091825);
            if (land==null) return;
            canvas.save();
            canvas.translate(getWidth()/2f,getHeight()/2f);
            canvas.scale(getWidth()/360f,getHeight()/180f);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(0xff34546b);
            canvas.drawPath(land,paint);
            if (point!=null) {
                paint.setColor(0xff67e8ff);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(1.1f);
                canvas.drawPath(track,paint);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(0xffffc24a);
                canvas.drawCircle((float)point.longitude,(float)-point.latitude,3,paint);
            }
            canvas.restore();
        }
    }

    private void stop() { open=false; map.removeCallbacks(tick); }
    public void close() { stop(); dialog.dismiss(); }
}
