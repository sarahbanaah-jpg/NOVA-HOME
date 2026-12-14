package com.novahome.launcher;

import android.content.Context;
import android.graphics.Color;

public final class NexoraTheme {
    private static final String PREFS = "nexora_personalization";
    private static final String KEY_ACCENT = "accent_color";
    private static final String KEY_COMPACT = "compact_layout";
    private static final String KEY_AI = "shortcut_ai";
    private static final String KEY_ORBIT = "shortcut_orbit";
    private static final String KEY_UPDATES = "shortcut_updates";
    private static final String KEY_SHARE = "shortcut_share";
    private static final String KEY_SUITE = "shortcut_suite";
    public static final int DEFAULT_ACCENT = 0xFF9B78FF;

    private NexoraTheme() {}

    public static int getAccent(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getInt(KEY_ACCENT, DEFAULT_ACCENT);
    }

    public static void setAccent(Context context, int color) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putInt(KEY_ACCENT, color).apply();
    }

    public static boolean isCompact(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_COMPACT, false);
    }

    public static void setCompact(Context context, boolean compact) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_COMPACT, compact).apply();
    }

    public static boolean isShortcutEnabled(Context context, String key) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getBoolean(key, true);
    }

    public static void setShortcutEnabled(Context context, String key, boolean enabled) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(key, enabled).apply();
    }

    public static String keyAi() { return KEY_AI; }
    public static String keyOrbit() { return KEY_ORBIT; }
    public static String keyUpdates() { return KEY_UPDATES; }
    public static String keyShare() { return KEY_SHARE; }
    public static String keySuite() { return KEY_SUITE; }

    public static void reset(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }

    public static int readableTextOn(int background) {
        double luminance = (0.2126 * Color.red(background)
                + 0.7152 * Color.green(background)
                + 0.0722 * Color.blue(background)) / 255.0;
        return luminance > 0.62 ? Color.BLACK : Color.WHITE;
    }
}
