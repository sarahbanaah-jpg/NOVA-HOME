package com.novahome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Build;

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
 * full-screen UpdateActivity so download + install happen entirely inside the app
 * (same flow as MediaHub Pro — no browser, no system DownloadManager UI).
 */
public class UpdateManager {
    public interface Listener {
        void onMessage(String message);
        /** Kept for compatibility; preferred path is UpdateActivity. */
        void onUpdateAvailable(String version, String notes, Runnable download);
        void onDownloadProgress(int percent, long downloaded, long total);
        void onDownloadComplete();
    }

    private final Activity activity;
    private final Listener listener;
    private static final String API =
            "https://api.github.com/repos/sarahbanaah-jpg/NOVA-HOME/releases/latest";
    private static final String PREF = "nova_update";

    public UpdateManager(Activity a, Listener l) {
        activity = a;
        listener = l;
    }

    public void check(boolean manual) {
        new Thread(() -> {
            HttpURLConnection c = null;
            try {
                c = (HttpURLConnection) new URL(API + "?cache_bust=" + System.currentTimeMillis()).openConnection();
                c.setRequestProperty("Accept", "application/vnd.github+json");
                c.setRequestProperty("User-Agent", "GRIMY-MOVIES-Android");
                c.setRequestProperty("Cache-Control", "no-cache, no-store");
                c.setConnectTimeout(12000);
                c.setReadTimeout(12000);
                int code = c.getResponseCode();
                if (code != 200) throw new IOException("Release service returned HTTP " + code);

                ByteArrayOutputStream out = new ByteArrayOutputStream();
                byte[] b = new byte[8192];
                int n;
                try (InputStream in = c.getInputStream()) {
                    while ((n = in.read(b)) != -1) out.write(b, 0, n);
                }
                JSONObject release = new JSONObject(out.toString("UTF-8"));
                String tag = release.optString("tag_name", "").replaceFirst("^[vV]", "");
                String notes = release.optString("body", "No release notes were provided.");
                activity.getSharedPreferences(PREF, 0).edit().putString("release_notes", notes).apply();

                JSONArray assets = release.optJSONArray("assets");
                JSONObject apk = null;
                if (assets != null) {
                    for (int i = 0; i < assets.length(); i++) {
                        JSONObject x = assets.getJSONObject(i);
                        if (x.optString("name", "").toLowerCase(Locale.ROOT).endsWith(".apk")) {
                            apk = x;
                            break;
                        }
                    }
                }
                if (apk == null) throw new IOException("The latest release does not contain an APK asset.");

                String url = apk.optString("browser_download_url", "");
                String digest = apk.optString("digest", "");
                long size = apk.optLong("size", 0L);

                if (!url.startsWith("https://github.com/sarahbanaah-jpg/NOVA-HOME/releases/download/"))
                    throw new IOException("The release APK URL is not a trusted GRIMY MOVIES release.");

                String sha256 = "";
                if (digest.matches("(?i)^sha256:[0-9a-f]{64}$")) {
                    sha256 = digest.substring(7);
                }

                int remote = versionCode(tag);
                int local = localVersionCode();
                if (remote <= local) {
                    if (manual) post(() -> listener.onMessage(
                            "GRIMY MOVIES is up to date (version " + localVersionName() + ")."));
                    return;
                }

                final String v = tag;
                final String body = notes;
                final String apkUrl = url;
                final String apkSha = sha256;
                final long apkSize = size;
                final boolean mandatory = body.toLowerCase(Locale.ROOT).contains("[mandatory]")
                        || body.toLowerCase(Locale.ROOT).contains("critical security");

                post(() -> {
                    showUpdateNotification(v, apkUrl, body, apkSize, apkSha, mandatory);
                    openUpdateScreen(v, apkUrl, body, apkSize, apkSha, mandatory);
                    // Keep legacy callback for any old UI wiring
                    listener.onUpdateAvailable(v, body, () -> openUpdateScreen(v, apkUrl, body, apkSize, apkSha, mandatory));
                });
            } catch (Exception e) {
                if (manual) post(() -> listener.onMessage("Could not check for updates: " + e.getMessage()));
            } finally {
                if (c != null) c.disconnect();
            }
        }).start();
    }

