package com.apogee.dashboard.core.diagnostics;

import com.apogee.dashboard.BuildConfig;

/**
 * Loads debug-only fixtures and diagnostic probe solely in DEBUG builds.
 * Release builds always receive DiagnosticsBridge.NoOp with zero debug code packaged.
 */
public final class DiagnosticsLoader {
    private static final String DEBUG_BRIDGE_CLASS =
            "com.apogee.dashboard.debug.DebugDiagnosticsBridge";

    private DiagnosticsLoader() {
    }

    public static DiagnosticsBridge load() {
        if (!BuildConfig.DEBUG) {
            return DiagnosticsBridge.NoOp.INSTANCE;
        }
        try {
            Class<?> clazz = Class.forName(DEBUG_BRIDGE_CLASS);
            Object instance = clazz.getDeclaredConstructor().newInstance();
            if (instance instanceof DiagnosticsBridge) {
                return (DiagnosticsBridge) instance;
            }
        } catch (Exception ignored) {
            // Fall back safely to no-op if debug bridge is absent.
        }
        return DiagnosticsBridge.NoOp.INSTANCE;
    }
}
