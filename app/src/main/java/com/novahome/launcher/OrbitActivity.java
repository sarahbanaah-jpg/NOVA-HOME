package com.novahome.launcher;

import android.Manifest;
import android.accessibilityservice.AccessibilityService;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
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
import java.util.ArrayList;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Orbit — Jarvis-style male voice.
 * In-app SpeechRecognizer (no Google popup UI).
 * Continuous conversation with barge-in interrupt.
 */
public class OrbitActivity extends Activity implements TextToSpeech.OnInitListener {
    private static final int REQ_MIC = 7102;
    private static final String SUPABASE_URL = "https://grdiscsxmmhlyoaxjnko.supabase.co";
    private static final String SUPABASE_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService aiExecutor = Executors.newSingleThreadExecutor();
    private final ArrayList<JSONObject> aiHistory = new ArrayList<>();
    private String deviceId;
    private boolean aiRequestInProgress;
    private LinearLayout chatLog;
    private ScrollView scroll;
    private EditText input;
    private TextView sendBtn, micBtn, statusLine;
    private TextToSpeech tts;
    private boolean ttsReady;
    private boolean speaking;
    private SpeechRecognizer recognizer;
    private boolean listening;
    private boolean continuous;
    private boolean restartAfterTts;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF030712);
        getWindow().setNavigationBarColor(0xFF030712);
        tts = new TextToSpeech(this, this);
        android.content.SharedPreferences prefs =
                getSharedPreferences("grimi_ai", MODE_PRIVATE);
        deviceId = prefs.getString("device_id", null);
        if (deviceId == null || deviceId.trim().isEmpty()) {
            deviceId = UUID.randomUUID().toString();
            prefs.edit().putString("device_id", deviceId).apply();
        }
        buildUi();
        initRecognizer();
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
        titles.addView(label("Created by Lexington · Male Jarvis voice", 12, 0xFF7A8BA8, false));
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
        addBubble("Orbit",
                "At your service. Tap MIC for continuous Jarvis-style listening — male voice, no Google popup. Speak anytime to interrupt me.",
                false);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, 0);
        micBtn = chip("MIC", true);
        row.addView(micBtn, new LinearLayout.LayoutParams(dp(56), dp(48)));
        micBtn.setOnClickListener(v -> toggleListening());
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

    private void initRecognizer() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            toast("Speech recognition not available on this device.");
            return;
        }
        try {
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) {
                    listening = true;
                    updateMicUi();
                    setStatus("Listening…");
                }

                @Override public void onBeginningOfSpeech() {
                    interruptSpeech();
                    setStatus("Hearing you…");
                }

                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}

                @Override public void onEndOfSpeech() {
                    setStatus("Processing…");
                }

                @Override public void onError(int error) {
                    listening = false;
                    updateMicUi();
                    if (continuous && error != SpeechRecognizer.ERROR_CLIENT
                            && error != SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                        main.postDelayed(() -> {
                            if (continuous && !isFinishing()) startListeningInternal();
                        }, 400);
                    } else if (!continuous) {
                        setStatus(statusText());
                    }
                }

                @Override public void onResults(Bundle results) {
                    listening = false;
                    ArrayList<String> list = results != null
                            ? results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            : null;
                    if (list != null && !list.isEmpty()) {
                        String heard = list.get(0);
                        input.setText(heard);
                        sendFromVoice(heard);
                    } else if (continuous) {
                        main.postDelayed(() -> {
                            if (continuous && !isFinishing()) startListeningInternal();
                        }, 350);
                    } else {
                        updateMicUi();
                        setStatus(statusText());
                    }
                }

                @Override public void onPartialResults(Bundle partialResults) {
                    ArrayList<String> list = partialResults != null
                            ? partialResults.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            : null;
                    if (list != null && !list.isEmpty()) {
                        input.setHint(list.get(0));
                    }
                }

                @Override public void onEvent(int eventType, Bundle params) {}
            });
        } catch (Exception e) {
            toast("Could not start in-app mic: " + e.getMessage());
        }
    }

    private void toggleListening() {
        if (continuous || listening) {
            stopContinuous();
            setStatus("Mic off.");
            return;
        }
        if (!hasMicPermission()) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
            return;
        }
        continuous = true;
        restartAfterTts = true;
        interruptSpeech();
        startListeningInternal();
        speakJarvis("Yes?");
    }

    private void stopContinuous() {
        continuous = false;
        restartAfterTts = false;
        listening = false;
        try {
            if (recognizer != null) recognizer.cancel();
        } catch (Exception ignored) {}
        updateMicUi();
    }

    private void startListeningInternal() {
        if (recognizer == null) {
            initRecognizer();
            if (recognizer == null) return;
        }
        if (!hasMicPermission()) return;
        try {
            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.UK);
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true);
            intent.putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3);
            intent.putExtra(RecognizerIntent.EXTRA_CALLING_PACKAGE, getPackageName());
            intent.putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false);
            recognizer.startListening(intent);
            listening = true;
            updateMicUi();
            setStatus("Listening…");
        } catch (Exception e) {
            listening = false;
            continuous = false;
            updateMicUi();
            toast("Mic error: " + e.getMessage());
        }
    }

    private boolean hasMicPermission() {
        return Build.VERSION.SDK_INT < 23
                || checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
    }

    private void updateMicUi() {
        if (micBtn == null) return;
        if (continuous || listening) {
            micBtn.setText("ON");
            micBtn.setBackground(rounded(0xFFFF5CB8, 0x66FFFFFF, 14));
            micBtn.setTextColor(0xFF0A0612);
        } else {
            micBtn.setText("MIC");
            micBtn.setBackground(rounded(0xFF5CE1FF, 0x665CE1FF, 14));
            micBtn.setTextColor(0xFF031018);
        }
    }

    private void interruptSpeech() {
        if (tts != null) {
            try { tts.stop(); } catch (Exception ignored) {}
        }
        speaking = false;
    }

    private String statusText() {
        boolean a11y = false;
        try { a11y = OrbitAccessibilityService.isConnected(); } catch (Throwable ignored) {}
        return "● " + (a11y ? "Phone control ON" : "Phone control OFF — SETUP")
                + (continuous ? " · continuous" : "");
    }

    private void setStatus(String s) {
        if (statusLine != null) statusLine.setText(s);
    }

    @Override protected void onResume() {
        super.onResume();
        setStatus(statusText());
    }

    @Override public void onInit(int status) {
        ttsReady = status == TextToSpeech.SUCCESS;
        if (!ttsReady || tts == null) return;

        int lang = tts.setLanguage(Locale.UK);
        if (lang == TextToSpeech.LANG_MISSING_DATA || lang == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts.setLanguage(Locale.US);
        }
        applyMaleVoice();
        tts.setSpeechRate(0.90f);
        tts.setPitch(0.78f);

        if (Build.VERSION.SDK_INT >= 21) {
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String utteranceId) { speaking = true; }
                @Override public void onError(String utteranceId) {
                    speaking = false;
                    maybeResumeListen();
                }
                @Override public void onDone(String utteranceId) {
                    speaking = false;
                    maybeResumeListen();
                }
            });
        }
    }

    /** Prefer an explicit male English voice when the engine provides one. */
    private void applyMaleVoice() {
        if (Build.VERSION.SDK_INT < 21 || tts == null) return;
        try {
            java.util.Set<android.speech.tts.Voice> voices = tts.getVoices();
            if (voices == null || voices.isEmpty()) return;

            android.speech.tts.Voice best = null;
            int bestScore = -1;
            for (android.speech.tts.Voice v : voices) {
                if (v == null) continue;
                String name = v.getName() == null ? "" : v.getName().toLowerCase(Locale.ROOT);
                String loc = v.getLocale() == null ? "" : v.getLocale().toString().toLowerCase(Locale.ROOT);
                if (name.contains("female") || name.contains("woman") || name.contains("girl")
                        || name.contains("fiona") || name.contains("karen") || name.contains("moira")
                        || name.contains("tessa") || name.contains("samantha") || name.contains("serena")
                        || name.contains("#female")) {
                    continue;
                }
                int score = 0;
                if (loc.startsWith("en_gb") || loc.startsWith("en-gb")) score += 8;
                else if (loc.startsWith("en")) score += 5;
                else continue;

                if (name.contains("male") || name.contains("#male") || name.contains("man")) score += 12;
                if (name.contains("daniel") || name.contains("oliver") || name.contains("thomas")
                        || name.contains("james") || name.contains("john") || name.contains("rux")
                        || name.contains("gba") || name.contains("gbn") || name.contains("gbr")
                        || name.contains("sfg") || name.contains("tpd") || name.contains("iom")
                        || name.contains("diphone") || name.contains("x-m")) score += 6;
                if (!v.isNetworkConnectionRequired()) score += 2;
                if (v.getQuality() >= android.speech.tts.Voice.QUALITY_HIGH) score += 2;
                if (score > bestScore) {
                    bestScore = score;
                    best = v;
                }
            }
            if (best != null) {
                tts.setVoice(best);
            }
        } catch (Exception ignored) {}
    }

    private void maybeResumeListen() {
        if (continuous && restartAfterTts && !isFinishing()) {
            main.postDelayed(() -> {
                if (continuous && !isFinishing() && !speaking) startListeningInternal();
            }, 280);
        }
    }

    @Override public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_MIC && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            continuous = true;
            restartAfterTts = true;
            startListeningInternal();
            speakJarvis("Yes?");
        } else {
            toast("Microphone permission is required for Orbit voice.");
        }
    }

    private void send() {
        String text = input.getText() == null ? "" : input.getText().toString().trim();
        if (text.isEmpty()) return;
        input.setText("");
        input.setHint("Command or question…");
        sendFromVoice(text);
    }

    private void sendFromVoice(String text) {
        if (text == null || text.trim().isEmpty()) return;
        String cleaned = text.trim();
        cleaned = cleaned.replaceAll("(?i)^(hey\\s+)?(orbit|jarvis|ok\\s+orbit)[,\\s]*", "").trim();
        if (cleaned.isEmpty()) cleaned = text.trim();

        addBubble("You", cleaned, true);
        String reply = handleLocal(cleaned);
        if (reply != null && !reply.trim().isEmpty()) {
            addBubble("Orbit", reply, false);
            speakJarvis(reply);
        } else {
            askOrbitAI(cleaned);
        }
    }

    private boolean phoneControlOn() {
        try { return OrbitAccessibilityService.isConnected(); } catch (Throwable t) { return false; }
    }

    private String handleLocal(String text) {
        String lower = text.toLowerCase(Locale.ROOT);
        boolean a11y = phoneControlOn();

        if (lower.contains("stop listening") || lower.contains("mic off") || lower.equals("stop")) {
            stopContinuous();
            return "Microphone offline. Tap MIC when you need me again.";
        }
        if (lower.contains("enable") && (lower.contains("access") || lower.contains("it") || lower.contains("permission")))
            return a11y
                    ? "Confirmed. Phone control is already active. Try commands like open WhatsApp, go home, or read the screen."
                    : "Please open SETUP and turn on the Orbit accessibility service, then return here.";
        if (lower.contains("whatsapp")) { openApp("com.whatsapp"); return "Opening WhatsApp."; }
        if (lower.contains("youtube")) { openApp("com.google.android.youtube"); return "Opening YouTube."; }
        if (lower.contains("chrome")) { openApp("com.android.chrome"); return "Opening Chrome."; }
        if (lower.contains("torch") || lower.contains("flashlight"))
            return a11y ? "Torch commands are ready. Say torch on or torch off."
                    : "Torch control needs Accessibility — enable it in SETUP.";
        if (lower.contains("battery"))
            return "Check the status bar for battery level.";
        if (lower.contains("go home") || lower.equals("home")) {
            try {
                if (OrbitAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_HOME))
                    return "Returning home.";
                return "Enable Accessibility in SETUP first.";
            } catch (Throwable t) { return "Enable Accessibility in SETUP first."; }
        }
        return null; // General conversation is handled by the AI backend.
    }

    private void askOrbitAI(String prompt) {
        if (aiRequestInProgress) {
            toast("Orbit is still preparing a reply. Please wait.");
            return;
        }
        aiRequestInProgress = true;
        setStatus("Orbit is thinking…");
        JSONObject userMessage = new JSONObject();
        try {
            userMessage.put("role", "user");
            userMessage.put("content", prompt);
            aiHistory.add(userMessage);
            while (aiHistory.size() > 12) aiHistory.remove(0);
        } catch (Exception ignored) {}

        aiExecutor.execute(() -> {
            String answer = null;
            String error = null;
            HttpURLConnection connection = null;
            try {
                URL endpoint = new URL(SUPABASE_URL + "/functions/v1/grimi-ai");
                connection = (HttpURLConnection) endpoint.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(45000);
                connection.setDoOutput(true);
                connection.setUseCaches(false);
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                connection.setRequestProperty("Accept", "application/json");
                connection.setRequestProperty("apikey", SUPABASE_KEY);

                JSONObject payload = new JSONObject();
                payload.put("device_id", deviceId);
                payload.put("assistant", "orbit");
                JSONArray messages = new JSONArray();
                for (JSONObject item : aiHistory) messages.put(item);
                payload.put("messages", messages);

                try (OutputStream stream = connection.getOutputStream()) {
                    stream.write(payload.toString().getBytes(StandardCharsets.UTF_8));
                    stream.flush();
                }

                int code = connection.getResponseCode();
                InputStream responseStream = code >= 200 && code < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder body = new StringBuilder();
                if (responseStream != null) {
                    try (BufferedReader reader = new BufferedReader(
                            new InputStreamReader(responseStream, StandardCharsets.UTF_8))) {
                        String line;
                        while ((line = reader.readLine()) != null && body.length() < 100000) {
                            body.append(line);
                        }
                    }
                }
                JSONObject response = new JSONObject(body.toString());
                if (code < 200 || code >= 300) {
                    error = response.optString("error", "");
                    if (error.isEmpty()) error = code == 429
                            ? "The AI service has reached its provider or server usage limit."
                            : "Orbit's AI service returned HTTP " + code + ". Please try again.";
                } else {
                    answer = response.optString("answer", "").trim();
                    if (answer.isEmpty()) error = "Orbit received an empty AI response. Please try again.";
                }
            } catch (java.net.SocketTimeoutException e) {
                error = "Orbit's AI service timed out. Check your connection and try again.";
            } catch (Exception e) {
                error = "Orbit could not reach the AI service. Check your connection and try again.";
            } finally {
                if (connection != null) connection.disconnect();
            }

            final String finalAnswer = answer;
            final String finalError = error;
            main.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                aiRequestInProgress = false;
                if (finalAnswer != null && !finalAnswer.isEmpty()) {
                    try {
                        JSONObject assistantMessage = new JSONObject();
                        assistantMessage.put("role", "assistant");
                        assistantMessage.put("content", finalAnswer);
                        aiHistory.add(assistantMessage);
                        while (aiHistory.size() > 12) aiHistory.remove(0);
                    } catch (Exception ignored) {}
                    addBubble("Orbit", finalAnswer, false);
                    speakJarvis(finalAnswer);
                } else {
                    String message = finalError == null ? "Orbit could not respond. Please try again." : finalError;
                    addBubble("Orbit", message, false);
                    speakJarvis(message);
                }
                setStatus(statusText());
            });
        });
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

    private void speakJarvis(String text) {
        if (!ttsReady || tts == null || text == null || text.isEmpty()) {
            maybeResumeListen();
            return;
        }
        try {
            if (recognizer != null && listening) recognizer.stopListening();
        } catch (Exception ignored) {}
        listening = false;
        updateMicUi();

        if (Build.VERSION.SDK_INT >= 21) {
            Bundle params = new Bundle();
            params.putString(TextToSpeech.Engine.KEY_PARAM_UTTERANCE_ID, "orbit");
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, params, "orbit");
        } else {
            tts.speak(text, TextToSpeech.QUEUE_FLUSH, null);
            main.postDelayed(this::maybeResumeListen, Math.max(1200, text.length() * 55));
        }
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
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private TextView chip(String s, boolean primary) {
        TextView t = label(s, 13, primary ? 0xFF031018 : Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(rounded(primary ? 0xFF5CE1FF : 0xFF0C1220, 0x665CE1FF, 14));
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    private GradientDrawable rounded(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(fill);
        g.setCornerRadius(dp(radiusDp));
        g.setStroke(dp(1), stroke);
        return g;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (continuous) stopContinuous();
        interruptSpeech();
    }

    @Override
    protected void onDestroy() {
        stopContinuous();
        aiExecutor.shutdownNow();
        try {
            if (recognizer != null) {
                recognizer.destroy();
                recognizer = null;
            }
        } catch (Exception ignored) {}
        if (tts != null) {
            try { tts.stop(); tts.shutdown(); } catch (Exception ignored) {}
            tts = null;
        }
        super.onDestroy();
    }
}
