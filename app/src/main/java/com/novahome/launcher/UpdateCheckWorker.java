package com.novahome.launcher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Build;

import androidx.core.content.ContextCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.Locale;

/**
 * Checks GitHub Releases while GRIMY MOVIES is not running.
 * The worker only announces an update; UpdateActivity handles notes,
 * in-app download progress, verification and the system installer.
 */
public final class UpdateCheckWorker extends Worker {
    private static final String RELEASES_API =
            "https://api.github.com/repos/sarahbanaah-jpg/NOVA-HOME/releases/latest";
    private static final String CHANNEL_ID = "grimy_updates";

    public UpdateCheckWorker(Context context, WorkerParameters params) {
        super(context, params);
    }

    @Override
    public Result doWork() {
        try {
            Context context = getApplicationContext();
            HttpURLConnection c = (HttpURLConnection) new URL(
                    RELEASES_API + "?cache_bust=" + System.currentTimeMillis()).openConnection();
            c.setConnectTimeout(12000);
            c.setReadTimeout(15000);
            c.setRequestProperty("Accept", "application/vnd.github+json");
            c.setRequestProperty("User-Agent", "GRIMY-MOVIES-UpdateWorker");
            if (c.getResponseCode() != 200) return Result.retry();

            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(c.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
            }

            JSONObject release = new JSONObject(body.toString());
            String tag = release.optString("tag_name", "").replaceFirst("^[vV]", "");
            String current = currentVersion(context);
            if (!isNewer(tag, current)) return Result.success();

            String notes = sanitizeReleaseNotes(release.optString("body", ""), tag);
            String apkUrl = null;
            long size = 0;
            String sha256 = "";
            JSONArray assets = release.optJSONArray("assets");
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject a = assets.getJSONObject(i);
                    String name = a.optString("name", "").toLowerCase(Locale.ROOT);
                    String url = a.optString("browser_download_url", "");
                    if (name.endsWith(".apk")
                            && url.startsWith("https://github.com/sarahbanaah-jpg/NOVA-HOME/releases/download/")) {
                        apkUrl = url;
                        size = a.optLong("size", 0);
                        break;
                    }
                }
            }
            if (apkUrl == null) return Result.success();

            boolean mandatory = notes.toLowerCase(Locale.ROOT).contains("[mandatory]")
                    || notes.toLowerCase(Locale.ROOT).contains("critical security");

            postNotification(context, tag, apkUrl, notes, size, sha256, mandatory);
            return Result.success();
        } catch (Exception e) {
            return Result.retry();
        }
    }

    private static String currentVersion(Context context) {
        try {
            PackageInfo pi = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return pi.versionName == null ? "0" : pi.versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    private static boolean isNewer(String remote, String local) {
        try {
            String[] a = remote.split("\\.");
            String[] b = local.split("\\.");
            int n = Math.max(a.length, b.length);
            for (int i = 0; i < n; i++) {
                int x = i < a.length ? Integer.parseInt(a[i].replaceAll("[^0-9]", "")) : 0;
                int y = i < b.length ? Integer.parseInt(b[i].replaceAll("[^0-9]", "")) : 0;
                if (x != y) return x > y;
            }
        } catch (Exception ignored) {}
        return false;
    }

    private void postNotification(Context context, String version, String apkUrl,
                                  String notes, long size, String sha256, boolean mandatory) {
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "App updates", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("New GRIMY MOVIES versions and release announcements");
            nm.createNotificationChannel(channel);
        }
        Intent open = new Intent(context, UpdateActivity.class);
        open.putExtra(UpdateActivity.EXTRA_VERSION, version);
        open.putExtra(UpdateActivity.EXTRA_APK_URL, apkUrl);
        open.putExtra(UpdateActivity.EXTRA_NOTES, notes);
        open.putExtra(UpdateActivity.EXTRA_SIZE, size);
        open.putExtra(UpdateActivity.EXTRA_SHA256, sha256);
        open.putExtra(UpdateActivity.EXTRA_MANDATORY, mandatory);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pi = PendingIntent.getActivity(
                context, 44, open,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        Notification.Builder b;
        if (Build.VERSION.SDK_INT >= 26) b = new Notification.Builder(context, CHANNEL_ID);
        else b = new Notification.Builder(context);
        b.setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("GRIMY MOVIES " + version + " available")
                .setContentText("A new version is ready. Open GRIMY MOVIES to review what's new, download the verified APK and install.")
                .setContentIntent(pi)
                .setAutoCancel(true);
        nm.notify(811, b.build());
    }

    private static String sanitizeReleaseNotes(String raw, String version) {
        if (raw == null) raw = "";
        String[] lines = raw.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        StringBuilder out = new StringBuilder();
        java.util.LinkedHashSet<String> seen = new java.util.LinkedHashSet<>();
        for (String line : lines) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            String lower = t.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains("full changelog")) continue;
            if (lower.contains("github.com/")) continue;
            if (lower.contains("sarahbanaah")) continue;
            if (lower.contains("nova-home/compare")) continue;
            t = t.replace("**", "").replace("__", "").replace("`", "");
            while (t.startsWith("#")) t = t.substring(1).trim();
            if (t.startsWith("- ") || t.startsWith("* ")) t = "• " + t.substring(2).trim();
            if (t.isEmpty()) continue;
            if (seen.add(t)) {
                if (out.length() > 0) out.append('\n');
                out.append(t);
            }
        }
        String cleaned = out.toString().trim();
        if (cleaned.isEmpty()) {
            return "GRIMY MOVIES " + (version == null ? "" : version).trim()
                    + "\n\nBug fixes and improvements.\nIn-app updates keep installing without opening a browser.";
        }
        if (cleaned.length() > 500) cleaned = cleaned.substring(0, 497) + "...";
        return cleaned;
    }
}
