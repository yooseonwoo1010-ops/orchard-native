// SPDX-License-Identifier: GPL-3.0-or-later
package dev.orchardnative.panel;

import static dev.orchardnative.panel.HomeBarGesture.Result.*;

public final class HomeBarGestureTest {
    static void check(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] args) {
        HomeBarGesture g = new HomeBarGesture(8);
        g.down(60, 24, 0); check(g.up(62, 22, 80) == HOME);
        g.down(60, 24, 20); check(g.move(62, -90)); check(g.up(65, -170, 240) == HOME);
        g.down(60, 24, 40); check(g.move(64, -150)); check(g.hold() == SWITCHER);
        check(g.up(65, -150, 800) == NONE);
        g.down(40, 20, 100); check(g.up(40, 20, 510) == SWITCHER);
        g.down(40, 20, 100); g.cancel(); check(g.hold() == NONE && g.up(40, 20, 200) == NONE);
        g.down(40, 20, 100); check(!g.move(130, 23)); check(g.up(40, 20, 200) == NONE);
        g.down(40, 20, 100); check(g.up(42, 72, 150) == NONE);
        check(HomeBarGesture.gap(0, 0, 24) == 24);
        check(HomeBarGesture.gap(0, 51, 24) == 51);
        check(HomeBarGesture.gap(82, 51, 24) == 82);
        System.out.println("HomeBarGestureTest: tap, swipe, hold, cancel and safe inset passed");
    }
}
