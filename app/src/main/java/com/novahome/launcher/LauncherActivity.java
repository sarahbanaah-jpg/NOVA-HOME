package com.novahome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.WallpaperManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.GridLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.text.Editable;
import android.text.TextWatcher;
import java.text.DateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;

public class LauncherActivity extends Activity {
    private final int BG = Color.rgb(9, 10, 16);
    private final int PANEL = Color.rgb(25, 27, 38);
    private final int ACCENT = Color.rgb(255, 111, 145);
    private GridLayout appGrid;
    private EditText search;
    private List<ResolveInfo> apps = new ArrayList<>();

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        buildHome();
        loadApps();
    }

    private GradientDrawable shape(int color, int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(radius);
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setGravity(Gravity.CENTER);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }

    private void buildHome() {
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setPadding(dp(20), dp(20), dp(20), dp(12));
        page.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{Color.rgb(17, 19, 32), BG, Color.rgb(24, 12, 25)}));
        setContentView(page);

        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView brand = text("NOVA", 15, ACCENT, true);
        brand.setGravity(Gravity.CENTER_VERTICAL | Gravity.LEFT);
        top.addView(brand, new LinearLayout.LayoutParams(0, dp(36), 1));
        TextView menu = text("⋮", 28, Color.WHITE, true);
        menu.setOnClickListener(v -> showMenu());
        top.addView(menu, new LinearLayout.LayoutParams(dp(42), dp(42)));
        page.addView(top);

        LinearLayout hero = new LinearLayout(this);
        hero.setOrientation(LinearLayout.VERTICAL);
        hero.setPadding(0, dp(26), 0, dp(22));
        TextView time = text(DateFormat.getTimeInstance(DateFormat.SHORT).format(new Date()), 46, Color.WHITE, false);
        time.setGravity(Gravity.LEFT);
        time.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        hero.addView(time);
        TextView date = text(DateFormat.getDateInstance(DateFormat.FULL).format(new Date()), 13, 0xFFB8BBC8, false);
        date.setGravity(Gravity.LEFT);
        hero.addView(date);
        page.addView(hero);

        LinearLayout quick = new LinearLayout(this);
        quick.setGravity(Gravity.CENTER_VERTICAL);
        quick.setPadding(dp(14), dp(12), dp(14), dp(12));
        quick.setBackground(shape(0xCC242635, dp(22)));
        TextView q = text("⌕   Search apps", 15, 0xFFBFC2CF, false);
        q.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        quick.addView(q, new LinearLayout.LayoutParams(0, dp(34), 1));
        TextView all = text("APPS", 11, ACCENT, true);
        quick.addView(all, new LinearLayout.LayoutParams(dp(48), dp(34)));
        page.addView(quick, new LinearLayout.LayoutParams(-1, -2));
        quick.setOnClickListener(v -> {
            search.requestFocus();
            ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
                    .showSoftInput(search, InputMethodManager.SHOW_IMPLICIT);
        });

        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(0xFF888B99);
        search.setHint("Find an app");
        search.setTextSize(14);
        search.setPadding(dp(14), 0, dp(14), 0);
        search.setBackground(shape(PANEL, dp(16)));
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(46));
        sp.topMargin = dp(14);
        page.addView(search, sp);

        TextView heading = text("YOUR APPS", 11, 0xFF9A9DAB, true);
        heading.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        heading.setPadding(dp(2), dp(18), 0, dp(8));
        page.addView(heading);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(false);
        appGrid = new GridLayout(this);
        appGrid.setColumnCount(4);
        appGrid.setUseDefaultMargins(false);
        scroll.addView(appGrid);
        page.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        TextView footer = text("N O V A   H O M E", 10, 0xFF777B89, true);
        LinearLayout.LayoutParams fp = new LinearLayout.LayoutParams(-1, dp(32));
        fp.topMargin = dp(6);
        page.addView(footer, fp);

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int st, int c, int a) {}
            public void onTextChanged(CharSequence s, int st, int before, int count) { renderApps(s.toString()); }
            public void afterTextChanged(Editable e) {}
        });
    }

    private void loadApps() {
        Intent intent = new Intent(Intent.ACTION_MAIN, null);
        intent.addCategory(Intent.CATEGORY_LAUNCHER);
        PackageManager pm = getPackageManager();
        apps = pm.queryIntentActivities(intent, 0);
        Collections.sort(apps, (a, b) ->
                a.loadLabel(pm).toString().compareToIgnoreCase(b.loadLabel(pm).toString()));
        renderApps(search == null ? "" : search.getText().toString());
    }

    private void renderApps(String filter) {
        if (appGrid == null) return;
        appGrid.removeAllViews();
        PackageManager pm = getPackageManager();
        String needle = filter == null ? "" : filter.trim().toLowerCase();
        int count = 0;
        for (ResolveInfo info : apps) {
            String label = info.loadLabel(pm).toString();
            if (!label.toLowerCase().contains(needle)) continue;
            LinearLayout tile = new LinearLayout(this);
            tile.setOrientation(LinearLayout.VERTICAL);
            tile.setGravity(Gravity.CENTER);
            tile.setPadding(dp(4), dp(10), dp(4), dp(10));
            ImageView icon = new ImageView(this);
            try { icon.setImageDrawable(info.loadIcon(pm)); } catch (Exception ignored) {}
            tile.addView(icon, new LinearLayout.LayoutParams(dp(48), dp(48)));
            TextView name = text(label, 11, Color.WHITE, false);
            name.setMaxLines(1);
            name.setEllipsize(android.text.TextUtils.TruncateAt.END);
            LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, dp(24));
            np.topMargin = dp(5);
            tile.addView(name, np);
            tile.setOnClickListener(v -> {
                try {
                    Intent launch = new Intent(Intent.ACTION_MAIN);
                    launch.addCategory(Intent.CATEGORY_LAUNCHER);
                    launch.setComponent(new ComponentName(info.activityInfo.packageName, info.activityInfo.name));
                    launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                    startActivity(launch);
                } catch (Exception e) {
                    new AlertDialog.Builder(this).setMessage("This app could not be opened.")
                            .setPositiveButton("OK", null).show();
                }
            });
            tile.setOnLongClickListener(v -> {
                new AlertDialog.Builder(this).setTitle(label)
                        .setItems(new String[]{"App info", "Uninstall"}, (dialog, which) -> {
                            Intent action = which == 0
                                    ? new Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    android.net.Uri.parse("package:" + info.activityInfo.packageName))
                                    : new Intent(Intent.ACTION_DELETE,
                                    android.net.Uri.parse("package:" + info.activityInfo.packageName));
                            startActivity(action);
                        }).show();
                return true;
            });
            GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
            gp.width = 0;
            gp.columnSpec = GridLayout.spec(count % 4, 1f);
            gp.rowSpec = GridLayout.spec(count / 4);
            appGrid.addView(tile, gp);
            count++;
        }
        if (count == 0) {
            TextView empty = text("No apps found", 14, 0xFFB8BBC8, false);
            GridLayout.LayoutParams gp = new GridLayout.LayoutParams();
            gp.width = -1;
            gp.height = dp(80);
            appGrid.addView(empty, gp);
        }
    }

    private void showMenu() {
        String[] items = {"Refresh apps", "Wallpaper", "Launcher settings", "System home settings"};
        new AlertDialog.Builder(this).setTitle("NOVA HOME").setItems(items, (d, which) -> {
            if (which == 0) loadApps();
            if (which == 1) {
                try { startActivity(new Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER)); }
                catch (Exception e) { startActivity(new Intent(Intent.ACTION_SET_WALLPAPER)); }
            }
            if (which == 2) {
                new AlertDialog.Builder(this).setTitle("NOVA settings")
                        .setMessage("NOVA HOME 1.0.0\n\nMinimal AMOLED launcher. App search, alphabetical app drawer, long-press app actions and native Android home integration are enabled.")
                        .setPositiveButton("OK", null).show();
            }
            if (which == 3) {
                try { startActivity(new Intent("android.settings.HOME_SETTINGS")); }
                catch (Exception e) { startActivity(new Intent(android.provider.Settings.ACTION_SETTINGS)); }
            }
        }).show();
    }

    private int dp(float value) {
        return (int)(value * getResources().getDisplayMetrics().density + 0.5f);
    }

    @Override protected void onResume() {
        super.onResume();
        if (appGrid != null) loadApps();
    }
}
