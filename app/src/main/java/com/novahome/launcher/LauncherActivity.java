package com.novahome.launcher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

public class LauncherActivity extends Activity {
    private static final int BG = 0xFF07060C;
    private static final int MUTED = 0xFF9B94B0;
    private static final int PINK = 0xFFFF5CB8;
    private static final int VIOLET = 0xFF9B75FF;

    private UpdateManager updateManager;
    private LinearLayout homePanel;
    private TextView statusLabel;
    private ProgressBar quietProgress;
    private View pulseRing;
    private int secretTaps;
    private long lastTapMs;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 92);
        }
        showSmoothOpen();
    }

    private void showSmoothOpen() {
        final FrameLayout splash = new FrameLayout(this);
        splash.setBackground(new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF080916, 0xFF151027, 0xFF070810}));
        setContentView(splash);

        View glow = new View(this);
        GradientDrawable glowBg = new GradientDrawable();
        glowBg.setShape(GradientDrawable.OVAL);
        glowBg.setColors(new int[]{0x669B75FF, 0x00000000});
        glow.setBackground(glowBg);
        FrameLayout.LayoutParams glp = new FrameLayout.LayoutParams(dp(220), dp(220), Gravity.CENTER);
        glp.bottomMargin = dp(40);
        splash.addView(glow, glp);
        glow.setScaleX(0.6f);
        glow.setScaleY(0.6f);
        glow.setAlpha(0f);
        glow.animate().alpha(1f).scaleX(1.15f).scaleY(1.15f).setDuration(900)
                .setInterpolator(new DecelerateInterpolator()).start();

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        splash.addView(center, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));

        FrameLayout emblem = new FrameLayout(this);
        GradientDrawable emblemBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFB99AFF, 0xFF7750D8, 0xFF33205F});
        emblemBg.setShape(GradientDrawable.OVAL);
        emblemBg.setStroke(dp(2), 0x99FFFFFF);
        emblem.setBackground(emblemBg);
        emblem.setElevation(dp(16));
        TextView mark = label("N", 52, Color.WHITE, true);
        mark.setGravity(Gravity.CENTER);
        emblem.addView(mark, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(dp(120), dp(120));
        ep.bottomMargin = dp(24);
        center.addView(emblem, ep);

        TextView name = label("NEXORA ISLAND", 26, Color.WHITE, true);
        name.setGravity(Gravity.CENTER);
        name.setLetterSpacing(0.22f);
        center.addView(name);

        TextView tag = label("Your phone, one living island", 12, 0xFFC8B8F4, true);
        tag.setGravity(Gravity.CENTER);
        tag.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = dp(10);
        center.addView(tag, tp);

        emblem.setScaleX(0.5f);
        emblem.setScaleY(0.5f);
        emblem.setAlpha(0f);
        name.setAlpha(0f);
        name.setTranslationY(dp(16));
        tag.setAlpha(0f);

        emblem.animate().alpha(1f).scaleX(1.06f).scaleY(1.06f).setDuration(780)
                .setInterpolator(new DecelerateInterpolator(1.15f))
                .withEndAction(() -> emblem.animate().scaleX(1f).scaleY(1f).setDuration(380)
                        .setInterpolator(new OvershootInterpolator(1.18f)).start())
                .start();
        name.animate().alpha(1f).translationY(0f).setStartDelay(400).setDuration(560)
                .setInterpolator(new DecelerateInterpolator(1.35f)).start();
        tag.animate().alpha(1f).setStartDelay(640).setDuration(480)
                .setInterpolator(new DecelerateInterpolator()).start();

        main.postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            splash.animate().alpha(0f).setDuration(280).withEndAction(() -> {
                if (isFinishing() || isDestroyed()) return;
                buildHome();
                wireHiddenUpdater();
                main.postDelayed(this::quietCheck, 1500);
            }).start();
        }, 1650);
    }

    private void buildHome() {
        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        setContentView(root);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        homePanel = new LinearLayout(this);
        homePanel.setOrientation(LinearLayout.VERTICAL);
        homePanel.setGravity(Gravity.CENTER_HORIZONTAL);
        homePanel.setPadding(dp(24), dp(48), dp(24), dp(36));
        scroll.addView(homePanel);

        FrameLayout emblemHost = new FrameLayout(this);
        LinearLayout.LayoutParams ehp = new LinearLayout.LayoutParams(dp(110), dp(110));
        ehp.bottomMargin = dp(14);
        ehp.gravity = Gravity.CENTER_HORIZONTAL;
        homePanel.addView(emblemHost, ehp);

        pulseRing = new View(this);
        GradientDrawable ring = new GradientDrawable();
        ring.setShape(GradientDrawable.OVAL);
        ring.setStroke(dp(2), 0x669B75FF);
        ring.setColor(Color.TRANSPARENT);
        pulseRing.setBackground(ring);
        emblemHost.addView(pulseRing, new FrameLayout.LayoutParams(-1, -1));
        startPulse();

        FrameLayout emblem = new FrameLayout(this);
        GradientDrawable emblemBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFB99AFF, 0xFF7750D8, 0xFF33205F});
        emblemBg.setShape(GradientDrawable.OVAL);
        emblemBg.setStroke(dp(2), 0x66FFFFFF);
        emblem.setBackground(emblemBg);
        TextView mark = label("N", 36, Color.WHITE, true);
        mark.setGravity(Gravity.CENTER);
        emblem.addView(mark, new FrameLayout.LayoutParams(-1, -1));
        FrameLayout.LayoutParams elp = new FrameLayout.LayoutParams(dp(84), dp(84), Gravity.CENTER);
        emblemHost.addView(emblem, elp);
        emblem.setOnClickListener(v -> onSecretTap());

        TextView title = label("NEXORA", 24, Color.WHITE, true);
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.18f);
        homePanel.addView(title);

        TextView version = label("v" + versionName(), 12, MUTED, false);
        version.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.topMargin = dp(6);
        homePanel.addView(version, vp);
        TextView islandSetup = primaryButton("◈  ACTIVATE NEXORA ISLAND");
        LinearLayout.LayoutParams islandLp = new LinearLayout.LayoutParams(-1, dp(56));
        islandLp.topMargin = dp(22);
        homePanel.addView(islandSetup, islandLp);
        islandSetup.setOnClickListener(v -> { press(v); startActivity(new Intent(this, NexoraIslandSetupActivity.class)); fadeTransition(); });

        LinearLayout notice = new LinearLayout(this);
        notice.setOrientation(LinearLayout.VERTICAL);
        notice.setPadding(dp(18), dp(18), dp(18), dp(18));
        GradientDrawable noticeBg = new GradientDrawable();
        noticeBg.setColor(0xFF12101A);
        noticeBg.setCornerRadius(dp(20));
        noticeBg.setStroke(dp(1), 0x445B4A8A);
        notice.setBackground(noticeBg);
        LinearLayout.LayoutParams np = new LinearLayout.LayoutParams(-1, -2);
        np.topMargin = dp(28);
        homePanel.addView(notice, np);

        notice.addView(label("A new way to use your phone", 15, PINK, true));
        TextView noticeBody = label(
                "NEXORA ISLAND adds a system-wide interactive pill while your existing NEXORA tools remain part of the app. Activate the island, then explore Music, Life, Share, Suite, assistants and updates below.\n\n"
                        + "Android will ask you to grant overlay, notification and accessibility access. For better background reliability, set NEXORA battery use to Unrestricted in system settings. You can revoke permissions at any time.",
                13, MUTED, false);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = dp(10);
        notice.addView(noticeBody, bp);

        TextView toolsSection = label("YOUR NEXORA TOOLS", 11, VIOLET, true);
        toolsSection.setLetterSpacing(0.14f);
        toolsSection.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams toolsSectionLp = new LinearLayout.LayoutParams(-1, -2);
        toolsSectionLp.topMargin = dp(26);
        homePanel.addView(toolsSection, toolsSectionLp);
        addShortcutRow(homePanel, "♫  MUSIC", () -> startActivity(new Intent(this, MusicPlayerActivity.class)),
                "✧  LIFE", () -> startActivity(new Intent(this, NexoraLifeActivity.class)));
        addShortcutRow(homePanel, "⇧  SHARE", () -> startActivity(new Intent(this, GrimyShareActivity.class)),
                "▦  SUITE", () -> startActivity(new Intent(this, GrimySuiteActivity.class)));
        addShortcutRow(homePanel, "⚙  FEATURES", () -> startActivity(new Intent(this, FeaturesActivity.class)),
                "↻  UPDATES", () -> startActivity(new Intent(this, UpdateActivity.class)));

        TextView vpnSection = label("PRIVACY & CONNECTIVITY", 11, VIOLET, true);
        vpnSection.setLetterSpacing(0.14f);
        vpnSection.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vsp = new LinearLayout.LayoutParams(-1, -2);
        vsp.topMargin = dp(26);
        homePanel.addView(vpnSection, vsp);

        LinearLayout vpnCard = new LinearLayout(this);
        vpnCard.setOrientation(LinearLayout.VERTICAL);
        vpnCard.setPadding(dp(18), dp(17), dp(18), dp(17));
        GradientDrawable vpnBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF21172F, 0xFF11101C});
        vpnBg.setCornerRadius(dp(20));
        vpnBg.setStroke(dp(1), 0x665B4A8A);
        vpnCard.setBackground(vpnBg);
        LinearLayout.LayoutParams vcp = new LinearLayout.LayoutParams(-1, -2);
        vcp.topMargin = dp(12);
        homePanel.addView(vpnCard, vcp);
        vpnCard.addView(label("◉  GRIMY VPN", 17, Color.WHITE, true));
        TextView vpnDescription = label("US Virginia test gateway • OpenVPN TCP 443", 12, MUTED, false);
        LinearLayout.LayoutParams vdp = new LinearLayout.LayoutParams(-1, -2);
        vdp.topMargin = dp(7);
        vpnCard.addView(vpnDescription, vdp);
        TextView vpnOpen = primaryButton("OPEN GRIMY VPN");
        LinearLayout.LayoutParams vbp = new LinearLayout.LayoutParams(-1, dp(48));
        vbp.topMargin = dp(14);
        vpnCard.addView(vpnOpen, vbp);
        vpnOpen.setOnClickListener(v -> {
            press(v);
            startActivity(new Intent(this, GrimyVpnActivity.class));
            fadeTransition();
        });
        vpnCard.setOnClickListener(v -> startActivity(new Intent(this, GrimyVpnActivity.class)));

        TextView section = label("ASSISTANTS", 11, VIOLET, true);
        section.setLetterSpacing(0.14f);
        section.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(28);
        homePanel.addView(section, sp);

        TextView grimi = primaryButton("✦  GRIMY AI ASSISTANT");
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, dp(58));
        gp.topMargin = dp(14);
        homePanel.addView(grimi, gp);
        grimi.setOnClickListener(v -> {
            press(v);
            startActivity(new Intent(this, GrimiAiActivity.class));
            fadeTransition();
        });

        TextView orbit = primaryButton("◈  ORBIT ASSISTANT");
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-1, dp(58));
        op.topMargin = dp(12);
        homePanel.addView(orbit, op);
        orbit.setOnClickListener(v -> {
            press(v);
            startActivity(new Intent(this, OrbitTermsActivity.class));
            fadeTransition();
        });

        statusLabel = label("", 12, MUTED, false);
        statusLabel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams st = new LinearLayout.LayoutParams(-1, -2);
        st.topMargin = dp(22);
        homePanel.addView(statusLabel, st);

        quietProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        quietProgress.setIndeterminate(true);
        quietProgress.setAlpha(0f);
        quietProgress.setVisibility(View.INVISIBLE);
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(dp(96), dp(3));
        qp.topMargin = dp(10);
        qp.gravity = Gravity.CENTER_HORIZONTAL;
        homePanel.addView(quietProgress, qp);

        for (int i = 0; i < homePanel.getChildCount(); i++) {
            View child = homePanel.getChildAt(i);
            child.setAlpha(0f);
            child.setTranslationY(dp(14));
            child.animate().alpha(1f).translationY(0f)
                    .setStartDelay(45L * i)
                    .setDuration(340L)
                    .setInterpolator(new DecelerateInterpolator(1.3f))
                    .start();
        }
    }

    private void addShortcutRow(LinearLayout parent, String leftText, Runnable leftAction,
                                String rightText, Runnable rightAction) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.topMargin = dp(10);
        parent.addView(row, rowLp);
        TextView left = primaryButton(leftText);
        TextView right = primaryButton(rightText);
        LinearLayout.LayoutParams itemLp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        itemLp.rightMargin = dp(6);
        row.addView(left, itemLp);
        LinearLayout.LayoutParams rightLp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        rightLp.leftMargin = dp(6);
        row.addView(right, rightLp);
        left.setTextSize(12);
        right.setTextSize(12);
        left.setOnClickListener(v -> { press(v); leftAction.run(); fadeTransition(); });
        right.setOnClickListener(v -> { press(v); rightAction.run(); fadeTransition(); });
    }

    private void startPulse() {
        if (pulseRing == null) return;
        pulseRing.animate().cancel();
        pulseRing.setScaleX(1f);
        pulseRing.setScaleY(1f);
        pulseRing.setAlpha(0.75f);
        pulseRing.animate()
                .scaleX(1.35f).scaleY(1.35f).alpha(0f)
                .setDuration(1600)
                .setInterpolator(new AccelerateDecelerateInterpolator())
                .withEndAction(() -> {
                    if (pulseRing != null && !isFinishing()) startPulse();
                })
                .start();
    }

    private void wireHiddenUpdater() {
        try { UpdateWorkScheduler.schedule(getApplicationContext()); } catch (Exception ignored) {}
        updateManager = new UpdateManager(this, new UpdateManager.Listener() {
            @Override public void onMessage(String message) {
                if (message == null) return;
                String m = message.toLowerCase();
                if (m.contains("latest") || m.contains("could not") || m.contains("already"))
                    showStatus(message);
            }
            @Override public void onUpdateAvailable(String version, String notes, Runnable download) {
                showStatus("Opening update…");
                setQuietProgress(false);
            }
            @Override public void onDownloadProgress(int percent, long downloaded, long total) {}
            @Override public void onDownloadComplete() {}
        });
    }

    private void quietCheck() {
        if (updateManager == null) return;
        setQuietProgress(true);
        updateManager.check(false);
        main.postDelayed(() -> setQuietProgress(false), 9000);
    }

    private void onSecretTap() {
        long now = System.currentTimeMillis();
        if (now - lastTapMs > 1400) secretTaps = 0;
        lastTapMs = now;
        secretTaps++;
        if (secretTaps >= 7) {
            secretTaps = 0;
            showStatus("Checking for updates…");
            setQuietProgress(true);
            if (updateManager != null) updateManager.check(true);
        }
    }

    private void setQuietProgress(boolean on) {
        if (quietProgress == null) return;
        if (on) {
            quietProgress.setVisibility(View.VISIBLE);
            quietProgress.animate().alpha(0.9f).setDuration(240).start();
        } else {
            quietProgress.animate().alpha(0f).setDuration(280)
                    .withEndAction(() -> quietProgress.setVisibility(View.INVISIBLE))
                    .start();
        }
    }

    private void showStatus(String msg) {
        if (statusLabel == null) return;
        statusLabel.setText(msg == null ? "" : msg);
        statusLabel.setAlpha(0f);
        statusLabel.animate().alpha(1f).setDuration(260).start();
        main.postDelayed(() -> {
            if (statusLabel == null) return;
            statusLabel.animate().alpha(0f).setDuration(360)
                    .withEndAction(() -> statusLabel.setText(""))
                    .start();
            setQuietProgress(false);
        }, 3200);
    }

    private TextView primaryButton(String text) {
        TextView t = label(text, 15, 0xFF0A0612, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setColors(new int[]{PINK, VIOLET});
        bg.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        bg.setCornerRadius(dp(18));
        t.setBackground(bg);
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    private void press(View v) {
        v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(70)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(140)
                        .setInterpolator(new OvershootInterpolator(1.2f)).start())
                .start();
    }

    private void fadeTransition() {
        try {
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        } catch (Exception ignored) {}
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "4.9.1";
        }
    }

    private TextView label(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (updateManager != null) updateManager.resumeInstall();
        if (pulseRing != null) startPulse();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (pulseRing != null) pulseRing.animate().cancel();
    }
}
