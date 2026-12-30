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
        expect(DialDigits.suggestion("+82 (10) 0000-0000").equals("+821000000000"));
        expect(DialDigits.suggestion("010-0000-0000").equals("01000000000"));
        for(String invalid : new String[]{null, "", " + ", "12+3", "12;0", "*21*123#", "12,3", "tel:123",
                "1\n2", "1\u202e2", "1234567890123456", "+1234567890123456", "%2b123"})
            expect(DialDigits.suggestion(invalid).isEmpty());
        d.clear();
        for(char c : "+12345".toCharArray()) { d.add(c); expect(!d.directCandidate()); }
        d.add('6'); expect(d.directCandidate());
        d.clear();
        for(char c : "112".toCharArray()) d.add(c);
        expect(d.ready() && !d.directCandidate());
        System.out.println("DialDigitsTest: local, international, edit, limit and unsafe characters passed");
    }
}
