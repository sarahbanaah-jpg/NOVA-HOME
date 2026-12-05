package com.novahome.launcher;

import android.app.job.JobParameters;
import android.app.job.JobService;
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
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

public class UpdateCheckJobService extends JobService {
    private static final String RELEASE_API =
        "https://api.github.com/repos/sarahbanaah-jpg/NOVA-HOME/releases/latest";
    private volatile boolean stopped;
    private volatile HttpURLConnection activeConnection;

    @Override public boolean onStartJob(JobParameters params) {
        stopped = false;
        new Thread(() -> {
            boolean retry = checkForUpdate();
            if (!stopped) jobFinished(params, retry);
        }, "GrimyUpdateCheck").start();
        return true;
    }

    @Override public boolean onStopJob(JobParameters params) {
        stopped = true;
        HttpURLConnection connection = activeConnection;
        if (connection != null) connection.disconnect();
        return true;
    }

    private boolean checkForUpdate() {
        HttpURLConnection connection = null;
        try {
            String endpoint = RELEASE_API + "?cache_bust=" + System.currentTimeMillis();
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            activeConnection = connection;
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("Cache-Control", "no-cache, no-store");
            connection.setRequestProperty("Pragma", "no-cache");
            connection.setRequestProperty("User-Agent", "GRIMY-MOVIES-Android-Background-Updater");

            int response = connection.getResponseCode();
            if (stopped) return false;
            if (response == 404) return false;
            if (response != 200) return true;

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            try (InputStream input = connection.getInputStream()) {
                while ((count = input.read(buffer)) != -1) {
                    if (stopped) return false;
                    output.write(buffer, 0, count);
                }
            }

            JSONObject release = new JSONObject(output.toString("UTF-8"));
            String version = release.optString("tag_name", "").replaceFirst("^[vV]", "");
            String current = currentVersionName();
            if (version.isEmpty() || current.isEmpty() || !isNewer(version, current)) return false;

            JSONArray assets = release.optJSONArray("assets");
            boolean hasVerifiedApk = false;
            if (assets != null) {
                for (int i = 0; i < assets.length(); i++) {
                    JSONObject asset = assets.getJSONObject(i);
                    String name = asset.optString("name", "").toLowerCase(Locale.ROOT);
                    String url = asset.optString("browser_download_url", "");
                    String digest = asset.optString("digest", "");
                    if (name.endsWith(".apk") && url.startsWith("https://github.com/")
                            && digest.matches("(?i)^sha256:[0-9a-f]{64}$")) {
                        hasVerifiedApk = true;
                        break;
                    }
                }
            }
            if (!hasVerifiedApk || stopped) return false;

            Context context = getApplicationContext();
            String lastNotified = context.getSharedPreferences("nova_update", Context.MODE_PRIVATE)
                .getString("background_notified_version", "");
            if (!version.equals(lastNotified) && postNotification(context, version)) {
                context.getSharedPreferences("nova_update", Context.MODE_PRIVATE)
                    .edit().putString("background_notified_version", version).apply();
            }
            return false;
        } catch (Exception error) {
            return !stopped;
        } finally {
            if (connection != null) connection.disconnect();
            activeConnection = null;
        }
    }

    private String currentVersionName() {
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName == null ? "" : info.versionName;
        } catch (Exception ignored) {
            return "";
        }
    }

    private boolean isNewer(String remote, String current) {
        try {
            String[] a = remote.split("[.+-]");
            String[] b = current.split("[.+-]");
            for (int i = 0; i < Math.max(a.length, b.length); i++) {
                int left = i < a.length ? Integer.parseInt(a[i].replaceAll("[^0-9].*$", "")) : 0;
                int right = i < b.length ? Integer.parseInt(b[i].replaceAll("[^0-9].*$", "")) : 0;
                if (left != right) return left > right;
            }
        } catch (Exception ignored) { }
        return false;
    }

    private boolean postNotification(Context context, String version) {
        if (Build.VERSION.SDK_INT >= 33
                && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) return false;

        NotificationManager manager =
            (NotificationManager) getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return false;
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new NotificationChannel(
                "nova_updates", "GRIMY MOVIES updates", NotificationManager.IMPORTANCE_DEFAULT));
        }

        Intent open = new Intent(context, LauncherActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pending = PendingIntent.getActivity(
            context, 7702, open,
            PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23
                ? PendingIntent.FLAG_IMMUTABLE : 0));

        Notification.Builder notification = Build.VERSION.SDK_INT >= 26
            ? new Notification.Builder(context, "nova_updates")
            : new Notification.Builder(context);
        notification.setSmallIcon(android.R.drawable.stat_sys_download_done)
            .setContentTitle("GRIMY MOVIES update available")
            .setContentText("Version " + version + " is ready. Tap to open the in-app updater.")
            .setContentIntent(pending)
            .setAutoCancel(true);
        try {
            manager.notify(7702, notification.build());
            return true;
        } catch (SecurityException ignored) {
            return false;
        }
    }
}
