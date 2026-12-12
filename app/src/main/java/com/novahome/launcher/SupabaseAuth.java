package com.novahome.launcher;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.os.Handler;
import android.os.Looper;
import android.util.Base64;

import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.security.KeyStore;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

public final class SupabaseAuth {
    public static final String PROJECT_URL = "https://grdiscsxmmhlyoaxjnko.supabase.co";
    public static final String PUBLISHABLE_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
    private static final String PREFS = "nexora_supabase_session";
    private static final String SESSION = "encrypted_session";
    private static final String KEY_ALIAS = "nexora_supabase_session_key";
    private static final ExecutorService IO = Executors.newCachedThreadPool();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private SupabaseAuth() {}

    public interface Callback {
        void onComplete(JSONObject result, String error);
    }

    public static void run(Work work, Callback callback) {
        IO.execute(() -> {
            JSONObject result = null;
            String error = null;
            try { result = work.execute(); }
            catch (Exception e) { error = friendly(e); }
            final JSONObject value = result;
            final String problem = error;
            if (callback != null) MAIN.post(() -> callback.onComplete(value, problem));
        });
    }

    public interface Work { JSONObject execute() throws Exception; }

    public static JSONObject signUp(String email, String password, Context context) throws Exception {
        JSONObject body = new JSONObject();
        body.put("email", email);
        body.put("password", password);
        JSONObject response = request("/auth/v1/signup", "POST", body, null);
        JSONObject session = response.optJSONObject("session");
        if (session != null && session.has("access_token")) saveSessionFromResponse(context, response);
        return response;
    }

    public static JSONObject signIn(String email, String password, Context context) throws Exception {
        JSONObject body = new JSONObject();
        body.put("email", email);
        body.put("password", password);
        JSONObject response = request("/auth/v1/token?grant_type=password", "POST", body, null);
        saveSessionFromResponse(context, response);
        return response;
    }

    public static JSONObject resetPassword(String email) throws Exception {
        JSONObject body = new JSONObject();
        body.put("email", email);
        return request("/auth/v1/recover", "POST", body, null);
    }

    public static JSONObject currentUser(Context context) throws Exception {
        String token = getAccessToken(context);
        if (token == null) throw new IllegalStateException("Your session has expired. Please sign in again.");
        return request("/auth/v1/user", "GET", null, token);
    }

    public static String getAccessToken(Context context) throws Exception {
        JSONObject session = readSession(context);
        if (session == null) return null;
        long expires = session.optLong("expires_at", 0L);
        String access = session.optString("access_token", "");
        if (!access.isEmpty() && expires > System.currentTimeMillis() / 1000L + 120L) return access;
        String refresh = session.optString("refresh_token", "");
        if (refresh.isEmpty()) { clearSession(context); return null; }
        JSONObject body = new JSONObject();
        body.put("refresh_token", refresh);
        try {
            JSONObject renewed = request("/auth/v1/token?grant_type=refresh_token", "POST", body, null);
            saveSessionFromResponse(context, renewed);
            return renewed.optString("access_token", null);
        } catch (Exception e) {
            clearSession(context);
            throw e;
        }
    }

    public static boolean hasSession(Context context) {
        JSONObject session = readSession(context);
        return session != null && !session.optString("refresh_token", "").isEmpty();
    }

    public static String userEmail(Context context) {
        JSONObject session = readSession(context);
        return session == null ? "" : session.optString("email", "");
    }

    public static String userId(Context context) {
        JSONObject session = readSession(context);
        return session == null ? "" : session.optString("user_id", "");
    }

    public static boolean isAdmin(Context context) {
        return "leonelsquare7@gmail.com".equalsIgnoreCase(userEmail(context));
    }

    public static void signOut(Context context) {
        try {
            String token = getAccessToken(context);
            if (token != null) request("/auth/v1/logout", "POST", new JSONObject(), token);
        } catch (Exception ignored) { }
        clearSession(context);
    }

