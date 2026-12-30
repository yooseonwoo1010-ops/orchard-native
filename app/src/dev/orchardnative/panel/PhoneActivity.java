// SPDX-License-Identifier: GPL-3.0-or-later
package dev.orchardnative.panel;

import android.Manifest;
import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.provider.Settings;
import android.telecom.TelecomManager;
import android.telephony.TelephonyManager;
import android.telephony.SubscriptionManager;
import android.telephony.ServiceState;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.media.AudioFormat;
import android.media.AudioRecord;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/** Foreground keypad. Only the explicit confirmation button may request an outgoing call. */
public final class PhoneActivity extends Activity {
    private static final int GREEN = 0xff65e7aa, FG = 0xfff6f8ff, MUTED = 0xffb5becc;
    private static final int REQUEST_TEST = 674;
    private final DialDigits digits = new DialDigits();
    private TextView number, levelSummary;
    private Button dial, simCall, testButton;
    private TextView voice;
    private static final int REQUEST_CALL = 675;
    private static final String OFFER = "dev.orchardnative.panel.CALL_OFFER";
    // The launcher shortcut exports this activity. Never accept tel: data or a phone
    // number extra from it. Consume a one-time in-process suggestion on the UI thread.
    private static String offerToken, offerDigits;
    private static long offerTime;
    private boolean waitingForPermission;
    private ProgressBar meter;
    private volatile Thread tester;
    private Button network, signal;
    private ConnectivityManager cm;
    private boolean monitoring;
    private final ConnectivityManager.NetworkCallback route = new ConnectivityManager.NetworkCallback() {
        @Override public void onAvailable(Network n) { refreshRoute(); }
        @Override public void onLost(Network n) { refreshRoute(); }
        @Override public void onCapabilitiesChanged(Network n, NetworkCapabilities c) { refreshRoute(); }
    };
    private void refreshRoute() {
        if (network == null || isFinishing()) return;
        NetworkCapabilities caps=null;
        try {
            Network active = cm==null?null:cm.getActiveNetwork();
            if(active!=null) caps=cm.getNetworkCapabilities(active);
        } catch(RuntimeException ignored) { }
        int id = caps==null?R.string.orchard_offline
                :caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)?R.string.orchard_vpn
                :caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)?R.string.orchard_cell
                :caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)?R.string.orchard_wifi
                :R.string.orchard_other;
        network.setText(getString(R.string.orchard_route,getString(id)));
        updateVoice();
        if(signal!=null) signal.setText(CellularLink.optedIn(this) && CellularLink.granted(this)
                ?R.string.orchard_sig_off:R.string.orchard_sig_on);
    }
    private void updateVoice() {
        int sim = R.string.orchard_sim_unknown, state = R.string.orchard_sim_voice_unknown;
        try {
            TelephonyManager tm = getSystemService(TelephonyManager.class);
            if (tm == null || !tm.isVoiceCapable()) {
                state = R.string.orchard_sim_no_voice;
            } else {
                int sub = SubscriptionManager.getDefaultVoiceSubscriptionId();
                if (Build.VERSION.SDK_INT >= 29 && SubscriptionManager.isValidSubscriptionId(sub))
                    tm = tm.createForSubscriptionId(sub);
                switch (tm.getSimState()) {
                    case TelephonyManager.SIM_STATE_READY: sim = R.string.orchard_sim_present; break;
                    case TelephonyManager.SIM_STATE_ABSENT: sim = R.string.orchard_sim_no_sim; break;
                    case TelephonyManager.SIM_STATE_PIN_REQUIRED:
                    case TelephonyManager.SIM_STATE_PUK_REQUIRED:
                    case TelephonyManager.SIM_STATE_NETWORK_LOCKED: sim = R.string.orchard_sim_locked; break;
                }
                // Never request location, device identifiers or contacts to show this status.
                ServiceState service = CellularLink.granted(this) ? tm.getServiceState() : null;
                if (service != null) {
                    switch (service.getState()) {
                        case ServiceState.STATE_IN_SERVICE: state = R.string.orchard_sim_registered; break;
                        case ServiceState.STATE_EMERGENCY_ONLY: state = R.string.orchard_sim_emergency_only; break;
                        case ServiceState.STATE_POWER_OFF:
                        case ServiceState.STATE_OUT_OF_SERVICE: state = R.string.orchard_sim_unavailable; break;
                    }
                }
            }
        } catch (RuntimeException ignored) { }
        voice.setText(getString(R.string.orchard_sim_status, getString(sim), getString(state)));
    }
    private void openSimSettings() {
        stopTest();
        String first = Build.VERSION.SDK_INT >= 31 ? Settings.ACTION_MANAGE_ALL_SIM_PROFILES_SETTINGS
                : Settings.ACTION_NETWORK_OPERATOR_SETTINGS;
        for (String action : new String[]{first, Settings.ACTION_WIRELESS_SETTINGS}) {
            try { startActivity(new Intent(action)); return; }
            catch (android.content.ActivityNotFoundException | SecurityException ignored) { }
        }
        openConnections();
    }
    private void openConnections() {
        stopTest();
        String first=Build.VERSION.SDK_INT>=29?Settings.Panel.ACTION_INTERNET_CONNECTIVITY:Settings.ACTION_WIRELESS_SETTINGS;
        for(String action:new String[]{first,Settings.ACTION_WIRELESS_SETTINGS,Settings.ACTION_SETTINGS}) {
            try { startActivity(new Intent(action)); return; }
            catch(android.content.ActivityNotFoundException | SecurityException ignored) { }
        }
        Toast.makeText(this,R.string.nav_unavailable,Toast.LENGTH_LONG).show();
    }
    private void toggleSignal() {
        if(!CellularLink.supported(this)) return;
        stopTest();
        if(CellularLink.optedIn(this) && CellularLink.granted(this)) {
            CellularLink.toggle(this,false); refreshRoute(); return;
        }
        Dialogs.builder(this).setTitle(R.string.cellular_status)
                .setMessage(R.string.orchard_sig_explain)
                .setNegativeButton(android.R.string.cancel,null)
                .setPositiveButton(android.R.string.ok,(d,w)->{
                    CellularLink.toggle(this,true);
                    refreshRoute();
                }).show();
    }
    @Override protected void onStart() {
        super.onStart();
        cm=getSystemService(ConnectivityManager.class);
        if(cm!=null && !monitoring) {
            try {
                cm.registerDefaultNetworkCallback(route,new android.os.Handler(getMainLooper()));
                monitoring=true;
            } catch(RuntimeException ignored) { }
        }
        refreshRoute();
    }
    @Override protected void onResume() {
        super.onResume(); refreshRoute();
    }
    @Override protected void onStop() {
        if(monitoring) {
            monitoring=false;
            try { cm.unregisterNetworkCallback(route); } catch(RuntimeException ignored) { }
        }
        super.onStop();
    }

    static void open(Activity activity) {
        open(activity, null);
    }
    static void open(Activity activity, String raw) {
        if (activity instanceof MainActivity) ((MainActivity)activity).unpinIfPinned();
        Intent intent = new Intent(activity, PhoneActivity.class);
        String value = DialDigits.suggestion(raw);
        if (!value.isEmpty()) {
            String token = java.util.UUID.randomUUID().toString();
            offerToken = token;
            offerDigits = value;
            offerTime = SystemClock.elapsedRealtime();
            intent.putExtra(OFFER, token);
            new android.os.Handler(activity.getMainLooper()).postDelayed(() -> {
                if (token.equals(offerToken)) offerToken = offerDigits = null;
            }, 15000);
        }
        activity.startActivity(intent);
    }
    private boolean acceptOffer() {
        if (offerToken == null || SystemClock.elapsedRealtime() - offerTime > 15000) return false;
        try {
            if (!offerToken.equals(getIntent().getStringExtra(OFFER))) return false;
        } catch (RuntimeException malformed) { return false; }
        for (int i = 0; i < offerDigits.length(); i++) digits.add(offerDigits.charAt(i));
        offerToken = offerDigits = null;
        return true;
    }
    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppLanguage.wrap(ThemePrefs.wrap(base)));
    }
    private int dp(float x) { return Math.round(x * getResources().getDisplayMetrics().density); }
    private LinearLayout line(int direction) {
        LinearLayout view = new LinearLayout(this);
        view.setGravity(Gravity.CENTER);
        view.setOrientation(direction);
        return view;
    }
    private LinearLayout.LayoutParams size(int w, int h) {
        return new LinearLayout.LayoutParams(w,h);
    }
    private void cell(LinearLayout row, View item, int height, float weight) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0,dp(height),weight);
        lp.setMargins(dp(4),dp(4),dp(4),dp(4));
        row.addView(item,lp);
    }
    private TextView label(String s, int sp, int color) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(sp); t.setTextColor(color); t.setGravity(Gravity.CENTER);
        return t;
    }
    private Button button(String label, int sp, int color, int bg, View.OnClickListener click) {
        Button b = new Button(this);
        b.setFilterTouchesWhenObscured(true);
        b.setAllCaps(false); b.setText(label); b.setTextSize(sp); b.setTextColor(color);
        b.setPadding(dp(4),0,dp(4),0); b.setMinWidth(0); b.setMinimumWidth(0);
        GradientDrawable shape = new GradientDrawable();
        shape.setCornerRadius(dp(22)); shape.setColor(bg);
        b.setBackground(new RippleDrawable(ColorStateList.valueOf(0x44ffffff), shape, null));
        b.setElevation(0f); b.setStateListAnimator(null); b.setGravity(Gravity.CENTER);
        b.setOnClickListener(click);
        return b;
    }
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        boolean suggested = state == null && acceptOffer();
        if (suggested) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        ScrollView scroller = new ScrollView(this);
        scroller.setBackgroundColor(0xff0a101a);
        scroller.setFillViewport(true);
        if (Build.VERSION.SDK_INT>=30) {
            getWindow().setDecorFitsSystemWindows(false);
            scroller.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets safe=insets.getInsets(WindowInsets.Type.systemBars()|WindowInsets.Type.displayCutout());
                v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        }
        LinearLayout body=line(LinearLayout.VERTICAL);
        int side=Math.max(dp(12),(getResources().getDisplayMetrics().widthPixels-dp(400))/2);
        body.setPadding(side,dp(10),side,dp(14));
        scroller.addView(body,new ScrollView.LayoutParams(-1,-2));
        LinearLayout top=line(LinearLayout.HORIZONTAL); body.addView(top,size(-1,-2));
        TextView title=label(getString(R.string.orchard_phone_title),23,FG);
        title.setTypeface(Typeface.DEFAULT_BOLD); title.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        cell(top,title,48,3f);
        cell(top,button(getString(R.string.orchard_close),14,GREEN,0xff192331,v->finish()),48,1.2f);
        number=label("",34,FG); number.setSingleLine(true);
        number.setAutoSizeTextTypeUniformWithConfiguration(15,34,1,android.util.TypedValue.COMPLEX_UNIT_SP);
        number.setTextDirection(View.TEXT_DIRECTION_LTR);
        number.setSaveEnabled(false);
        number.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        body.addView(number,size(-1,dp(65)));
        for (String keys:new String[]{"123","456","789","+0<"}) {
            LinearLayout row=line(LinearLayout.HORIZONTAL); body.addView(row,size(-1,-2));
            for(int i=0;i<3;i++) {
                final char c=keys.charAt(i);
                Button b=button(c=='<'?"⌫":String.valueOf(c),25,c=='<'?GREEN:FG,0xff1d2839,v->{
                    if(c=='<') digits.erase(); else digits.add(c);
                    refresh();
                });
                if(c=='<') {
                    b.setContentDescription(getString(R.string.orchard_erase));
                    b.setTooltipText(getString(R.string.orchard_clear));
                    b.setOnLongClickListener(v->{ digits.clear(); refresh(); return true; });
                }
                cell(row,b,54,1);
            }
        }
        simCall=button(getString(R.string.orchard_sim_call),16,0xff073525,GREEN,v->requestCall());
        dial=button(getString(R.string.orchard_call),15,FG,0xff1d2839,v->openDialer());
        LinearLayout action=line(LinearLayout.HORIZONTAL); body.addView(action,size(-1,-2));
        cell(action,simCall,54,1);
        cell(action,dial,54,1);
        TextView detail=label(getString(suggested ? R.string.orchard_sim_suggested : R.string.orchard_phone_detail),13,MUTED);
        detail.setPadding(dp(8),dp(6),dp(8),dp(20)); body.addView(detail,size(-1,-2));
        LinearLayout dataRow=line(LinearLayout.HORIZONTAL); body.addView(dataRow,size(-1,-2));
        network=button("",14,FG,0xff1d2839,v->openConnections());
        cell(dataRow,network,54,1);
        if (CellularLink.supported(this)) {
            signal=button("",14,GREEN,0xff192c2b,v->toggleSignal());
            cell(dataRow,signal,54,1);
        }
        LinearLayout simRow=line(LinearLayout.HORIZONTAL); body.addView(simRow,size(-1,-2));
        voice=label("",13,MUTED);
        cell(simRow,voice,46,2);
        cell(simRow,button(getString(R.string.orchard_sim_settings),14,GREEN,0xff192c2b,v->openSimSettings()),46,1);
        TextView dataNote=label(getString(R.string.orchard_cell_note),12,MUTED);
        dataNote.setPadding(dp(6),dp(4),dp(6),dp(12)); body.addView(dataNote,size(-1,-2));
        testButton=button(getString(R.string.orchard_mic_test),16,GREEN,0xff192c2b,v->testClicked());
        LinearLayout controls=line(LinearLayout.HORIZONTAL); body.addView(controls,size(-1,-2));
        cell(controls,testButton,48,1);
        meter=new ProgressBar(this,null,android.R.attr.progressBarStyleHorizontal);
        meter.setMax(100); meter.setProgressTintList(ColorStateList.valueOf(GREEN));
        meter.setPadding(dp(12),0,dp(12),0); body.addView(meter,size(-1,dp(24)));
        levelSummary=label(getString(R.string.orchard_level_help),13,MUTED);
        body.addView(levelSummary,size(-1,-2));
        setContentView(scroller); refresh();
    }
    private void refresh() {
        if(!digits.value().isEmpty()) getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        number.setText(digits.value());
        if(digits.value().isEmpty()) getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        simCall.setEnabled(digits.ready()); simCall.setAlpha(digits.ready()?1f:.46f);
        dial.setEnabled(digits.ready()); dial.setAlpha(digits.ready()?1f:.46f);
    }
    private boolean directAllowed() {
        // Short codes, emergencies and phones without reliable emergency lookup
        // always use Android's built-in dialer, without requesting CALL_PHONE.
        if (!digits.directCandidate() || Build.VERSION.SDK_INT < 29) return false;
        try {
            TelephonyManager tm = getSystemService(TelephonyManager.class);
            return tm != null && tm.isVoiceCapable() && !tm.isEmergencyNumber(digits.value());
        } catch (RuntimeException unavailable) { return false; }
    }
    private void fallback() {
        Toast.makeText(this, R.string.orchard_sim_fallback, Toast.LENGTH_LONG).show();
        openDialer();
    }
    private void requestCall() {
        if (!digits.ready() || waitingForPermission || !hasWindowFocus()) return;
        stopTest();
        if (!directAllowed()) { fallback(); return; }
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            waitingForPermission = true;
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, REQUEST_CALL);
            return;
        }
        confirmCall();
    }
    private void confirmCall() {
        if (!digits.ready() || isFinishing() || isDestroyed()) return;
        String target = digits.value();
        Dialogs.Modal dialog = Dialogs.builder(this)
                .setTitle(R.string.orchard_sim_call)
                .setMessage(getString(R.string.orchard_sim_confirm_body, target))
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.orchard_sim_confirm, (d, which) -> {
                    if (!target.equals(digits.value()) || isFinishing() || isDestroyed()) return;
                    if (!directAllowed() || checkSelfPermission(Manifest.permission.CALL_PHONE)
                            != PackageManager.PERMISSION_GRANTED) { fallback(); return; }
                    try {
                        TelecomManager telecom = getSystemService(TelecomManager.class);
                        if (telecom == null) { fallback(); return; }
                        // Let Telecom choose the user's default outgoing account or show its chooser.
                        telecom.placeCall(Uri.fromParts("tel", target, null), new Bundle());
                        digits.clear(); refresh();
                    } catch (RuntimeException unavailable) { fallback(); }
                }).create();
        dialog.getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        dialog.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setFilterTouchesWhenObscured(true);
        dialog.show();
    }
    private void openDialer() {
        if (!digits.ready()) return;
        stopTest();
        Intent i=new Intent(Intent.ACTION_DIAL,Uri.fromParts("tel",digits.value(),null));
        try {
            startActivity(i);
            digits.clear(); refresh();
        } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            Toast.makeText(this,R.string.orchard_phone_missing,Toast.LENGTH_LONG).show();
        }
    }
    private void testClicked() {
        if(tester!=null) { stopTest(); levelSummary.setText(R.string.orchard_level_help); return; }
        if(checkSelfPermission(Manifest.permission.RECORD_AUDIO)!=PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO},REQUEST_TEST);
            return;
        }
        if(!hasWindowFocus() || MicLink.inCall(this)) { levelSummary.setText(R.string.orchard_level_failed); return; }
        testButton.setText(R.string.orchard_mic_stop); meter.setProgress(0);
        levelSummary.setText(R.string.orchard_level_help);
        tester=new Thread(this::checkLevels,"foreground-mic-check");
        tester.start();
    }
    @Override public void onRequestPermissionsResult(int code,String[] names,int[] results) {
        super.onRequestPermissionsResult(code,names,results);
        if(code==REQUEST_CALL && waitingForPermission) {
            waitingForPermission = false;
            if (results.length > 0 && results[0] == PackageManager.PERMISSION_GRANTED) confirmCall();
            else fallback();
        } else if(code==CellularLink.REQUEST) {
            if(CellularLink.granted(this) && CellularLink.supported(this)) CellularLink.toggle(this,true);
            else Toast.makeText(this,R.string.cellular_status_denied,Toast.LENGTH_LONG).show();
            refreshRoute();
        } else if(code==REQUEST_TEST) {
            boolean granted=results.length>0 && results[0]==PackageManager.PERMISSION_GRANTED;
            levelSummary.setText(granted?R.string.orchard_level_ready:R.string.mic_denied);
        }
    }
    private void stopTest() {
        Thread previous=tester; tester=null;
        if(previous!=null) previous.interrupt();
        if(testButton!=null) testButton.setText(R.string.orchard_mic_test);
        if(meter!=null) meter.setProgress(0);
    }
    private void checkLevels() {
        Thread me=Thread.currentThread();
        AudioRecord input=null;
        int peak=0, readCount=0, outcome=R.string.orchard_level_failed;
        short[] chunk=new short[960];
        try {
            if(tester!=me || MicLink.inCall(this)) return;
            int min=AudioRecord.getMinBufferSize(48000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT);
            if(min<=0) return;
            input=new AudioRecord(MediaRecorder.AudioSource.MIC,48000,AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,Math.max(min,9600));
            if(tester!=me || input.getState()!=AudioRecord.STATE_INITIALIZED) return;
            input.startRecording();
            if(input.getRecordingState()!=AudioRecord.RECORDSTATE_RECORDING) return;
            long deadline=SystemClock.elapsedRealtime()+4000, next=0;
            int recent=0;
            while(tester==me && SystemClock.elapsedRealtime()<deadline) {
                int n=input.read(chunk,0,chunk.length,AudioRecord.READ_NON_BLOCKING);
                if(n<0) return;
                int amplitude=0;
                for(int k=0;k<n;k++) amplitude=Math.max(amplitude,Math.abs((int)chunk[k]));
                readCount+=n; peak=Math.max(peak,amplitude); recent=Math.max(recent,amplitude);
                long now=SystemClock.elapsedRealtime();
                if(now>=next) {
                    if(MicLink.inCall(this)) return;
                    next=now+80;
                    final int value=Math.min(100,(int)(Math.sqrt(recent/32768.0)*160));
                    recent=0;
                    runOnUiThread(()->{ if(tester==me) meter.setProgress(value); });
                }
                Thread.sleep(n==0?8:15);
            }
            if(readCount>0) outcome=peak>=100?R.string.orchard_level_heard:R.string.orchard_level_quiet;
        } catch(InterruptedException stopped) {
            Thread.currentThread().interrupt();
        } catch(RuntimeException unavailable) {
            outcome=R.string.orchard_level_failed;
        } finally {
            if(input!=null) input.release();
            java.util.Arrays.fill(chunk,(short)0);
            final int message=outcome;
            runOnUiThread(()->{ if(tester==me) { stopTest(); levelSummary.setText(message); } });
        }
    }
    @Override public void onWindowFocusChanged(boolean focused) {
        super.onWindowFocusChanged(focused);
        if(!focused) stopTest();
    }
    @Override protected void onPause() { stopTest(); super.onPause(); }
    @Override protected void onDestroy() { digits.clear(); super.onDestroy(); }
}
