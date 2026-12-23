package com.apogee.dashboard.data;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;


import android.content.*;
import com.apogee.dashboard.core.domain.IssOrbit;
import com.apogee.dashboard.data.network.*;
import java.util.Random;
import org.json.JSONException;
import java.io.IOException;

public final class OrbitStore {
    private static final String URL = "https://celestrak.org/NORAD/elements/gp.php?CATNR=25544&FORMAT=JSON";
    private final SharedPreferences prefs;
    private final HostBudget budget;

    public OrbitStore(Context app) {
        prefs = app.getSharedPreferences("orbit",Context.MODE_PRIVATE);
        budget = new HostBudget(prefs);
    }

    public String refresh(long now) {
        if (!FeatureFlags.permits(Source.CELESTRAK)) return "Orbit refresh disabled";
        long minute = now/60000%30;
        if (minute<2 || minute>=28) return "Busy provider window · try again in five minutes";
        long interval = 21600000L+new Random().nextInt(300001);
        HostBudget.Result gate = budget.reserve("gp",now,interval);
        if (gate==HostBudget.Result.STORAGE_ERROR) return "Orbit budget unavailable";
        if (gate!=HostBudget.Result.RESERVED) return "Refresh limited · six hours plus up to five minutes";
        try {
            HttpTransport.HttpResponse result = new Ll2HttpTransport().get(URL);
            if (result.statusCode!=200) {
                if (!budget.retry("gp",System.currentTimeMillis(),result.statusCode,result.retryAfterHeader,interval))
                    return "Orbit cooldown storage unavailable";
                return "CelesTrak unavailable · HTTP "+result.statusCode;
            }
            if (result.body.length()>8192) return "Unexpected element data";
            IssOrbit candidate = IssOrbit.fromJson(result.body,now);
            IssOrbit old = load();
            if (!candidate.usable(now) || (old!=null && old.usable(now) && candidate.epoch<old.epoch))
                return "Outdated or future elements";
            return prefs.edit().putString("elements",result.body).putLong("fetch",now).commit()
                    ? "Elements updated" : "Storage unavailable";
        } catch (JSONException | IOException | RuntimeException failure) {
            return "Update unavailable · using saved elements if valid";
        }
    }

    public IssOrbit load() {
        if (!FeatureFlags.permits(Source.CELESTRAK)) return null;
        try {
            return IssOrbit.fromJson(prefs.getString("elements","[]"),prefs.getLong("fetch",0));
        } catch (JSONException | RuntimeException failure) {
            return null;
        }
    }

    public float coordinate(boolean latitude) {
        return prefs.getFloat(latitude ? "lat" : "lon",latitude ? 51.61f : 0.52f);
    }

    public void save(float lat,float lon) {
        if (!prefs.edit().putFloat("lat",lat).putFloat("lon",lon).commit()) throw new IllegalStateException();
    }
}
