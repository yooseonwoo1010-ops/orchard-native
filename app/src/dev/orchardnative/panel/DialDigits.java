// SPDX-License-Identifier: GPL-3.0-or-later
package dev.orchardnative.panel;

/** Manual keypad and validated guest suggestions. Reject service codes and post-dial characters. */
final class DialDigits {
    private final StringBuilder number = new StringBuilder();
    // Reject the entire suggestion rather than truncating, stripping codes or dialing a prefix.
    static String suggestion(String raw) {
        if (raw == null || raw.length() > 64) return "";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < raw.length(); i++) {
            char c = raw.charAt(i);
            if (c == ' ' || c == '-' || c == '(' || c == ')' || c == '\u00a0') continue;
            if ((c >= '0' && c <= '9') || (c == '+' && out.length() == 0)) out.append(c);
            else return "";
        }
        int count = out.length() - (out.length() > 0 && out.charAt(0) == '+' ? 1 : 0);
        return count > 0 && count <= 15 ? out.toString() : "";
    }
    boolean directCandidate() { return number.length() - (international() ? 1 : 0) >= 6; }
    void add(char c) {
        if (c=='+' && number.length()==0) number.append(c);
        else if (c>='0' && c<='9' && number.length() < (international() ? 16 : 15)) number.append(c);
    }
    void erase() { if (number.length()>0) number.setLength(number.length()-1); }
    void clear() { number.setLength(0); }
    boolean international() { return number.length()>0 && number.charAt(0)=='+'; }
    boolean ready() { return number.length() > (international() ? 1 : 0); }
    String value() { return number.toString(); }
}
