package com.apogee.dashboard.feature.settings;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.TextView;
import com.apogee.dashboard.R;
import com.apogee.dashboard.core.diagnostics.DiagnosticsBridge;
import com.apogee.dashboard.core.platform.AppExecutors;
import com.apogee.dashboard.core.platform.DisplayBrightnessPreset;
import com.apogee.dashboard.feature.common.UiColorHelper;

/**
 * Display settings overlay controller (S04, R07–R09, T12): keep-awake, app-window brightness
 * presets (Normal/Dim/Night), live UK timezone (GMT/BST), manual refresh, fullscreen toggle,
 * visible app exit with recovery guidance, and version/source attribution.
 * Debug diagnostics attach exclusively via DiagnosticsBridge in DEBUG builds.
 */
public final class SettingsOverlayController {
    public interface Callbacks {
        void onCloseRequested();

        void onToggleKeepAwake();

        void onSelectBrightnessPreset(DisplayBrightnessPreset preset);

        void onRefreshRequested();

        void onToggleFullscreen();

        void onExitAppRequested();

        void onDebugScenarioChanged();
    }

    private final Callbacks callbacks;
    private final DiagnosticsBridge diagnosticsBridge;
    private final AppExecutors executors;

    private View overlayView;
    private Button keepAwakeToggle;
    private Button brightnessNormalButton;
    private Button brightnessDimButton;
    private Button brightnessNightButton;
    private TextView timezoneValue;
    private Button refreshButton;
    private Button fullscreenToggle;
    private TextView footerNote;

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
        brightnessNormalButton = overlayView.findViewById(R.id.settings_brightness_normal);
        brightnessDimButton = overlayView.findViewById(R.id.settings_brightness_dim);
        brightnessNightButton = overlayView.findViewById(R.id.settings_brightness_night);
        timezoneValue = overlayView.findViewById(R.id.settings_timezone_value);
        refreshButton = overlayView.findViewById(R.id.settings_refresh_button);
        fullscreenToggle = overlayView.findViewById(R.id.settings_fullscreen_toggle);
        Button exitAppButton = overlayView.findViewById(R.id.settings_exit_app_button);
        ViewGroup debugSlot = overlayView.findViewById(R.id.settings_debug_slot);
        footerNote = overlayView.findViewById(R.id.settings_footer_note);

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
        brightnessNormalButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onSelectBrightnessPreset(DisplayBrightnessPreset.NORMAL);
            }
        });
        brightnessDimButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onSelectBrightnessPreset(DisplayBrightnessPreset.DIM);
            }
        });
        brightnessNightButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onSelectBrightnessPreset(DisplayBrightnessPreset.NIGHT);
            }
        });
        refreshButton.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                callbacks.onRefreshRequested();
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

    public void renderState(
            boolean keepAwake,
            DisplayBrightnessPreset brightnessPreset,
            boolean immersive,
            boolean refreshing,
            String timezoneLabel,
            String appVersion) {
        if (overlayView == null) {
            return;
        }
        Context context = overlayView.getContext();
        DisplayBrightnessPreset activePreset = brightnessPreset != null
                ? brightnessPreset
                : DisplayBrightnessPreset.NORMAL;

        keepAwakeToggle.setText(keepAwake ? R.string.settings_on : R.string.settings_off);
        styleActiveButton(context, keepAwakeToggle, keepAwake);

        styleActiveButton(context, brightnessNormalButton, activePreset == DisplayBrightnessPreset.NORMAL);
        styleActiveButton(context, brightnessDimButton, activePreset == DisplayBrightnessPreset.DIM);
        styleActiveButton(context, brightnessNightButton, activePreset == DisplayBrightnessPreset.NIGHT);

        if (timezoneLabel != null && !timezoneLabel.isEmpty()) {
            timezoneValue.setText(timezoneLabel);
        }
        refreshButton.setEnabled(!refreshing);
        refreshButton.setText(refreshing ? R.string.refreshing_action : R.string.settings_refresh_now);

        fullscreenToggle.setText(immersive
                ? R.string.settings_exit_fullscreen
                : R.string.settings_enter_fullscreen);
        footerNote.setText(context.getString(
                R.string.settings_footer_version_format,
                appVersion != null ? appVersion : "1.0"));
    }

    private static void styleActiveButton(Context context, Button button, boolean active) {
        button.setBackgroundResource(active
                ? R.drawable.bg_button_accent
                : R.drawable.bg_button_outline);
        button.setTextColor(UiColorHelper.getColor(
                context,
                active ? R.color.apogee_accent : R.color.apogee_text_primary));
    }
}
