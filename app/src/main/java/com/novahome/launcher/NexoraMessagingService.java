package com.novahome.launcher;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import com.google.firebase.messaging.FirebaseMessagingService;
import com.google.firebase.messaging.RemoteMessage;
import org.json.JSONObject;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

public final class NexoraMessagingService extends FirebaseMessagingService {
    private static final String CHANNEL="nexora_announcements";

    @Override public void onNewToken(String token) {
        register(getApplicationContext(), token);
    }

    static void register(Context context, String token) {
        if (context == null || token == null || token.isEmpty()) return;
        new Thread(() -> {
            HttpURLConnection c = null;
            try {
                String access = SupabaseAuth.getAccessToken(context);
                String userId = SupabaseAuth.userId(context);
                if (access == null || userId.isEmpty()) return;
                JSONObject row = new JSONObject();
                row.put("user_id", userId);
                row.put("token", token);
                row.put("platform", "android");
                row.put("updated_at", java.time.Instant.now().toString());
                c = (HttpURLConnection) new URL(SupabaseAuth.PROJECT_URL +
                        "/rest/v1/device_tokens?on_conflict=token").openConnection();
                c.setRequestMethod("POST");
                c.setConnectTimeout(12000);
                c.setReadTimeout(15000);
                c.setDoOutput(true);
                c.setRequestProperty("apikey", SupabaseAuth.PUBLISHABLE_KEY);
                c.setRequestProperty("Authorization", "Bearer " + access);
                c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                c.setRequestProperty("Prefer", "resolution=merge-duplicates,return=minimal");
                try (OutputStream out = c.getOutputStream()) {
                    out.write(new org.json.JSONArray().put(row).toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
                }
                int code = c.getResponseCode();
                if (code == 401) {
                    // A later app launch will refresh the session and retry token registration.
                }
            } catch (Exception ignored) {
            } finally {
                if (c != null) c.disconnect();
            }
        }, "nexora-token-register").start();
    }

    @Override public void onMessageReceived(RemoteMessage message) {
        String title = message.getNotification() != null ? message.getNotification().getTitle() : message.getData().get("title");
        String body = message.getNotification() != null ? message.getNotification().getBody() : message.getData().get("body");
        if (title == null) title = "NEXORA announcement";
        if (body == null) body = "You have a new notification.";
        NotificationManager manager = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= 26)
            manager.createNotificationChannel(new NotificationChannel(CHANNEL, "NEXORA announcements", NotificationManager.IMPORTANCE_HIGH));
        Intent open = new Intent(this, LauncherActivity.class);
        open.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        open.putExtra("notification_target", message.getData().getOrDefault("target", "home"));
        PendingIntent pending = PendingIntent.getActivity(this, (int) System.currentTimeMillis(), open,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        NotificationCompat.Builder notification = new NotificationCompat.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.grimy_movies_icon)
                .setContentTitle(title)
                .setContentText(body)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(body))
                .setAutoCancel(true)
                .setContentIntent(pending)
                .setPriority(NotificationCompat.PRIORITY_HIGH);
        manager.notify((int) (System.currentTimeMillis() & 0x7fffffff), notification.build());
    }
}
