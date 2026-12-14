package com.novahome.launcher;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;

public class LauncherActivity extends Activity {
    private static final int BG = 0xFF060812, MUTED = 0xFFC9B8A0;
    private static final int XMAS_GOLD = 0xFFE8C56A;
    private UpdateManager updateManager;
    private WebView movieWebView;
    private ProgressBar movieProgress;
    private LinearLayout root, modeChooser;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        android.content.SharedPreferences authPrefs = getSharedPreferences("grimy_suite", MODE_PRIVATE);
        if (authPrefs.getString("access_token", "").isEmpty()) {
            startActivity(new Intent(this, LoginActivity.class));
            finish();
            return;
        }
        initializeMainApp();
    }

    private void initializeMainApp() {
        UpdateWorkScheduler.schedule(getApplicationContext());
        try { DeviceCommunityActivity.registerIfDue(getApplicationContext()); } catch (Exception ignored) {}
        buildShell();
        updateManager = new UpdateManager(this, new UpdateManager.Listener() {
            public void onMessage(String message) { toast(message); }
            public void onUpdateAvailable(String version, String notes, Runnable download) {}
            public void onDownloadProgress(int percent, long downloaded, long total) {}
            public void onDownloadComplete() {}
        });
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 92);
        }
        showModeChooser();
        updateManager.showWhatsNewIfNeeded();
        new Handler(Looper.getMainLooper()).postDelayed(() -> updateManager.check(false), 1200);
    }

    private void buildShell() {
        root = vertical();
        root.setBackground(new ChristmasSnowDrawable());
        root.setPadding(dp(10), dp(10), dp(10), dp(6));
        setContentView(root);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(8), dp(4), dp(4), dp(8));
        TextView pageTitle = text("NEXORA", 20, XMAS_GOLD, true);
        toolbar.addView(pageTitle, new LinearLayout.LayoutParams(0, dp(46), 1));
        TextView menu = action("⋮");
        toolbar.addView(menu, new LinearLayout.LayoutParams(dp(48), dp(46)));
        menu.setOnClickListener(v -> showMenu());
        root.addView(toolbar);

        movieProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        movieProgress.setMax(100);
        movieProgress.setVisibility(View.GONE);
        root.addView(movieProgress, new LinearLayout.LayoutParams(-1, dp(3)));

        modeChooser = vertical();
        modeChooser.setGravity(Gravity.CENTER);
        modeChooser.setPadding(dp(18), dp(20), dp(18), dp(20));

        TextView welcome = text("Welcome", 22, XMAS_GOLD, true);
        welcome.setGravity(Gravity.CENTER);
        modeChooser.addView(welcome);

        TextView intro = text("Pick what you want to do", 13, MUTED, false);
        intro.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = dp(8);
        modeChooser.addView(intro, ip);

        TextView verLabel = text("v4.5.7 · Grimy Phone teaser", 12, XMAS_GOLD, false);
        verLabel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.topMargin = dp(6);
        modeChooser.addView(verLabel, vp);

        TextView coming = primaryAction("✨  WHAT'S COMING");
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, dp(62));
        cp.topMargin = dp(28);
        modeChooser.addView(coming, cp);
        coming.setOnClickListener(v -> startActivity(new Intent(this, GrimyPhoneComingActivity.class)));

        TextView movies = primaryAction("🎬  WATCH MOVIES");
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, dp(58));
        mp.topMargin = dp(12);
        modeChooser.addView(movies, mp);
        movies.setOnClickListener(v -> showComingSoon());

        TextView grimi = primaryAction("✦  GRIMI AI ASSISTANT");
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, dp(58));
        gp.topMargin = dp(12);
        modeChooser.addView(grimi, gp);
        grimi.setOnClickListener(v -> startActivity(new Intent(this, GrimiAiActivity.class)));

        TextView orbitBtn = primaryAction("◈  ORBIT ASSISTANT");
        LinearLayout.LayoutParams orbitLp = new LinearLayout.LayoutParams(-1, dp(58));
        orbitLp.topMargin = dp(12);
        modeChooser.addView(orbitBtn, orbitLp);
        orbitBtn.setOnClickListener(v -> startActivity(new Intent(this, OrbitActivity.class)));

        TextView updates = action("🎁  CHECK FOR UPDATES");
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(-1, dp(54));
        up.topMargin = dp(12);
        modeChooser.addView(updates, up);
        updates.setOnClickListener(v -> { if (updateManager != null) updateManager.check(true); });

        TextView share = action("↗  GRIMY SHARE");
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(54));
        sp.topMargin = dp(10);
        modeChooser.addView(share, sp);
        share.setOnClickListener(v -> startActivity(new Intent(this, GrimyShareActivity.class)));

        TextView suite = action("✦  GRIMY SUITE");
        LinearLayout.LayoutParams suiteParams = new LinearLayout.LayoutParams(-1, dp(54));
        suiteParams.topMargin = dp(10);
        modeChooser.addView(suite, suiteParams);
        suite.setOnClickListener(v -> startActivity(new Intent(this, GrimySuiteActivity.class)));

        root.addView(modeChooser, new LinearLayout.LayoutParams(-1, 0, 1));

        movieWebView = new WebView(this);
        movieWebView.setBackgroundColor(Color.BLACK);
        movieWebView.setVisibility(View.GONE);
        root.addView(movieWebView, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private void showComingSoon() {
        new AlertDialog.Builder(this).setTitle("Watch Movies")
                .setMessage("Coming soon.")
                .setPositiveButton("OK", null).show();
    }

    private void showModeChooser() {
        if (modeChooser != null) modeChooser.setVisibility(View.VISIBLE);
        if (movieWebView != null) movieWebView.setVisibility(View.GONE);
    }

    private void showMenu() {
        android.content.SharedPreferences authPrefs = getSharedPreferences("grimy_suite", MODE_PRIVATE);
        boolean isAdmin = !authPrefs.getString("access_token", "").isEmpty()
                && "leonelsquare7@gmail.com".equalsIgnoreCase(authPrefs.getString("email", ""));
        String[] items = isAdmin ? new String[] {
                "Home", "What's Coming · Grimy Phone", "Watch Movies · Coming Soon", "GRIMI AI Assistant", "Orbit assistant", "Check for app updates",
                "Device Community", "GRIMY Control Center", "GRIMY SHARE", "GRIMY SUITE", "Orbit Intelligence Studio",
                "About NEXORA", "Notification Admin", "Sign out"
        } : new String[] {
                "Home", "What's Coming · Grimy Phone", "Watch Movies · Coming Soon", "GRIMI AI Assistant", "Orbit assistant", "Check for app updates",
                "Device Community", "GRIMY Control Center", "GRIMY SHARE", "GRIMY SUITE", "Orbit Intelligence Studio",
                "About NEXORA", "Sign out"
        };
        new AlertDialog.Builder(this).setTitle("NEXORA").setItems(items, (d, which) -> {
            if (which == 0) showModeChooser();
            else if (which == 1) startActivity(new Intent(this, GrimyPhoneComingActivity.class));
            else if (which == 2) showComingSoon();
            else if (which == 3) startActivity(new Intent(this, GrimiAiActivity.class));
            else if (which == 4) startActivity(new Intent(this, OrbitActivity.class));
            else if (which == 5 && updateManager != null) updateManager.check(true);
            else if (which == 6) startActivity(new Intent(this, DeviceCommunityActivity.class));
            else if (which == 7) startActivity(new Intent(this, GrimyFeaturesActivity.class));
            else if (which == 8) startActivity(new Intent(this, GrimyShareActivity.class));
            else if (which == 9) startActivity(new Intent(this, GrimySuiteActivity.class));
            else if (which == 10) startActivity(new Intent(this, OrbitStudioActivity.class));
            else if (which == 11) new AlertDialog.Builder(this).setTitle("NEXORA")
                    .setMessage("NEXORA 4.5.7 — Grimy Phone teaser, Orbit, GRIMI AI, Share, Suite.")
                    .setPositiveButton("OK", null).show();
            else if (isAdmin && which == 12) startActivity(new Intent(this, NotificationAdminActivity.class));
            else if ((!isAdmin && which == 12) || (isAdmin && which == 13)) {
                authPrefs.edit().clear().apply();
                startActivity(new Intent(this, LoginActivity.class));
                finish();
            }
        }).show();
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private TextView action(String s) {
        TextView t = text(s, 15, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xCC12141F);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0x66E8C56A);
        t.setBackground(bg);
        t.setClickable(true); t.setFocusable(true);
        return t;
    }

    private TextView primaryAction(String s) {
        TextView t = text(s, 15, 0xFF1A1208, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(18), dp(16), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColors(new int[]{0xFFE8C56A, 0xFFC9A24A});
        bg.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        bg.setCornerRadius(dp(18));
        t.setBackground(bg);
        t.setClickable(true); t.setFocusable(true);
        return t;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onResume() {
        super.onResume();
        if (updateManager != null) {
            updateManager.resumeInstall();
            long now = System.currentTimeMillis();
            long last = getSharedPreferences("nova_update", 0).getLong("last_auto_check", 0L);
            if (now - last > 3L * 60L * 60L * 1000L) {
                getSharedPreferences("nova_update", 0).edit().putLong("last_auto_check", now).apply();
                updateManager.check(false);
            }
        }
    }

    @Override protected void onDestroy() {
        if (movieWebView != null) {
            movieWebView.destroy();
            movieWebView = null;
        }
        super.onDestroy();
    }
}
