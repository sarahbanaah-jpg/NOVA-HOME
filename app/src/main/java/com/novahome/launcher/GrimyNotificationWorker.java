package com.novahome.launcher;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;
import androidx.core.app.NotificationCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;

/** Periodically syncs unread NEXORA inbox items when Android schedules background work. */
public final class GrimyNotificationWorker extends Worker {
    private static final String BASE = "https://grdiscsxmmhlyoaxjnko.supabase.co";
    private static final String KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
    private static final String CHANNEL = "nexora_inbox";
    public GrimyNotificationWorker(Context context, WorkerParameters params) { super(context, params); }

    @Override public Result doWork() {
        Context context = getApplicationContext();
        SharedPreferences session = context.getSharedPreferences("grimy_suite", Context.MODE_PRIVATE);
        String userId = session.getString("user_id", "");
        String token = session.getString("access_token", "");
        if (userId.isEmpty() || token.isEmpty()) return Result.success();
        try {
            JSONArray rows = fetchUnread(userId, token);
            if (rows == null) {
                token = refreshSession(session);
                if (token.isEmpty()) return Result.retry();
                rows = fetchUnread(userId, token);
            }
            if (rows == null) return Result.retry();

            SharedPreferences state = context.getSharedPreferences("nexora_notification_state", Context.MODE_PRIVATE);
            String last = state.getString("last_notified_at", "");
            String newest = last;
            if (last.isEmpty() && rows.length() > 0) {
                newest = rows.optJSONObject(0).optString("created_at", "");
                state.edit().putString("last_notified_at", newest).apply();
                return Result.success();
            }
            for (int i = rows.length() - 1; i >= 0; i--) {
                JSONObject row = rows.optJSONObject(i);
                if (row == null) continue;
                String created = row.optString("created_at", "");
                if (created.compareTo(last) <= 0) continue;
                postNotification(context, row);
                if (created.compareTo(newest) > 0) newest = created;
            }
            if (!newest.isEmpty()) state.edit().putString("last_notified_at", newest).apply();
            return Result.success();
        } catch (Exception e) {
            return Result.retry();
        }
    }

    private JSONArray fetchUnread(String userId, String token) throws Exception {
        String query = BASE + "/rest/v1/grimy_notifications?user_id=eq."
                + URLEncoder.encode(userId, "UTF-8")
                + "&read_at=is.null&select=id,title,body,created_at&order=created_at.desc&limit=10";
        HttpURLConnection c = (HttpURLConnection) new URL(query).openConnection();
        try {
            c.setConnectTimeout(12000); c.setReadTimeout(15000);
            c.setRequestProperty("apikey", KEY);
            c.setRequestProperty("Authorization", "Bearer " + token);
            int code = c.getResponseCode();
            String raw = read(c, code);
            if (code == 401) return null;
            if (code < 200 || code >= 300) throw new Exception("Notification sync HTTP " + code);
            return new JSONArray(raw);
        } finally { c.disconnect(); }
    }

    private String refreshSession(SharedPreferences session) throws Exception {
        String refresh = session.getString("refresh_token", "");
        if (refresh.isEmpty()) return "";
        HttpURLConnection c = (HttpURLConnection) new URL(BASE + "/auth/v1/token?grant_type=refresh_token").openConnection();
        try {
            c.setRequestMethod("POST"); c.setDoOutput(true); c.setConnectTimeout(12000); c.setReadTimeout(15000);
            c.setRequestProperty("apikey", KEY); c.setRequestProperty("Content-Type", "application/json");
            JSONObject body = new JSONObject(); body.put("refresh_token", refresh);
            try (OutputStream out = c.getOutputStream()) { out.write(body.toString().getBytes("UTF-8")); }
            int code = c.getResponseCode(); String raw = read(c, code);
            if (code < 200 || code >= 300) return "";
            JSONObject result = new JSONObject(raw);
            String access = result.optString("access_token", "");
            String nextRefresh = result.optString("refresh_token", refresh);
            if (!access.isEmpty()) session.edit().putString("access_token", access).putString("refresh_token", nextRefresh).apply();
            return access;
        } finally { c.disconnect(); }
    }

    private void postNotification(Context context, JSONObject row) {
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) return;
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel channel = new NotificationChannel(CHANNEL, "NEXORA messages and alerts", NotificationManager.IMPORTANCE_DEFAULT);
            manager.createNotificationChannel(channel);
        }
        Intent open = new Intent(context, LauncherActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pending = PendingIntent.getActivity(context, 7101, open,
                PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0));
        int id = row.optString("id", "").hashCode();
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.grimy_movies_icon)
                .setContentTitle(row.optString("title", "NEXORA notification"))
                .setContentText(row.optString("body", "You have a new update."))
                .setStyle(new NotificationCompat.BigTextStyle().bigText(row.optString("body", "")))
                .setContentIntent(pending).setAutoCancel(true).setPriority(NotificationCompat.PRIORITY_DEFAULT);
        manager.notify(id, builder.build());
    }

    private String read(HttpURLConnection c, int code) throws Exception {
        InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
        if (in == null) return "";
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (InputStream source = in) {
            byte[] buffer = new byte[4096]; int count;
            while ((count = source.read(buffer)) != -1) out.write(buffer, 0, count);
        }
        return out.toString("UTF-8");
    }
}
