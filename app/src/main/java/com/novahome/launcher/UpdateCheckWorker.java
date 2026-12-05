package com.novahome.launcher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Build;

import androidx.work.Worker;
import androidx.work.WorkerParameters;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

public class UpdateCheckWorker extends Worker {
    private static final String RELEASE_API =
        "https://api.github.com/repos/sarahbanaah-jpg/NOVA-HOME/releases/latest";

    public UpdateCheckWorker(Context context, WorkerParameters params) {
        super(context, params);
    }

    @Override public Result doWork() {
        HttpURLConnection connection = null;
        try {
            String endpoint = RELEASE_API + "?cache_bust=" + System.currentTimeMillis();
            connection = (HttpURLConnection) new URL(endpoint).openConnection();
            connection.setRequestMethod("GET");
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(15000);
            connection.setRequestProperty("Accept", "application/vnd.github+json");
            connection.setRequestProperty("Cache-Control", "no-cache, no-store");
            connection.setRequestProperty("Pragma", "no-cache");
            connection.setRequestProperty("User-Agent", "GRIMY-MOVIES-Android-Background-Updater");

            int response = connection.getResponseCode();
            if (response != 200) return response == 404 ? Result.success() : Result.retry();

            ByteArrayOutputStream output = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            int count;
            try (InputStream input = connection.getInputStream()) {
                while ((count = input.read(buffer)) != -1) output.write(buffer, 0, count);
            }

            JSONObject release = new JSONObject(output.toString("UTF-8"));
            String version = release.optString("tag_name", "").replaceFirst("^[vV]", "");
            String current = currentVersionName();
            if (version.isEmpty() || current.isEmpty() || !isNewer(version, current)) return Result.success();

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
            if (!hasVerifiedApk) return Result.success();

            Context context = getApplicationContext();
            String lastNotified = context.getSharedPreferences("nova_update", Context.MODE_PRIVATE)
                .getString("background_notified_version", "");
            if (!version.equals(lastNotified)) {
                postNotification(context, version);
                context.getSharedPreferences("nova_update", Context.MODE_PRIVATE)
                    .edit().putString("background_notified_version", version).apply();
            }
            return Result.success();
        } catch (Exception error) {
            return Result.retry();
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private String currentVersionName() {
        try {
            PackageInfo info = getApplicationContext().getPackageManager()
                .getPackageInfo(getApplicationContext().getPackageName(), 0);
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

    private void postNotification(Context context, String version) {
        if (Build.VERSION.SDK_INT >= 33
                && context.checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                    != android.content.pm.PackageManager.PERMISSION_GRANTED) return;

        NotificationManager manager =
            (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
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
        } catch (SecurityException ignored) { }
    }
}
