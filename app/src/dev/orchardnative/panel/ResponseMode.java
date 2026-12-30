// SPDX-License-Identifier: GPL-3.0-or-later
package dev.orchardnative.panel;

import android.content.Context;
import android.content.SharedPreferences;

/** Phone-only, reversible performance preset. No system-wide setting changes. */
final class ResponseMode {
    static final String FAST = "orchard_fast_touch";
    private static final String OLD_WIDTH = "orchard_old_points", OLD_SCALE = "orchard_old_scale",
            OLD_MODE = "orchard_old_hz", OLD_TOUCH = "orchard_old_touch", OLD_STATS = "orchard_old_stats";
    static final int POINTS = 346;
    private ResponseMode() {}

    static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PhoneDisplay.PREFS, Context.MODE_PRIVATE);
    }
    static boolean enabled(Context c) {
        return prefs(c).getBoolean(FAST, false);
    }
    static boolean saved(Context c) {
        return prefs(c).contains(OLD_WIDTH);
    }
    static void turbo(Context c) {
        SharedPreferences p = prefs(c);
        SharedPreferences.Editor save = p.edit();
        if (!saved(c)) {
            save.putInt(OLD_WIDTH, p.getInt(PhoneDisplay.WIDTH, 390))
                .putInt(OLD_SCALE, p.getInt(PhoneDisplay.SCALE, PerformanceProfile.phoneQuality()))
                .putString(OLD_MODE, Gpu.RefreshMode.current(c).name())
                .putBoolean(OLD_TOUCH, enabled(c)).putBoolean(OLD_STATS, PerformanceOverlay.enabled(c));
        }
        save.putInt(PhoneDisplay.WIDTH, POINTS).putInt(PhoneDisplay.SCALE, 2).putBoolean(FAST, true).apply();
        Gpu.RefreshMode.HZ120.save(c);
        PerformanceOverlay.setEnabled(c, true);
    }
    static void restore(Context c) {
        if (!saved(c)) return;
        SharedPreferences p = prefs(c);
        try { Gpu.RefreshMode.valueOf(p.getString(OLD_MODE, "AUTO")).save(c); }
        catch (IllegalArgumentException e) { Gpu.RefreshMode.AUTO.save(c); }
        PerformanceOverlay.setEnabled(c, p.getBoolean(OLD_STATS, false));
        p.edit().putInt(PhoneDisplay.WIDTH, p.getInt(OLD_WIDTH, 390))
            .putInt(PhoneDisplay.SCALE, p.getInt(OLD_SCALE, PerformanceProfile.phoneQuality()))
            .putBoolean(FAST, p.getBoolean(OLD_TOUCH, false)).remove(OLD_WIDTH)
            .remove(OLD_SCALE).remove(OLD_MODE).remove(OLD_STATS).remove(OLD_TOUCH).apply();
    }
}
