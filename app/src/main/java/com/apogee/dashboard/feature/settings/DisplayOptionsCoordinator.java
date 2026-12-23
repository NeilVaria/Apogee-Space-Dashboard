package com.apogee.dashboard.feature.settings;

import android.content.Context;
import android.content.SharedPreferences;
import android.view.View;
import android.widget.Button;
import com.apogee.dashboard.ApogeeApplication;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.domain.DisplayPolicy;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.RepositoryState;
import com.apogee.dashboard.data.MissionAlerts;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;

/**
 * Coordinates Settings display options (night schedule, SpaceX mode, dashboard layout/rotation),
 * filtered RepositoryState caching, and checked off-main mission preference persistence
 * (P2-03, P3-03, EXP_05_07_INTEGRATION.md).
 */
public final class DisplayOptionsCoordinator {
    public interface Listener {
        void onOptionsChanged(boolean resetRotation);

        void onNightModeChanged(boolean nightActive);
    }

    public interface MissionPrefCallback {
        void onCompleted(boolean success, int messageResId);
    }

    private final SharedPreferences options;
    private final Listener listener;

    private RepositoryState cachedInput;
    private RepositoryState cachedOutput;
    private boolean nightActive;
    private long lastNightMinute = -1L;

    public DisplayOptionsCoordinator(Context context, Listener listener) {
        this.options = context.getSharedPreferences("expansion", Context.MODE_PRIVATE);
        this.listener = listener;
    }

    public SharedPreferences getPreferences() {
        return options;
    }

    public boolean isNightActive() {
        return nightActive;
    }

    public boolean isSpaceXOnly() {
        return options.getBoolean("spacex", false);
    }

    public boolean isFiltersActive() {
        return isSpaceXOnly()
                || !options.getString("provider", "").isEmpty()
                || !options.getString("rocket", "").isEmpty()
                || !options.getString("country", "").isEmpty();
    }

    public int getWidgetOrder() {
        return options.getInt("widgets", 0);
    }

    public boolean isShowOverview() {
        return options.getBoolean("overview", false);
    }

    public int getRotationSeconds() {
        return options.getInt("rotation", 0);
    }

    public boolean isRotationPaused() {
        return options.getBoolean("paused", false);
    }

    public void invalidateFilterCache() {
        cachedInput = null;
        cachedOutput = null;
    }

    public RepositoryState filteredState(RepositoryState raw) {
        if (raw == null || !isFiltersActive()) {
            return raw;
        }
        if (cachedInput != raw) {
            cachedInput = raw;
            cachedOutput = DisplayPolicy.filter(
                    raw,
                    isSpaceXOnly() ? "SpaceX" : options.getString("provider", ""),
                    options.getString("rocket", ""),
                    options.getString("country", ""));
        }
        return cachedOutput;
    }

    public boolean evaluateNight(long nowUtc, boolean manualOverride) {
        lastNightMinute = nowUtc / 60000L;
        long end = options.getBoolean("night", false)
                ? DisplayPolicy.nightEnd(nowUtc, options.getInt("start", 22), options.getInt("end", 7))
                : 0L;
        long override = options.getLong("manualUntil", 0L);
        if (manualOverride || override != end) {
            long next = manualOverride ? end : 0L;
            if (next != override) {
                options.edit().putLong("manualUntil", next).apply();
            }
            override = next;
        }
        boolean nextNight = DisplayPolicy.dim(end, override);
        boolean changed = nextNight != nightActive;
        nightActive = nextNight;
        if (changed) {
            listener.onNightModeChanged(nightActive);
        }
        return changed;
    }

    public void evaluateNightOnMinuteTick(long nowUtc) {
        if (lastNightMinute != nowUtc / 60000L) {
            evaluateNight(nowUtc, false);
        }
    }

    public void bindSettingsControls(View settingsRoot, long nowUtc) {
        if (settingsRoot == null) {
            return;
        }
        bindToggle(settingsRoot, R.id.night_auto, "night", "Night schedule · UK", nowUtc);
        bindOption(settingsRoot, R.id.night_start, "start", "Starts",
                new int[]{22, 23, 0, 19, 20, 21},
                new String[]{"22:00", "23:00", "00:00", "19:00", "20:00", "21:00"}, nowUtc);
        bindOption(settingsRoot, R.id.night_end, "end", "Ends",
                new int[]{7, 8, 9, 5, 6},
                new String[]{"07:00", "08:00", "09:00", "05:00", "06:00"}, nowUtc);
        bindToggle(settingsRoot, R.id.filter_spacex, "spacex", "SpaceX focus mode", nowUtc);
        bindOption(settingsRoot, R.id.widget_order, "widgets", "Dashboard cards",
                new int[]{0, 1, 2, 3},
                new String[]{"Featured / list", "List / featured", "Featured only", "List only"}, nowUtc);
        bindToggle(settingsRoot, R.id.show_overview, "overview", "7 / 30 day overview", nowUtc);
        bindOption(settingsRoot, R.id.rotation, "rotation", "Rotate",
                new int[]{0, 30, 60, 120},
                new String[]{"Off", "30s", "60s", "120s"}, nowUtc);
        bindToggle(settingsRoot, R.id.rotation_pause, "paused", "Pause", nowUtc);
    }

