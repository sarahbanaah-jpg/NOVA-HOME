package com.novahome.launcher;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;
import java.util.UUID;

public final class DeviceCommunityActivity extends Activity {
    private static final String ENDPOINT = "https://grdiscsxmmhlyoaxjnko.supabase.co/functions/v1/grimy-device-community";
    private static final String API_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
    private static final String PREFS = "grimy_device_community";
    private static final long REGISTER_INTERVAL_MS = 12L * 60L * 60L * 1000L;
    private static final int BG = 0xFF080710;
    private static final int SURFACE = 0xFF191426;
    private static final int ACCENT = 0xFFFF7BAE;
    private final Handler main = new Handler(Looper.getMainLooper());
    private LinearLayout rows;
    private TextView total;
    private TextView status;
    private EditText search;
    private JSONArray models = new JSONArray();

    public static void registerIfDue(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        long last = prefs.getLong("last_attempt", 0L);
        if (System.currentTimeMillis() - last < REGISTER_INTERVAL_MS) return;
        registerNow(context, null);
    }

    private static void registerNow(Context context, Runnable callback) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        String installationId = prefs.getString("installation_id", "");
        if (installationId.isEmpty()) {
            installationId = UUID.randomUUID().toString();
            prefs.edit().putString("installation_id", installationId).apply();
        }
        final String id = installationId;
        prefs.edit().putLong("last_attempt", System.currentTimeMillis()).apply();

