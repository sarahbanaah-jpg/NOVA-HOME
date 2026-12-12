package com.novahome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.LinearLayout;\nimport android.widget.ImageView;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** NEXORA NEXUS authentication backed by Supabase Auth. */
public final class LoginActivity extends Activity {
    private static final String BASE = "https://grdiscsxmmhlyoaxjnko.supabase.co";
    private static final String API_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
    private static final int BG = 0xFF050509, PANEL = 0xFF15121D, PINK = 0xFFFF27C8;
    private static final int WHITE = 0xFFF5F3FA, MUTED = 0xFFAAA5B5;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private EditText emailField, passwordField;
    private TextView status, signIn, createAccount, reset;
    private boolean busy;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildUi();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_VERTICAL);
        page.setPadding(dp(26), dp(28), dp(26), dp(28));
        page.setBackgroundColor(BG);
        scroll.addView(page);
        setContentView(scroll);

        TextView mark = label("◈", 54, PINK, true);
        mark.setGravity(Gravity.CENTER);
        page.addView(mark, new LinearLayout.LayoutParams(-1, dp(72)));
        TextView brand = label("NEXORA", 27, WHITE, true);
        brand.setGravity(Gravity.CENTER);
        page.addView(brand);
        TextView subbrand = label("N E X U S", 12, PINK, true);
        subbrand.setGravity(Gravity.CENTER);
        page.addView(subbrand);

        TextView heading = label("GRIMY CONNECT", 23, WHITE, true);
        LinearLayout.LayoutParams hp = params(-1, -2, 0, 9, 0);
        page.addView(heading, hp);
        TextView subtitle = label("Create an account or sign in to use GRIMY social and cloud services.", 14, MUTED, false);
        page.addView(subtitle, params(-1, -2, 0, 26, 0));

        emailField = field("Email address", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        page.addView(emailField, params(-1, 58, 0, 12, 0));
        passwordField = field("Password (at least 8 characters)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        page.addView(passwordField, params(-1, 58, 0, 12, 0));

        status = label("", 13, 0xFFFFA6D8, false);
        page.addView(status, params(-1, -2, 0, 6, 0));
        signIn = action("SIGN IN", true);
        page.addView(signIn, params(-1, 56, 0, 10, 0));
        signIn.setOnClickListener(v -> signIn());
        createAccount = action("CREATE ACCOUNT", false);
        page.addView(createAccount, params(-1, 56, 0, 12, 0));
        createAccount.setOnClickListener(v -> createAccount());

        reset = label("Forgot password?  Reset with email OTP", 14, PINK, true);
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(0, dp(12), 0, dp(12));
        reset.setClickable(true);
        page.addView(reset);
        reset.setOnClickListener(v -> requestPasswordReset());
    }

    private EditText field(String hint, int inputType) {
        EditText e = new EditText(this);
        e.setSingleLine(true);
        e.setTextSize(15);
        e.setTextColor(WHITE);
        e.setHintTextColor(0xFF858091);
        e.setHint(hint);
        e.setInputType(inputType);
        e.setPadding(dp(16), dp(10), dp(16), dp(10));
        e.setBackground(panel());
        return e;
    }

    private TextView action(String text, boolean primary) {
        TextView t = label(text, 14, primary ? BG : WHITE, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable d = new GradientDrawable();
        d.setCornerRadius(dp(16));
        if (primary) d.setColors(new int[]{0xFFFF4DCE, 0xFFB918F5});
        else { d.setColor(PANEL); d.setStroke(dp(1), 0xFF713A80); }
        t.setBackground(d);
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    private GradientDrawable panel() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(PANEL);
        d.setCornerRadius(dp(15));
        d.setStroke(dp(1), 0xFF55305F);
        return d;
    }

    private TextView label(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private LinearLayout.LayoutParams params(int w, int h, int left, int top, int right) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(w, h);
        p.leftMargin = dp(left); p.topMargin = dp(top); p.rightMargin = dp(right);
        return p;
    }

    private String email() { return emailField.getText().toString().trim(); }
    private String password() { return passwordField.getText().toString(); }

    private boolean validEmail() {
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email()).matches()) {
            emailField.setError("Enter a valid email address"); emailField.requestFocus(); return false;
        }
        return true;
    }

    private boolean validCredentials() {
        if (!validEmail()) return false;
        if (password().length() < 8) {
            passwordField.setError("Use at least 8 characters"); passwordField.requestFocus(); return false;
        }
        return true;
    }

    private void createAccount() {
        if (busy || !validCredentials()) return;
        JSONObject body = new JSONObject();
        try { body.put("email", email()); body.put("password", password()); }
        catch (Exception ignored) {}
        runRequest("Creating your NEXORA account…", () -> request("/auth/v1/signup", "POST", body, null), result -> {
            if (result.has("access_token")) {
                saveSession(result);
                openApp();
            } else {
                showOtpDialog("Verify your email", "Enter the 6-digit signup code sent to " + email(),
                        "signup", code -> verifyOtp("signup", email(), code, null));
                setStatus("Account created. Check your inbox and spam folder for the 6-digit code.");
            }
        });
    }

    private void signIn() {
        if (busy || !validCredentials()) return;
        JSONObject body = new JSONObject();
        try { body.put("email", email()); body.put("password", password()); }
        catch (Exception ignored) {}
        String path = "/auth/v1/token?grant_type=password";
        runRequest("Signing in securely…", () -> request(path, "POST", body, null), result -> {
            if (result.has("access_token")) {
                saveSession(result);
                openApp();
            } else setStatus("Sign-in did not return a session. Check your details or verify your email first.");
        }, error -> {
            if (error.contains("email_not_confirmed")) {
                setStatus("Your email is not verified yet. Request a fresh code.");
                showOtpDialog("Verify your email", "Enter the 6-digit signup code sent to " + email(),
                        "signup", code -> verifyOtp("signup", email(), code, null));
            } else setStatus(humanError(error));
        });
    }

    private void requestPasswordReset() {
        if (busy || !validEmail()) return;
        JSONObject body = new JSONObject();
        try { body.put("email", email()); }
        catch (Exception ignored) {}
        runRequest("Requesting password reset code…", () -> request("/auth/v1/recover", "POST", body, null), result -> {
            setStatus("If this address has an account, a password reset code has been requested. Check inbox and spam.");
            showOtpDialog("Password reset code", "Enter the 6-digit recovery code sent to " + email(),
                    "recovery", code -> verifyOtp("recovery", email(), code, null));
        });
    }

    private void verifyOtp(String type, String address, String code, String ignored) {
        JSONObject body = new JSONObject();
        try { body.put("type", type); body.put("email", address); body.put("token", code); }
        catch (Exception ignoredError) {}
        runRequest("Verifying code…", () -> request("/auth/v1/verify", "POST", body, null), result -> {
            if ("recovery".equals(type)) {
                String recoveryToken = result.optString("access_token", "");
                if (recoveryToken.isEmpty()) { setStatus("Code verified, but the recovery session was missing. Request a new code."); return; }
                showNewPasswordDialog(recoveryToken);
            } else {
                if (result.has("access_token")) saveSession(result);
                setStatus("Email verified successfully. You can now sign in.");
                passwordField.setText("");
                if (result.has("access_token")) openApp();
            }
        }, error -> setStatus(humanError(error) + " You can request a new code."));
    }

    private void showOtpDialog(String title, String message, String type, OtpAction action) {
        EditText code = field("6-digit email code", InputType.TYPE_CLASS_NUMBER);
        code.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(6)});
        LinearLayout wrap = new LinearLayout(this);
        wrap.setPadding(dp(22), dp(8), dp(22), 0);
        wrap.addView(code, new LinearLayout.LayoutParams(-1, dp(56)));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setView(wrap).setNegativeButton("CANCEL", null)
                .setPositiveButton("VERIFY", null).setNeutralButton("RESEND CODE", null).create();
        dialog.setOnShowListener(v -> {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
                String value = code.getText().toString().trim();
                if (value.length() != 6) { code.setError("Enter all 6 digits"); return; }
                dialog.dismiss(); action.run(value);
            });
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener(b -> {
                resendCode(type, addressForDialog(message));
            });
        });
        dialog.show();
    }

    private String addressForDialog(String ignored) { return email(); }

    private void resendCode(String type, String address) {
        JSONObject body = new JSONObject();
        String path;
        try {
            body.put("email", address);
            if ("recovery".equals(type)) {
                path = "/auth/v1/recover";
            } else {
                body.put("type", "signup");
                path = "/auth/v1/resend";
            }
        } catch (Exception ignored) { return; }
        runRequest("Requesting another code…", () -> request(path, "POST", body, null),
                result -> setStatus("A new code request was accepted. Check inbox and spam."));
    }

    private void showNewPasswordDialog(String recoveryToken) {
        EditText first = field("New password (at least 8 characters)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        EditText second = field("Confirm new password", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        LinearLayout wrap = new LinearLayout(this); wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(dp(22), dp(8), dp(22), 0);
        wrap.addView(first, new LinearLayout.LayoutParams(-1, dp(56)));
        wrap.addView(second, params(-1, 56, 0, 10, 0));
        AlertDialog dialog = new AlertDialog.Builder(this).setTitle("Create a new password")
                .setView(wrap).setNegativeButton("CANCEL", null).setPositiveButton("UPDATE PASSWORD", null).create();
        dialog.setOnShowListener(v -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(b -> {
            String a = first.getText().toString(), c = second.getText().toString();
            if (a.length() < 8) { first.setError("Use at least 8 characters"); return; }
            if (!a.equals(c)) { second.setError("Passwords do not match"); return; }
            dialog.dismiss();
            JSONObject payload = new JSONObject();
            try { payload.put("password", a); } catch (Exception ignored) {}
            runRequest("Updating password…", () -> request("/auth/v1/user", "PUT", payload, recoveryToken),
                    result -> setStatus("Password updated. Sign in with your new password."),
                    error -> setStatus(humanError(error)));
        }));
        dialog.show();
    }

    private JSONObject request(String path, String method, JSONObject body, String bearer) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(BASE + path).openConnection();
        try {
            c.setRequestMethod(method); c.setConnectTimeout(20000); c.setReadTimeout(30000);
            c.setRequestProperty("apikey", API_KEY);
            c.setRequestProperty("Authorization", "Bearer " + (bearer == null || bearer.isEmpty() ? API_KEY : bearer));
            c.setRequestProperty("Content-Type", "application/json");
            c.setRequestProperty("Accept", "application/json");
            if (body != null) {
                c.setDoOutput(true);
                try (OutputStream out = c.getOutputStream()) { out.write(body.toString().getBytes("UTF-8")); }
            }
            int code = c.getResponseCode();
            InputStream in = code >= 400 ? c.getErrorStream() : c.getInputStream();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            if (in != null) try (InputStream stream = in) {
                byte[] buffer = new byte[4096]; int n;
                while ((n = stream.read(buffer)) != -1) bytes.write(buffer, 0, n);
            }
            String raw = bytes.toString("UTF-8");
            JSONObject json = raw.isEmpty() ? new JSONObject() : new JSONObject(raw);
            if (code < 200 || code >= 300) throw new AuthException(json.optString("msg", json.optString("message", json.optString("error_description", json.optString("error", "Request failed (" + code + ")")))));
            return json;
        } finally { c.disconnect(); }
    }

    private void runRequest(String progress, Request request, Success success) {
        runRequest(progress, request, success, error -> setStatus(humanError(error)));
    }

    private void runRequest(String progress, Request request, Success success, Failure failure) {
        setBusy(true, progress);
        io.execute(() -> {
            try {
                JSONObject result = request.run();
                runOnUiThread(() -> { setBusy(false, ""); success.run(result); });
            } catch (Exception e) {
                String error = e.getMessage() == null ? "Request failed" : e.getMessage();
                runOnUiThread(() -> { setBusy(false, ""); failure.run(error); });
            }
        });
    }

    private void saveSession(JSONObject result) {
        String access = result.optString("access_token", "");
        String userId = result.optJSONObject("user") == null ? "" : result.optJSONObject("user").optString("id", "");
        android.content.SharedPreferences.Editor editor = getSharedPreferences("grimy_suite", MODE_PRIVATE).edit();
        editor.putString("access_token", access);
        editor.putString("user_id", userId);
        editor.putString("email", email());
        editor.putString("username", email().split("@")[0]);
        editor.apply();
    }

    private void openApp() {
        startActivity(new android.content.Intent(this, LauncherActivity.class));
        finish();
    }

    private String humanError(String error) {
        String s = error == null ? "" : error.toLowerCase();
        if (s.contains("invalid login credentials")) return "Email or password is incorrect.";
        if (s.contains("email not confirmed")) return "Verify your email before signing in.";
        if (s.contains("already registered") || s.contains("user already registered")) return "This email already has an account. Sign in or reset its password.";
        if (s.contains("weak_password") || s.contains("password should")) return "Choose a stronger password (at least 8 characters).";
        if (s.contains("rate limit")) return "Too many requests. Wait a few minutes and try again.";
        if (s.contains("network") || s.contains("unable to resolve")) return "Network error. Check your internet connection.";
        return error == null || error.isEmpty() ? "Something went wrong. Please try again." : error;
    }

    private void setStatus(String value) { if (status != null) status.setText(value); }
    private void setBusy(boolean value, String message) {
        busy = value; setStatus(message);
        if (signIn != null) { signIn.setEnabled(!value); signIn.setAlpha(value ? .55f : 1f); }
        if (createAccount != null) { createAccount.setEnabled(!value); createAccount.setAlpha(value ? .55f : 1f); }
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
    @Override protected void onDestroy() { io.shutdownNow(); super.onDestroy(); }

    private interface Request { JSONObject run() throws Exception; }
    private interface Success { void run(JSONObject result); }
    private interface Failure { void run(String error); }
    private interface OtpAction { void run(String code); }
    private static final class AuthException extends Exception { AuthException(String message) { super(message); } }
}
