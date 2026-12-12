package com.novahome.launcher;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.RecognitionListener;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.speech.tts.UtteranceProgressListener;
import java.util.Locale;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.*;
import org.json.JSONArray;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.*;

public class GrimiAiActivity extends Activity {
    private static final String SUPABASE_URL = "https://grdiscsxmmhlyoaxjnko.supabase.co";
    private static final String SUPABASE_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
    private static final int BG = 0xFF080A12, PANEL = 0xFF151827, ACCENT = 0xFFB58CFF, GOLD = 0xFFE8C56A;
    private LinearLayout messages;
    private EditText input;
    private TextView status, quota;
    private Button send, mic;
    private final JSONArray history = new JSONArray();
    private SpeechRecognizer recognizer;
    private TextToSpeech tts;
    private boolean ttsReady = false;
    private String deviceId;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        SharedPreferences prefs = getSharedPreferences("grimi_ai", MODE_PRIVATE);
        deviceId = prefs.getString("device_id", null);
        if (deviceId == null) {
            deviceId = UUID.randomUUID().toString();
            prefs.edit().putString("device_id", deviceId).apply();
        }
        tts = new TextToSpeech(this, result -> {
            if (result == TextToSpeech.SUCCESS) {
                int languageResult = tts.setLanguage(Locale.US);
                if (languageResult != TextToSpeech.LANG_MISSING_DATA && languageResult != TextToSpeech.LANG_NOT_SUPPORTED) {
                    selectMaleEnglishVoice();
                    // A slightly slower, lower delivery is less clipped and less synthetic.
                    tts.setSpeechRate(0.94f);
                    tts.setPitch(0.96f);
                    ttsReady = true;
                }
            }
        });
        buildUi();
        addMessage("assistant", "Hello! I'm GRIMI AI. Ask me anything, or tap the microphone to speak.");
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(12), dp(16), dp(12));
        root.setBackgroundColor(BG);
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = label("‹", 34, Color.WHITE, true);
        header.addView(back, new LinearLayout.LayoutParams(dp(42), dp(48)));
        back.setOnClickListener(v -> finish());
        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        TextView title = label("GRIMI AI", 21, GOLD, true);
        TextView sub = label("YOUR NOVA HOME ASSISTANT", 10, 0xFFB6B8C8, false);
        titles.addView(title); titles.addView(sub);
        header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        root.addView(header);

        TextView orb = label("✦", 40, ACCENT, true);
        orb.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams orbP = new LinearLayout.LayoutParams(-1, dp(68));
        orbP.topMargin = dp(8);
        root.addView(orb, orbP);

        status = label("Ready when you are", 12, 0xFFB6B8C8, false);
        status.setGravity(Gravity.CENTER);
        root.addView(status);
        quota = label("Daily shared limits: 10 per device · 100 total", 10, 0xFF85899B, false);
        quota.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams qp = new LinearLayout.LayoutParams(-1, -2);
        qp.topMargin = dp(4);
        root.addView(quota, qp);

        ScrollView scroll = new ScrollView(this);
        messages = new LinearLayout(this);
        messages.setOrientation(LinearLayout.VERTICAL);
        messages.setPadding(0, dp(12), 0, dp(12));
        scroll.addView(messages);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, 0, 1);
        sp.topMargin = dp(10);
        root.addView(scroll, sp);

        LinearLayout composer = new LinearLayout(this);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        input = new EditText(this);
        input.setSingleLine(false);
        input.setMaxLines(3);
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(0xFF85899B);
        input.setHint("Message GRIMI AI…");
        input.setTextSize(15);
        input.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable field = new GradientDrawable();
        field.setColor(PANEL); field.setCornerRadius(dp(18));
        input.setBackground(field);
        composer.addView(input, new LinearLayout.LayoutParams(0, dp(52), 1));

        mic = new Button(this);
        mic.setText("🎙");
        composer.addView(mic, new LinearLayout.LayoutParams(dp(52), dp(52)));
        mic.setOnClickListener(v -> startVoice());
        send = new Button(this);
        send.setText("➤");
        composer.addView(send, new LinearLayout.LayoutParams(dp(54), dp(52)));
        send.setOnClickListener(v -> submit());
        root.addView(composer);
    }

    private void addMessage(String role, String content) {
        LinearLayout messageBlock = new LinearLayout(this);
        messageBlock.setOrientation(LinearLayout.VERTICAL);
        TextView bubble = label((role.equals("assistant") ? "GRIMI  " : "YOU  ") + content, 14,
                role.equals("assistant") ? 0xFFF2F1F8 : Color.WHITE, false);
        bubble.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(role.equals("assistant") ? PANEL : 0xFF28203C);
        bg.setCornerRadius(dp(16));
        bubble.setBackground(bg);
        messageBlock.addView(bubble, new LinearLayout.LayoutParams(-1, -2));
        if (role.equals("assistant")) {
            Button speakButton = new Button(this);
            speakButton.setText("▶ Speak");
            speakButton.setOnClickListener(v -> speakAnswer(content, speakButton));
            LinearLayout.LayoutParams speakParams = new LinearLayout.LayoutParams(-2, dp(44));
            speakParams.gravity = Gravity.END;
            messageBlock.addView(speakButton, speakParams);
        }
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(9);
        messages.addView(messageBlock, p);
    }

    private void submit() {
        String prompt = input.getText().toString().trim();
        if (prompt.isEmpty()) return;
        input.setText("");
        ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(input.getWindowToken(), 0);
        addMessage("user", prompt);
        remember("user", prompt);
        sendRequest();
    }

    private void remember(String role, String content) {
        try {
            JSONObject message = new JSONObject();
            message.put("role", role);
            message.put("content", content);
            history.put(message);
        } catch (Exception ignored) {}
    }

    private void sendRequest() {
        send.setEnabled(false); mic.setEnabled(false);
        status.setText("GRIMI is thinking…");
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                URL url = new URL(SUPABASE_URL + "/functions/v1/grimi-ai");
                connection = (HttpURLConnection) url.openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(45000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Content-Type", "application/json");
                connection.setRequestProperty("apikey", SUPABASE_KEY);
                JSONObject payload = new JSONObject();
                payload.put("device_id", deviceId);
                JSONArray recent = new JSONArray();
                int start = Math.max(0, history.length() - 12);
                for (int i = start; i < history.length(); i++) recent.put(history.getJSONObject(i));
                payload.put("messages", recent);
                try (OutputStream out = connection.getOutputStream()) {
                    out.write(payload.toString().getBytes("UTF-8"));
                }
                int code = connection.getResponseCode();
                InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
                StringBuilder raw = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"))) {
                    String line; while ((line = reader.readLine()) != null) raw.append(line);
                }
                JSONObject response = new JSONObject(raw.toString());
                if (code < 200 || code >= 300) throw new IOException(response.optString("error", "Request failed (" + code + ")"));
                String answer = response.getString("answer");
                runOnUiThread(() -> {
                    addMessage("assistant", answer);
                    remember("assistant", answer);
                    quota.setText("Remaining today · this device: " + response.optInt("device_remaining") +
                            " · everyone: " + response.optInt("global_remaining"));
                    status.setText("Ready when you are");
                    send.setEnabled(true); mic.setEnabled(true);
                });
            } catch (Exception e) {
                String error = e.getMessage() == null ? "Could not reach GRIMI AI." : e.getMessage();
                runOnUiThread(() -> {
                    addMessage("assistant", error);
                    status.setText("Connection unavailable");
                    send.setEnabled(true); mic.setEnabled(true);
                });
            } finally { if (connection != null) connection.disconnect(); }
        }).start();
    }


    private void speakAnswer(String answer, Button button) {
        if (!ttsReady || tts == null) {
            Toast.makeText(this, "Text-to-Speech is not ready. Check your phone's speech settings.", Toast.LENGTH_LONG).show();
            return;
        }
        if (tts.isSpeaking()) {
            tts.stop();
            button.setText("▶ Speak");
            return;
        }
        button.setText("■ Stop");
        tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
            @Override public void onStart(String utteranceId) {}
            @Override public void onDone(String utteranceId) {
                runOnUiThread(() -> button.setText("▶ Speak"));
            }
            @Override public void onError(String utteranceId) {
                runOnUiThread(() -> button.setText("▶ Speak"));
            }
        });
        int result = tts.speak(answer, TextToSpeech.QUEUE_FLUSH, null, "grimi_reply");
        if (result == TextToSpeech.ERROR) {
            button.setText("▶ Speak");
            Toast.makeText(this, "Could not play this answer.", Toast.LENGTH_SHORT).show();
        }
    }

    private void selectMaleEnglishVoice() {
        if (tts == null || android.os.Build.VERSION.SDK_INT < 21) return;
        try {
            Set<Voice> voices = tts.getVoices();
            if (voices == null) return;
            Voice selected = null;
            int selectedScore = -1;
            for (Voice voice : voices) {
                if (!voice.getLocale().getLanguage().equals("en")) continue;
                String name = voice.getName().toLowerCase(Locale.ROOT);
                int score = 0;
                if (name.contains("male") || name.contains("david") || name.contains("daniel")
                        || name.contains("aaron") || name.contains("fred") || name.contains("guy")
                        || name.contains("mark")) score += 10;
                if (name.contains("network")) score += 2;
                if (name.contains("female")) score -= 20;
                if (score > selectedScore) { selected = voice; selectedScore = score; }
            }
            if (selected != null && selectedScore > 0) tts.setVoice(selected);
        } catch (Exception ignored) {
            // Keep the device's default English voice when voice metadata is unavailable.
        }
    }

    private void startVoice() {
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Speech recognition is not available on this device.", Toast.LENGTH_LONG).show();
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 41);
            return;
        }
        if (recognizer != null) recognizer.destroy();
        recognizer = SpeechRecognizer.createSpeechRecognizer(this);
        recognizer.setRecognitionListener(new RecognitionListener() {
            public void onReadyForSpeech(Bundle p) { status.setText("Listening…"); }
            public void onBeginningOfSpeech() {}
            public void onRmsChanged(float r) {}
            public void onBufferReceived(byte[] b) {}
            public void onEndOfSpeech() { status.setText("Processing your voice…"); }
            public void onError(int e) { status.setText("Ready when you are"); }
            public void onResults(Bundle results) {
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty()) { input.setText(matches.get(0)); submit(); }
            }
            public void onPartialResults(Bundle p) {}
            public void onEvent(int t, Bundle p) {}
        });
        Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
        recognizer.startListening(intent);
    }

    private TextView label(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }

    @Override protected void onDestroy() {
        if (recognizer != null) { recognizer.destroy(); recognizer = null; }
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }
}