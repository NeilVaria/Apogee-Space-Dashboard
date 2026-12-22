package com.apogee.dashboard.feature.settings;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.diagnostics.DiagnosticsBridge;
import com.apogee.dashboard.core.platform.AppExecutors;
import com.apogee.dashboard.feature.common.UiColorHelper;

/**
 * Display settings overlay controller (keep-awake, night dimming, safe fullscreen exit,
 * visible app exit). Debug diagnostics attach exclusively via DiagnosticsBridge in DEBUG builds.
 */
public final class SettingsOverlayController {
    public interface Callbacks {
        void onCloseRequested();

        void onToggleKeepAwake();

        void onToggleNightDim();

        void onToggleFullscreen();

        void onExitAppRequested();

        void onDebugScenarioChanged();
    }

    private final Callbacks callbacks;
    private final DiagnosticsBridge diagnosticsBridge;
    private final AppExecutors executors;

    private View overlayView;
    private Button keepAwakeToggle;
    private Button nightDimToggle;
    private Button fullscreenToggle;
    private ViewGroup debugSlot;

    public SettingsOverlayController(
            Callbacks callbacks,
            DiagnosticsBridge diagnosticsBridge,
            AppExecutors executors) {
        this.callbacks = callbacks;
        this.diagnosticsBridge = diagnosticsBridge;
        this.executors = executors;
    }

    public void attach(ViewGroup container) {
        LayoutInflater inflater = LayoutInflater.from(container.getContext());
        overlayView = inflater.inflate(R.layout.view_settings_overlay, container, false);
        container.removeAllViews();
        container.addView(overlayView);

        View scrim = overlayView.findViewById(R.id.settings_scrim);
        Button closeButton = overlayView.findViewById(R.id.settings_close_button);
        keepAwakeToggle = overlayView.findViewById(R.id.settings_keep_awake_toggle);
        nightDimToggle = overlayView.findViewById(R.id.settings_night_dim_toggle);
        fullscreenToggle = overlayView.findViewById(R.id.settings_fullscreen_toggle);
        Button exitAppButton = overlayView.findViewById(R.id.settings_exit_app_button);
        debugSlot = overlayView.findViewById(R.id.settings_debug_slot);

        scrim.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onCloseRequested();
            }
        });
        closeButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onCloseRequested();
            }
        });
        keepAwakeToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onToggleKeepAwake();
            }
        });
        nightDimToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onToggleNightDim();
            }
        });
        fullscreenToggle.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onToggleFullscreen();
            }
        });
        exitAppButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onExitAppRequested();
            }
        });

        diagnosticsBridge.attachSettingsDiagnostics(debugSlot, executors, new Runnable() {
            @Override
            public void run() {
                callbacks.onDebugScenarioChanged();
            }
        });
    }

    public void renderState(boolean keepAwake, boolean nightDim, boolean immersive) {
        if (overlayView == null) {
            return;
        }
        Context context = overlayView.getContext();
        styleToggle(context, keepAwakeToggle, keepAwake);
        styleToggle(context, nightDimToggle, nightDim);
        fullscreenToggle.setText(immersive
                ? R.string.settings_exit_fullscreen
                : R.string.settings_enter_fullscreen);
    }

    private static void styleToggle(Context context, Button button, boolean enabled) {
        button.setText(enabled ? R.string.settings_on : R.string.settings_off);
        button.setBackgroundResource(enabled
                ? R.drawable.bg_button_accent
                : R.drawable.bg_button_outline);
        button.setTextColor(UiColorHelper.getColor(
                context,
                enabled ? R.color.apogee_accent : R.color.apogee_text_primary));
    }
}
