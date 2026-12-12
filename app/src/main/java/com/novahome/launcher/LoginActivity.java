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

import org.json.JSONObject;

public class LoginActivity extends Activity {
    private static final int BG = 0xFF080A12;
    private static final int GOLD = 0xFFE8C56A;
    private EditText emailField, passwordField;
    private TextView status, signIn, createAccount, reset;
    private boolean busy;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        if (SupabaseAuth.hasSession(this)) {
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

        reset = label("Forgot password?", 14, GOLD, true);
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

    private String email() { return emailField.getText().toString().trim(); }
    private String password() { return passwordField.getText().toString(); }

    private boolean valid(boolean requirePassword) {
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email()).matches()) {
            emailField.setError("Enter a valid email address");
            emailField.requestFocus();
            return false;
        }
        if (requirePassword && password().length() < 6) {
            passwordField.setError("Password must contain at least 6 characters");
            passwordField.requestFocus();
            return false;
        }
        return true;
    }

    private void signIn() {
        if (busy || !valid(true)) return;
        final String enteredEmail = email();
        final String enteredPassword = password();
        setBusy(true, "Signing in securely…");
        SupabaseAuth.run(() -> SupabaseAuth.signIn(enteredEmail, enteredPassword, this), (result, error) -> {
            if (isFinishing() || isDestroyed()) return;
            if (error != null) setBusy(false, error);
            else openApp();
        });
    }

    private void createAccount() {
        if (busy || !valid(true)) return;
        final String enteredEmail = email();
        final String enteredPassword = password();
        setBusy(true, "Creating your account…");
        SupabaseAuth.run(() -> SupabaseAuth.signUp(enteredEmail, enteredPassword, this), (result, error) -> {
            if (isFinishing() || isDestroyed()) return;
            if (error != null) setBusy(false, error);
            else if (result != null && result.has("access_token")) openApp();
            else setBusy(false, "Account created. Check your inbox for the Supabase verification email, then sign in.");
        });
    }

    private void resetPassword() {
        if (busy || !valid(false)) return;
        final String enteredEmail = email();
        setBusy(true, "Sending password reset email…");
        SupabaseAuth.run(() -> SupabaseAuth.resetPassword(enteredEmail), (result, error) -> {
            if (isFinishing() || isDestroyed()) return;
            setBusy(false, error == null
                    ? "If an account exists for this email, a password reset email has been sent."
                    : error);
        });
    }

    private void setBusy(boolean value, String message) {
        busy = value;
        status.setText(message == null ? "" : message);
        signIn.setEnabled(!value);
        createAccount.setEnabled(!value);
        reset.setEnabled(!value);
        signIn.setAlpha(value ? 0.55f : 1f);
        createAccount.setAlpha(value ? 0.55f : 1f);
    }

    private void openApp() {
        startActivity(new android.content.Intent(this, LauncherActivity.class));
        finish();
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
