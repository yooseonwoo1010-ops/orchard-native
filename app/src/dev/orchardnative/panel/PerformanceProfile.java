// SPDX-License-Identifier: GPL-3.0-or-later
package dev.orchardnative.panel;

import android.os.Build;

/** Defaults for the Snapdragon Galaxy S22 Ultra. User preferences still override them. */
final class PerformanceProfile {
    private PerformanceProfile() {}

    static boolean s22Ultra(String model, String soc) {
        // The S22 Ultra also shipped with Exynos/Xclipse; never select Turnip there.
        return model != null && model.toUpperCase(java.util.Locale.ROOT).startsWith("SM-S908")
                && "SM8450".equalsIgnoreCase(soc);
    }

    static boolean s22Ultra() {
        return Build.VERSION.SDK_INT >= 31 && s22Ultra(Build.MODEL, Build.SOC_MODEL);
    }

    static int phoneQuality(boolean profile) { return profile ? 2 : 3; }
    static int phoneQuality() { return phoneQuality(s22Ultra()); }
}
