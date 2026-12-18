package com.novahome.launcher;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.content.SharedPreferences;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * NEXORA ISLAND: local-only notification and battery island with GRIMI AI entry.
 * Android notification access and draw-over-apps permission are user controlled.
 */
public final class NexoraIslandService extends NotificationListenerService {
    private static final String SUPABASE_URL = "https://grdiscsxmmhlyoaxjnko.supabase.co";
    private static final String SUPABASE_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private WindowManager windowManager;
    private LinearLayout island;
    private WindowManager.LayoutParams layout;
    private boolean expanded;
    private TextView headline;
    private TextView detail;
    private TextView status;
    private EditText aiInput;
    private LinearLayout actions;
    private PendingIntent latestIntent;
    private String latestTitle = "NEXORA ISLAND";
    private String latestText = "Your phone, in one living pill.";
    private int batteryLevel = -1;
    private boolean charging;
    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            if (level >= 0 && scale > 0) batteryLevel = Math.round(level * 100f / scale);
            charging = plugged != 0;
            refreshCompact();
        }
    };

    @Override public void onListenerConnected() {
        super.onListenerConnected();
        main.post(() -> {
            registerReceiver(batteryReceiver, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            showIsland();
        });
    }

    @Override public void onListenerDisconnected() {
        removeIsland();
        try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
        super.onListenerDisconnected();
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getPackageName().equals(getPackageName())) return;
        Notification n = sbn.getNotification();
        if (n == null || (n.flags & Notification.FLAG_ONGOING_EVENT) != 0 && n.extras == null) return;
        CharSequence title = n.extras == null ? null : n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = n.extras == null ? null : n.extras.getCharSequence(Notification.EXTRA_TEXT);
        String app = sbn.getPackageName();
        try {
            CharSequence label = getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(app, 0));
            if (title == null || title.length() == 0) title = label;
        } catch (Exception ignored) {}
        latestTitle = title == null ? "Notification" : title.toString();
        latestText = text == null ? "New activity" : text.toString();
        latestIntent = n.contentIntent;
        main.post(() -> {
            if (headline != null) headline.setText(latestTitle);
            if (detail != null) detail.setText(latestText);
            if (actions != null) buildNotificationActions(n);
            if (!expanded) pulse();
        });
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        // The island intentionally keeps the latest alert until dismissed by the user.
    }

    private void showIsland() {
        if (island != null || Build.VERSION.SDK_INT < 23 || !Settings.canDrawOverlays(this)) return;
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        island = new LinearLayout(this);
        island.setOrientation(LinearLayout.VERTICAL);
        island.setPadding(dp(15), dp(10), dp(15), dp(10));
        island.setBackground(panel(0xFF08090D, 0xFF34323E, 30));
        island.setElevation(dp(14));
        LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        TextView mark = text("◈", 17, 0xFFC9A9FF, true);
        top.addView(mark, new LinearLayout.LayoutParams(dp(26), dp(28)));
        headline = text(latestTitle, 12, Color.WHITE, true);
        top.addView(headline, new LinearLayout.LayoutParams(0, dp(28), 1));
        TextView expand = text("⌄", 20, 0xFFC9A9FF, true);
        top.addView(expand, new LinearLayout.LayoutParams(dp(25), dp(28)));
        expand.setGravity(Gravity.CENTER);
        island.addView(top);
        detail = text(latestText, 11, 0xFFB9B5C4, false);
        detail.setMaxLines(2);
        detail.setVisibility(View.GONE);
        island.addView(detail);
        actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.VERTICAL);
        actions.setVisibility(View.GONE);
        island.addView(actions);
        TextView aiLabel = text("✦  ASK GRIMI", 11, 0xFFC9A9FF, true);
        aiLabel.setPadding(0, dp(12), 0, dp(5));
        actions.addView(aiLabel);
        LinearLayout composer = new LinearLayout(this);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        aiInput = new EditText(this);
        aiInput.setSingleLine(true);
        aiInput.setTextSize(13);
        aiInput.setTextColor(Color.WHITE);
        aiInput.setHintTextColor(0xFF898493);
        aiInput.setHint("Ask your island AI…");
        aiInput.setPadding(dp(10), 0, dp(8), 0);
        aiInput.setBackground(panel(0xFF191821, 0xFF393544, 18));
        composer.addView(aiInput, new LinearLayout.LayoutParams(0, dp(42), 1));
        TextView send = text("➤", 16, Color.WHITE, true);
        send.setGravity(Gravity.CENTER);
        send.setBackground(panel(0xFF8D6BE0, 0xFFAA91F2, 22));
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(dp(42), dp(42));
        sendLp.leftMargin = dp(8);
        composer.addView(send, sendLp);
        send.setOnClickListener(v -> askGrimi());
        actions.addView(composer);
        status = text("GRIMI is ready · private on this device", 10, 0xFF8F899C, false);
        status.setPadding(0, dp(7), 0, 0);
        actions.addView(status);
        island.setOnClickListener(v -> toggleExpanded());
        top.setOnClickListener(v -> toggleExpanded());

        int type = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
        layout = new WindowManager.LayoutParams(dp(190), dp(42), type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        layout.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        layout.y = dp(8);
        try {
            windowManager.addView(island, layout);
            refreshCompact();
        } catch (Exception e) {
            island = null;
        }
    }

    private void toggleExpanded() {
        if (island == null || layout == null) return;
        expanded = !expanded;
        layout.width = expanded ? Math.min(dp(350), getResources().getDisplayMetrics().widthPixels - dp(24)) : dp(190);
        layout.height = expanded ? dp(235) : dp(42);
        layout.flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | (expanded ? 0 : WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        detail.setVisibility(expanded ? View.VISIBLE : View.GONE);
        actions.setVisibility(expanded ? View.VISIBLE : View.GONE);
        try { windowManager.updateViewLayout(island, layout); } catch (Exception ignored) {}
        if (expanded) {
            headline.setText("NEXORA ISLAND");
        } else {
            refreshCompact();
            try { ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(aiInput.getWindowToken(), 0); } catch (Exception ignored) {}
        }
    }

    private void refreshCompact() {
        if (headline == null || expanded) return;
        if (charging) headline.setText("⚡  " + batteryLevel + "% · Charging");
        else if (batteryLevel >= 0 && batteryLevel <= 20) headline.setText("◉  Low battery · " + batteryLevel + "%");
        else headline.setText("◈  " + latestTitle);
    }

    private void pulse() {
        if (island == null) return;
        island.animate().cancel();
        island.setScaleX(0.94f); island.setScaleY(0.94f);
        island.animate().scaleX(1f).scaleY(1f).setDuration(260).start();
    }

    private void buildNotificationActions(Notification n) {
        if (actions == null) return;
        // Expose only actions explicitly supplied by the source notification.
        for (int i = actions.getChildCount() - 1; i >= 3; i--) actions.removeViewAt(i);
        if (n.actions == null) return;
        int count = Math.min(2, n.actions.length);
        for (int i = 0; i < count; i++) {
            Notification.Action action = n.actions[i];
            if (action == null || action.actionIntent == null) continue;
            TextView button = text(action.title == null ? "Open" : action.title.toString(), 11, 0xFFE5DDF4, true);
            button.setPadding(dp(8), dp(7), dp(8), dp(7));
            button.setBackground(panel(0xFF211E2B, 0xFF484153, 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(5);
            actions.addView(button, lp);
            button.setOnClickListener(v -> {
                try { action.actionIntent.send(); } catch (PendingIntent.CanceledException ignored) {}
            });
        }
    }

    private void askGrimi() {
        String prompt = aiInput == null ? "" : aiInput.getText().toString().trim();
        if (prompt.isEmpty()) return;
        aiInput.setText("");
        status.setText("GRIMI is thinking…");
        io.execute(() -> {
            String answer = requestGrimi(prompt);
            main.post(() -> {
                if (status == null) return;
                status.setText(answer);
                detail.setText(answer);
                if (!expanded) toggleExpanded();
            });
        });
    }

    private String requestGrimi(String prompt) {
        HttpURLConnection c = null;
        try {
            SharedPreferences prefs = getSharedPreferences("grimi_ai", MODE_PRIVATE);
            String deviceId = prefs.getString("device_id", null);
            if (deviceId == null || deviceId.trim().isEmpty()) {
                deviceId = java.util.UUID.randomUUID().toString();
                prefs.edit().putString("device_id", deviceId).apply();
            }
            c = (HttpURLConnection)new URL(SUPABASE_URL + "/functions/v1/grimi-ai").openConnection();
            c.setRequestMethod("POST"); c.setConnectTimeout(10000); c.setReadTimeout(30000);
            c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("Accept", "application/json"); c.setRequestProperty("apikey", SUPABASE_KEY);
            JSONObject body = new JSONObject(); body.put("device_id", deviceId);
            JSONArray messages = new JSONArray(); JSONObject message = new JSONObject();
            message.put("role", "user"); message.put("content", prompt); messages.put(message);
            body.put("messages", messages);
            try (OutputStream out = c.getOutputStream()) { out.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
            int code = c.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            StringBuilder raw = new StringBuilder();
            if (stream != null) try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line; while ((line = reader.readLine()) != null && raw.length() < 50000) raw.append(line);
            }
            JSONObject result = new JSONObject(raw.toString());
            if (code < 200 || code >= 300) return result.optString("error", "GRIMI is temporarily unavailable.");
            String answer = result.optString("answer", "").trim();
            return answer.isEmpty() ? "GRIMI returned an empty reply." : answer;
        } catch (Exception e) { return "GRIMI could not connect. Check your internet and try again."; }
        finally { if (c != null) c.disconnect(); }
    }

    private void removeIsland() {
        if (windowManager != null && island != null) try { windowManager.removeView(island); } catch (Exception ignored) {}
        island = null; headline = null; detail = null; actions = null; status = null; aiInput = null;
    }

    private GradientDrawable panel(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color); d.setCornerRadius(dp(radius));
        d.setStroke(dp(1), stroke); return d;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override public void onDestroy() {
        removeIsland();
        try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
        io.shutdownNow();
        super.onDestroy();
    }
}
