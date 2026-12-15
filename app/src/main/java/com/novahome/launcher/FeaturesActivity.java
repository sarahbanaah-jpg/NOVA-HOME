package com.novahome.launcher;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.widget.CompoundButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

/** Lists the 4.7 feature pack and accessibility toggles. */
public class FeaturesActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF050508);
        getWindow().setNavigationBarColor(0xFF050508);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(28), dp(18), dp(32));
        root.setBackgroundColor(0xFF050508);
        scroll.addView(root);
        setContentView(scroll);

        TextView back = pill("‹  Home");
        back.setOnClickListener(v -> finish());
        root.addView(back, lp(-2, dp(36), 0, 16));

        TextView title = label("FEATURE PACK", 12, 0xFF9B75FF, true);
        title.setLetterSpacing(0.14f);
        root.addView(title);
        TextView head = label("NEXORA 4.7.0", 26, Color.WHITE, true);
        LinearLayout.LayoutParams hp = lp(-1, -2, 6, 4);
        root.addView(head, hp);
        root.addView(label("Twenty improvements focused on motion, music, and daily flow.", 13, 0xFF9B94B0, false));

        // Toggles
        root.addView(section("PREFERENCES"), lp(-1, -2, 22, 8));
        root.addView(toggleRow("Haptic feedback", NexoraFeaturePack.haptics(this),
                (btn, on) -> NexoraFeaturePack.setHaptics(this, on)));
        root.addView(toggleRow("Reduced motion", NexoraFeaturePack.reducedMotion(this),
                (btn, on) -> NexoraFeaturePack.setReducedMotion(this, on)));

        root.addView(section("WHAT'S IN 4.7"), lp(-1, -2, 22, 8));
        String[] features = NexoraFeaturePack.featureList();
        for (int i = 0; i < features.length; i++) {
            TextView row = label(features[i], 13, 0xFFE8EEF8, false);
            row.setPadding(dp(14), dp(12), dp(14), dp(12));
            GradientDrawable bg = new GradientDrawable();
            bg.setColor(0xFF12101A);
            bg.setCornerRadius(dp(14));
            bg.setStroke(dp(1), 0x33352E48);
            row.setBackground(bg);
            LinearLayout.LayoutParams rlp = lp(-1, -2, 0, 8);
            root.addView(row, rlp);
            if (!NexoraFeaturePack.reducedMotion(this)) {
                row.setAlpha(0f);
                row.setTranslationY(dp(12));
                row.animate().alpha(1f).translationY(0).setStartDelay(30L * i).setDuration(280)
                        .setInterpolator(new DecelerateInterpolator()).start();
            }
        }

        try {
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        } catch (Exception ignored) {}
    }

    private View toggleRow(String title, boolean initial, CompoundButton.OnCheckedChangeListener listener) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF12101A);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), 0x33352E48);
        row.setBackground(bg);
        TextView t = label(title, 14, Color.WHITE, true);
        row.addView(t, new LinearLayout.LayoutParams(0, -2, 1));
        Switch sw = new Switch(this);
        sw.setChecked(initial);
        sw.setOnCheckedChangeListener(listener);
        row.addView(sw);
        LinearLayout.LayoutParams lp = lp(-1, -2, 0, 8);
        row.setLayoutParams(lp);
        return row;
    }

    private TextView section(String s) {
        TextView t = label(s, 11, 0xFFFF5CB8, true);
        t.setLetterSpacing(0.1f);
        return t;
    }

    private TextView pill(String s) {
        TextView t = label(s, 12, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF1A1726);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), 0x445B4A8A);
        t.setBackground(bg);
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

    private LinearLayout.LayoutParams lp(int w, int h, int top, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.topMargin = dp(top);
        p.bottomMargin = dp(bottom);
        return p;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @Override
    public void finish() {
        super.finish();
        try {
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        } catch (Exception ignored) {}
    }
}
