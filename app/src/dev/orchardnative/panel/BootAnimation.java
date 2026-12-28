// SPDX-License-Identifier: GPL-3.0-or-later
// Orchard Native fork: original chip boot graphic, no upstream logo.
package dev.orchardnative.panel;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;

final class BootAnimation {
    static final float INTRO = 1.35f;
    static final float WIDTH = 232, TOP = -116, BOTTOM = 116;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

    void draw(Canvas c, float cx, float cy, float unit, float t) {
        c.save();
        c.translate(cx, cy);
        c.scale(unit, unit);
        float progress = Math.max(0f, Math.min(1f, t / INTRO));
        int alpha = Math.round(255 * progress);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(9f);
        paint.setStrokeCap(Paint.Cap.ROUND);
        paint.setColor(0xff56d7f6);
        paint.setAlpha(alpha);
        c.drawRoundRect(new RectF(-72,-72,72,72),18,18,paint);
        for (int n=-48;n<=48;n+=32) {
            c.drawLine(n,-91,n,-77,paint);
            c.drawLine(n,77,n,91,paint);
            c.drawLine(-91,n,-77,n,paint);
            c.drawLine(77,n,91,n,paint);
        }
        paint.setStyle(Paint.Style.FILL);
        paint.setColor(0xff8aa6ff);
        paint.setAlpha(alpha);
        c.drawRoundRect(new RectF(-37,-37,37,37),9,9,paint);
        paint.setColor(0xff16203b);
        paint.setAlpha(alpha);
        c.drawRect(-17,-17,17,17,paint);
        c.restore();
    }
}
