// SPDX-License-Identifier: GPL-3.0-or-later
package dev.orchardnative.panel;

public final class DialDigitsTest {
    static void expect(boolean b) { if (!b) throw new AssertionError("manual dial input"); }
    public static void main(String[] args) {
        DialDigits d = new DialDigits();
        expect(!d.ready()); d.erase(); d.add('+'); expect(!d.ready());
        for(char c: "+82-10 (1234) 5678*#,;N+".toCharArray()) d.add(c);
        expect(d.ready() && d.value().equals("+821012345678"));
        d.clear();
        for(char c: "01012345678".toCharArray()) d.add(c);
        d.erase(); expect(d.value().equals("0101234567"));
        for (int i = 0; i < 64; i++) d.add('9');
        expect(d.value().length() == 15);
        d.clear();
        for(char c: "*#;%,N+#".toCharArray()) d.add(c);
        expect(!d.ready());
        System.out.println("DialDigitsTest: local, international, edit, limit and unsafe characters passed");
    }
}
