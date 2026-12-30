// SPDX-License-Identifier: GPL-3.0-or-later
package dev.orchardnative.panel;
public final class FramePresentationTest {
    public static void main(String[] args) {
        if (!PerformanceOverlay.presentation(10,130,1000000000L,true).equals("120")
            || !PerformanceOverlay.presentation(10,130,2000000000L,true).equals("60")
            || !PerformanceOverlay.presentation(10,10,1000000000L,true).equals("--")
            || !PerformanceOverlay.presentation(10,70,1000000000L,false).equals("--")
            || !PerformanceOverlay.presentation(9,1,1000000L,true).equals("--")
            || !PerformanceOverlay.presentation(10,20,0,true).equals("--")) throw new AssertionError();
        PhoneDisplay fast = new PhoneDisplay(ResponseMode.POINTS, 2);
        if (fast.width != 692 || fast.height != 1496 || BootStats.optionWidth("--short-queue") != 1)
            throw new AssertionError(fast.width + "x" + fast.height);
        System.out.println("Presentation-rate samples, startup options and 346pt layout OK");
    }
}
