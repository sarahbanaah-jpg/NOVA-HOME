package com.novahome.launcher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.view.Gravity;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** First-run Orbit instructions + agree (Lexington / Jarvis-style / Accessibility). */
public class OrbitTermsActivity extends Activity {
    private static final String PREF = "orbit_prefs";
    private static final String KEY_TERMS = "orbit_terms_accepted_v1";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF030712);
        getWindow().setNavigationBarColor(0xFF030712);

        if (getSharedPreferences(PREF, MODE_PRIVATE).getBoolean(KEY_TERMS, false)) {
            openOrbit();
            return;
        }

        FrameLayout host = new FrameLayout(this);
        host.setBackgroundColor(0xFF030712);
        setContentView(host);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        host.addView(scroll, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(36), dp(20), dp(28));
        scroll.addView(root);

        TextView brand = label("ORBIT", 26, 0xFF5CE1FF, true);
        brand.setLetterSpacing(0.16f);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand);

        TextView by = label("Created by Lexington", 13, 0xFF9B75FF, true);
        by.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams byp = new LinearLayout.LayoutParams(-1, -2);
        byp.topMargin = dp(6);
        root.addView(by, byp);

        TextView sub = label("Before you continue, please read and agree", 12, 0xFF7A8BA8, false);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp0 = new LinearLayout.LayoutParams(-1, -2);
        sp0.topMargin = dp(8);
        root.addView(sub, sp0);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xFF0C1220);
        cardBg.setCornerRadius(dp(20));
        cardBg.setStroke(dp(1), 0x445CE1FF);
        card.setBackground(cardBg);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = dp(22);
        root.addView(card, cp);

        String[] lines = {
                "Orbit is a phone assistant built by Lexington.",
                "",
                "What Orbit can do (Jarvis-style)",
                "• Open apps (WhatsApp, YouTube, Chrome, and more)",
                "• Voice commands and spoken replies",
                "• Torch / flashlight on or off",
                "• Volume and media play / pause / next",
                "• Brightness up or down",
                "• Set timers and alarms",
                "• Read text from the screen",
                "• Tap, type, scroll using Accessibility",
                "• Go Home, Back, open Recents",
                "• Clipboard, share, and dial",
                "• Floating bubble for quick access",
                "",
                "Accessibility",
                "Some actions need Android Accessibility permission. Orbit only uses it for commands you request. You can turn the service off anytime in system settings.",
                "",
                "Privacy & terms",
                "• You stay in control of every action",
                "• Mic is used only when you start listening",
                "• Do not use Orbit for harm, spam, or illegal activity",
                "• By tapping Agree you accept these instructions"
        };
        for (String line : lines) {
            boolean head = line.startsWith("What Orbit") || line.startsWith("Accessibility") || line.startsWith("Privacy");
            TextView t = label(line.isEmpty() ? " " : line, head ? 14 : 13, head ? 0xFF5CE1FF : 0xFFD5DEEA, head);
            t.setPadding(0, dp(line.isEmpty() ? 4 : 3), 0, dp(2));
            card.addView(t);
        }

        TextView agree = label("I AGREE — CONTINUE", 15, 0xFF031018, true);
        agree.setGravity(Gravity.CENTER);
        agree.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable ag = new GradientDrawable();
        ag.setColors(new int[]{0xFF5CE1FF, 0xFF9B75FF});
        ag.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        ag.setCornerRadius(dp(18));
        agree.setBackground(ag);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
        ap.topMargin = dp(22);
        root.addView(agree, ap);
        agree.setOnClickListener(v -> {
            getSharedPreferences(PREF, MODE_PRIVATE).edit().putBoolean(KEY_TERMS, true).apply();
            openOrbit();
        });

        TextView decline = label("Not now — go back", 13, 0xFF7A8BA8, false);
        decline.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = dp(14);
        root.addView(decline, dlp);
        decline.setOnClickListener(v -> finish());

        root.setAlpha(0f);
        root.setTranslationY(dp(16));
        root.animate().alpha(1f).translationY(0f).setDuration(420).start();
    }

    private void openOrbit() {
        startActivity(new Intent(this, OrbitActivity.class));
        try {
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        } catch (Exception ignored) {}
        finish();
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
}