    private void bindOption(
            View root, int id, String key, String label, int[] values, String[] names, long nowUtc) {
        Button button = root.findViewById(id);
        if (button == null) {
            return;
        }
        int index = 0;
        int current = options.getInt(key, values[0]);
        for (int i = 0; i < values.length; i++) {
            if (values[i] == current) {
                index = i;
                break;
            }
        }
        button.setText(root.getContext().getString(R.string.option_pair, label, names[index]));
        final int next = values[(index + 1) % values.length];
        button.setOnClickListener(v -> {
            options.edit().putInt(key, next).apply();
            boolean resetRotation = "rotation".equals(key);
            evaluateNight(nowUtc, false);
            bindSettingsControls(root, nowUtc);
            listener.onOptionsChanged(resetRotation);
        });
    }

    private void bindToggle(View root, int id, String key, String label, long nowUtc) {
        Button button = root.findViewById(id);
        if (button == null) {
            return;
        }
        boolean on = options.getBoolean(key, false);
        button.setText(root.getContext().getString(R.string.option_pair, label, on ? "On" : "Off"));
        button.setOnClickListener(v -> {
            SharedPreferences.Editor editor = options.edit().putBoolean(key, !on);
            if ("spacex".equals(key)) {
                editor.remove("provider");
            }
            editor.apply();
            invalidateFilterCache();
            if ("night".equals(key)) {
                evaluateNight(nowUtc, false);
            }
            bindSettingsControls(root, nowUtc);
            listener.onOptionsChanged(false);
        });
    }

    /**
     * Persists favourite, pin, or reminder mutations through MissionArchive.setMission(...)
     * (single serialized IO writer: persists before cancellation, serializes against alarm
     * delivery, and maps LIMIT / UNAVAILABLE / STORAGE_ERROR / SCHEDULE_UNAVAILABLE separately).
     */
    public static void mutateMissionPreferenceAsync(
            ApogeeApplication app,
            Launch launch,
            LaunchSnapshot rawSnapshot,
            int action,
            MissionPrefCallback callback) {
        if (rawSnapshot == null || rawSnapshot.isSynthetic() || launch == null) {
            callback.onCompleted(false, R.string.pref_requires_live);
            return;
        }
        final String id = launch.getId();
        app.getExecutors().runOnIo(() -> {
            SharedPreferences p = MissionAlerts.prefs(app);
            Set<String> ids = p.getStringSet("ids", Collections.emptySet());
            boolean isFav = ids.contains(id);
            boolean isPinned = id.equals(p.getString("pin", null));
            boolean isAlert = p.getBoolean("alert." + id, false);

            boolean nextFav;
            boolean nextPin;
            boolean nextAlert;
            if (action == 0) {
                nextFav = !isFav;
                nextPin = nextFav && isPinned;
                nextAlert = nextFav && isAlert;
            } else if (action == 1) {
                nextPin = !isPinned;
                nextFav = true;
                nextAlert = isAlert;
            } else {
                nextAlert = !isAlert;
                nextFav = true;
                nextPin = isPinned;
            }

            com.apogee.dashboard.data.MissionArchive.PreferenceResult result =
                    app.getArchive().setMission(launch, rawSnapshot, nextFav, nextPin, nextAlert);

            final boolean ok;
            final int msg;
            switch (result) {
                case SAVED:
                    ok = true;
                    msg = nextFav ? R.string.pref_saved_notice : R.string.pref_removed_notice;
                    break;
                case LIMIT:
                    ok = false;
                    msg = R.string.pref_limit_reached;
                    break;
                case SCHEDULE_UNAVAILABLE:
                    ok = true;
                    msg = R.string.pref_schedule_unavailable;
                    break;
                case STORAGE_ERROR:
                    ok = false;
                    msg = R.string.pref_save_failed;
                    break;
                case UNAVAILABLE:
                default:
                    ok = false;
                    msg = R.string.pref_requires_live;
                    break;
            }
            app.getExecutors().runOnMain(() -> callback.onCompleted(ok, msg));
        });
    }
}
