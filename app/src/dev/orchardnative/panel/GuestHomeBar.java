// SPDX-License-Identifier: GPL-3.0-or-later
package dev.orchardnative.panel;

import android.content.Intent;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;

/** Occupies a separate row outside the guest picture and above Android's gesture inset. */
final class GuestHomeBar extends LinearLayout {
    static final String PREF = "orchard-home-strip";
    private final HomeBarGesture gesture;
    private final FrameLayout target;
    private final ImageButton mic;
    private final Runnable held = () -> fireHold();

    GuestHomeBar(MainActivity host, PanelView panel) {
        super(host);
        setOrientation(HORIZONTAL);
        setBackgroundColor(0xff050609);
        setGravity(Gravity.CENTER);
        setMotionEventSplittingEnabled(false);
        gesture = new HomeBarGesture(ViewConfiguration.get(host).getScaledTouchSlop());
        ImageButton phone = icon(R.drawable.orchard_handset, R.string.orchard_phone);
        phone.setOnClickListener(v -> PhoneActivity.open(host));
        phone.setTooltipText(host.getString(R.string.orchard_guest_dial_tip));
        phone.setOnLongClickListener(v -> {
            GuestClipboard.offerNumber(host);
            return true;
        });
        addView(phone, new LayoutParams(dp(48), dp(48)));
        ImageButton recent = icon(R.drawable.ic_tray_switcher, R.string.nav_switcher);
        recent.setOnClickListener(v -> panel.appSwitcher());
        addView(recent, new LayoutParams(dp(48), dp(48)));

        target = new FrameLayout(host);
        target.setContentDescription(host.getString(R.string.orchard_home_action));
        target.setOnClickListener(v -> panel.home());
        target.setOnLongClickListener(v -> { panel.appSwitcher(); return true; });
        View pill = new View(host);
        GradientDrawable fill = new GradientDrawable();
        fill.setCornerRadius(dp(4));
        fill.setColor(0xfff4f5fa);
        pill.setBackground(fill);
        target.addView(pill, new FrameLayout.LayoutParams(dp(102), dp(5), Gravity.CENTER));
        target.setOnTouchListener(this::touch);
        addView(target, new LayoutParams(dp(144), dp(48)));
        mic = icon(R.drawable.orchard_mic_muted, R.string.orchard_mic_on);
        mic.setOnClickListener(v -> host.toggleGuestMic());
        refreshMic();
        addView(mic, new LayoutParams(dp(48), dp(48)));

        ImageButton gear = icon(R.drawable.ic_shortcut_settings, R.string.orchard_open_settings);
        gear.setOnClickListener(v -> {
            host.unpinIfPinned();
            host.startActivity(new Intent(host, SettingsActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
        addView(gear, new LayoutParams(dp(48), dp(48)));
    }

    void refreshMic() {
        boolean enabled=MicLink.enabled(getContext());
        mic.setImageResource(enabled?R.drawable.orchard_mic:R.drawable.orchard_mic_muted);
        mic.setContentDescription(getResources().getString(enabled?R.string.orchard_mic_off:R.string.orchard_mic_on));
        mic.setTooltipText(mic.getContentDescription());
    }

    @Override protected void onMeasure(int widthSpec, int heightSpec) {
        int width=MeasureSpec.getSize(widthSpec);
        int button=Math.min(dp(48),Math.max(1,width/5));
        int middle=Math.min(dp(144),Math.max(1,width-4*button));
        for(int i=0;i<getChildCount();i++) {
            View child=getChildAt(i);
            child.getLayoutParams().width=child==target?middle:button;
        }
        target.getChildAt(0).getLayoutParams().width=Math.max(1,Math.min(dp(102),middle-dp(14)));
        super.onMeasure(widthSpec,heightSpec);
    }

    private int dp(int n) { return Math.round(n * getResources().getDisplayMetrics().density); }
    private ImageButton icon(int image, int description) {
        ImageButton b = new ImageButton(getContext());
        b.setBackgroundResource(android.R.drawable.list_selector_background);
        b.setImageResource(image);
        b.setScaleType(ImageView.ScaleType.FIT_CENTER);
        int pad = dp(image == R.drawable.ic_shortcut_settings ? 8 : 13);
        b.setPadding(pad, pad, pad, pad);
        b.setContentDescription(getResources().getString(description));
        return b;
    }
    void cancel() {
        gesture.cancel();
        target.removeCallbacks(held);
        target.setAlpha(1f);
    }
    private void fireHold() {
        if (isShown() && hasWindowFocus() && gesture.hold() == HomeBarGesture.Result.SWITCHER) {
            target.performLongClick();
        }
        cancel();
    }
    private boolean touch(View v, MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                cancel();
                gesture.down(e.getX(), e.getY(), e.getEventTime());
                target.setAlpha(.57f);
                target.postDelayed(held, HomeBarGesture.HOLD_MS);
                break;
            case MotionEvent.ACTION_MOVE:
                if (!gesture.move(e.getX(), e.getY())) cancel();
                break;
            case MotionEvent.ACTION_UP:
                HomeBarGesture.Result action = gesture.up(e.getX(), e.getY(), e.getEventTime());
                cancel();
                if (hasWindowFocus()) {
                    if (action == HomeBarGesture.Result.HOME) v.performClick();
                    else if (action == HomeBarGesture.Result.SWITCHER) v.performLongClick();
                }
                break;
            case MotionEvent.ACTION_POINTER_DOWN:
            case MotionEvent.ACTION_CANCEL:
            case MotionEvent.ACTION_OUTSIDE:
                cancel();
                break;
            default: break;
        }
        return true;
    }
    @Override protected void onDetachedFromWindow() {
        cancel();
        super.onDetachedFromWindow();
    }
}
