package com.novahome.launcher;

import android.Manifest;
import android.accessibilityservice.AccessibilityService;
import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Locale;

/** Orbit assistant — Lexington terms open via OrbitTermsActivity. */
public class OrbitActivity extends Activity implements TextToSpeech.OnInitListener {
    private static final int REQ_SPEECH = 7101;
    private static final int REQ_MIC = 7102;
    private final Handler main = new Handler(Looper.getMainLooper());
    private LinearLayout chatLog;
    private ScrollView scroll;
    private EditText input;
    private TextView sendBtn, micBtn, statusLine;
    private TextToSpeech tts;
    private boolean ttsReady;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF030712);
        getWindow().setNavigationBarColor(0xFF030712);
        tts = new TextToSpeech(this, this);
        buildUi();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF030712);
        root.setPadding(dp(14), dp(32), dp(14), dp(10));
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = chip("←", false);
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(10), 0, 0, 0);
        titles.addView(label("ORBIT", 22, 0xFF5CE1FF, true));
        titles.addView(label("Created by Lexington · Jarvis-style", 12, 0xFF7A8BA8, false));
        header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        TextView perms = chip("SETUP", false);
        perms.setOnClickListener(v -> showPermissionHub());
        header.addView(perms, new LinearLayout.LayoutParams(dp(64), dp(42)));
        root.addView(header);

        statusLine = label(statusText(), 12, 0xFF5CE1FF, false);
        statusLine.setPadding(0, dp(8), 0, dp(4));
        root.addView(statusLine);

        HorizontalScrollView chipsScroll = new HorizontalScrollView(this);
        chipsScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setPadding(0, dp(8), 0, dp(4));
        String[][] actions = {
                {"Battery", "battery"}, {"Torch", "toggle flashlight"},
                {"Play", "play music"}, {"Pause", "pause music"},
                {"Bright+", "brightness up"}, {"WhatsApp", "open whatsapp"},
                {"Home", "go home"}, {"Help", "what can you do"}
        };
        for (String[] a : actions) {
            TextView c = chip(a[0], false);
            c.setPadding(dp(12), dp(8), dp(12), dp(8));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-2, -2);
            lp.rightMargin = dp(8);
            chips.addView(c, lp);
            final String cmd = a[1];
            c.setOnClickListener(v -> { input.setText(cmd); send(); });
        }
        chipsScroll.addView(chips);
        root.addView(chipsScroll);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        chatLog = new LinearLayout(this);
        chatLog.setOrientation(LinearLayout.VERTICAL);
        chatLog.setPadding(0, dp(10), 0, dp(10));
        scroll.addView(chatLog);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        addBubble("Orbit", "Ready. Use SETUP for Accessibility. Commands work like Jarvis: open apps, torch, volume, brightness, timers, screen read, and more.", false);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, 0);
        micBtn = chip("MIC", true);
        row.addView(micBtn, new LinearLayout.LayoutParams(dp(56), dp(48)));
        micBtn.setOnClickListener(v -> startVoiceInput());
        input = new EditText(this);
        input.setHint("Command or question…");
        input.setHintTextColor(0xFF5A6A80);
        input.setTextColor(Color.WHITE);
        input.setTextSize(15);
        input.setBackground(rounded(0xFF0C1220, 0x445CE1FF, 18));
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(0, -2, 1);
        ip.leftMargin = dp(8);
        row.addView(input, ip);
        sendBtn = chip("Send", true);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(72), dp(48));
        sp.leftMargin = dp(8);
        row.addView(sendBtn, sp);
        sendBtn.setOnClickListener(v -> send());
        root.addView(row);
    }

    private String statusText() {
        boolean a11y = false;
        try { a11y = OrbitAccessibilityService.isConnected(); } catch (Throwable ignored) {}
        return "● " + (a11y ? "Phone control ON" : "Phone control OFF — tap SETUP");
    }

    @Override protected void onResume() {
        super.onResume();
        if (statusLine != null) statusLine.setText(statusText());
    }

    @Override public void onInit(int status) {
        ttsReady = status == TextToSpeech.SUCCESS;
        if (ttsReady && tts != null) tts.setLanguage(Locale.getDefault());
    }

    private void startVoiceInput() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        try {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault());
            intent.putExtra(RecognizerIntent.EXTRA_PROMPT, "Listening…");
            startActivityForResult(intent, REQ_SPEECH);
        } catch (Exception e) { toast("Speech not available."); }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC && grantResults.length > 0 && grantResults[0] == android.content.pm.PackageManager.PERMISSION_GRANTED)
            startVoiceInput();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SPEECH && resultCode == RESULT_OK && data != null) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) { input.setText(results.get(0)); send(); }
        }
    }

    private void send() {
        String text = input.getText() == null ? "" : input.getText().toString().trim();
        if (text.isEmpty()) return;
        input.setText("");
        addBubble("You", text, true);
        String reply = handleLocal(text);
        addBubble("Orbit", reply, false);
        speak(reply);
    }

    private String handleLocal(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        if (lower.contains("what can you do") || lower.contains("help"))
            return "I can open apps, control torch, volume, media, brightness, timers, alarms, clipboard, dial, share, read the screen, and use Accessibility taps — Jarvis-style. Tap SETUP first.";
        if (lower.contains("whatsapp")) { openApp("com.whatsapp"); return "Opening WhatsApp."; }
        if (lower.contains("youtube")) { openApp("com.google.android.youtube"); return "Opening YouTube."; }
        if (lower.contains("chrome")) { openApp("com.android.chrome"); return "Opening Chrome."; }
        if (lower.contains("torch") || lower.contains("flashlight"))
            return "Enable Accessibility in SETUP for full torch control, or use your phone quick settings.";
        if (lower.contains("battery"))
            return "Check your status bar for battery, or enable full phone control in SETUP.";
        if (lower.contains("go home") || lower.equals("home")) {
            try {
                if (OrbitAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_HOME))
                    return "Going home.";
                return "Enable Accessibility in SETUP.";
            } catch (Throwable t) { return "Enable Accessibility in SETUP."; }
        }
        return "Got it. For full Jarvis control enable Accessibility in SETUP, then try commands like open WhatsApp, torch on, volume up, or read the screen.";
    }

    private void openApp(String pkg) {
        try {
            Intent i = getPackageManager().getLaunchIntentForPackage(pkg);
            if (i != null) startActivity(i);
            else toast("App not installed");
        } catch (Exception e) { toast("Could not open app"); }
    }

    private void showPermissionHub() {
        try {
            startActivity(new Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS));
        } catch (Exception e) { toast("Open Settings → Accessibility and enable Orbit."); }
    }

    private void speak(String text) {
        if (ttsReady && tts != null) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "orbit");
    }

    private TextView addBubble(String who, String text, boolean me) {
        TextView t = label((me ? "You: " : "Orbit: ") + text, 14, me ? 0xFFE8EEF8 : 0xFFD5DEEA, false);
        t.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(me ? 0xFF152033 : 0xFF0C1220);
        bg.setCornerRadius(dp(14));
        t.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(6);
        chatLog.addView(t, lp);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        return t;
    }

    private TextView label(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private TextView chip(String s, boolean primary) {
        TextView t = label(s, 13, primary ? 0xFF031018 : Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(rounded(primary ? 0xFF5CE1FF : 0xFF0C1220, 0x665CE1FF, 14));
        t.setClickable(true); t.setFocusable(true);
        return t;
    }

    private GradientDrawable rounded(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill); g.setCornerRadius(dp(radiusDp)); g.setStroke(dp(1), stroke);
        return g;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); tts = null; }
        super.onDestroy();
    }
}
