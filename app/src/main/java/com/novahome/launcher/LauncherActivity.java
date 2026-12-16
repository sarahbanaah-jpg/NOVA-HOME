package com.novahome.launcher;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateInterpolator;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

/**
 * NEXORA 4.8 — discontinued shell.
 * Shows a smooth farewell animation. All product features are retired.
 * The only remaining capability is a hidden in-app update path so a
 * future release can still be installed from inside this build.
 */
public class LauncherActivity extends Activity {
    private static final int BG = 0xFF07060C;
    private static final int MUTED = 0xFF9B94B0;
    private static final int PINK = 0xFFFF5CB8;
    private static final int VIOLET = 0xFF9B75FF;

    private UpdateManager updateManager;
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
        showDiscontinuedExperience();
    }

    private void showDiscontinuedExperience() {
        final FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(BG);
        setContentView(root);

        // Soft radial gradient card in the center
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setGravity(Gravity.CENTER_HORIZONTAL);
        card.setPadding(dp(28), dp(36), dp(28), dp(32));
        GradientDrawable cardBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF14101C, 0xFF0C0A12});
        cardBg.setCornerRadius(dp(28));
        cardBg.setStroke(dp(1), 0x334E3D70);
        card.setBackground(cardBg);
        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        cardLp.leftMargin = dp(24);
        cardLp.rightMargin = dp(24);
        root.addView(card, cardLp);

        // Emblem
        FrameLayout emblem = new FrameLayout(this);
        GradientDrawable emblemBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFB99AFF, 0xFF7750D8, 0xFF33205F});
        emblemBg.setShape(GradientDrawable.OVAL);
        emblemBg.setStroke(dp(2), 0x66FFFFFF);
        emblem.setBackground(emblemBg);
        emblem.setElevation(dp(12));
        TextView mark = label("N", 42, Color.WHITE, true);
        mark.setGravity(Gravity.CENTER);
        emblem.addView(mark, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams emblemLp = new LinearLayout.LayoutParams(dp(96), dp(96));
        emblemLp.bottomMargin = dp(22);
        card.addView(emblem, emblemLp);

        // Secret: 7 quick taps on the emblem opens hidden update check
        emblem.setOnClickListener(v -> onSecretTap());

        TextView brand = label("NEXORA", 26, Color.WHITE, true);
        brand.setLetterSpacing(0.22f);
        brand.setGravity(Gravity.CENTER);
        card.addView(brand);

        TextView badge = label("DISCONTINUED", 11, PINK, true);
        badge.setLetterSpacing(0.18f);
        badge.setGravity(Gravity.CENTER);
        badge.setPadding(dp(14), dp(6), dp(14), dp(6));
        GradientDrawable badgeBg = new GradientDrawable();
        badgeBg.setColor(0x33FF5CB8);
        badgeBg.setCornerRadius(dp(20));
        badgeBg.setStroke(dp(1), 0x66FF5CB8);
        badge.setBackground(badgeBg);
        LinearLayout.LayoutParams badgeLp = new LinearLayout.LayoutParams(-2, -2);
        badgeLp.topMargin = dp(14);
        badgeLp.gravity = Gravity.CENTER_HORIZONTAL;
        card.addView(badge, badgeLp);

        TextView message = label(
                "This version of NEXORA is no longer active.\n\n" +
                "Thank you for being part of the journey.\n" +
                "When a new chapter is ready, it will appear here.",
                14, MUTED, false);
        message.setGravity(Gravity.CENTER);
        message.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams msgLp = new LinearLayout.LayoutParams(-1, -2);
        msgLp.topMargin = dp(22);
        card.addView(message, msgLp);

        quietProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        quietProgress.setIndeterminate(true);
        quietProgress.setAlpha(0f);
        quietProgress.setVisibility(View.INVISIBLE);
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(dp(120), dp(3));
        progLp.topMargin = dp(28);
        progLp.gravity = Gravity.CENTER_HORIZONTAL;
        card.addView(quietProgress, progLp);

        statusLabel = label("", 12, VIOLET, false);
        statusLabel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams stLp = new LinearLayout.LayoutParams(-1, -2);
        stLp.topMargin = dp(12);
        card.addView(statusLabel, stLp);

        TextView version = label("v" + versionName(), 11, 0xFF6E6782, false);
        version.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams verLp = new LinearLayout.LayoutParams(-1, -2);
        verLp.topMargin = dp(20);
        card.addView(version, verLp);

        // Entrance animation
        card.setAlpha(0f);
        card.setScaleX(0.92f);
        card.setScaleY(0.92f);
        card.setTranslationY(dp(24));
        emblem.setAlpha(0f);
        emblem.setScaleX(0.6f);
        emblem.setScaleY(0.6f);
        brand.setAlpha(0f);
        badge.setAlpha(0f);
        message.setAlpha(0f);
        version.setAlpha(0f);

        card.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setDuration(720)
                .setInterpolator(new DecelerateInterpolator(1.4f))
                .start();

        emblem.animate().alpha(1f).scaleX(1.05f).scaleY(1.05f).setDuration(600)
                .setStartDelay(180)
                .setInterpolator(new DecelerateInterpolator(1.2f))
                .withEndAction(() -> emblem.animate().scaleX(1f).scaleY(1f).setDuration(360)
                        .setInterpolator(new OvershootInterpolator(1.1f)).start())
                .start();

        brand.animate().alpha(1f).setStartDelay(420).setDuration(480)
                .setInterpolator(new DecelerateInterpolator()).start();
        badge.animate().alpha(1f).setStartDelay(560).setDuration(420)
                .setInterpolator(new DecelerateInterpolator()).start();
        message.animate().alpha(1f).setStartDelay(700).setDuration(520)
                .setInterpolator(new DecelerateInterpolator()).start();
        version.animate().alpha(1f).setStartDelay(900).setDuration(400)
                .setInterpolator(new DecelerateInterpolator()).start();

        // Wire hidden updater + quiet auto-check
        updateManager = new UpdateManager(this, new UpdateManager.Listener() {
            @Override public void onMessage(String message) {
                showStatus(message);
            }
            @Override public void onUpdateAvailable(String version, String notes, Runnable download) {}
            @Override public void onDownloadProgress(int percent, long downloaded, long total) {}
            @Override public void onDownloadComplete() {}
        });

        // Quiet background check a few seconds after the farewell settles
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            quietCheck();
        }, 3200);
    }

    /** Seven rapid taps on the logo open the hidden update path. */
    private void onSecretTap() {
        long now = System.currentTimeMillis();
        if (now - lastTapMs > 1400) secretTaps = 0;
        lastTapMs = now;
        secretTaps++;
        if (secretTaps >= 7) {
            secretTaps = 0;
            showStatus("Checking for a new chapter…");
            setQuietProgress(true);
            if (updateManager != null) updateManager.check(true);
        }
    }

    private void quietCheck() {
        if (updateManager == null) return;
        setQuietProgress(true);
        updateManager.check(false);
        // Hide spinner after a short window if nothing happens
        new Handler(Looper.getMainLooper()).postDelayed(() -> setQuietProgress(false), 8000);
    }

    private void setQuietProgress(boolean on) {
        if (quietProgress == null) return;
        if (on) {
            quietProgress.setVisibility(View.VISIBLE);
            quietProgress.animate().alpha(0.85f).setDuration(280).start();
        } else {
            quietProgress.animate().alpha(0f).setDuration(320)
                    .withEndAction(() -> quietProgress.setVisibility(View.INVISIBLE))
                    .start();
        }
    }

    private void showStatus(String msg) {
        if (statusLabel == null) return;
        statusLabel.setText(msg == null ? "" : msg);
        statusLabel.setAlpha(0f);
        statusLabel.animate().alpha(1f).setDuration(280).start();
        if (msg != null && (msg.toLowerCase().contains("latest") || msg.toLowerCase().contains("could not"))) {
            setQuietProgress(false);
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                if (statusLabel != null) {
                    statusLabel.animate().alpha(0f).setDuration(400)
                            .setInterpolator(new AccelerateInterpolator())
                            .withEndAction(() -> statusLabel.setText(""))
                            .start();
                }
            }, 2800);
        }
    }

    private String versionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "4.8.0";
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
