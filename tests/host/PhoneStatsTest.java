// SPDX-License-Identifier: GPL-3.0-or-later
package dev.orchardnative.panel;
public final class PhoneStatsTest {
    private static void check(boolean b) { if (!b) throw new AssertionError(); }
    public static void main(String[] args) {
        PhoneStats t=new PhoneStats();
        t.note(100,99); t.note(0,99); check(t.takeP95()==-1);
        for(int i=0;i<95;i++) t.note(1,4_000_002L);
        for(int i=0;i<5;i++) t.note(1,150_000_001L);
        check(t.takeP95()==5); check(t.takeP95()==-1);
        t.note(1,500_000_002L); check(t.takeP95()==251);
        t.note(1,1); check(t.takeP95()==0);
        PhoneStats.Average avg = new PhoneStats.Average();
        for(int i=0;i<9;i++) check(avg.push(120,1_000_000_000L,true)==-1);
        check(avg.push(120,1_000_000_000L,true)==120);
        check(avg.push(60,1_000_000_000L,true)==114);
        check(avg.push(60,1_000_000_000L,false)==-1);
        for(int i=0;i<9;i++) check(avg.push(72,1_200_000_000L,true)==-1);
        check(avg.push(72,1_200_000_000L,true)==60);
        check(avg.push(0,1_000_000_000L,true)==-1);
        check(avg.push(120,9_000_000_000L,true)==-1);
        System.out.println("Input histogram, missing feedback, delayed sample weighting and rollover OK");
    }
}
