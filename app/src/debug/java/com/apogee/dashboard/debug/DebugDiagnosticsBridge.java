package com.apogee.dashboard.debug;

import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.content.res.Configuration;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.diagnostics.DiagnosticsBridge;
import com.apogee.dashboard.core.domain.Clock;
import com.apogee.dashboard.core.domain.LaunchDataSource;
import com.apogee.dashboard.core.platform.AppExecutors;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Debug-only implementation of DiagnosticsBridge loaded via reflection in DEBUG builds only.
 * Defaults to live LaunchRepository; provides opt-in synthetic scenario preview,
 * controlled T08 200% font-scale configuration override, and LL2 TLS probe.
 */
public final class DebugDiagnosticsBridge implements DiagnosticsBridge {
    private SyntheticFixtureDataSource dataSource;
    private String lastProbeSummary;
    private volatile float fontScaleOverride = 0f;
    private final AtomicBoolean probeInFlight = new AtomicBoolean(false);

    public DebugDiagnosticsBridge() {
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    @Override
    public LaunchDataSource wrapDataSource(LaunchDataSource liveDataSource, Clock clock) {
        if (dataSource == null) {
            dataSource = new SyntheticFixtureDataSource(liveDataSource, clock);
        }
        return dataSource;
    }

    @Override
    public Context wrapActivityContext(Context base) {
        if (fontScaleOverride <= 0f) {
            return base;
        }
        Configuration config = new Configuration(base.getResources().getConfiguration());
        config.fontScale = fontScaleOverride;
        return base.createConfigurationContext(config);
    }

    @Override
    public void attachSettingsDiagnostics(
            final ViewGroup debugSlot,
            final AppExecutors executors,
            final Runnable onScenarioChanged) {
        if (debugSlot == null) {
            return;
        }
        debugSlot.removeAllViews();
        debugSlot.setVisibility(View.VISIBLE);

        Context context = debugSlot.getContext();
        View panel = LayoutInflater.from(context)
                .inflate(R.layout.view_debug_diagnostics, debugSlot, false);
        debugSlot.addView(panel);

        final LinearLayout scenarioContainer = panel.findViewById(R.id.debug_scenario_buttons);
        renderScenarioButtons(context, scenarioContainer, onScenarioChanged);

        final Button probeButton = panel.findViewById(R.id.debug_probe_button);
        final TextView probeResultView = panel.findViewById(R.id.debug_probe_result);
        if (lastProbeSummary != null) {
            probeResultView.setText(lastProbeSummary);
        }
        probeButton.setEnabled(!probeInFlight.get());

        probeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                if (!probeInFlight.compareAndSet(false, true)) {
                    return;
                }
                probeButton.setEnabled(false);
                probeResultView.setText(R.string.debug_probe_running);
                executors.runOnIo(new Runnable() {
                    @Override
                    public void run() {
                        final Ll2TlsProbe.Result result = Ll2TlsProbe.executeStrictProbe();
                        executors.runOnMain(new Runnable() {
                            @Override
                            public void run() {
                                probeInFlight.set(false);
                                lastProbeSummary = result.formatForDisplay();
                                probeButton.setEnabled(true);
                                probeResultView.setText(lastProbeSummary);
                            }
                        });
                    }
                });
            }
        });
    }

    private void renderScenarioButtons(
            final Context context,
            final LinearLayout container,
            final Runnable onScenarioChanged) {
        container.removeAllViews();
        String active = dataSource != null ? dataSource.getActiveMode() : SyntheticFixtureDataSource.MODE_LIVE;
        int gapPx = context.getResources().getDimensionPixelSize(R.dimen.space_2);

        List<SyntheticFixtureCatalog.ScenarioDescriptor> options = new ArrayList<>();
        options.add(new SyntheticFixtureCatalog.ScenarioDescriptor(
                SyntheticFixtureDataSource.MODE_LIVE, "Live Launch Library 2 (Cache-first)"));
        options.addAll(SyntheticFixtureCatalog.allScenarios());

        for (final SyntheticFixtureCatalog.ScenarioDescriptor scenario : options) {
            boolean selected = scenario.id.equals(active);
            Button button = new Button(context);
            button.setText(scenario.label);
            button.setAllCaps(false);
            button.setTextSize(13f);
            button.setMinHeight(context.getResources().getDimensionPixelSize(R.dimen.touch_min));
            button.setBackgroundResource(selected
                    ? R.drawable.bg_button_accent
                    : R.drawable.bg_button_outline);
            button.setTextColor(getColorCompat(context,
                    selected ? R.color.apogee_accent : R.color.apogee_text_primary));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.bottomMargin = gapPx;
            button.setLayoutParams(lp);
            button.setOnClickListener(new View.OnClickListener() {
                @Override
                public void onClick(View v) {
                    if (dataSource != null) {
                        dataSource.selectMode(scenario.id);
                    }
                    renderScenarioButtons(context, container, onScenarioChanged);
                    if (onScenarioChanged != null) {
                        onScenarioChanged.run();
                    }
                }
            });
            container.addView(button);
        }

        // Debug-only controlled T08 200% font-scale toggle (never compiled into release builds)
        final boolean scaled200 = fontScaleOverride >= 1.99f;
        Button fontButton = new Button(context);
        fontButton.setText(scaled200
                ? "T08 Font scale: 200% (Tap for 100%)"
                : "T08 Font scale: 100% (Tap for 200%)");
        fontButton.setAllCaps(false);
        fontButton.setTextSize(13f);
        fontButton.setMinHeight(context.getResources().getDimensionPixelSize(R.dimen.touch_min));
        fontButton.setBackgroundResource(scaled200
                ? R.drawable.bg_button_accent
                : R.drawable.bg_button_outline);
        fontButton.setTextColor(getColorCompat(context,
                scaled200 ? R.color.apogee_accent : R.color.apogee_text_primary));
        LinearLayout.LayoutParams fontLp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT);
        fontLp.bottomMargin = gapPx;
        fontButton.setLayoutParams(fontLp);
        fontButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                fontScaleOverride = scaled200 ? 0f : 2.0f;
                Activity activity = findActivity(v.getContext());
                if (activity != null) {
                    activity.recreate();
                }
            }
        });
        container.addView(fontButton);
    }

    private static Activity findActivity(Context context) {
        Context current = context;
        while (current instanceof ContextWrapper) {
            if (current instanceof Activity) {
                return (Activity) current;
            }
            current = ((ContextWrapper) current).getBaseContext();
        }
        return null;
    }

    @SuppressWarnings("deprecation")
    private static int getColorCompat(Context context, int colorResId) {
        return context.getResources().getColor(colorResId);
    }
}
