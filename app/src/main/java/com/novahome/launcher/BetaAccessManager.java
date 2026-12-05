package com.novahome.launcher;

import android.app.Activity;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

public final class BetaAccessManager {
    public interface Callback { void onResult(JSONObject result); }
    private static final String BASE = "https://grdiscsxmmhlyoaxjnko.supabase.co";
    private static final String KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
    private static final String PREF = "nova_beta_session";
    private final Activity activity;
    private final Handler main = new Handler(Looper.getMainLooper());

    public BetaAccessManager(Activity activity) { this.activity = activity; }

    public void restore(Callback callback) {
        new Thread(() -> {
            JSONObject result;
            try {
                if (activity.getSharedPreferences(PREF, 0).getString("access_token", "").isEmpty()) result = new JSONObject();
                else if (!ensureFreshSession()) { signOut(); result = error("Your session expired. Please sign in again."); }
                else result = invoke("status", new JSONObject());
            } catch (Exception e) { result = error(message(e)); }
            deliver(callback, result);
        }).start();
    }

    public void authenticate(String email, String password, boolean create, Callback callback) {
        new Thread(() -> {
            JSONObject result;
            try {
                JSONObject payload = new JSONObject();
                payload.put("email", email.trim().toLowerCase(Locale.ROOT));
                payload.put("password", password);
                String endpoint = create ? "/auth/v1/signup" : "/auth/v1/token?grant_type=password";
                result = request(endpoint, payload, null);
                String token = result.optString("access_token", "");
                if (!token.isEmpty()) {
                    activity.getSharedPreferences(PREF, 0).edit()
                        .putString("access_token", token)
                        .putString("refresh_token", result.optString("refresh_token", ""))
                        .putLong("expires_at", System.currentTimeMillis()/1000L + result.optLong("expires_in", 3600))
                        .putString("email", email.trim().toLowerCase(Locale.ROOT)).apply();
                    JSONObject status = invoke("status", new JSONObject());
                    if (status != null) result = status;
                    else result = error("Could not verify beta access. Check your connection and try again.");
                } else if (create && result.has("id")) {
                    result = error("Account created. Check your email for the confirmation link, then sign in.");
                    result.put("signup_pending", true);
                } else if (create) {
                    result = error("Account created if the address is eligible. Check your email for a confirmation link, then sign in.");
                    result.put("signup_pending", true);
                }
            } catch (Exception e) { result = error(message(e)); }
            deliver(callback, result);
        }).start();
    }

    public void call(String action, JSONObject extras, Callback callback) {
        new Thread(() -> {
            JSONObject result;
            try {
                if (!ensureFreshSession()) { signOut(); result = error("Your session expired. Please sign in again."); }
                else result = invoke(action, extras);
            } catch (Exception e) { result = error(message(e)); }
            if (result == null) result = error("Unable to contact the beta access service.");
            deliver(callback, result);
        }).start();
    }

    private boolean ensureFreshSession() throws Exception {
        android.content.SharedPreferences prefs = activity.getSharedPreferences(PREF, 0);
        if (prefs.getString("access_token", "").isEmpty()) return false;
        if (prefs.getLong("expires_at", 0) > System.currentTimeMillis()/1000L + 90) return true;
        String refresh = prefs.getString("refresh_token", "");
        if (refresh.isEmpty()) return false;
        JSONObject renewed = request("/auth/v1/token?grant_type=refresh_token", new JSONObject().put("refresh_token", refresh), null);
        String next = renewed.optString("access_token", "");
        if (next.isEmpty()) return false;
        prefs.edit().putString("access_token", next).putString("refresh_token", renewed.optString("refresh_token", refresh))
            .putLong("expires_at", System.currentTimeMillis()/1000L + renewed.optLong("expires_in", 3600)).apply();
        return true;
    }

    public void signOut() {
        activity.getSharedPreferences(PREF, 0).edit().clear().apply();
    }

    public boolean isSignedIn() {
        return !activity.getSharedPreferences(PREF, 0).getString("access_token", "").isEmpty();
    }

    private JSONObject invoke(String action, JSONObject extras) {
        try {
            JSONObject body = extras == null ? new JSONObject() : new JSONObject(extras.toString());
            body.put("action", action);
            body.put("device_hash", deviceHash());
            body.put("device_name", Build.MANUFACTURER + " " + Build.MODEL);
            String token = activity.getSharedPreferences(PREF, 0).getString("access_token", "");
            return request("/functions/v1/nova-beta-access", body, token);
        } catch (Exception e) { return error(message(e)); }
    }

    private JSONObject request(String path, JSONObject body, String bearer) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(BASE + path).openConnection();
        try {
            c.setRequestMethod("POST");
            c.setConnectTimeout(15000);
            c.setReadTimeout(20000);
            c.setDoOutput(true);
            c.setRequestProperty("apikey", KEY);
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("Accept", "application/json");
            if (bearer != null && !bearer.isEmpty()) c.setRequestProperty("Authorization", "Bearer " + bearer);
            byte[] bytes = body.toString().getBytes("UTF-8");
            try (OutputStream out = c.getOutputStream()) { out.write(bytes); }
            int status = c.getResponseCode();
            InputStream in = status >= 200 && status < 300 ? c.getInputStream() : c.getErrorStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            if (in != null) {
                byte[] buffer = new byte[4096]; int n;
                while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                in.close();
            }
            String text = out.toString("UTF-8");
            JSONObject result;
            try { result = text.isEmpty() ? new JSONObject() : new JSONObject(text); }
            catch (Exception ignored) { result = new JSONObject().put("error", "Unexpected server response."); }
            if (status < 200 || status >= 300) {
                if (!result.has("error")) result.put("error", "Request failed (HTTP " + status + ").");
                if (status == 401 && bearer != null) signOut();
            }
            return result;
        } finally { c.disconnect(); }
    }

    public String getAccessToken() { return activity.getSharedPreferences(PREF, 0).getString("access_token", ""); }

    public String deviceHash() throws Exception {
        String id = Settings.Secure.getString(activity.getContentResolver(), Settings.Secure.ANDROID_ID);
        byte[] digest = MessageDigest.getInstance("SHA-256").digest((activity.getPackageName() + ":" + id).getBytes("UTF-8"));
        StringBuilder hex = new StringBuilder();
        for (byte b : digest) hex.append(String.format(Locale.ROOT, "%02x", b & 0xff));
        return hex.toString();
    }

    private JSONObject error(String value) {
        try { return new JSONObject().put("error", value); }
        catch (Exception ignored) { return new JSONObject(); }
    }
    private String message(Exception e) {
        String s = e.getMessage();
        return s == null || s.isEmpty() ? "Network request failed." : s;
    }
    private void deliver(Callback callback, JSONObject result) {
        main.post(() -> callback.onResult(result == null ? error("No response.") : result));
    }
}
