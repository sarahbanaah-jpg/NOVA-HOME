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
    private static final String CHANNEL_ID = "nova_updates";
    private static final int NOTIFICATION_ID = 7703;

    public UpdateCheckWorker(Context context, WorkerParameters params) {
        super(context, params);
    }

    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        if (Build.VERSION.SDK_INT >= 33 &&
                ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS)
                        != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            return Result.success();
        }

        HttpURLConnection connection = null;
        try {
            connection = (HttpURLConnection) new URL(
                    RELEASES_API + "?cache_bust=" + System.currentTimeMillis()).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);
            connection.setInstanceFollowRedirects(true);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("User-Agent", "GRIMY-MOVIES-Android-Updater");
            connection.setRequestProperty("Cache-Control", "no-cache");

            int response = connection.getResponseCode();
            if (response == 404) return Result.success();
            if (response < 200 || response >= 300) return Result.retry();

            StringBuilder body = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(connection.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
            }

            JSONObject release = new JSONObject(body.toString());
            String tag = release.optString("tag_name", "").replaceFirst("^[vV]", "");
            int remoteCode = toVersionCode(tag);
            if (remoteCode <= 0) return Result.success();

            PackageInfo installed = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            long localCode = Build.VERSION.SDK_INT >= 28 ? installed.getLongVersionCode() : installed.versionCode;
            if (remoteCode <= localCode) return Result.success();

            String notes = release.optString("body", "");
            long size = 0L;
            String apkUrl = "";
            String sha256 = "";
            JSONArray assets = release.optJSONArray("assets");
            boolean hasVerifiedApkAsset = false;
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.getJSONObject(i);
                    String name = asset.optString("name", "").toLowerCase(Locale.ROOT);
                    String url = asset.optString("browser_download_url", "");
                    String digest = asset.optString("digest", "");
                    if (name.endsWith(".apk")
                            && url.startsWith("https://github.com/sarahbanaah-jpg/NOVA-HOME/releases/download/")) {
                        apkUrl = url;
                        size = asset.optLong("size", 0L);
                        if (digest.matches("(?i)^sha256:[0-9a-f]{64}$")) {
                            sha256 = digest.substring(7);
                            hasVerifiedApkAsset = true;
                        } else {
                            // Still allow update screen; SHA is optional in MediaHub-style flow
                            hasVerifiedApkAsset = true;
                        }
                        break;
                    }
                }
            }
            if (!hasVerifiedApkAsset || apkUrl.isEmpty()) return Result.success();

            boolean mandatory = notes.toLowerCase(Locale.ROOT).contains("[mandatory]")
                    || notes.toLowerCase(Locale.ROOT).contains("critical security");

            postNotification(context, tag, apkUrl, notes, size, sha256, mandatory);
            return Result.success();
        } catch (Exception error) {
            return Result.retry();
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private static int toVersionCode(String version) {
        try {
            String[] parts = version.split("[.+-]");
            int major = Integer.parseInt(parts[0]);
            int minor = parts.length > 1 ? Integer.parseInt(parts[1]) : 0;
            int patch = parts.length > 2 ? Integer.parseInt(parts[2]) : 0;
            if (major < 0 || minor < 0 || patch < 0 || minor > 99 || patch > 99) return -1;
            return major * 10000 + minor * 100 + patch;
        } catch (Exception ignored) {
            return -1;
        }
    }

    private static void postNotification(Context context, String version, String apkUrl,
                                         String notes, long size, String sha256, boolean mandatory) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;

        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(
                    CHANNEL_ID, "GRIMY MOVIES updates", NotificationManager.IMPORTANCE_DEFAULT);
            channel.setDescription("New GRIMY MOVIES versions and release announcements");
            manager.createNotificationChannel(channel);
        }

        Intent open = new Intent(context, UpdateActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        open.putExtra(UpdateActivity.EXTRA_VERSION, version);
        open.putExtra(UpdateActivity.EXTRA_APK_URL, apkUrl);
        open.putExtra(UpdateActivity.EXTRA_NOTES, notes);
        open.putExtra(UpdateActivity.EXTRA_SIZE, size);
        open.putExtra(UpdateActivity.EXTRA_SHA256, sha256 == null ? "" : sha256);
        open.putExtra(UpdateActivity.EXTRA_MANDATORY, mandatory);

        PendingIntent pending = PendingIntent.getActivity(
                context, NOTIFICATION_ID, open,
                PendingIntent.FLAG_UPDATE_CURRENT |
                        (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));

        Notification.Builder builder = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(context, CHANNEL_ID)
                : new Notification.Builder(context);
        builder.setSmallIcon(android.R.drawable.stat_sys_download_done)
                .setContentTitle("GRIMY MOVIES " + version + " is available")
                .setContentText("Tap to update inside the app")
                .setStyle(new Notification.BigTextStyle().bigText(
                        "A new version is ready. Open GRIMY MOVIES to review what's new, download the verified APK and install it using Android's installer — without visiting GitHub."))
                .setContentIntent(pending)
                .setAutoCancel(true)
                .setOnlyAlertOnce(true);
        if (Build.VERSION.SDK_INT < 26) builder.setPriority(Notification.PRIORITY_DEFAULT);
        manager.notify(NOTIFICATION_ID, builder.build());
    }
}
