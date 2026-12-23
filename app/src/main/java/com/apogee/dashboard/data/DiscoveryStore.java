package com.apogee.dashboard.data;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;


import android.content.*;
import android.graphics.*;
import com.apogee.dashboard.core.domain.Discovery;
import com.apogee.dashboard.core.domain.Discovery.*;
import com.apogee.dashboard.data.network.*;
import java.io.*;
import java.util.*;
import org.json.*;

/** Only called on the application serial IO executor. One snapshot per feed. */
public final class DiscoveryStore {
    private final HostBudget budget;
    private final SharedPreferences prefs;
    private final File folder;
    private final Ll2HttpTransport http = new Ll2HttpTransport();

    public DiscoveryStore(Context app) {
        prefs = app.getSharedPreferences("explore",Context.MODE_PRIVATE);
        folder = app.getCacheDir();
        budget = new HostBudget(prefs);
    }

    public static final class Page {
        public final long fetched;
        public final List<Item> rows;
        private Page(long fetched,List<Item> rows) {
            this.fetched = fetched;
            this.rows = rows;
        }
    }

    public Page load(Feed feed) {
        try {
            long checked = fetched(feed);
            if (checked<=0) return null;
            return new Page(checked,Discovery.fromCache(feed,read(feed),FeatureFlags.permits(Source.APOD_IMAGE)));
        } catch (JSONException | RuntimeException invalid) {
            return null;
        }
    }

    public Bitmap image(String url) { return picture(url); }

    public String refresh(Feed feed,long requestedAt) {
        // Use the dispatch clock for budget accounting. Never trust a queued UI timestamp.
        if (requestedAt<=0 || requestedAt>System.currentTimeMillis()+60000L) return "Check device clock";
        return refresh(feed);
    }

    interface WallClock { long now(); }

    static final class Response {
        final HttpTransport.HttpResponse value;
        final long completed;
        Response(HttpTransport http,Feed feed,WallClock clock) throws HttpTransport.TransportException {
            value = http.get(feed.url);
            completed = clock.now();
        }
    }

    public String refresh(Feed feed) {
        if (!FeatureFlags.permits(feed==Feed.APOD ? Source.APOD : Source.NEWS)) return "Refresh disabled";
        String key = feed.name();
        long now = System.currentTimeMillis();
        HostBudget.Result gate = budget.reserve(key,now,feed.interval);
        if (gate==HostBudget.Result.STORAGE_ERROR) return "Budget unavailable · showing saved content";
        if (gate!=HostBudget.Result.RESERVED) return "Refresh limited · showing saved content";
        try {
            Response received = new Response(http,feed,System::currentTimeMillis);
            HttpTransport.HttpResponse response = received.value;
            if (response.statusCode!=200) {
                if (!budget.retry(key,received.completed,response.statusCode,response.retryAfterHeader,feed.interval))
                    return "Cooldown storage unavailable · showing saved content";
                return "Service unavailable · HTTP "+response.statusCode;
            }
            List<Item> rows = Discovery.parse(feed,response.body);
            JSONArray cache = new JSONArray();
            for (Item row : rows) cache.put(new JSONArray().put(row.title).put(row.credit)
                    .put(row.link).put(row.image == null ? "" : row.image));
            if (!prefs.edit().putString(key,cache.toString()).putLong(key+"Time",received.completed).commit())
                return "Could not save metadata";
            if (feed == Feed.APOD && FeatureFlags.permits(Source.APOD_IMAGE) && rows.get(0).image!=null) {
                if (!download(rows.get(0).image)) return "Metadata updated · image unavailable";
            }
            return "Updated";
        } catch (IOException | JSONException | RuntimeException failure) {
            return "Update unavailable · showing saved content";
        }
    }

    private static boolean allowed(Feed feed) {
        return FeatureFlags.permits(feed==Feed.APOD ? Source.APOD : Source.NEWS);
    }

    public long fetched(Feed feed) { return allowed(feed) ? prefs.getLong(feed.name()+"Time",0) : 0; }

    public JSONArray read(Feed feed) throws JSONException {
        return allowed(feed) ? new JSONArray(prefs.getString(feed.name(),"[]")) : new JSONArray();
    }

    private boolean download(String url) {
        // The public image CDN has its own host limit. Never issue a second API call.
        if (folder==null || !FeatureFlags.permits(Source.APOD_IMAGE)
                || budget.reserve("APOD_IMAGE",System.currentTimeMillis(),Feed.APOD.interval)
                !=HostBudget.Result.RESERVED) return false;
        File temp = new File(folder,"apod.part");
        File next = new File(folder,"apod.next");
        File cached = new File(folder,"apod.jpg");
        Bitmap bitmap = null;
        try {
            if (next.exists() && !next.delete()) return false;
            try (FileOutputStream out = new FileOutputStream(temp)) {
                HttpTransport.HttpResponse response = http.request(url,out);
                if (response.statusCode!=200) {
                    budget.retry("APOD_IMAGE",System.currentTimeMillis(),response.statusCode,
                            response.retryAfterHeader,Feed.APOD.interval);
                    return false;
                }
            }
            bitmap = decode(temp);
            if (bitmap==null) return false;
            try (FileOutputStream out = new FileOutputStream(next)) {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG,85,out)) return false;
            }
            if (next.length()>2097152 || !prefs.edit().remove("image").commit()) return false;
            return next.renameTo(cached) && prefs.edit().putString("image",url).commit();
        } catch (IOException failure) {
            return false;
        } finally {
            if (bitmap!=null) bitmap.recycle();
            temp.delete();
            next.delete();
        }
    }

    public Bitmap picture(String url) {
        if (!FeatureFlags.permits(Source.APOD_IMAGE) || folder==null || url==null || url.isEmpty() || !url.equals(prefs.getString("image",null))) return null;
        return decode(new File(folder,"apod.jpg"));
    }

    private static Bitmap decode(File file) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(),options);
        options.inSampleSize = Discovery.sample(options.outWidth,options.outHeight);
        if (options.inSampleSize==0 || !("image/jpeg".equals(options.outMimeType)
                || "image/png".equals(options.outMimeType))) return null;
        options.inJustDecodeBounds = false;
        Bitmap result = BitmapFactory.decodeFile(file.getPath(),options);
        if (result!=null && (result.getWidth()>800 || result.getHeight()>480)) {
            result.recycle();
            return null;
        }
        return result;
    }
}
