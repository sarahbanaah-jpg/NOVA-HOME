package com.novahome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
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
    private static final int BG = 0xFF080710, SURFACE = 0xFF191426, ACCENT = 0xFFFF7BAE;
    private final Handler main = new Handler(Looper.getMainLooper());
    private LinearLayout root, rows;
    private TextView status, summary;
    private EditText search;
    private JSONArray devices = new JSONArray();
    private String ownerPassword = "";
    private volatile String ownerSession = "";

    public static void registerIfDue(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        if (System.currentTimeMillis() - prefs.getLong("last_success", 0L) < REGISTER_INTERVAL_MS) return;
        String id = prefs.getString("installation_id", "");
        if (id.isEmpty()) {
            id = UUID.randomUUID().toString();
            prefs.edit().putString("installation_id", id).apply();
        }
        final String installationId = id;
        new Thread(() -> {
            try {
                String appVersion = "Unknown";
                long appVersionCode = 1L;
                try {
                    android.content.pm.PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
                    if (info.versionName != null) appVersion = info.versionName;
                    appVersionCode = Build.VERSION.SDK_INT >= 28 ? info.getLongVersionCode() : info.versionCode;
                } catch (Exception ignored) { }
                JSONObject payload = new JSONObject();
                payload.put("action", "register");
                payload.put("installation_id", installationId);
                payload.put("manufacturer", Build.MANUFACTURER);
                payload.put("model", Build.MODEL);
                payload.put("android_version", Build.VERSION.RELEASE);
                payload.put("sdk_int", Build.VERSION.SDK_INT);
                payload.put("app_version", appVersion);
                payload.put("app_version_code", appVersionCode);
                String[] abis = Build.SUPPORTED_ABIS;
                payload.put("primary_abi", abis != null && abis.length > 0 ? abis[0] : "Unknown");
                JSONObject result = request(payload);
                if (result.optBoolean("registered", false)) {
                    prefs.edit().putLong("last_success", System.currentTimeMillis()).apply();
                }
            } catch (Exception ignored) {
                // Retry on the next app launch; failed network attempts must not suppress registration for 12 hours.
            }
        }, "grimy-device-register").start();
    }

    private static JSONObject request(JSONObject payload) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(ENDPOINT).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(12000);
            c.setReadTimeout(20000);
            c.setDoOutput(true);
            c.setRequestProperty("apikey", API_KEY);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("Accept", "application/json");
            try (OutputStream out = c.getOutputStream()) { out.write(payload.toString().getBytes("UTF-8")); }
            int code = c.getResponseCode();
            InputStream in = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            if (in != null) {
                byte[] buffer = new byte[4096]; int n;
                while ((n = in.read(buffer)) != -1) bytes.write(buffer, 0, n);
                in.close();
            }
            String body = bytes.toString("UTF-8");
            JSONObject result;
            try { result = body.isEmpty() ? new JSONObject() : new JSONObject(body); }
            catch (Exception e) { throw new IllegalStateException("The device service returned an invalid response."); }
            if (code < 200 || code >= 300) throw new IllegalStateException(result.optString("error", "Request failed (HTTP " + code + ")."));
            return result;
        } finally { c.disconnect(); }
    }

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildLogin();
    }

    private void buildBase(String heading, String subheading) {
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(16), dp(18), dp(12));
        root.setBackgroundColor(BG);
        setContentView(root);
        TextView back = text("‹   BACK", 13, ACCENT, true);
        back.setGravity(Gravity.CENTER_VERTICAL);
        root.addView(back, new LinearLayout.LayoutParams(-1, dp(42)));
        back.setOnClickListener(v -> finish());
        root.addView(text(heading, 21, Color.WHITE, true));
        TextView sub = text(subheading, 12, 0xFFBDB5CC, false);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2); sp.topMargin = dp(5);
        root.addView(sub, sp);
    }

    private void buildLogin() {
        buildBase("DEVICE COMMUNITY", "Private owner access · device operations");
        TextView label = text("Owner password", 13, Color.WHITE, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2); lp.topMargin = dp(28);
        root.addView(label, lp);
        EditText password = new EditText(this);
        password.setSingleLine(true);
        password.setInputType(129);
        password.setTextColor(Color.WHITE);
        password.setHintTextColor(0xFFAAA1B8);
        password.setHint("Enter your private owner password");
        password.setPadding(dp(14), 0, dp(14), 0);
        password.setBackground(panel(SURFACE, 0xFF55436F, 14));
        LinearLayout.LayoutParams ep = new LinearLayout.LayoutParams(-1, dp(52)); ep.topMargin = dp(9);
        root.addView(password, ep);
        TextView enter = action("UNLOCK OWNER DASHBOARD");
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, dp(52)); bp.topMargin = dp(14);
        root.addView(enter, bp);
        status = text("Your password is checked securely by the server.", 11, 0xFFBDB5CC, false);
        LinearLayout.LayoutParams st = new LinearLayout.LayoutParams(-1, -2); st.topMargin = dp(14);
        root.addView(status, st);
        enter.setOnClickListener(v -> {
            String supplied = password.getText().toString();
            if (supplied.length() < 20) { status.setText("Enter your full owner password."); return; }
            ownerPassword = supplied;
            enter.setEnabled(false);
            status.setText("Verifying owner access…");
            loadDashboard(() -> enter.setEnabled(true));
        });
    }

    private void buildDashboard(JSONObject data) {
        buildBase("DEVICE COMMUNITY", "Owner control center · private device directory");
        int total = data.optInt("total_devices", 0);
        int active = data.optInt("active_90_days", 0);
        int modelCount = data.optInt("model_count", 0);
        summary = text(total + " total installations     " + active + " active (90 days)     " + modelCount + " models",
                13, ACCENT, true);
        LinearLayout.LayoutParams sm = new LinearLayout.LayoutParams(-1, -2); sm.topMargin = dp(16);
        root.addView(summary, sm);

        LinearLayout controls = new LinearLayout(this);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        search = new EditText(this);
        search.setSingleLine(true);
        search.setTextColor(Color.WHITE);
        search.setHintTextColor(0xFFAAA1B8);
        search.setHint("Search model, manufacturer, version or ID");
        search.setTextSize(13);
        search.setPadding(dp(12), 0, dp(12), 0);
        search.setBackground(panel(SURFACE, 0xFF55436F, 13));
        controls.addView(search, new LinearLayout.LayoutParams(0, dp(48), 1));
        TextView refresh = action("↻");
        LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(dp(48), dp(48)); rp.leftMargin = dp(8);
        controls.addView(refresh, rp);
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.topMargin = dp(13);
        root.addView(controls, cp);
        refresh.setOnClickListener(v -> loadDashboard(null));

        status = text("Loading device records…", 11, 0xFFBDB5CC, false);
        LinearLayout.LayoutParams st = new LinearLayout.LayoutParams(-1, -2); st.topMargin = dp(10);
        root.addView(status, st);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        rows = new LinearLayout(this);
        rows.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams list = new LinearLayout.LayoutParams(-1, 0, 1); list.topMargin = dp(9);
        root.addView(scroll, list);
        scroll.addView(rows);
        search.addTextChangedListener(new TextWatcher() {
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
            public void onTextChanged(CharSequence s, int start, int before, int count) { renderDevices(); }
            public void afterTextChanged(Editable e) {}
        });
        devices = data.optJSONArray("devices");
        if (devices == null) devices = new JSONArray();
        status.setText("Owner authenticated · " + devices.length() + " device records");
        renderDevices();
    }

    private void loadDashboard(Runnable done) {
        new Thread(() -> {
            JSONObject result = null; String error = null;
            try {
                if (ownerSession.isEmpty()) {
                    JSONObject login = new JSONObject();
                    login.put("action", "admin_login");
                    login.put("owner_password", ownerPassword);
                    JSONObject auth = request(login);
                    ownerSession = auth.optString("owner_session", "");
                    if (!auth.optBoolean("ok", false) || ownerSession.isEmpty())
                        throw new IllegalStateException(auth.optString("error", "Owner authentication failed."));
                    ownerPassword = "";
                }
                JSONObject payload = new JSONObject();
                payload.put("action", "admin_list");
                payload.put("owner_session", ownerSession);
                result = request(payload);
                if (!result.optBoolean("ok", false))
                    error = result.optString("error", "Could not load device records.");
            } catch (Exception e) {
                error = e.getMessage() == null ? "Could not connect to the device service." : e.getMessage();
                if (error.toLowerCase(Locale.ROOT).contains("session") ||
                    error.toLowerCase(Locale.ROOT).contains("owner authentication")) ownerSession = "";
            }
            final JSONObject response = result; final String problem = error;
            main.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (problem != null) {
                    if (status != null) status.setText(problem);
                    if (root != null && summary == null) Toast.makeText(this, problem, Toast.LENGTH_LONG).show();
                } else {
                    if (root == null || rows == null) buildDashboard(response);
                    else {
                        summary.setText(response.optInt("total_devices", 0) + " total installations     "
                                + response.optInt("active_90_days", 0) + " active (90 days)     "
                                + response.optInt("model_count", 0) + " models");
                        devices = response.optJSONArray("devices");
                        if (devices == null) devices = new JSONArray();
                        status.setText("Owner authenticated · " + devices.length() + " device records");
                        renderDevices();
                    }
                }
                if (done != null) done.run();
            });
        }, "grimy-owner-dashboard").start();
    }

    private void renderDevices() {
        if (rows == null) return;
        rows.removeAllViews();
        String q = search == null ? "" : search.getText().toString().trim().toLowerCase(Locale.ROOT);
        int shown = 0;
        for (int i = 0; i < devices.length(); i++) {
            JSONObject d = devices.optJSONObject(i); if (d == null) continue;
            String id = d.optString("installation_id", "");
            String manufacturer = d.optString("manufacturer", "Unknown");
            String model = d.optString("model", "Android device");
            String android = d.optString("android_version", "Unknown");
            String app = d.optString("app_version", "Unknown");
            String seen = d.optString("last_seen", "Unknown");
            String haystack = (id + " " + manufacturer + " " + model + " " + android + " " + app).toLowerCase(Locale.ROOT);
            if (!haystack.contains(q)) continue;
            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(14), dp(13), dp(14), dp(12));
            card.setBackground(panel(SURFACE, 0xFF40334F, 16));
            card.addView(text(manufacturer + " " + model, 15, Color.WHITE, true));
            card.addView(text("Android " + android + " · App " + app + " · SDK " + d.optInt("sdk_int"),
                    12, ACCENT, true));
            card.addView(text("Last seen: " + seen, 10, 0xFFBDB5CC, false));
            card.addView(text("Installation: " + (id.length() > 12 ? id.substring(0, 8) + "…" + id.substring(id.length()-4) : id),
                    10, 0xFF938BA2, false));
            TextView remove = action("REMOVE DEVICE RECORD");
            LinearLayout.LayoutParams rp = new LinearLayout.LayoutParams(-1, dp(40)); rp.topMargin = dp(9);
            card.addView(remove, rp);
            remove.setOnClickListener(v -> new AlertDialog.Builder(this)
                    .setTitle("Remove this device record?")
                    .setMessage("This removes the installation from the directory. If the app remains installed, it may register again later.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Remove", (dialog, which) -> deleteDevice(id)));
            LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2); cp.bottomMargin = dp(9);
            rows.addView(card, cp); shown++;
        }
        if (shown == 0) {
            TextView empty = text(q.isEmpty() ? "No device installations are recorded yet." : "No matching devices.", 13, 0xFFBDB5CC, false);
            empty.setGravity(Gravity.CENTER); empty.setPadding(dp(8), dp(30), dp(8), dp(30));
            rows.addView(empty);
        }
    }

    private void deleteDevice(String id) {
        new Thread(() -> {
            String error = null;
            try {
                JSONObject p = new JSONObject(); p.put("action", "admin_delete");
                p.put("owner_session", ownerSession); p.put("installation_id", id);
                JSONObject r = request(p);
                if (!r.optBoolean("ok", false)) error = r.optString("error", "Could not remove device.");
            } catch (Exception e) { error = e.getMessage(); }
            final String problem = error;
            main.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                if (problem != null) Toast.makeText(this, problem, Toast.LENGTH_LONG).show();
                else { Toast.makeText(this, "Device record removed", Toast.LENGTH_SHORT).show(); loadDashboard(null); }
            });
        }, "grimy-device-remove").start();
    }

    private TextView text(String s, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        return t;
    }
    private TextView action(String s) {
        TextView t = text(s, 12, Color.WHITE, true); t.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable(); bg.setColor(0xFF292137);
        bg.setCornerRadius(dp(13)); bg.setStroke(dp(1), 0xFF655079); t.setBackground(bg);
        t.setClickable(true); t.setFocusable(true); return t;
    }
    private GradientDrawable panel(int color, int stroke, int radius) {
        GradientDrawable d = new GradientDrawable(); d.setColor(color);
        d.setCornerRadius(dp(radius)); d.setStroke(dp(1), stroke); return d;
    }
    private int dp(float v) { return (int)(v * getResources().getDisplayMetrics().density + 0.5f); }
}
