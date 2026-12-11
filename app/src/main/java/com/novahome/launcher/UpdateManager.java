package com.novahome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;

import androidx.core.content.ContextCompat;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * Checks GitHub Releases for a newer GRIMY MOVIES build, then opens the
 * full-screen UpdateActivity for notes, download progress and install.
 */
public final class UpdateManager {
    public interface Listener {
        void onMessage(String message);
        void onUpdateAvailable(String version, String notes, Runnable download);
        void onDownloadProgress(int percent, long downloaded, long total);
        void onDownloadComplete();
    }

    private static final String PREF = "nova_update";
    private static final String RELEASES_API =
            "https://api.github.com/repos/sarahbanaah-jpg/NOVA-HOME/releases/latest";

    private final Activity activity;
    private final Listener listener;
    private final Handler main = new Handler(Looper.getMainLooper());
    private boolean checking;

    public UpdateManager(Activity activity, Listener listener) {
        this.activity = activity;
        this.listener = listener;
    }

    public void check(boolean userInitiated) {
        if (checking) {
            if (userInitiated) listener.onMessage("Already checking for updates…");
            return;
        }
        checking = true;
        if (userInitiated) listener.onMessage("Checking for updates…");
        new Thread(() -> {
            try {
                HttpURLConnection c = (HttpURLConnection) new URL(RELEASES_API).openConnection();
                c.setConnectTimeout(12000);
                c.setReadTimeout(15000);
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("User-Agent", "GRIMY-MOVIES-Updater");
                int code = c.getResponseCode();
                if (code != 200) throw new IOException("Release service returned HTTP " + code);
                InputStream in = c.getInputStream();
                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] buf = new byte[4096];
                int n;
                while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
                in.close();
                JSONObject release = new JSONObject(out.toString("UTF-8"));
                String tag = release.optString("tag_name", "").replaceFirst("^[vV]", "");
                String notes = sanitizeReleaseNotes(release.optString("body", ""), tag);
                activity.getSharedPreferences(PREF, 0).edit().putString("release_notes", notes).apply();

                JSONArray assets = release.optJSONArray("assets");
                String apkUrl = null;
                long apkSize = 0;
                String apkSha = "";
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject a = assets.getJSONObject(i);
                        String name = a.optString("name", "").toLowerCase(Locale.ROOT);
                        if (name.endsWith(".apk")) {
                            apkUrl = a.optString("browser_download_url", "");
                            apkSize = a.optLong("size", 0);
                            break;
                        }
                    }
                }
                if (apkUrl == null || apkUrl.isEmpty())
                    throw new IOException("The latest release does not contain an APK asset.");
                if (!apkUrl.startsWith("https://github.com/sarahbanaah-jpg/NOVA-HOME/releases/download/"))
                    throw new IOException("The release APK URL is not a trusted GRIMY MOVIES release.");

                String current = currentVersion();
                final String v = tag;
                final String body = notes;
                final String url = apkUrl;
                final long size = apkSize;
                final String sha = apkSha;
                final boolean mandatory = body.toLowerCase(Locale.ROOT).contains("[mandatory]")
                        || body.toLowerCase(Locale.ROOT).contains("critical security");

                main.post(() -> {
                    checking = false;
                    if (isNewer(v, current)) {
                        showUpdateNotification(v, url, body, size, sha, mandatory);
                        openUpdateScreen(v, url, body, size, sha, mandatory);
                    } else if (userInitiated) {
                        listener.onMessage("You're on the latest version (" + current + ").");
                    }
                });
            } catch (Exception e) {
                main.post(() -> {
                    checking = false;
                    if (userInitiated) listener.onMessage("Could not check for updates. Try again later.");
                });
            }
        }, "grimy-update-check").start();
    }

    public void openUpdateScreen(String version, String apkUrl, String notes,
                                 long apkSize, String apkSha, boolean mandatory) {
        Intent intent = new Intent(activity, UpdateActivity.class);
        intent.putExtra(UpdateActivity.EXTRA_VERSION, version);
        intent.putExtra(UpdateActivity.EXTRA_APK_URL, apkUrl);
        intent.putExtra(UpdateActivity.EXTRA_NOTES, notes);
        intent.putExtra(UpdateActivity.EXTRA_SIZE, apkSize);
        intent.putExtra(UpdateActivity.EXTRA_SHA256, apkSha);
        intent.putExtra(UpdateActivity.EXTRA_MANDATORY, mandatory);
        activity.startActivity(intent);
    }

    private void showUpdateNotification(String version, String apkUrl, String notes,
                                        long apkSize, String apkSha, boolean mandatory) {
        try {
            NotificationManager nm = (NotificationManager) activity.getSystemService(Activity.NOTIFICATION_SERVICE);
            if (nm == null) return;
            String channelId = "grimy_updates";
            if (Build.VERSION.SDK_INT >= 26) {
                NotificationChannel channel = new NotificationChannel(
                        channelId, "App updates", NotificationManager.IMPORTANCE_DEFAULT);
                channel.setDescription("New GRIMY MOVIES versions");
                nm.createNotificationChannel(channel);
            }
            Intent open = new Intent(activity, UpdateActivity.class);
            open.putExtra(UpdateActivity.EXTRA_VERSION, version);
            open.putExtra(UpdateActivity.EXTRA_APK_URL, apkUrl);
            open.putExtra(UpdateActivity.EXTRA_NOTES, notes);
            open.putExtra(UpdateActivity.EXTRA_SIZE, apkSize);
            open.putExtra(UpdateActivity.EXTRA_SHA256, apkSha);
            open.putExtra(UpdateActivity.EXTRA_MANDATORY, mandatory);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pi = PendingIntent.getActivity(
                    activity, 44, open,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
            android.app.Notification.Builder b;
            if (Build.VERSION.SDK_INT >= 26) b = new android.app.Notification.Builder(activity, channelId);
            else b = new android.app.Notification.Builder(activity);
            b.setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("GRIMY MOVIES " + version + " available")
                    .setContentText("A new version is ready. Open GRIMY MOVIES to review what's new and install.")
                    .setContentIntent(pi)
                    .setAutoCancel(true);
            nm.notify(811, b.build());
        } catch (Exception ignored) {}
    }

    public void resumeInstall() {
        // UpdateActivity handles install resume when opened from notification.
    }

    public void showWhatsNewIfNeeded() {
        try {
            String current = currentVersion();
            android.content.SharedPreferences p = activity.getSharedPreferences(PREF, 0);
            String shown = p.getString("whats_new_shown", "");
            if (current.equals(shown)) return;
            p.edit().putString("whats_new_shown", current).apply();
            new AlertDialog.Builder(activity).setTitle("What's New · " + current)
                    .setMessage("Welcome to GRIMY MOVIES " + current + ".\n\n"
                            + sanitizeReleaseNotes(p.getString("release_notes", ""), current))
                    .setPositiveButton("OK", null).show();
        } catch (Exception ignored) {}
    }

    private String currentVersion() {
        try {
            PackageInfo pi = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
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

    /** Turn GitHub release markdown into short user-facing notes (no repo links). */
    static String sanitizeReleaseNotes(String raw, String version) {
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
