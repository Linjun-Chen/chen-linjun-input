// SPDX-License-Identifier: GPL-3.0-or-later
package com.osfans.trime.unified;

import android.app.ActivityManager;
import android.content.Context;
import android.os.BatteryManager;
import android.os.Build;
import android.os.PowerManager;

/** Local-only preparation policy. No change to which models or features the user enables. */
public final class OnDevicePerformance {
    static final String KEY = "on_device_performance";
    static final long GIB = 1L << 30;
    static final int EARLY_MS = 350;
    static final int STANDARD_MS = 1500;

    private OnDevicePerformance() {}

    static String normalize(String value) {
        return "fast".equals(value) || "standard".equals(value) ? value : "auto";
    }

    public static String mode(Context context) {
        try {
            return normalize(InputOptions.prefs(context).getString(KEY, "auto"));
        } catch (ClassCastException invalidPreference) {
            return "auto";
        }
    }

    public static void setMode(Context context, String value) {
        InputOptions.prefs(context).edit().putString(KEY, normalize(value)).apply();
    }

    static boolean eligible(String preference, long total, long available, long threshold,
            boolean constrained, int battery, boolean saving, int thermal) {
        String requested = normalize(preference);
        if ("standard".equals(requested) || constrained || saving || battery <= 20 || battery > 100
                || thermal < 0 || thermal > PowerManager.THERMAL_STATUS_LIGHT) return false;
        return total >= ("fast".equals(requested) ? 6 : 10) * GIB
            && available <= total && available >= 2 * GIB && threshold >= 0
            && available - GIB >= threshold;
    }

    /** Sample only at preparation time, never in the candidate/keystroke hot path. */
    public static boolean isFast(Context context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false;
        try {
            String requested = mode(context);
            if ("standard".equals(requested)) return false;
            ActivityManager activity = context.getSystemService(ActivityManager.class);
            PowerManager power = context.getSystemService(PowerManager.class);
            BatteryManager battery = context.getSystemService(BatteryManager.class);
            if (activity == null || power == null || battery == null || !power.isInteractive()) return false;
            ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
            activity.getMemoryInfo(memory);
            return eligible(requested, memory.totalMem, memory.availMem, memory.threshold,
                memory.lowMemory || activity.isLowRamDevice(),
                battery.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY),
                power.isPowerSaveMode(), power.getCurrentThermalStatus());
        } catch (RuntimeException | LinkageError unavailable) {
            return false;
        }
    }
}
