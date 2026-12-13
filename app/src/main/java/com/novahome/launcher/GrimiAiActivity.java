package com.novahome.launcher;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.speech.RecognitionListener;
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.Voice;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Locale;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class GrimiAiActivity extends Activity {
    private static final String SUPABASE_URL = "https://grdiscsxmmhlyoaxjnko.supabase.co";
    private static final String SUPABASE_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";

    private static final int BG = 0xFF101114;
    private static final int PANEL = 0xFF1D1F24;
    private static final int USER_BUBBLE = 0xFF302B3C;
    private static final int TEXT = 0xFFF4F2F8;
    private static final int MUTED = 0xFF9B98A5;
    private static final int ACCENT = 0xFFC5A8FF;
    private static final int MAX_HISTORY = 20;
    private static final String PREFS = "grimi_ai";
    private static final String CHAT_PREFS = "grimi_chats";
    private static final String HISTORY_KEY = "messages";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final List<ChatMessage> history = new ArrayList<>();

    private LinearLayout messages;
    private ScrollView scroll;
    private EditText input;
    private TextView status;
    private TextView quota;
    private ImageButton send;
    private ImageButton mic;
    private SharedPreferences chatPrefs;
    private SpeechRecognizer recognizer;
    private TextToSpeech speech;
    private boolean speechReady;
    private String deviceId;
    private boolean requestInProgress;
    private boolean destroyed;
    private boolean chatTouched;

    private static final class ChatMessage {
        final String role;
        final String content;

        ChatMessage(String role, String content) {
            this.role = role;
            this.content = content;
        }
    }

    private static final class ApiResult {
        final String answer;
        final String error;
        final String quotaText;

        ApiResult(String answer, String error, String quotaText) {
            this.answer = answer;
            this.error = error;
            this.quotaText = quotaText;
        }

        boolean isSuccess() {
            return answer != null && !answer.isEmpty();
        }
    }

    @Override
    public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        SharedPreferences prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        deviceId = prefs.getString("device_id", null);
        if (deviceId == null || deviceId.trim().isEmpty()) {
            deviceId = UUID.randomUUID().toString();
            prefs.edit().putString("device_id", deviceId).apply();
        }

        chatPrefs = getSharedPreferences(CHAT_PREFS, MODE_PRIVATE);
        buildUi();
        initializeSpeech();
        addMessage("assistant", "Hi, I'm GRIMI. What can I help you with?");
        loadSavedChat();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(14), dp(8), dp(14), dp(9));
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, dp(3), 0, dp(11));

        TextView back = label("‹", 34, TEXT, false);
        back.setGravity(Gravity.CENTER);
        header.addView(back, new LinearLayout.LayoutParams(dp(42), dp(46)));
        back.setOnClickListener(v -> finish());

        TextView avatar = label("✦", 19, BG, true);
        avatar.setGravity(Gravity.CENTER);
        GradientDrawable avatarBg = new GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFE5D9FF, 0xFF9B78E8});
        avatarBg.setShape(GradientDrawable.OVAL);
        avatar.setBackground(avatarBg);
        header.addView(avatar, new LinearLayout.LayoutParams(dp(35), dp(35)));

        LinearLayout identity = new LinearLayout(this);
        identity.setOrientation(LinearLayout.VERTICAL);
        identity.setPadding(dp(10), 0, 0, 0);
        identity.addView(label("GRIMI", 17, TEXT, true));
        identity.addView(label("AI ASSISTANT", 9, MUTED, true));
        header.addView(identity, new LinearLayout.LayoutParams(0, -2, 1));

        TextView newChat = label("＋", 25, TEXT, false);
        newChat.setGravity(Gravity.CENTER);
        newChat.setContentDescription("Start a new chat");
        header.addView(newChat, new LinearLayout.LayoutParams(dp(46), dp(44)));
        newChat.setOnClickListener(v -> startNewChat());

        TextView voice = label("VOICE", 10, ACCENT, true);
        voice.setGravity(Gravity.CENTER);
        voice.setContentDescription("Choose GRIMI voice and spoken reply settings");
        header.addView(voice, new LinearLayout.LayoutParams(dp(54), dp(44)));
        voice.setOnClickListener(v -> showVoicePicker());

        TextView device = label("ID", 11, MUTED, true);
        device.setGravity(Gravity.CENTER);
        device.setContentDescription("Copy device ID");
        header.addView(device, new LinearLayout.LayoutParams(dp(34), dp(44)));
        device.setOnClickListener(v -> copyDeviceId());

        root.addView(header);
        View divider = new View(this);
        divider.setBackgroundColor(0xFF2A2930);
        root.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        messages = new LinearLayout(this);
        messages.setOrientation(LinearLayout.VERTICAL);
        messages.setPadding(0, dp(17), 0, dp(18));
        scroll.addView(messages, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        status = label("Ready", 11, MUTED, false);
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
        statusParams.bottomMargin = dp(5);
        root.addView(status, statusParams);

        quota = label("Daily usage limits apply", 10, 0xFF77737F, false);
        quota.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams quotaParams = new LinearLayout.LayoutParams(-1, -2);
        quotaParams.bottomMargin = dp(8);
        root.addView(quota, quotaParams);

        LinearLayout composer = new LinearLayout(this);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        composer.setPadding(dp(7), dp(5), dp(6), dp(5));
        GradientDrawable composerBg = new GradientDrawable();
        composerBg.setColor(PANEL);
        composerBg.setCornerRadius(dp(25));
        composer.setBackground(composerBg);

        mic = new ImageButton(this);
        mic.setImageResource(android.R.drawable.ic_btn_speak_now);
        mic.setColorFilter(0xFFD2C8E5);
        mic.setBackgroundColor(Color.TRANSPARENT);
        mic.setContentDescription("Speak a message");
        composer.addView(mic, new LinearLayout.LayoutParams(dp(42), dp(44)));
        mic.setOnClickListener(v -> startVoice());

        input = new EditText(this);
        input.setSingleLine(false);
        input.setMinLines(1);
        input.setMaxLines(4);
        input.setTextColor(TEXT);
        input.setHintTextColor(0xFF85818E);
        input.setHint("Message GRIMI…");
        input.setTextSize(15);
        input.setBackgroundColor(Color.TRANSPARENT);
        input.setPadding(dp(8), dp(8), dp(5), dp(8));
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
        composer.addView(input, new LinearLayout.LayoutParams(0, -2, 1));

        send = new ImageButton(this);
        send.setImageResource(android.R.drawable.ic_menu_send);
        send.setColorFilter(Color.WHITE);
        GradientDrawable sendBg = new GradientDrawable();
        sendBg.setColor(0xFF9674D8);
        sendBg.setShape(GradientDrawable.OVAL);
        send.setBackground(sendBg);
        send.setContentDescription("Send message");
        composer.addView(send, new LinearLayout.LayoutParams(dp(43), dp(43)));
        send.setOnClickListener(v -> submit());
        root.addView(composer);

        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND) {
                submit();
                return true;
            }
            return false;
        });
    }

    private void loadSavedChat() {
        io.execute(() -> {
            List<ChatMessage> loaded = new ArrayList<>();
            try {
                String rawHistory = chatPrefs.getString(HISTORY_KEY, null);
                JSONArray saved;
                if (rawHistory != null) {
                    saved = new JSONArray(rawHistory);
                } else {
                    // Migrate the previous multi-conversation format without blocking the UI.
                    JSONArray conversations = new JSONArray(
                            chatPrefs.getString("conversations", "[]"));
                    String selectedId = chatPrefs.getString("current_chat_id", null);
                    saved = new JSONArray();
                    for (int i = 0; i < conversations.length(); i++) {
                        JSONObject conversation = conversations.optJSONObject(i);
                        if (conversation != null && selectedId != null
                                && selectedId.equals(conversation.optString("id"))) {
                            JSONArray oldMessages = conversation.optJSONArray("messages");
                            if (oldMessages != null) saved = oldMessages;
                            break;
                        }
                    }
                }
                int start = Math.max(0, saved.length() - MAX_HISTORY);
                for (int i = start; i < saved.length(); i++) {
                    JSONObject item = saved.optJSONObject(i);
                    if (item == null) continue;
                    String role = item.optString("role", "");
                    String content = item.optString("content", "").trim();
                    if (("user".equals(role) || "assistant".equals(role)) && !content.isEmpty()) {
                        loaded.add(new ChatMessage(role, content));
                    }
                }
            } catch (Exception ignored) {
                loaded.clear();
            }
            main.post(() -> {
                if (destroyed || isFinishing() || isDestroyed() || chatTouched || !history.isEmpty()) return;
                if (loaded.isEmpty()) return;
                history.clear();
                history.addAll(loaded);
                messages.removeAllViews();
                for (ChatMessage item : history) addMessage(item.role, item.content);
                status.setText("Ready");
            });
        });
    }

    private void addMessage(String role, String content) {
        boolean assistant = "assistant".equals(role);
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);

        if (assistant) {
            LinearLayout heading = new LinearLayout(this);
            heading.setGravity(Gravity.CENTER_VERTICAL);
            heading.addView(label("✦", 16, ACCENT, true),
                    new LinearLayout.LayoutParams(dp(25), dp(27)));
            heading.addView(label("GRIMI", 12, 0xFFD9C9F8, true));
            block.addView(heading);

            TextView body = label(content, 15, TEXT, false);
            body.setTextIsSelectable(true);
            body.setLineSpacing(dp(4), 1.0f);
            body.setPadding(dp(2), dp(6), dp(2), dp(4));
            block.addView(body, new LinearLayout.LayoutParams(-1, -2));

            TextView copy = label("Copy", 11, MUTED, true);
            copy.setPadding(dp(3), dp(7), dp(12), dp(7));
            copy.setOnClickListener(v -> {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(ClipData.newPlainText("GRIMI answer", content));
                Toast.makeText(this, "Copied", Toast.LENGTH_SHORT).show();
            });
            block.addView(copy);
        } else {
            TextView body = label(content, 15, TEXT, false);
            body.setPadding(dp(14), dp(10), dp(14), dp(10));
            body.setLineSpacing(dp(3), 1.0f);
            GradientDrawable bubble = new GradientDrawable();
            bubble.setColor(USER_BUBBLE);
            bubble.setCornerRadius(dp(19));
            body.setBackground(bubble);

            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.END);
            line.addView(body, new LinearLayout.LayoutParams(-2, -2));
            block.addView(line);
        }

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = assistant ? dp(20) : dp(14);
        messages.addView(block, params);
        scroll.post(() -> {
            if (!destroyed && scroll != null) scroll.fullScroll(View.FOCUS_DOWN);
        });
    }

    private void submit() {
        if (requestInProgress || destroyed) return;
        String prompt = input.getText().toString().trim();
        if (prompt.isEmpty()) return;

        input.setText("");
        Object service = getSystemService(Context.INPUT_METHOD_SERVICE);
        if (service instanceof InputMethodManager) {
            ((InputMethodManager) service).hideSoftInputFromWindow(input.getWindowToken(), 0);
        }

        chatTouched = true;
        addToHistory("user", prompt);
        addMessage("user", prompt);
        sendRequest();
    }

    private void addToHistory(String role, String content) {
        history.add(new ChatMessage(role, content));
        while (history.size() > MAX_HISTORY) history.remove(0);
        persistHistory();
    }

    private void persistHistory() {
        final List<ChatMessage> snapshot = new ArrayList<>(history);
        io.execute(() -> {
            JSONArray saved = new JSONArray();
            for (ChatMessage item : snapshot) {
                JSONObject object = new JSONObject();
                try {
                    object.put("role", item.role);
                    object.put("content", item.content);
                    saved.put(object);
                } catch (Exception ignored) {
                }
            }
            chatPrefs.edit().putString(HISTORY_KEY, saved.toString()).apply();
        });
    }

    private void startNewChat() {
        if (requestInProgress) {
            Toast.makeText(this, "Wait for the current reply to finish.", Toast.LENGTH_SHORT).show();
            return;
        }
        chatTouched = true;
        history.clear();
        messages.removeAllViews();
        addMessage("assistant", "New chat. What would you like to work on?");
        persistHistory();
        status.setText("Ready");
        input.requestFocus();
    }

    private void sendRequest() {
        if (requestInProgress || destroyed) return;
        requestInProgress = true;
        setBusy(true);
        status.setText("GRIMI is thinking…");

        final List<ChatMessage> snapshot = new ArrayList<>(history);
        io.execute(() -> {
            ApiResult result = requestAnswer(snapshot);
            main.post(() -> {
                if (destroyed || isFinishing() || isDestroyed()) return;
                requestInProgress = false;
                setBusy(false);
                if (result.isSuccess()) {
                    addToHistory("assistant", result.answer);
                    addMessage("assistant", result.answer);
                    speakReply(result.answer);
                    if (result.quotaText != null) quota.setText(result.quotaText);
                    status.setText("Ready");
                } else {
                    addMessage("assistant", result.error == null
                            ? "GRIMI could not respond. Please try again." : result.error);
                    if (result.quotaText != null) quota.setText(result.quotaText);
                    status.setText("Ready");
                }
            });
        });
    }

    private ApiResult requestAnswer(List<ChatMessage> snapshot) {
        HttpURLConnection connection = null;
        try {
            URL endpoint = new URL(SUPABASE_URL + "/functions/v1/grimi-ai");
            connection = (HttpURLConnection) endpoint.openConnection();
            connection.setRequestMethod("POST");
            connection.setConnectTimeout(10000);
            connection.setReadTimeout(30000);
            connection.setDoOutput(true);
            connection.setUseCaches(false);
            connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            connection.setRequestProperty("Accept", "application/json");
            connection.setRequestProperty("apikey", SUPABASE_KEY);

            JSONObject payload = new JSONObject();
            payload.put("device_id", deviceId);
            JSONArray outgoing = new JSONArray();
            int start = Math.max(0, snapshot.size() - 12);
            for (int i = start; i < snapshot.size(); i++) {
                ChatMessage item = snapshot.get(i);
                JSONObject message = new JSONObject();
                message.put("role", item.role);
                message.put("content", item.content.length() > 4000
                        ? item.content.substring(0, 4000) : item.content);
                outgoing.put(message);
            }
            payload.put("messages", outgoing);

            try (OutputStream output = connection.getOutputStream()) {
                output.write(payload.toString().getBytes(StandardCharsets.UTF_8));
                output.flush();
            }

            int code = connection.getResponseCode();
            InputStream stream = (code >= 200 && code < 300)
                    ? connection.getInputStream() : connection.getErrorStream();
            if (stream == null) {
                return new ApiResult(null, "GRIMI's server returned an empty response (HTTP "
                        + code + "). Please try again.", null);
            }

            StringBuilder raw = new StringBuilder();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    raw.append(line);
                    if (raw.length() > 100000) break;
                }
            }

            JSONObject response;
            try {
                response = new JSONObject(raw.toString());
            } catch (Exception parseError) {
                return new ApiResult(null,
                        "GRIMI received an invalid server response (HTTP " + code + ").", null);
            }

            String quotaText = null;
            if (response.has("device_remaining") || response.has("global_remaining")) {
                quotaText = "Remaining today · this device: "
                        + response.optInt("device_remaining", -1)
                        + " · everyone: " + response.optInt("global_remaining", -1)
                        + (response.optBoolean("bonus_available", false) ? " · bonus ready" : "");
            }

            if (code < 200 || code >= 300) {
                String error = response.optString("error", "");
                if (error.isEmpty()) {
                    error = code == 429
                            ? "GRIMI's daily usage limit has been reached. Please try again later."
                            : "GRIMI's service is temporarily unavailable (HTTP " + code + ").";
                }
                return new ApiResult(null, error, quotaText);
            }

            String answer = response.optString("answer", "").trim();
            if (answer.isEmpty()) {
                return new ApiResult(null, "GRIMI returned an empty answer. Please try again.", quotaText);
            }
            return new ApiResult(answer, null, quotaText);
        } catch (java.net.SocketTimeoutException timeout) {
            return new ApiResult(null,
                    "GRIMI took too long to respond. Check your connection and try again.", null);
        } catch (IOException networkError) {
            return new ApiResult(null,
                    "Could not connect to GRIMI. Check your internet connection and try again.", null);
        } catch (Exception error) {
            return new ApiResult(null,
                    "GRIMI hit an unexpected error. Please try again.", null);
        } finally {
            if (connection != null) connection.disconnect();
        }
    }

    private void setBusy(boolean busy) {
        send.setEnabled(!busy);
        mic.setEnabled(!busy);
        input.setEnabled(!busy);
        send.setAlpha(busy ? 0.55f : 1.0f);
        mic.setAlpha(busy ? 0.55f : 1.0f);
    }

    private void copyDeviceId() {
        ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
        clipboard.setPrimaryClip(ClipData.newPlainText("GRIMI device ID", deviceId));
        Toast.makeText(this, "Device ID copied", Toast.LENGTH_SHORT).show();
    }

    private void startVoice() {
        if (destroyed || requestInProgress) return;
        if (!SpeechRecognizer.isRecognitionAvailable(this)) {
            Toast.makeText(this, "Speech recognition is not available on this device.",
                    Toast.LENGTH_LONG).show();
            return;
        }
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO)
                != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 41);
            return;
        }

        try {
            if (recognizer != null) recognizer.destroy();
            recognizer = SpeechRecognizer.createSpeechRecognizer(this);
            recognizer.setRecognitionListener(new RecognitionListener() {
                @Override public void onReadyForSpeech(Bundle params) {
                    if (!destroyed) status.setText("Listening…");
                }
                @Override public void onBeginningOfSpeech() {}
                @Override public void onRmsChanged(float rmsdB) {}
                @Override public void onBufferReceived(byte[] buffer) {}
                @Override public void onEndOfSpeech() {
                    if (!destroyed) status.setText("Processing voice…");
                }
                @Override public void onError(int error) {
                    if (!destroyed) status.setText("Ready");
                }
                @Override public void onResults(Bundle results) {
                    if (destroyed) return;
                    ArrayList<String> matches =
                            results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                    if (matches != null && !matches.isEmpty()) {
                        input.setText(matches.get(0));
                        submit();
                    } else {
                        status.setText("Ready");
                    }
                }
                @Override public void onPartialResults(Bundle partialResults) {}
                @Override public void onEvent(int eventType, Bundle params) {}
            });

            Intent intent = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
            intent.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
            intent.putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false);
            recognizer.startListening(intent);
        } catch (Exception error) {
            status.setText("Ready");
            Toast.makeText(this, "Could not start voice input.", Toast.LENGTH_SHORT).show();
        }
    }


    private void initializeSpeech() {
        speech = new TextToSpeech(this, result -> {
            if (result != TextToSpeech.SUCCESS || destroyed || speech == null) return;
            speechReady = true;
            if (!applySavedVoice()) speech.setLanguage(Locale.getDefault());
        });
    }

    private boolean applySavedVoice() {
        if (!speechReady || speech == null) return false;
        SharedPreferences prefs = getSharedPreferences("grimi_voice", MODE_PRIVATE);
        String selectedName = prefs.getString("voice_name", "");
        if (selectedName.isEmpty()) return false;
        try {
            for (Voice voice : speech.getVoices()) {
                if (selectedName.equals(voice.getName())) {
                    speech.setVoice(voice);
                    return true;
                }
            }
        } catch (Exception ignored) {}
        return false;
    }

    private void showVoicePicker() {
        if (!speechReady || speech == null) {
            Toast.makeText(this, "Voice engine is still starting. Try again in a moment.",
                    Toast.LENGTH_SHORT).show();
            return;
        }
        List<Voice> voices = new ArrayList<>();
        try {
            for (Voice voice : speech.getVoices()) {
                if (voice != null && voice.getLocale() != null) voices.add(voice);
            }
        } catch (Exception ignored) {}
        Collections.sort(voices, Comparator.comparing(
                v -> v.getLocale().getDisplayName() + " " + v.getName(),
                String.CASE_INSENSITIVE_ORDER));

        SharedPreferences prefs = getSharedPreferences("grimi_voice", MODE_PRIVATE);
        boolean enabled = prefs.getBoolean("spoken_replies_enabled", false);
        String[] choices = new String[voices.size() + 1];
        choices[0] = (enabled ? "Turn spoken replies OFF" : "Turn spoken replies ON")
                + "  ·  currently " + (enabled ? "ON" : "OFF");
        for (int i = 0; i < voices.size(); i++) {
            Voice voice = voices.get(i);
            choices[i + 1] = voice.getLocale().getDisplayName() + "  ·  " + voice.getName();
        }
        new AlertDialog.Builder(this)
                .setTitle("GRIMI voice")
                .setMessage("Choose an installed device voice. Available voices depend on your Android text-to-speech engine.")
                .setItems(choices, (dialog, which) -> {
                    if (which == 0) {
                        boolean next = !prefs.getBoolean("spoken_replies_enabled", false);
                        prefs.edit().putBoolean("spoken_replies_enabled", next).apply();
                        Toast.makeText(this, next ? "Spoken replies enabled" : "Spoken replies disabled",
                                Toast.LENGTH_SHORT).show();
                        if (next) speech.speak("Spoken replies are now enabled.", TextToSpeech.QUEUE_FLUSH,
                                null, "grimi_voice_toggle");
                        return;
                    }
                    Voice selected = voices.get(which - 1);
                    int result = speech.setVoice(selected);
                    if (result == TextToSpeech.SUCCESS) {
                        prefs.edit()
                                .putString("voice_name", selected.getName())
                                .putString("voice_locale", selected.getLocale().toLanguageTag())
                                .apply();
                        speech.speak("Hello, I'm GRIMI. This is my selected voice.",
                                TextToSpeech.QUEUE_FLUSH, null, "grimi_voice_preview");
                        Toast.makeText(this, "Voice selected: " + selected.getLocale().getDisplayName(),
                                Toast.LENGTH_SHORT).show();
                    } else {
                        Toast.makeText(this, "That voice could not be loaded.", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void speakReply(String text) {
        if (!speechReady || speech == null || destroyed) return;
        SharedPreferences prefs = getSharedPreferences("grimi_voice", MODE_PRIVATE);
        if (!prefs.getBoolean("spoken_replies_enabled", false)) return;
        String clean = text == null ? "" : text.trim();
        if (clean.isEmpty()) return;
        if (clean.length() > 3500) clean = clean.substring(0, 3500);
        speech.speak(clean, TextToSpeech.QUEUE_FLUSH, null, "grimi_reply");
    }

    private TextView label(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(null, Typeface.BOLD);
        return view;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override
    public void onDestroy() {
        destroyed = true;
        if (recognizer != null) {
            try {
                recognizer.cancel();
                recognizer.destroy();
            } catch (Exception ignored) {
            }
            recognizer = null;
        }
        io.shutdownNow();
        if (speech != null) {
            try { speech.stop(); speech.shutdown(); } catch (Exception ignored) {}
            speech = null;
        }
        super.onDestroy();
    }
}
