// SPDX-License-Identifier: GPL-3.0-or-later

package dev.orchardnative.panel;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.LauncherActivityInfo;
import android.content.pm.LauncherApps;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.view.WindowInsets;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.ScrollView;
import android.widget.SearchView;
import android.widget.TextView;
import android.widget.Toast;

import java.text.Collator;
import java.util.ArrayList;

/**
 * Android Home is deliberately not MainActivity: even if guest boot fails or stops,
 * the user can always open Android settings or choose another home app.
 */
public final class OrchardHomeActivity extends Activity {
    private static final String DIRECT = "home_direct_ios";
    private static final long ESCAPE_MS = 4000;
    private long allowDirectAfter;
    private boolean pendingDirect;
    private Button guest;
    private AlertDialog drawer;

    @Override protected void attachBaseContext(Context base) {
        super.attachBaseContext(AppLanguage.wrap(ThemePrefs.wrap(base)));
    }

    private static boolean open(Activity host, Intent intent) {
        try {
            host.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return true;
        } catch (android.content.ActivityNotFoundException | SecurityException unavailable) {
            return false;
        }
    }

    // No implicit change of defaults. The Android selection screen works in both directions.
    static void chooseHome(Activity host) {
        if (!open(host, new Intent(Settings.ACTION_HOME_SETTINGS))
                && !open(host, new Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
                && !open(host, new Intent(Settings.ACTION_SETTINGS)))
            Toast.makeText(host, R.string.nav_unavailable, Toast.LENGTH_SHORT).show();
    }

    private void launch(Intent intent) {
        if (!open(this, intent)) unavailable();
    }

    private void unavailable() {
        Toast.makeText(this, R.string.nav_unavailable, Toast.LENGTH_SHORT).show();
    }

    private void openGuest() {
        allowDirectAfter = android.os.SystemClock.elapsedRealtime() + ESCAPE_MS;
        launch(Intent.makeMainActivity(new ComponentName(this, MainActivity.class)));
    }

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        Ui ui = new Ui(this);
        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(ui.bg);
        if (Build.VERSION.SDK_INT >= 30) {
            getWindow().setDecorFitsSystemWindows(false);
            scroll.setOnApplyWindowInsetsListener((v, insets) -> {
                android.graphics.Insets safe = insets.getInsets(
                        WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                v.setPadding(safe.left, safe.top, safe.right, safe.bottom);
                return insets;
            });
        }
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(ui.dp(20), ui.dp(36), ui.dp(20), ui.dp(32));
        scroll.addView(body);
        ui.column(body);
        ui.label(body, "Orchard Native", 30, ui.textPrimary).setTypeface(Typeface.DEFAULT_BOLD);
        // A cold start always shows this recovery screen, regardless of the launch intent.
        guest = ui.button(body, "", v -> openGuest());
        ui.primary(guest);
        guest.setLayoutParams(ui.wrap(ui.dp(22)));
        guest.setMinimumHeight(ui.dp(64));

        LinearLayout apps = ui.card(body, null);
        ui.leadingRow(apps, R.drawable.orchard_handset, ui.textSecondary,
                getString(R.string.orchard_phone), null, null,
                v -> launch(new Intent(this, PhoneActivity.class)));
        ui.leadingRow(apps, R.drawable.ic_ui_home_apps, ui.textSecondary,
                getString(R.string.orchard_home_apps), null, null, v -> showApps());
        ui.leadingRow(apps, R.drawable.ic_ui_home_controls, ui.textSecondary,
                getString(R.string.orchard_home_settings), null, null,
                v -> launch(new Intent(this, SettingsActivity.class)));
        ui.leadingRow(apps, R.drawable.ic_ui_home_hardware, ui.textSecondary,
                getString(R.string.orchard_home_system), null, null,
                v -> launch(new Intent(Settings.ACTION_SETTINGS)));
        LinearLayout defaults = ui.card(body, null);
        ui.leadingRow(defaults, R.drawable.ic_ui_home_desktop, ui.textSecondary,
                getString(R.string.orchard_home_choose), getString(R.string.orchard_home_help),
                null, v -> chooseHome(this));
        android.content.SharedPreferences prefs = getSharedPreferences("panel", MODE_PRIVATE);
        ui.switchRow(defaults, getString(R.string.orchard_home_direct),
                getString(R.string.orchard_home_direct_help), prefs.getBoolean(DIRECT, false),
                (view, checked) -> prefs.edit().putBoolean(DIRECT, checked).apply());
        setContentView(scroll);
    }

    @Override protected void onResume() {
        super.onResume();
        Device device = Device.current(this);
        guest.setText(getString(R.string.orchard_home_open, device.system));
        boolean direct = pendingDirect;
        pendingDirect = false;
        // Returning with Back, a failed launch, or a configuration change never relaunches.
        if (direct && android.os.SystemClock.elapsedRealtime() >= allowDirectAfter
                && getSharedPreferences("panel", MODE_PRIVATE).getBoolean(DIRECT, false)
                && device == Device.PHONE && device.installed(this)) {
            openGuest();
        }
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        pendingDirect = drawer == null && Intent.ACTION_MAIN.equals(intent.getAction())
                && intent.hasCategory(Intent.CATEGORY_HOME);
        if (drawer != null) drawer.dismiss();
    }

    @Override protected void onDestroy() {
        if (drawer != null) drawer.dismiss();
        super.onDestroy();
    }

    private static final class Entry {
        final ComponentName component;
        final String label;
        Entry(LauncherActivityInfo info) {
            component = info.getComponentName();
            label = info.getLabel().toString().replace('\n', ' ').replace('\r', ' ');
        }
        @Override public String toString() { return label + "\n" + component.getPackageName(); }
    }

    // Query this profile only when the drawer opens. App labels stay local and in memory.
    private void showApps() {
        if (drawer != null) return;
        LauncherApps launcher = getSystemService(LauncherApps.class);
        if (launcher == null) { unavailable(); return; }
        LinearLayout body = new LinearLayout(this);
        body.setOrientation(LinearLayout.VERTICAL);
        SearchView search = new SearchView(this);
        search.setIconifiedByDefault(false);
        search.setQueryHint(getString(R.string.orchard_home_search));
        body.addView(search, -1, -2);
        ListView list = new ListView(this);
        body.addView(list, -1, -2);
        TextView empty = new TextView(this);
        empty.setGravity(android.view.Gravity.CENTER);
        body.addView(empty, -1, -2);
        list.setEmptyView(empty);
        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.orchard_home_apps).setView(body)
                .setNegativeButton(R.string.orchard_close, null).create();
        drawer = dialog;
        dialog.setOnDismissListener(d -> drawer = null);
        dialog.show();
        new Thread(() -> {
            ArrayList<Entry> entries = new ArrayList<>();
            try {
                for (LauncherActivityInfo info : launcher.getActivityList(null, Process.myUserHandle())) {
                    if (getPackageName().equals(info.getComponentName().getPackageName())) continue;
                    try { entries.add(new Entry(info)); }
                    catch (RuntimeException removed) { /* An app disappeared during lookup. */ }
                }
                Collator sort = Collator.getInstance();
                entries.sort((a, b) -> sort.compare(a.label, b.label));
            } catch (RuntimeException unavailable) {
                entries.clear();
            }
            runOnUiThread(() -> {
                if (drawer != dialog || !dialog.isShowing() || isDestroyed()) return;
                ArrayAdapter<Entry> adapter = new ArrayAdapter<>(this,
                        android.R.layout.simple_list_item_1, entries);
                list.setAdapter(adapter);
                empty.setText(R.string.orchard_home_empty);
                list.setOnItemClickListener((parent, view, index, id) -> {
                    Entry entry = adapter.getItem(index);
                    dialog.dismiss();
                    try {
                        launcher.startMainActivity(entry.component, Process.myUserHandle(), null, null);
                    } catch (RuntimeException removed) { unavailable(); }
                });
                search.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
                    @Override public boolean onQueryTextChange(String q) {
                        adapter.getFilter().filter(q);
                        return true;
                    }
                    @Override public boolean onQueryTextSubmit(String q) { return false; }
                });
                if (search.getQuery().length() != 0) adapter.getFilter().filter(search.getQuery());
            });
        }, "Orchard-app-drawer").start();
    }
}
