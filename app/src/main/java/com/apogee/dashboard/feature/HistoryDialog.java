package com.apogee.dashboard.feature;
import com.apogee.dashboard.core.flags.FeatureFlags;
import com.apogee.dashboard.core.flags.FeatureFlags.Source;


import android.app.*;
import com.apogee.dashboard.R;
import android.widget.*;
import com.apogee.dashboard.ApogeeApplication;
import com.apogee.dashboard.core.domain.*;
import com.apogee.dashboard.data.HistoryStore;
import java.util.*;

public final class HistoryDialog {
    private final Activity activity;
    private final ApogeeApplication app;
    private final HistoryStore store;
    private final EditText query;
    private final TextView summary;
    private final Button search, fetch;
    private final ListView list;
    private final AlertDialog dialog;
    private volatile boolean open = true;
    private int page;

    public HistoryDialog(Activity owner) {
        activity = owner;
        app = (ApogeeApplication) owner.getApplication();
        store = app.getHistory();
        LinearLayout panel = new LinearLayout(owner);
        panel.setOrientation(LinearLayout.VERTICAL);
        summary = new TextView(owner);
        panel.addView(summary);
        LinearLayout controls = new LinearLayout(owner);
        query = new EditText(owner);
        query.setHint("Name, rocket, provider or outcome");
        query.setSingleLine();
        controls.addView(query,new LinearLayout.LayoutParams(0,-2,1));
        search = new Button(owner);
        search.setText(R.string.search_history);
        search.setOnClickListener(v -> run(false));
        controls.addView(search);
        fetch = new Button(owner);
        fetch.setText(owner.getString(R.string.load_history,1));
        fetch.setOnClickListener(v -> run(true));
        controls.addView(fetch);
        panel.addView(controls);
        list = new ListView(owner);
        panel.addView(list,new LinearLayout.LayoutParams(-1,0,1));
        dialog = new AlertDialog.Builder(owner).setTitle("Launch history · LL2")
                .setView(panel).setNegativeButton(android.R.string.cancel,null).create();
        dialog.setOnDismissListener(d -> open = false);
        dialog.show();
        run(false);
    }

    private void run(boolean network) {
        String term = query.getText().toString().trim().toLowerCase(Locale.UK);
        fetch.setEnabled(false);
        search.setEnabled(false);
        summary.setText(R.string.history_read);
        app.getExecutors().runOnIo(() -> {
            List<String> rows = new ArrayList<>();
            String status;
            int next = page;
            try {
                String note = "";
                if (network && open
                        && app.getLaunchDataSource().currentState().isOffline()) note = "Offline";
                else if (network && open) {
                    note = store.fetch(page, app.getLaunchDataSource().currentSnapshot(), () -> open);
                    if (note.startsWith("Fetched") || note.equals("Page already cached")) next++;
                }
                List<Launch> all = store.load();
                for (Launch l : all) {
                    String row = LaunchHistory.row(l);
                    if (row.toLowerCase(Locale.UK).contains(term)) rows.add(row);
                }
                long oldest = store.oldestFetch();
                status = note + " · " + rows.size() + " matches / " + all.size() + " cached"
                        + (oldest == 0 ? "" : " · oldest check " + TimeFormatter.formatUtcDateTime(oldest));
            } catch (RuntimeException failure) {
                status = "History storage unavailable";
            }
            String message = status;
            int following = next;
            app.getExecutors().runOnMain(() -> {
                if (!open || activity.isDestroyed()) return;
                summary.setText(message);
                list.setAdapter(new ArrayAdapter<>(activity, android.R.layout.simple_list_item_1, rows));
                page = following % 10;
                fetch.setText(activity.getString(R.string.load_history,page+1));
                fetch.setEnabled(FeatureFlags.permits(Source.HISTORY));
                if (!fetch.isEnabled()) fetch.setText(R.string.offline_only);
                search.setEnabled(true);
            });
        });
    }

    public void close() { dialog.dismiss(); }
}