    public void openUpdateScreen(String version, String apkUrl, String notes,
                                 long sizeBytes, String sha256, boolean mandatory) {
        Intent intent = new Intent(activity, UpdateActivity.class);
        intent.putExtra(UpdateActivity.EXTRA_VERSION, version);
        intent.putExtra(UpdateActivity.EXTRA_APK_URL, apkUrl);
        intent.putExtra(UpdateActivity.EXTRA_NOTES, notes);
        intent.putExtra(UpdateActivity.EXTRA_SIZE, sizeBytes);
        intent.putExtra(UpdateActivity.EXTRA_SHA256, sha256 == null ? "" : sha256);
        intent.putExtra(UpdateActivity.EXTRA_MANDATORY, mandatory);
        activity.startActivity(intent);
    }

    private void showUpdateNotification(String version, String apkUrl, String notes,
                                        long sizeBytes, String sha256, boolean mandatory) {
        try {
            NotificationManager nm = (NotificationManager) activity.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) return;
            if (Build.VERSION.SDK_INT >= 26) {
                nm.createNotificationChannel(new NotificationChannel(
                        "nova_updates", "GRIMY MOVIES updates", NotificationManager.IMPORTANCE_DEFAULT));
            }

            Intent open = new Intent(activity, UpdateActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            open.putExtra(UpdateActivity.EXTRA_VERSION, version);
            open.putExtra(UpdateActivity.EXTRA_APK_URL, apkUrl);
            open.putExtra(UpdateActivity.EXTRA_NOTES, notes);
            open.putExtra(UpdateActivity.EXTRA_SIZE, sizeBytes);
            open.putExtra(UpdateActivity.EXTRA_SHA256, sha256 == null ? "" : sha256);
            open.putExtra(UpdateActivity.EXTRA_MANDATORY, mandatory);

            PendingIntent pi = PendingIntent.getActivity(
                    activity, 7702, open,
                    PendingIntent.FLAG_UPDATE_CURRENT
                            | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));

            Notification.Builder b = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(activity, "nova_updates")
                    : new Notification.Builder(activity);
            b.setSmallIcon(android.R.drawable.stat_sys_download_done)
                    .setContentTitle("GRIMY MOVIES " + version + " is available")
                    .setContentText("Tap to update inside the app")
                    .setStyle(new Notification.BigTextStyle().bigText(
                            "A new version is ready. Open GRIMY MOVIES to review what's new, download the verified APK and install it without leaving the app."))
                    .setAutoCancel(true)
                    .setContentIntent(pi);
            if (Build.VERSION.SDK_INT < 26) b.setPriority(Notification.PRIORITY_DEFAULT);
            nm.notify(7702, b.build());
        } catch (Exception ignored) {
        }
    }

    /** Install permission may have been granted after returning from Settings. */
    public void resumeInstall() {
        // Download + install now live in UpdateActivity; nothing to resume here.
    }

    public void showWhatsNewIfNeeded() {
        String current = localVersionName();
        android.content.SharedPreferences p = activity.getSharedPreferences(PREF, 0);
        String seen = p.getString("seen_version", "");
        if (seen.isEmpty()) {
            p.edit().putString("seen_version", current).apply();
            return;
        }
        if (current != null && !current.equals(seen)) {
            p.edit().putString("seen_version", current).apply();
            new AlertDialog.Builder(activity).setTitle("What's New · " + current)
                    .setMessage("Welcome to GRIMY MOVIES.\n\nExplore the updated experience and in-app updates.\n\n"
                            + p.getString("release_notes", ""))
                    .setPositiveButton("Continue", null).show();
        }
    }

    private int localVersionCode() {
        try {
            PackageInfo p = activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0);
            return (int) (Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode);
        } catch (Exception e) {
            return 0;
        }
    }

    private String localVersionName() {
        try {
            return activity.getPackageManager().getPackageInfo(activity.getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "unknown";
        }
    }

    private int versionCode(String v) {
        try {
            String[] p = v.split("[.-]");
            int major = Integer.parseInt(p[0]);
            int minor = p.length > 1 ? Integer.parseInt(p[1]) : 0;
            int patch = p.length > 2 ? Integer.parseInt(p[2]) : 0;
            return major * 10000 + minor * 100 + patch;
        } catch (Exception e) {
            return -1;
        }
    }

    private void post(Runnable r) {
        activity.runOnUiThread(() -> {
            if (!activity.isFinishing()) r.run();
        });
    }
}
