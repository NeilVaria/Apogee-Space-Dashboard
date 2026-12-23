package com.apogee.dashboard.feature;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;


import android.app.*;
import com.apogee.dashboard.R;
import android.content.*;
import android.graphics.Bitmap;
import android.net.Uri;
import android.widget.*;
import com.apogee.dashboard.ApogeeApplication;
import com.apogee.dashboard.core.domain.*;
import com.apogee.dashboard.core.domain.Discovery.*;
import com.apogee.dashboard.data.DiscoveryStore;
import org.json.*;

public final class ExploreDialog {
    private final Activity owner;
    private final ApogeeApplication app;
    private final AlertDialog dialog;
    private final LinearLayout body;
    private final Button news, apod;
    private final TextView status;
    private final ScrollView scroll;
    private volatile boolean open = true;
    private Bitmap photo;

    public ExploreDialog(Activity activity) {
        owner = activity;
        app = (ApogeeApplication) activity.getApplication();
        LinearLayout panel = new LinearLayout(owner);
        panel.setOrientation(LinearLayout.VERTICAL);
        LinearLayout actions = new LinearLayout(owner);
        news = button("Refresh news");
        apod = button("Refresh APOD");
        news.setOnClickListener(v -> load(Feed.NEWS));
        apod.setOnClickListener(v -> load(Feed.APOD));
        actions.addView(news,new LinearLayout.LayoutParams(0,-2,1));
        actions.addView(apod,new LinearLayout.LayoutParams(0,-2,1));
        panel.addView(actions);
        status = new TextView(owner);
        panel.addView(status);
        scroll = new ScrollView(owner);
        body = new LinearLayout(owner);
        body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);
        panel.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        dialog = new AlertDialog.Builder(owner).setTitle("Explore").setView(panel)
                .setNegativeButton(android.R.string.cancel,null).create();
        dialog.setOnDismissListener(d -> {
            open = false;
            clear();
        });
        dialog.show();
        load(null);
    }

    private Button button(String label) {
        Button b = new Button(owner);
        b.setAllCaps(false);
        b.setText(label);
        return b;
    }

    private void clear() {
        body.removeAllViews();
        if (photo!=null) photo.recycle();
        photo = null;
    }

    private void label(String text) {
        TextView view = new TextView(owner);
        view.setTextSize(16);
        view.setPadding(12,12,12,8);
        view.setText(text);
        body.addView(view);
    }

    private void entry(String text, String source, String link) {
        label(text);
        if (!Webcast.allowed(true,link)) {
            label(source);
            return;
        }
        Button b = button(source+" ↗");
        b.setOnClickListener(v -> {
            try {
                owner.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link))
                        .addCategory(Intent.CATEGORY_BROWSABLE));
            } catch (ActivityNotFoundException | SecurityException unavailable) {
                status.setText(R.string.browser_missing);
            }
        });
        body.addView(b);
    }

    private void load(Feed feed) {
        if (photo!=null) clear();
        news.setEnabled(false);
        apod.setEnabled(false);
        status.setText(feed==null ? "Reading saved content…" : "Refreshing…");
        app.getExecutors().runOnIo(() -> {
            if (!open) return;
            String note = "Saved content";
            JSONArray headlines = new JSONArray(), pictures = new JSONArray();
            long n = 0, p = 0;
            Bitmap image = null;
            try {
                DiscoveryStore store = new DiscoveryStore(app);
                if (feed!=null) note = app.getLaunchDataSource().currentState().isOffline()
                        ? "Offline · saved content" : store.refresh(feed);
                headlines = store.read(Feed.NEWS);
                pictures = store.read(Feed.APOD);
                n = store.fetched(Feed.NEWS);
                p = store.fetched(Feed.APOD);
                if (pictures.length()>0) image = store.picture(pictures.getJSONArray(0).getString(3));
            } catch (JSONException | RuntimeException failure) {
                note = "Saved content unavailable";
            }
            render(feed,note,headlines,pictures,n,p,image);
        });
    }

    private void render(Feed feed,String note,JSONArray headlines,JSONArray pictures,long n,long p,Bitmap image) {
        app.getExecutors().runOnMain(() -> {
            if (!open || owner.isDestroyed()) {
                if (image!=null) image.recycle();
                return;
            }
            clear();
            photo = image;
            status.setText(note);
            news.setEnabled(FeatureFlags.permits(Source.NEWS));
            apod.setEnabled(FeatureFlags.permits(Source.APOD));
            if (!news.isEnabled()) news.setText(R.string.news_offline);
            if (!apod.isEnabled()) apod.setText(R.string.apod_offline);
            label("On this day · London");
            for (Item day : Discovery.events(System.currentTimeMillis())) entry(day.title,day.credit,day.link);
            if (feed==Feed.NEWS) section(Feed.NEWS,headlines,n);
            section(Feed.APOD,pictures,p);
            if (feed!=Feed.NEWS) section(Feed.NEWS,headlines,n);
            scroll.scrollTo(0,0);
        });
    }

    private void section(Feed feed, JSONArray rows, long saved) {
        long age = System.currentTimeMillis()-saved;
        String title = feed==Feed.APOD ? "Astronomy Picture of the Day" : "Spaceflight News API";
        label(title+" · "+(rows.length()==0 ? "No saved entries" :
                (age<0 || age>=feed.interval ? "Stale" : "Cached")+" · "+TimeFormatter.formatUtcDateTime(saved)));
        if (feed==Feed.APOD && rows.length()>0) {
            if (photo==null) label("Metadata only");
            else {
                ImageView view = new ImageView(owner);
                view.setAdjustViewBounds(true);
                view.setImageBitmap(photo);
                view.setContentDescription(rows.optJSONArray(0).optString(0));
                body.addView(view);
            }
        }
        for (int i=0;i<rows.length();i++) {
            JSONArray row = rows.optJSONArray(i);
            if (row!=null) entry(row.optString(0),row.optString(1),row.optString(2));
        }
    }

    public void close() {
        open = false;
        dialog.dismiss();
    }
}
