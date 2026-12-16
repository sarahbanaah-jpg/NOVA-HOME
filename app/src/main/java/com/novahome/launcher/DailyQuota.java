package com.novahome.launcher;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.Calendar;
import java.util.Locale;

/**
 * Per-device daily quota for AI assistants (GRIMI / Orbit cloud).
 * Default: 50 requests per calendar day (local device time).
 */
public final class DailyQuota {
    public static final int LIMIT = 50;
    private static final String PREF = "nexora_daily_quota";
    private static final String KEY_DAY = "day_key";
    private static final String KEY_COUNT = "count";

    private DailyQuota() {}

    private static SharedPreferences prefs(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }

    private static String todayKey() {
        Calendar cal = Calendar.getInstance();
        return String.format(Locale.US, "%04d-%02d-%02d",
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH) + 1,
                cal.get(Calendar.DAY_OF_MONTH));
    }

    private static void rollIfNeeded(SharedPreferences p) {
        String today = todayKey();
        String stored = p.getString(KEY_DAY, "");
        if (!today.equals(stored)) {
            p.edit().putString(KEY_DAY, today).putInt(KEY_COUNT, 0).apply();
        }
    }

    public static int used(Context c) {
        SharedPreferences p = prefs(c);
        rollIfNeeded(p);
        return p.getInt(KEY_COUNT, 0);
    }

    public static int remaining(Context c) {
        return Math.max(0, LIMIT - used(c));
    }

    public static boolean canUse(Context c) {
        return remaining(c) > 0;
    }

    /** Consume one request. Returns false if limit already reached. */
    public static boolean consume(Context c) {
        SharedPreferences p = prefs(c);
        rollIfNeeded(p);
        int count = p.getInt(KEY_COUNT, 0);
        if (count >= LIMIT) return false;
        p.edit().putInt(KEY_COUNT, count + 1).apply();
        return true;
    }

    public static String statusLine(Context c) {
        int left = remaining(c);
        return "Today · " + left + " of " + LIMIT + " left on this device";
    }
}
