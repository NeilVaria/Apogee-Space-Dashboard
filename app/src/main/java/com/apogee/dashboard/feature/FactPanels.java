package com.apogee.dashboard.feature;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import android.widget.*;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.domain.*;
import com.apogee.dashboard.core.domain.MissionFacts.*;
import java.util.*;

/** Unmounted components for reviewed provider records. Callbacks own navigation and IO. */
public final class FactPanels {
    private FactPanels() {}

    private static LinearLayout column(Context c) {
        LinearLayout view = new LinearLayout(c);
        view.setOrientation(LinearLayout.VERTICAL);
        return view;
    }

    private static void text(LinearLayout panel,String value) {
        TextView label = new TextView(panel.getContext());
        label.setTextAppearance(panel.getContext(),android.R.style.TextAppearance_Material_Body1);
        label.setTextSize(16);
        label.setPadding(12,10,12,10);
        label.setText(value);
        panel.addView(label);
    }

    public static View mission(Context c,String launchId,List<Payload> payloads,List<Stage> stages) {
        LinearLayout panel = column(c);
        List<Payload> linkedPayloads = MissionFacts.payloadsFor(launchId,payloads);
        if (linkedPayloads.isEmpty()) text(panel,FactRows.payload(null));
        for (Payload p : linkedPayloads) text(panel,FactRows.payload(p));
        boolean linked = false;
        for (Stage stage : stages) if (stage.launchId.equals(launchId)) {
            linked = true;
            text(panel,FactRows.stage(stage));
        }
        if (!linked) text(panel,FactRows.stage(null));
        return panel;
    }

    public interface Selection { void select(String id); }

    public static ListView directory(Context c,Map<String,String> labels,Selection action) {
        ListView list = new ListView(c);
        List<String> ids = new ArrayList<>(labels.keySet());
        List<String> rows = new ArrayList<>();
        for (String id : ids) rows.add(labels.get(id));
        list.setAdapter(new ArrayAdapter<>(c,android.R.layout.simple_list_item_1,rows));
        list.setOnItemClickListener((parent,v,index,item) -> action.select(ids.get(index)));
        return list;
    }

    public static View booster(Context c,Fleet fleet,Stage stage,Selection openLaunch) {
        LinearLayout panel = column(c);
        text(panel,fleet.scope());
        text(panel,FactRows.stage(stage));
        Map<String,String> flights = new LinkedHashMap<>();
        for (Launch l : fleet.flights(stage.booster.id)) flights.put(l.getId(),LaunchHistory.row(l));
        if (flights.isEmpty()) text(panel,"No linked flights in this cache");
        else panel.addView(directory(c,flights,openLaunch),new LinearLayout.LayoutParams(-1,0,1));
        return panel;
    }

    public static View milestones(Context c,List<Event> records,long asOf,Selection openEvidence) {
        Map<String,String> rows = new LinkedHashMap<>();
        for (Event e : MissionFacts.milestones(records,asOf)) rows.put(e.record.id,FactRows.milestone(e));
        if (!rows.isEmpty()) return directory(c,rows,openEvidence);
        LinearLayout empty = column(c);
        text(empty,"No verified milestones in this cache");
        return empty;
    }

    public static View comparison(Context c,Rocket left,Rocket right) {
        LinearLayout panel = column(c);
        text(panel,FactRows.comparison(left,right));
        if (left.configuration.id.equals(right.configuration.id)) return panel;
        LinearLayout specs = new LinearLayout(c);
        for (Rocket rocket : new Rocket[]{left,right}) {
            LinearLayout details = column(c);
            text(details,FactRows.rocket(rocket));
            specs.addView(details,new LinearLayout.LayoutParams(0,-2,1));
        }
        panel.addView(specs);
        if (left.heightM!=null && right.heightM!=null) {
            View bars = new Heights(c,left,right);
            panel.addView(bars,new LinearLayout.LayoutParams(-1,Math.round(144*c.getResources().getDisplayMetrics().density)));
        }
        return panel;
    }

    private static final class Heights extends View {
        private final Rocket a,b;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        Heights(Context c,Rocket a,Rocket b) {
            super(c);
            this.a = a;
            this.b = b;
            paint.setColor(c.getResources().getColor(R.color.apogee_accent));
            setContentDescription(a.name+" "+a.heightM+" m · "+b.name+" "+b.heightM+" m");
        }
        @Override protected void onDraw(Canvas canvas) {
            float w = getWidth(), base = getHeight()-2;
            double[] heights = a.bars(b,(int)base);
            if (heights.length!=2) return;
            canvas.drawRect(0,base,w,base+1,paint);
            for (int i=0;i<2;i++) {
                float x = w*(0.25f+i*0.5f);
                canvas.drawRect(x-w/20,base-(float)heights[i],x+w/20,base,paint);
            }
        }
    }
}