    public static JSONObject request(String path, String method, JSONObject body, String bearer) throws Exception {
        HttpURLConnection connection = (HttpURLConnection) new URL(PROJECT_URL + path).openConnection();
        try {
            connection.setRequestMethod(method);
            connection.setConnectTimeout(15000);
            connection.setReadTimeout(20000);
            connection.setRequestProperty("apikey", PUBLISHABLE_KEY);
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            if (bearer != null && !bearer.isEmpty()) connection.setRequestProperty("Authorization", "Bearer " + bearer);
            if (body != null) {
                connection.setDoOutput(true);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(body.toString().getBytes(StandardCharsets.UTF_8));
                }
            }
            int code = connection.getResponseCode();
            InputStream input = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            if (input != null) {
                byte[] buffer = new byte[4096];
                int count;
                while ((count = input.read(buffer)) != -1) bytes.write(buffer, 0, count);
                input.close();
            }
            String raw = bytes.toString("UTF-8");
            JSONObject result;
            try { result = raw.isEmpty() ? new JSONObject() : new JSONObject(raw); }
            catch (Exception e) { result = new JSONObject().put("message", raw); }
            if (code < 200 || code >= 300) {
                String message = result.optString("msg", result.optString("message",
                        result.optString("error_description", result.optString("error", "Request failed (HTTP " + code + ")."))));
                throw new AuthException(message, code);
            }
            return result;
        } finally {
            connection.disconnect();
        }
    }

    private static void saveSessionFromResponse(Context context, JSONObject response) throws Exception {
        if (context == null) return;
        String access = response.optString("access_token", "");
        String refresh = response.optString("refresh_token", "");
        JSONObject user = response.optJSONObject("user");
        if (user == null) user = response;
        if (access.isEmpty() || refresh.isEmpty()) return;
        JSONObject session = new JSONObject();
        session.put("access_token", access);
        session.put("refresh_token", refresh);
        session.put("user_id", user.optString("id", ""));
        session.put("email", user.optString("email", ""));
        long expiresAt = response.optLong("expires_at", 0L);
        if (expiresAt == 0L) expiresAt = System.currentTimeMillis() / 1000L + response.optLong("expires_in", 3600L);
        session.put("expires_at", expiresAt);
        String encrypted = encrypt(session.toString());
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(SESSION, encrypted).apply();
    }

    private static JSONObject readSession(Context context) {
        try {
            String encrypted = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(SESSION, null);
            if (encrypted == null || encrypted.isEmpty()) return null;
            return new JSONObject(decrypt(encrypted));
        } catch (Exception e) {
            clearSession(context);
            return null;
        }
    }

    private static void clearSession(Context context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().clear().apply();
    }

    private static SecretKey getKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(KEY_ALIAS)) return (SecretKey) store.getKey(KEY_ALIAS, null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    private static String encrypt(String plain) throws Exception {
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getKey());
        byte[] iv = cipher.getIV();
        byte[] encrypted = cipher.doFinal(plain.getBytes(StandardCharsets.UTF_8));
        byte[] combined = new byte[1 + iv.length + encrypted.length];
        combined[0] = (byte) iv.length;
        System.arraycopy(iv, 0, combined, 1, iv.length);
        System.arraycopy(encrypted, 0, combined, 1 + iv.length, encrypted.length);
        return Base64.encodeToString(combined, Base64.NO_WRAP);
    }

    private static String decrypt(String encoded) throws Exception {
        byte[] combined = Base64.decode(encoded, Base64.NO_WRAP);
        int ivLength = combined[0] & 0xFF;
        byte[] iv = new byte[ivLength];
        byte[] encrypted = new byte[combined.length - 1 - ivLength];
        System.arraycopy(combined, 1, iv, 0, ivLength);
        System.arraycopy(combined, 1 + ivLength, encrypted, 0, encrypted.length);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getKey(), new GCMParameterSpec(128, iv));
        return new String(cipher.doFinal(encrypted), StandardCharsets.UTF_8);
    }

    private static String friendly(Exception error) {
        if (error instanceof AuthException) {
            AuthException auth = (AuthException) error;
            String message = auth.getMessage() == null ? "" : auth.getMessage();
            String lower = message.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains("invalid login credentials")) return "Email or password is incorrect.";
            if (lower.contains("email not confirmed")) return "Please verify your email using the link we sent, then sign in.";
            if (lower.contains("user already registered") || lower.contains("already been registered")) return "An account already exists for this email. Please sign in.";
            if (lower.contains("password should be") || lower.contains("weak password")) return "Choose a stronger password.";
            if (lower.contains("rate limit")) return "Too many attempts. Please wait before trying again.";
            return message.isEmpty() ? "Authentication failed. Please try again." : message;
        }
        if (error instanceof java.net.UnknownHostException || error instanceof java.net.SocketTimeoutException)
            return "Could not connect to NEXORA. Check your internet connection and try again.";
        return error.getMessage() == null ? "Something went wrong. Please try again." : error.getMessage();
    }

    private static final class AuthException extends Exception {
        final int status;
        AuthException(String message, int status) { super(message); this.status = status; }
    }
}
