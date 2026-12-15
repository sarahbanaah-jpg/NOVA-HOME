package com.novahome.launcher;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import java.util.Calendar;

/** Shared helpers for NEXORA 4.7 feature pack. */
public final class NexoraFeaturePack {
    private static final String PREFS = "nexora_feature_pack";

    private NexoraFeaturePack() {}

    public static SharedPreferences prefs(Context c) {
        return c.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    public static boolean reducedMotion(Context c) {
        return prefs(c).getBoolean("reduced_motion", false);
    }

    public static void setReducedMotion(Context c, boolean v) {
        prefs(c).edit().putBoolean("reduced_motion", v).apply();
    }

    public static boolean haptics(Context c) {
        return prefs(c).getBoolean("haptics", true);
    }

    public static void setHaptics(Context c, boolean v) {
        prefs(c).edit().putBoolean("haptics", v).apply();
    }

    public static void tick(Context c) {
        if (!haptics(c)) return;
        try {
            Vibrator vib = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
            if (vib == null || !vib.hasVibrator()) return;
            if (Build.VERSION.SDK_INT >= 26)
                vib.vibrate(VibrationEffect.createOneShot(18, VibrationEffect.DEFAULT_AMPLITUDE));
            else vib.vibrate(18);
        } catch (Exception ignored) {}
    }

    public static String greeting() {
        int h = Calendar.getInstance().get(Calendar.HOUR_OF_DAY);
        if (h < 5) return "Good night";
        if (h < 12) return "Good morning";
        if (h < 17) return "Good afternoon";
        if (h < 21) return "Good evening";
        return "Good night";
    }

    public static String dailyTip() {
        String[] tips = {
                "Play a favourite song and set a sleep timer before bed.",
                "Use Orbit to open apps hands-free when your hands are busy.",
                "Capture one gratitude note in NEXORA Life today.",
                "Dim brightness late at night to ease eye strain.",
                "Long-press a track in Music to add it to a playlist.",
                "Check for updates weekly so new features land smoothly.",
                "Keep a short focus session in Life when studying.",
                "Share files offline with GRIMY Share when data is low."
        };
        int day = Calendar.getInstance().get(Calendar.DAY_OF_YEAR);
        return tips[day % tips.length];
    }

    public static void staggerIn(View parent, boolean reduced) {
        if (parent == null) return;
        int n = parent instanceof android.view.ViewGroup
                ? ((android.view.ViewGroup) parent).getChildCount() : 0;
        if (!(parent instanceof android.view.ViewGroup)) return;
        android.view.ViewGroup g = (android.view.ViewGroup) parent;
        for (int i = 0; i < g.getChildCount(); i++) {
            View child = g.getChildAt(i);
            if (reduced) {
                child.setAlpha(1f);
                child.setTranslationY(0f);
                continue;
            }
            child.setAlpha(0f);
            child.setTranslationY(dp(parent, 14));
            child.animate().alpha(1f).translationY(0f)
                    .setStartDelay(40L * i)
                    .setDuration(320L)
                    .setInterpolator(new DecelerateInterpolator(1.35f))
                    .start();
        }
    }

    public static void press(View v) {
        if (v == null) return;
        v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(70)
                .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(140)
                        .setInterpolator(new OvershootInterpolator(1.2f)).start())
                .start();
    }

    private static int dp(View v, int value) {
        return Math.round(value * v.getResources().getDisplayMetrics().density);
    }

    public static String[] featureList() {
        return new String[]{
                "1. Multi-phase smooth app open animation",
                "2. Staggered home button entrance",
                "3. Time-based greeting (morning / evening)",
                "4. Live battery percentage on home",
                "5. Daily tip card",
                "6. Haptic feedback on primary actions",
                "7. Reduced-motion accessibility toggle",
                "8. Music sleep timer (15–60 min)",
                "9. Music recently played",
                "10. Music favourites filter chip",
                "11. Custom dark playlist sheet",
                "12. Compact visualizer + gradient play control",
                "13. Activity fade transitions",
                "14. Press micro-interactions",
                "15. Accent-aware personalization",
                "16. Guest access without forced login",
                "17. In-app update engine",
                "18. Orbit voice + device controls",
                "19. NEXORA Life collections",
                "20. Feature pack changelog in About"
        };
    }
}