        new Thread(() -> {
            try {
                JSONObject payload = new JSONObject();
                payload.put("action", "register");
                payload.put("installation_id", id);
                payload.put("manufacturer", Build.MANUFACTURER);
                payload.put("model", Build.MODEL);
                payload.put("android_version", Build.VERSION.RELEASE);
                payload.put("sdk_int", Build.VERSION.SDK_INT);
                payload.put("app_version", BuildConfig.VERSION_NAME);
                payload.put("app_version_code", BuildConfig.VERSION_CODE);
                String[] abis = Build.SUPPORTED_ABIS;
                payload.put("primary_abi", abis != null && abis.length > 0 ? abis[0] : "Unknown");
                request(payload);
            } catch (Exception ignored) {
                // Registration is best-effort; the app's movie and updater flows remain independent.
            } finally {
                if (callback != null && context instanceof Activity) {
                    ((Activity) context).runOnUiThread(callback);
                }
            }
        }).start();
    }

    private static JSONObject request(JSONObject payload) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(ENDPOINT).openConnection();
        try {
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(12000);
            connection.setReadTimeout(15000);
            connection.setDoOutput(true);
            connection.setRequestProperty("apikey", API_KEY);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");
            byte[] bytes = payload.toString().getBytes("UTF-8");
            try (OutputStream out = connection.getOutputStream()) { out.write(bytes); }
            int code = connection.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (in != null) {
                byte[] buffer = new byte[4096];
                int read;
                while ((read = in.read(buffer)) != -1) out.write(buffer, 0, read);
                in.close();
            }
            String body = out.toString("UTF-8");
            if (code < 200 || code >= 300) throw new IllegalStateException("Community service returned HTTP " + code);
            return body.isEmpty() ? new JSONObject() : new JSONObject(body);
        } finally {
            connection.disconnect();
        }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildScreen();
        status.setText("Updating this device and loading community statistics…");
        registerNow(this, this::loadDirectory);
    }

    private void buildScreen() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(18), dp(18), dp(12));
        root.setBackgroundColor(BG);
        setContentView(root);

        TextView back = text("‹   BACK", 13, ACCENT, true);
        back.setGravity(Gravity.CENTER_VERTICAL);
        back.setPadding(dp(4), dp(4), dp(4), dp(12));
        root.addView(back, new LinearLayout.LayoutParams(-1, dp(42)));
        back.setOnClickListener(v -> finish());

        TextView title = text("GRIMY DEVICE COMMUNITY", 20, Color.WHITE, true);
        root.addView(title);
        TextView subtitle = text("See the phones powering the GRIMY community", 12, 0xFFBDB5CC, false);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(6);
        root.addView(subtitle, sp);

        total = text("— devices recorded", 15, ACCENT, true);
        LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(-1, -2);
        tp.topMargin = dp(18);
        root.addView(total, tp);

        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(0xFFAAA1B8);
        search.setHint("Search phone model or manufacturer");
        search.setTextSize(14);
        search.setPadding(dp(14), 0, dp(14), 0);
        search.setBackground(panel(SURFACE, 0xFF55436F, 16));
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(-1, dp(48));
        qp.topMargin = dp(14);
        root.addView(search, qp);

        status = text("Loading…", 12, 0xFFBDB5CC, false);
        LinearLayout.LayoutParams stp = new LinearLayout.LayoutParams(-1, -2);
        stp.topMargin = dp(12);
        root.addView(status, stp);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, 0, 1);
        rp.topMargin = dp(10);
        root.addView(scroll, rp);
        scroll.addView(rows);

        TextView privacy = text("Privacy: GRIMY shares aggregate phone-model counts only. It does not publish account names, emails, IMEI numbers, serial numbers or installation IDs. Statistics include devices seen in the last 90 days.", 10, 0xFF938BA2, false);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2);
        pp.topMargin = dp(12);
        root.addView(privacy, pp);

        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            public void onTextChanged(CharSequence s, int start, int before, int count) { renderRows(); }
            public void afterTextChanged(Editable e) { }
        });
    }

    private void loadDirectory() {
        new Thread(() -> {
            JSONObject result = null;
            String error = null;
            try {
                JSONObject payload = new JSONObject();
                payload.put("action", "list");
                result = request(payload);
                if (!result.optBoolean("ok", false)) error = result.optString("error", "Could not load community statistics.");
            } catch (Exception e) {
                error = "Could not connect. Check your internet connection and try again.";
            }
            final JSONObject data = result;
            final String message = error;
            main.post(() -> {
                if (isFinishing()) return;
                if (message != null) {
                    status.setText(message);
                    Toast.makeText(this, message, Toast.LENGTH_LONG).show();
                    return;
                }
                models = data.optJSONArray("device_models");
                if (models == null) models = new JSONArray();
                total.setText(data.optInt("total_devices", 0) + " active devices · last 90 days");
                status.setText(models.length() + " phone models reported");
                renderRows();
            });
        }).start();
    }

    private void renderRows() {
        if (rows == null) return;
        rows.removeAllViews();
        String query = search == null ? "" : search.getText().toString().trim().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (int i = 0; i < models.length(); i++) {
            JSONObject item = models.optJSONObject(i);
            if (item == null) continue;
            String manufacturer = item.optString("manufacturer", "Unknown");
            String model = item.optString("model", "Android device");
            if (!manufacturer.toLowerCase(Locale.ROOT).contains(query) && !model.toLowerCase(Locale.ROOT).contains(query)) continue;

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(15), dp(13), dp(15), dp(13));
            card.setBackground(panel(SURFACE, 0xFF40334F, 18));
            TextView name = text(manufacturer + " " + model, 15, Color.WHITE, true);
            card.addView(name);
            TextView count = text(item.optInt("device_count", 0) + " devices · Android", 12, ACCENT, true);
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
            cp.topMargin = dp(5);
            card.addView(count, cp);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.bottomMargin = dp(9);
            rows.addView(card, lp);
            shown++;
        }
        if (shown == 0) {
            TextView empty = text(query.isEmpty() ? "No community devices have been reported yet." : "No matching phone models.", 13, 0xFFBDB5CC, false);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(8), dp(32), dp(8), dp(32));
            rows.addView(empty, new LinearLayout.LayoutParams(-1, -2));
        }
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return view;
    }

    private GradientDrawable panel(int color, int stroke, int radius) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        drawable.setStroke(dp(1), stroke);
        return drawable;
    }
}
