package com.apogee.dashboard.feature;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;


import android.app.*;
import com.apogee.dashboard.R;
import android.content.*;
import android.net.Uri;
import android.widget.*;
import com.apogee.dashboard.ApogeeApplication;
import com.apogee.dashboard.core.domain.*;
import com.apogee.dashboard.data.UpdateStore;
import java.util.*;
import org.json.*;

public final class UpdateDialog {
    private final Activity owner;
    private final ApogeeApplication app;
    private final String id;
    private final boolean webcast;
    private final ImageView image;
    private final Button browser;
    private final AlertDialog dialog;
    private final ListView list;
    private final TextView note;
    private final Button refresh;
    private volatile boolean open = true;

    public UpdateDialog(Activity owner,String id,boolean webcast) {
        this.webcast = webcast;
        this.owner = owner;
        this.id = id;
        app = (ApogeeApplication) owner.getApplication();
        LinearLayout panel = new LinearLayout(owner);
        panel.setOrientation(LinearLayout.VERTICAL);
        note = new TextView(owner);
        panel.addView(note);
        refresh = new Button(owner);
        refresh.setText(webcast ? "Check official webcast" : "Check for updates");
        refresh.setOnClickListener(v -> load(true));
        panel.addView(refresh);
        list = new ListView(owner);
        panel.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        list.setVisibility(webcast ? android.view.View.GONE : android.view.View.VISIBLE);
        image = new ImageView(owner);
        image.setVisibility(android.view.View.GONE);
        image.setContentDescription("QR for the official webcast");
        panel.addView(image,new LinearLayout.LayoutParams(-1,0,1));
        browser = new Button(owner);
        browser.setVisibility(android.view.View.GONE);
        panel.addView(browser);
        dialog = new AlertDialog.Builder(owner).setTitle(webcast ? "Official webcast · LL2" : "Mission updates · LL2")
                .setView(panel).setNegativeButton(android.R.string.cancel,null).create();
        dialog.setOnDismissListener(d -> open=false);
        dialog.show();
        load(false);
    }

    private void load(boolean fetch) {
        refresh.setEnabled(false);
        image.setVisibility(android.view.View.GONE);
        browser.setVisibility(android.view.View.GONE);
        note.setText(fetch ? "Checking…" : "Reading saved updates…");
        app.getExecutors().runOnIo(() -> {
            List<String> text = new ArrayList<>(), links = new ArrayList<>();
            String status = webcast ? "Saved link" : "Saved updates";
            String official = "";
            try {
                UpdateStore store = app.getUpdates();
                if (fetch && open) status = app.getLaunchDataSource().currentState().isOffline() ? "Offline"
                        : store.refresh(id,app.getLaunchDataSource().currentSnapshot(),() -> open);
                UpdateStore.Page page = store.read(id);
                long age = System.currentTimeMillis()-page.fetched;
                status += page.fetched==0 ? " · no cache" : " · "+TimeFormatter.formatUtcDateTime(page.fetched)
                        +(age<0 ? " · check clock" : " · "+age/60000+" min old");
                if (webcast) {
                    if (age>=0 && age<86400000L && Webcast.eligible(true,page.webcast)) official = page.webcast;
                    else status += " · no current verified link";
                }
                if (!webcast && page.fetched>0 && page.rows.length()==0) status += " · no updates supplied";
                for (int i=0;!webcast && i<page.rows.length();i++) {
                    JSONArray row = page.rows.getJSONArray(i);
                    String link = row.getString(2);
                    links.add(link);
                    text.add(TimeFormatter.formatUtcDateTime(row.getLong(0))+" · "+row.getString(1)
                            +(link.isEmpty() ? "" : "\nSource ↗ "+Uri.parse(link).getHost()));
                }
            } catch (RuntimeException | JSONException unavailable) {
                status = "Updates unavailable";
            }
            String message = status;
            String destination = official;
            android.graphics.Bitmap qr = destination.isEmpty() ? null : bitmap(destination);
            app.getExecutors().runOnMain(() -> {
                if (!open || owner.isDestroyed()) return;
                refresh.setEnabled(FeatureFlags.permits(webcast ? Source.WEBCAST : Source.TIMELINE));
                if (!refresh.isEnabled()) refresh.setText(R.string.offline_only);
                note.setText(message);
                if (webcast) {
                    if (qr!=null) {
                        image.setImageBitmap(qr);
                        image.setVisibility(android.view.View.VISIBLE);
                        browser.setText(owner.getString(R.string.open_site,Uri.parse(destination).getHost()));
                        browser.setVisibility(android.view.View.VISIBLE);
                        browser.setOnClickListener(v -> browse(destination));
                    }
                    return;
                }
                list.setAdapter(new ArrayAdapter<>(owner,android.R.layout.simple_list_item_1,text));
                list.setOnItemClickListener((parent,v,index,item) -> {
                    String link = links.get(index);
                    browse(link);
                });
            });
        });
    }

    private void browse(String link) {
        if (!Webcast.allowed(true,link)) return;
        try {
            owner.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse(link))
                    .addCategory(Intent.CATEGORY_BROWSABLE));
        } catch (ActivityNotFoundException | SecurityException missing) {
            note.setText(R.string.browser_missing);
        }
    }

    private static android.graphics.Bitmap bitmap(String link) {
        io.nayuki.qrcodegen.QrCode qr = Webcast.encode(true,link);
        if (qr==null) return null;
        int scale = 480/(qr.size+8);
        int size = (qr.size+8)*scale;
        android.graphics.Bitmap result = android.graphics.Bitmap.createBitmap(size,size,
                android.graphics.Bitmap.Config.RGB_565);
        android.graphics.Canvas canvas = new android.graphics.Canvas(result);
        canvas.drawColor(android.graphics.Color.WHITE);
        android.graphics.Paint black = new android.graphics.Paint();
        for (int y=0;y<qr.size;y++) {
            for (int x=0;x<qr.size;x++) {
                if (qr.getModule(x,y)) canvas.drawRect((x+4)*scale,(y+4)*scale,(x+5)*scale,(y+5)*scale,black);
            }
        }
        return result;
    }

    public void close() { open=false; dialog.dismiss(); }
}
