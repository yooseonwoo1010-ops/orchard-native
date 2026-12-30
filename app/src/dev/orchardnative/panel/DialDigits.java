// SPDX-License-Identifier: GPL-3.0-or-later
package dev.orchardnative.panel;

/** Manual keypad only. No external intent parameters, service codes or post-dial characters. */
final class DialDigits {
    private final StringBuilder number = new StringBuilder();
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
