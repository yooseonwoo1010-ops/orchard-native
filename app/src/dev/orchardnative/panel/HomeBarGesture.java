// SPDX-License-Identifier: GPL-3.0-or-later
package dev.orchardnative.panel;

/** Single-pointer gesture recognizer. No Android callbacks after a cancelled press. */
final class HomeBarGesture {
    enum Result { NONE, HOME, SWITCHER }
    static final int HOLD_MS = 410;
    private boolean active;
    private float startX, startY;
    private long startMs;
    private final int slop;
    HomeBarGesture(int slop) { this.slop = Math.max(1, slop); }
    void down(float x, float y, long ms) {
        active = true;
        startX = x;
        startY = y;
        startMs = ms;
    }
    boolean move(float x, float y) {
        float rise = startY - y;
        if (rise < -2 * slop || Math.abs(x - startX) > Math.max(3 * slop, rise)) cancel();
        return active;
    }
    Result hold() {
        if (!active) return Result.NONE;
        cancel();
        return Result.SWITCHER;
    }
    Result up(float x, float y, long ms) {
        if (!move(x, y)) return Result.NONE;
        if (ms - startMs >= HOLD_MS) return hold();
        cancel();
        return Result.HOME;
    }
    void cancel() { active = false; }

    /** Leave the full system gesture zone alone, even when the Android bar is transient. */
    static int gap(int nav, int mandatory, int minimum) {
        return Math.max(Math.max(nav, mandatory), minimum);
    }
}
