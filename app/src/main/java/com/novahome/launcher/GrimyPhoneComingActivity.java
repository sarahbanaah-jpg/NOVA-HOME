package com.novahome.launcher;

import android.animation.AnimatorSet;
import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.LinearInterpolator;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * Professional animated teaser for Grimy Phone — gaming & camera device
 * being created with Samsung engineers in Nairobi.
 */
public class GrimyPhoneComingActivity extends Activity {

    private ValueAnimator pulseAnim;
    private ValueAnimator shimmerAnim;
    private ObjectAnimator floatAnim;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF05070F);
        getWindow().setNavigationBarColor(0xFF05070F);

        FrameLayout root = new FrameLayout(this);
        root.setBackground(animatedBg());

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);

        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setGravity(Gravity.CENTER_HORIZONTAL);
        content.setPadding(dp(24), dp(48), dp(24), dp(40));

        // Back
        TextView back = pill("←  BACK", false);
        LinearLayout.LayoutParams backLp = new LinearLayout.LayoutParams(-2, -2);
        backLp.gravity = Gravity.START;
        backLp.bottomMargin = dp(28);
        content.addView(back, backLp);
        back.setOnClickListener(v -> finish());

        // Badge
        TextView badge = pill("WHAT'S COMING", true);
        badge.setAlpha(0f);
        content.addView(badge, centerLp(dp(8)));

        // Hero title with gradient text
        TextView title = new TextView(this);
        title.setText("GRIMY PHONE");
        title.setTextSize(36);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        title.setLetterSpacing(0.12f);
        title.setAlpha(0f);
        title.setScaleX(0.92f);
        title.setScaleY(0.92f);
        content.addView(title, centerLp(dp(16)));

        // Animated COMING SOON ribbon
        TextView soon = new TextView(this);
        soon.setText("COMING SOON");
        soon.setTextSize(15);
        soon.setTypeface(null, Typeface.BOLD);
        soon.setGravity(Gravity.CENTER);
        soon.setLetterSpacing(0.35f);
        soon.setTextColor(0xFFE8C56A);
        soon.setPadding(dp(22), dp(10), dp(22), dp(10));
        GradientDrawable ribbon = new GradientDrawable();
        ribbon.setColor(0x33E8C56A);
        ribbon.setCornerRadius(dp(24));
        ribbon.setStroke(dp(1), 0x99E8C56A);
        soon.setBackground(ribbon);
        soon.setAlpha(0f);
        content.addView(soon, centerLp(dp(20)));

        // Glass card
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(22), dp(24), dp(22), dp(24));
        GradientDrawable glass = new GradientDrawable();
        glass.setColor(0xCC0E1424);
        glass.setCornerRadius(dp(24));
        glass.setStroke(dp(1), 0x55A8C0FF);
        card.setBackground(glass);
        card.setAlpha(0f);
        card.setTranslationY(dp(28));

        TextView headline = label(
                "A whole new gaming & camera phone",
                18, 0xFFF2F6FF, true);
        headline.setGravity(Gravity.CENTER);
        card.addView(headline);

        TextView body = label(
                "Grimy Phone is being created by Samsung engineers in Nairobi — built for serious gaming performance and pro-level camera imaging.\n\n"
                        + "Expect flagship-class processing, immersive display, and a camera stack tuned for creators who shoot under real African light.",
                14, 0xFFB8C4D8, false);
        body.setGravity(Gravity.CENTER);
        body.setLineSpacing(dp(4), 1.15f);
        LinearLayout.LayoutParams bodyLp = new LinearLayout.LayoutParams(-1, -2);
        bodyLp.topMargin = dp(14);
        card.addView(body, bodyLp);

        // Feature chips
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER);
        chips.setPadding(0, dp(18), 0, 0);
        chips.addView(featureChip("🎮  Gaming"));
        chips.addView(spacer(dp(8)));
        chips.addView(featureChip("📷  Camera"));
        chips.addView(spacer(dp(8)));
        chips.addView(featureChip("📍  Nairobi"));
        card.addView(chips);

        TextView location = label("Samsung engineers · Nairobi, Kenya", 12, 0xFF7A8BA8, false);
        location.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams locLp = new LinearLayout.LayoutParams(-1, -2);
        locLp.topMargin = dp(16);
        card.addView(location, locLp);

        content.addView(card, centerLp(dp(8)));

        TextView footer = label("Stay tuned inside NEXORA · GRIMY", 12, 0xFF5A6A80, false);
        footer.setGravity(Gravity.CENTER);
        footer.setAlpha(0f);
        LinearLayout.LayoutParams footLp = new LinearLayout.LayoutParams(-1, -2);
        footLp.topMargin = dp(28);
        content.addView(footer, footLp);

        scroll.addView(content);
        root.addView(scroll, new FrameLayout.LayoutParams(-1, -1));
        setContentView(root);

        // Apply gold gradient shader after layout
        title.post(() -> {
            float w = title.getWidth();
            if (w <= 0) w = dp(280);
            Shader shader = new LinearGradient(0, 0, w, 0,
                    new int[]{0xFFFFE7A0, 0xFFE8C56A, 0xFFFFF4D0, 0xFFC9A24A},
                    new float[]{0f, 0.35f, 0.7f, 1f},
                    Shader.TileMode.CLAMP);
            title.getPaint().setShader(shader);
            title.invalidate();
        });

        // Entrance animations
        badge.animate().alpha(1f).setDuration(500).setStartDelay(80).start();
        title.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(700).setStartDelay(180)
                .setInterpolator(new AccelerateDecelerateInterpolator()).start();
        soon.animate().alpha(1f).setDuration(500).setStartDelay(420).start();
        card.animate().alpha(1f).translationY(0).setDuration(650).setStartDelay(520)
                .setInterpolator(new AccelerateDecelerateInterpolator()).start();
        footer.animate().alpha(1f).setDuration(500).setStartDelay(800).start();

        // Continuous pulse on COMING SOON
        pulseAnim = ValueAnimator.ofFloat(1f, 1.06f, 1f);
        pulseAnim.setDuration(1800);
        pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
        pulseAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        pulseAnim.addUpdateListener(a -> {
            float s = (float) a.getAnimatedValue();
            soon.setScaleX(s);
            soon.setScaleY(s);
        });
        pulseAnim.setStartDelay(900);
        pulseAnim.start();

        // Soft float on card
        floatAnim = ObjectAnimator.ofFloat(card, "translationY", 0, -dp(6), 0);
        floatAnim.setDuration(3200);
        floatAnim.setRepeatCount(ValueAnimator.INFINITE);
        floatAnim.setInterpolator(new AccelerateDecelerateInterpolator());
        floatAnim.setStartDelay(1100);
        floatAnim.start();

        // Subtle title opacity shimmer
        shimmerAnim = ValueAnimator.ofFloat(0.88f, 1f, 0.88f);
        shimmerAnim.setDuration(2400);
        shimmerAnim.setRepeatCount(ValueAnimator.INFINITE);
        shimmerAnim.setInterpolator(new LinearInterpolator());
        shimmerAnim.addUpdateListener(a -> title.setAlpha((float) a.getAnimatedValue()));
        shimmerAnim.setStartDelay(1000);
        shimmerAnim.start();
    }

    private GradientDrawable animatedBg() {
        GradientDrawable g = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF05070F, 0xFF0C1228, 0xFF15102A, 0xFF0A0E1A});
        return g;
    }

    private TextView featureChip(String s) {
        TextView t = label(s, 12, 0xFFE8EEF8, true);
        t.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0x331A2540);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), 0x445CE1FF);
        t.setBackground(bg);
        return t;
    }

    private View spacer(int w) {
        View v = new View(this);
        v.setLayoutParams(new LinearLayout.LayoutParams(w, 1));
        return v;
    }

    private TextView pill(String s, boolean accent) {
        TextView t = label(s, 12, accent ? 0xFF031018 : Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(10), dp(16), dp(10));
        GradientDrawable bg = new GradientDrawable();
        if (accent) {
            bg.setColors(new int[]{0xFFE8C56A, 0xFFC9A24A});
            bg.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        } else {
            bg.setColor(0xCC12141F);
            bg.setStroke(dp(1), 0x66E8C56A);
        }
        bg.setCornerRadius(dp(16));
        t.setBackground(bg);
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    private TextView label(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private LinearLayout.LayoutParams centerLp(int bottom) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
        lp.gravity = Gravity.CENTER_HORIZONTAL;
        lp.bottomMargin = bottom;
        return lp;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    protected void onDestroy() {
        if (pulseAnim != null) pulseAnim.cancel();
        if (shimmerAnim != null) shimmerAnim.cancel();
        if (floatAnim != null) floatAnim.cancel();
        super.onDestroy();
    }
}
