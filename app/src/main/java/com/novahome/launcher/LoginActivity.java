package com.novahome.launcher;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.InputType;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import com.google.firebase.auth.FirebaseAuth;

public class LoginActivity extends Activity {
    private static final int BG = 0xFF080A12;
    private static final int GOLD = 0xFFE8C56A;
    private FirebaseAuth auth;
    private EditText emailField;
    private EditText passwordField;
    private TextView status;
    private TextView signIn;
    private TextView createAccount;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        auth = FirebaseAuth.getInstance();
        if (auth.getCurrentUser() != null) {
            openApp();
            return;
        }
        buildUi();
    }

    private void buildUi() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER);
        page.setPadding(dp(26), dp(32), dp(26), dp(32));
        page.setBackgroundColor(BG);
        scroll.addView(page);
        setContentView(scroll);

        TextView brand = label("NEXORA", 30, GOLD, true);
        brand.setGravity(Gravity.CENTER);
        page.addView(brand);

        TextView heading = label("Welcome", 23, Color.WHITE, true);
        heading.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams hp = new LinearLayout.LayoutParams(-1, -2);
        hp.topMargin = dp(18);
        page.addView(heading, hp);

        TextView subtitle = label("Sign in or create an account to continue.", 14, 0xFFB9B7C2, false);
        subtitle.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sub = new LinearLayout.LayoutParams(-1, -2);
        sub.topMargin = dp(7);
        page.addView(subtitle, sub);

        emailField = field("Email address", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS);
        addField(page, emailField, 30);
        passwordField = field("Password (at least 6 characters)", InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        addField(page, passwordField, 12);

        status = label("", 13, 0xFFFFB4AB, false);
        LinearLayout.LayoutParams st = new LinearLayout.LayoutParams(-1, -2);
        st.topMargin = dp(10);
        page.addView(status, st);

        signIn = action("SIGN IN", true);
        LinearLayout.LayoutParams si = new LinearLayout.LayoutParams(-1, dp(54));
        si.topMargin = dp(18);
        page.addView(signIn, si);
        signIn.setOnClickListener(v -> signIn());

        createAccount = action("CREATE ACCOUNT", false);
        LinearLayout.LayoutParams ca = new LinearLayout.LayoutParams(-1, dp(54));
        ca.topMargin = dp(10);
        page.addView(createAccount, ca);
        createAccount.setOnClickListener(v -> createAccount());

        TextView reset = label("Forgot password?", 14, GOLD, true);
        reset.setGravity(Gravity.CENTER);
        reset.setPadding(0, dp(18), 0, dp(12));
        reset.setClickable(true);
        page.addView(reset);
        reset.setOnClickListener(v -> resetPassword());
    }

    private EditText field(String hint, int inputType) {
        EditText edit = new EditText(this);
        edit.setSingleLine(true);
        edit.setTextSize(15);
        edit.setTextColor(Color.WHITE);
        edit.setHintTextColor(0xFF858391);
        edit.setHint(hint);
        edit.setInputType(inputType);
        edit.setPadding(dp(16), dp(12), dp(16), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xFF171A24);
        bg.setCornerRadius(dp(14));
        bg.setStroke(dp(1), 0xFF343746);
        edit.setBackground(bg);
        return edit;
    }

    private void addField(LinearLayout page, EditText field, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(56));
        p.topMargin = dp(top);
        page.addView(field, p);
    }

    private TextView action(String text, boolean primary) {
        TextView view = label(text, 14, primary ? 0xFF17130A : Color.WHITE, true);
        view.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable();
        bg.setCornerRadius(dp(15));
        if (primary) bg.setColor(GOLD);
        else {
            bg.setColor(0xFF171A24);
            bg.setStroke(dp(1), 0xFF8C7543);
        }
        view.setBackground(bg);
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private TextView label(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(null, Typeface.BOLD);
        return view;
    }

    private void signIn() {
        String email = email();
        String password = password();
        if (!valid(email, password)) return;
        setBusy(true, "Signing in…");
        auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        com.google.firebase.auth.FirebaseUser user = auth.getCurrentUser();
                        if (user != null && "leonelsquare7@gmail.com".equalsIgnoreCase(user.getEmail())) {
                            user.reload().addOnCompleteListener(reload -> {
                                com.google.firebase.auth.FirebaseUser refreshed = auth.getCurrentUser();
                                if (refreshed != null && refreshed.isEmailVerified()) openApp();
                                else {
                                    if (refreshed != null) refreshed.sendEmailVerification();
                                    auth.signOut();
                                    setBusy(false, "Verify leonelsquare7@gmail.com using the email link, then sign in again to access admin tools.");
                                }
                            });
                        } else openApp();
                    } else setBusy(false, authError(task.getException(), "Sign-in failed."));
                });
    }

    private void createAccount() {
        String email = email();
        String password = password();
        if (!valid(email, password)) return;
        setBusy(true, "Creating your account…");
        auth.createUserWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    if (task.isSuccessful()) {
                        com.google.firebase.auth.FirebaseUser user = auth.getCurrentUser();
                        if (user != null) user.sendEmailVerification()
                                .addOnCompleteListener(verify -> {
                                    auth.signOut();
                                    setBusy(false, verify.isSuccessful()
                                            ? "Account created. Verify your email from the link we sent, then sign in."
                                            : "Account created, but verification email could not be sent. Try signing in and resend it.");
                                });
                        else setBusy(false, "Account created. Please sign in.");
                    } else setBusy(false, authError(task.getException(), "Account creation failed."));
                });
    }

    private void resetPassword() {
        String email = email();
        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailField.setError("Enter a valid email address first");
            emailField.requestFocus();
            return;
        }
        setBusy(true, "Sending password reset email…");
        auth.sendPasswordResetEmail(email)
                .addOnCompleteListener(this, task -> {
                    setBusy(false, task.isSuccessful()
                            ? "If an account exists for this address, a reset email has been sent."
                            : authError(task.getException(), "Could not send the reset email."));
                });
    }

    private String email() { return emailField.getText().toString().trim(); }
    private String password() { return passwordField.getText().toString(); }

    private boolean valid(String email, String password) {
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            emailField.setError("Enter a valid email address");
            emailField.requestFocus();
            return false;
        }
        if (password.length() < 6) {
            passwordField.setError("Password must contain at least 6 characters");
            passwordField.requestFocus();
            return false;
        }
        return true;
    }

    // Firebase's error code is more reliable than parsing localized exception text.
    // Never log or display the password or authentication token.
    private String authError(Exception error, String fallback) {
        if (error instanceof com.google.firebase.auth.FirebaseAuthException) {
            String code = ((com.google.firebase.auth.FirebaseAuthException) error).getErrorCode();
            if (code == null) code = "";
            switch (code) {
                case "ERROR_OPERATION_NOT_ALLOWED":
                case "OPERATION_NOT_ALLOWED":
                    return "Email/password sign-up is disabled in Firebase Authentication. The app owner must enable the Email/Password provider for project nova-6744d.";
                case "ERROR_EMAIL_ALREADY_IN_USE":
                case "EMAIL_EXISTS":
                    return "An account already uses this email. Choose SIGN IN or use Forgot password.";
                case "ERROR_INVALID_EMAIL":
                case "INVALID_EMAIL":
                    return "That email address is not valid. Check it and try again.";
                case "ERROR_WEAK_PASSWORD":
                case "WEAK_PASSWORD":
                    return "Choose a stronger password with at least 6 characters.";
                case "ERROR_NETWORK_REQUEST_FAILED":
                    return "Network connection failed. Check your internet and try again.";
                case "ERROR_TOO_MANY_REQUESTS":
                    return "Too many attempts. Wait a while before trying again.";
                case "ERROR_USER_DISABLED":
                    return "This account has been disabled. Contact the app administrator.";
                case "ERROR_INVALID_CREDENTIAL":
                case "ERROR_WRONG_PASSWORD":
                case "ERROR_USER_NOT_FOUND":
                    return "Email or password is incorrect. Check your details or create an account.";
                case "ERROR_INVALID_API_KEY":
                    return "Firebase configuration error: the API key for this app is invalid.";
                case "ERROR_APP_NOT_AUTHORIZED":
                    return "Firebase configuration error: this Android app is not authorized for the configured API key.";
                default:
                    return "Firebase error (" + code + "): " + safeMessage(error, fallback);
            }
        }
        return safeMessage(error, fallback);
    }

    private String safeMessage(Exception error, String fallback) {
        if (error == null || error.getMessage() == null || error.getMessage().trim().isEmpty()) return fallback;
        String raw = error.getMessage();
        String lower = raw.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("network")) return "Network error. Check your internet connection.";
        if (lower.contains("already in use")) return "An account already uses this email. Try signing in.";
        if (lower.contains("no user record")) return "No account was found for this email.";
        if (lower.contains("password is invalid") || lower.contains("invalid credential")) return "Email or password is incorrect.";
        if (lower.contains("weak-password")) return "Choose a stronger password with at least 6 characters.";
        return fallback + " " + raw;
    }

    private void setBusy(boolean value, String message) {
        if (status != null) status.setText(message == null ? "" : message);
        if (signIn != null) signIn.setEnabled(!value);
        if (createAccount != null) createAccount.setEnabled(!value);
        if (signIn != null) signIn.setAlpha(value ? 0.55f : 1f);
        if (createAccount != null) createAccount.setAlpha(value ? 0.55f : 1f);
    }

    private void openApp() {
        startActivity(new android.content.Intent(this, LauncherActivity.class));
        finish();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
