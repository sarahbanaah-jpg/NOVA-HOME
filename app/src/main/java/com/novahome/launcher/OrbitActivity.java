package com.novahome.launcher;

import android.Manifest;
import android.accessibilityservice.AccessibilityService;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentName;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraManager;
import android.media.AudioManager;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.AlarmClock;
import android.provider.Settings;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.InputType;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class OrbitActivity extends Activity implements TextToSpeech.OnInitListener {
    private static final String PREF = "orbit_prefs";
    private static final String KEY_DEVICE_ID = "orbit_device_id";
    private static final String KEY_VOICE = "orbit_voice_out";
    private static final String KEY_HANDS_FREE = "orbit_hands_free";
    private static final String KEY_TERMS = "orbit_terms_accepted_v1";
    private static final String SUPABASE_URL = "https://grdiscsxmmhlyoaxjnko.supabase.co";
    private static final String SUPABASE_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
    private static final int REQ_SPEECH = 7101;
    private static final int REQ_MIC = 7102;

    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<String[]> history = new ArrayList<>();
    private LinearLayout chatLog;
    private ScrollView scroll;
    private EditText input;
    private TextView sendBtn;
    private TextView micBtn;
    private TextView statusLine;
    private boolean busy;
    private boolean voiceOut = true;
    private boolean handsFree = false;
    private boolean torchOn = false;
    private TextToSpeech tts;
    private boolean ttsReady;
    private String deviceId;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF030712);
        getWindow().setNavigationBarColor(0xFF030712);
        deviceId = prefs().getString(KEY_DEVICE_ID, null);
        if (deviceId == null || deviceId.trim().isEmpty()) {
            deviceId = java.util.UUID.randomUUID().toString();
            prefs().edit().putString(KEY_DEVICE_ID, deviceId).apply();
        }
        voiceOut = prefs().getBoolean(KEY_VOICE, true);
        handsFree = prefs().getBoolean(KEY_HANDS_FREE, false);
        tts = new TextToSpeech(this, this);

        if (!prefs().getBoolean(KEY_TERMS, false)) {
            showOrbitTerms();
            return;
        }
        buildOrbitMain();
    }

    private void showOrbitTerms() {
        FrameLayout host = new FrameLayout(this);
        host.setBackgroundColor(0xFF030712);
        setContentView(host);

        ScrollView termsScroll = new ScrollView(this);
        termsScroll.setFillViewport(true);
        host.addView(termsScroll, new FrameLayout.LayoutParams(-1, -1));

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(36), dp(20), dp(28));
        termsScroll.addView(root);

        TextView brand = label("ORBIT", 26, 0xFF5CE1FF, true);
        brand.setLetterSpacing(0.16f);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand);

        TextView by = label("Created by Lexington", 13, 0xFF9B75FF, true);
        by.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams byp = new LinearLayout.LayoutParams(-1, -2);
        byp.topMargin = dp(6);
        root.addView(by, byp);

        TextView sub = label("Before you continue, please read and agree", 12, 0xFF7A8BA8, false);
        sub.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams sp0 = new LinearLayout.LayoutParams(-1, -2);
        sp0.topMargin = dp(8);
        root.addView(sub, sp0);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(16));
        card.setBackground(rounded(0xFF0C1220, 0x445CE1FF, 20));
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, -2);
        cp.topMargin = dp(22);
        root.addView(card, cp);

        String[] lines = new String[] {
                "Orbit is a phone assistant built by Lexington.",
                "",
                "What Orbit can do (Jarvis-style)",
                "• Open apps (WhatsApp, YouTube, Chrome, and more)",
                "• Voice commands and spoken replies",
                "• Torch / flashlight on or off",
                "• Volume and media play / pause / next",
                "• Brightness up or down",
                "• Set timers and alarms",
                "• Read text from the screen",
                "• Tap, type, scroll using Accessibility",
                "• Go Home, Back, open Recents",
                "• Clipboard, share, and dial",
                "• Floating bubble for quick access",
                "",
                "Accessibility",
                "Some actions need Android Accessibility permission. Orbit only uses it for commands you request. You can turn the service off anytime in system settings.",
                "",
                "Privacy & terms",
                "• You stay in control of every action",
                "• Mic is used only when you start listening",
                "• Do not use Orbit for harm, spam, or illegal activity",
                "• By tapping Agree you accept these instructions"
        };
        for (String line : lines) {
            boolean head = line.startsWith("What Orbit") || line.startsWith("Accessibility") || line.startsWith("Privacy");
            TextView t = label(line.isEmpty() ? " " : line, head ? 14 : 13, head ? 0xFF5CE1FF : 0xFFD5DEEA, head);
            t.setPadding(0, dp(line.isEmpty() ? 4 : 3), 0, dp(2));
            card.addView(t);
        }

        TextView agree = label("I AGREE — CONTINUE", 15, 0xFF031018, true);
        agree.setGravity(Gravity.CENTER);
        agree.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable ag = new GradientDrawable();
        ag.setColors(new int[]{0xFF5CE1FF, 0xFF9B75FF});
        ag.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
        ag.setCornerRadius(dp(18));
        agree.setBackground(ag);
        LinearLayout.LayoutParams ap = new LinearLayout.LayoutParams(-1, -2);
        ap.topMargin = dp(22);
        root.addView(agree, ap);
        agree.setOnClickListener(v -> {
            prefs().edit().putBoolean(KEY_TERMS, true).apply();
            buildOrbitMain();
        });

        TextView decline = label("Not now — go back", 13, 0xFF7A8BA8, false);
        decline.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(-1, -2);
        dlp.topMargin = dp(14);
        root.addView(decline, dlp);
        decline.setOnClickListener(v -> finish());

        root.setAlpha(0f);
        root.setTranslationY(dp(16));
        root.animate().alpha(1f).translationY(0f).setDuration(420)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.3f)).start();
    }

    private void buildOrbitMain() {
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
        TextView gear = chip("⚙", false);
        gear.setOnClickListener(v -> showBackendInfo());
        header.addView(gear, new LinearLayout.LayoutParams(dp(42), dp(42)));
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
                {"Bubble", "show floating bubble"}, {"Read", "read the screen"},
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
        addBubble("Orbit", "Welcome. Tap SETUP for Accessibility + Overlay. Say or type commands — Jarvis-style phone control is ready after you enable permissions.", false);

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
        input.setMaxLines(4);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) { send(); return true; }
            return false;
        });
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
