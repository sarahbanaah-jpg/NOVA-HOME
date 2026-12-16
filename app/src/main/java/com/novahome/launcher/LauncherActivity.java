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
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

/**
 * NEXORA 4.9 — minimal home.
 * Other product features are discontinued for users.
 * Remaining: Grimy AI + Orbit assistants.
 * Updates stay hidden: quiet auto-check opens UpdateActivity when a new release exists.
 */
public class LauncherActivity extends Activity {
    private static final int BG = 0xFF07060C;
    private static final int MUTED = 0xFF9B94B0;
    private static final int PINK = 0xFFFF5CB8;
    private static final int VIOLET = 0xFF9B75FF;

    private UpdateManager updateManager;
    private LinearLayout homePanel;
    private TextView statusLabel;
    private ProgressBar quietProgress;
    private int secretTaps;
    private long lastTapMs;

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

        TextView name = label("NEXORA", 28, Color.WHITE, true);
        name.setGravity(Gravity.CENTER);
        name.setLetterSpacing(0.22f);
        center.addView(name);

        TextView tag = label("A quieter chapter", 12, 0xFFC8B8F4, true);
        tag.setGravity(Gravity.CENTER);
        tag.setLetterSpacing(0.12f);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = dp(10);
        center.addView(tag, tp);

        emblem.setScaleX(0.55f);
        emblem.setScaleY(0.55f);
        emblem.setAlpha(0f);
        name.setAlpha(0f);
        name.setTranslationY(dp(14));
        tag.setAlpha(0f);

        emblem.animate().alpha(1f).scaleX(1.05f).scaleY(1.05f).setDuration(720)
                .setInterpolator(new DecelerateInterpolator(1.2f))
                .withEndAction(() -> emblem.animate().scaleX(1f).scaleY(1f).setDuration(360)
                        .setInterpolator(new OvershootInterpolator(1.12f)).start())
                .start();
        name.animate().alpha(1f).translationY(0f).setStartDelay(380).setDuration(560)
                .setInterpolator(new DecelerateInterpolator(1.35f)).start();
        tag.animate().alpha(1f).setStartDelay(620).setDuration(480)
                .setInterpolator(new DecelerateInterpolator()).start();

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            buildHome();
            if (homePanel != null) {
                homePanel.setAlpha(0f);
                homePanel.setTranslationY(dp(18));
                homePanel.animate().alpha(1f).translationY(0f).setDuration(420)
                        .setInterpolator(new DecelerateInterpolator(1.3f)).start();
            }
            wireHiddenUpdater();
            new Handler(Looper.getMainLooper()).postDelayed(this::quietCheck, 1600);
        }, 1600);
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

        // Emblem (secret: 7 taps = manual update check)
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
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(dp(84), dp(84));
        ep.bottomMargin = dp(18);
        homePanel.addView(emblem, ep);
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

        // Discontinued notice card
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

        TextView noticeTitle = label("Features discontinued", 15, PINK, true);
        notice.addView(noticeTitle);
        TextView noticeBody = label(
                "Music, Life, Movies, Share, Suite, What's Coming, and the rest of the old home tools are no longer available in this version.\n\n" +
                        "Only Grimy AI and Orbit remain. Updates still install inside the app when a new release is published.",
                13, MUTED, false);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.topMargin = dp(10);
        notice.addView(noticeBody, bp);

        // Assistants only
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
            startActivity(new Intent(this, OrbitActivity.class));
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

        // Stagger children in
        for (int i = 0; i < homePanel.getChildCount(); i++) {
            View child = homePanel.getChildAt(i);
            child.setAlpha(0f);
            child.setTranslationY(dp(12));
            child.animate().alpha(1f).translationY(0f)
                    .setStartDelay(40L * i)
                    .setDuration(320L)
                    .setInterpolator(new DecelerateInterpolator(1.3f))
                    .start();
        }
    }

    private void wireHiddenUpdater() {
        try { UpdateWorkScheduler.schedule(getApplicationContext()); } catch (Exception ignored) {}
        updateManager = new UpdateManager(this, new UpdateManager.Listener() {
            @Override public void onMessage(String message) {
                // Stay quiet for auto-checks; only surface clear outcomes briefly
                if (message == null) return;
                String m = message.toLowerCase();
                if (m.contains("latest") || m.contains("could not") || m.contains("already"))
                    showStatus(message);
            }
            @Override public void onUpdateAvailable(String version, String notes, Runnable download) {
                // UpdateManager already opens UpdateActivity; keep UI calm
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
        new Handler(Looper.getMainLooper()).postDelayed(() -> setQuietProgress(false), 9000);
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
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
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
            return "4.9.0";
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
    }
}
