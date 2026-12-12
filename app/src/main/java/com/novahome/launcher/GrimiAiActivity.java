package com.novahome.launcher;

import android.Manifest;
import android.app.Activity;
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
import android.speech.RecognizerIntent;
import android.speech.SpeechRecognizer;
import android.speech.RecognitionListener;
import android.text.Html;
import android.text.Spanned;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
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
    private static final int BG = 0xFF101114;
    private static final int SURFACE = 0xFF1D1F24;
    private static final int USER_BUBBLE = 0xFF292B32;
    private static final int TEXT = 0xFFF2F2F5;
    private static final int MUTED = 0xFF9A9DA7;
    private static final int ACCENT = 0xFFC5A8FF;

    private LinearLayout messages;
    private ScrollView scroll;
    private EditText input;
    private TextView status, quota;
    private ImageButton send, mic;
    private final JSONArray history = new JSONArray();
    private SpeechRecognizer recognizer;
    private String deviceId;
    private boolean requestInProgress = false;
    private SharedPreferences chatPrefs;
    private JSONArray conversations = new JSONArray();
    private String currentChatId;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        getWindow().getDecorView().setSystemUiVisibility(0);
        SharedPreferences prefs = getSharedPreferences("grimi_ai", MODE_PRIVATE);
        deviceId = prefs.getString("device_id", null);
        if (deviceId == null) {
            deviceId = UUID.randomUUID().toString();
            prefs.edit().putString("device_id", deviceId).apply();
        }
        chatPrefs = getSharedPreferences("grimi_chats", MODE_PRIVATE);
        buildUi();
        addMessage("assistant", "Hey, I'm GRIMI. What would you like to work on?");
        new Thread(() -> {
            JSONArray savedConversations;
            String savedChatId;
            try {
                savedConversations = new JSONArray(chatPrefs.getString("conversations", "[]"));
                savedChatId = chatPrefs.getString("current_chat_id", null);
            } catch (Exception e) {
                savedConversations = new JSONArray();
                savedChatId = null;
            }
            final JSONArray loaded = savedConversations;
            final String loadedId = savedChatId;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                conversations = loaded;
                currentChatId = loadedId;
                while (history.length() > 0) history.remove(0);
                messages.removeAllViews();
                if (restoreCurrentConversation()) return;
                startNewChat(false);
            });
        }, "grimi-history-loader").start();
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(BG);
        root.setPadding(dp(16), dp(8), dp(16), dp(8));
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, dp(4), 0, dp(12));
        TextView back = label("‹", 34, TEXT, false);
        back.setGravity(Gravity.CENTER);
        header.addView(back, new LinearLayout.LayoutParams(dp(42), dp(48)));
        back.setOnClickListener(v -> finish());

        LinearLayout identity = new LinearLayout(this);
        identity.setGravity(Gravity.CENTER_VERTICAL);
        TextView avatar = label("✦", 19, BG, true);
        avatar.setGravity(Gravity.CENTER);
        GradientDrawable avatarBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFE2D2FF, 0xFF9C78E8});
        avatarBg.setShape(GradientDrawable.OVAL);
        avatar.setBackground(avatarBg);
        identity.addView(avatar, new LinearLayout.LayoutParams(dp(34), dp(34)));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(10), 0, 0, 0);
        titles.addView(label("GRIMI", 17, TEXT, true));
        titles.addView(label("AI ASSISTANT", 9, MUTED, true));
        identity.addView(titles);
        header.addView(identity, new LinearLayout.LayoutParams(0, -2, 1));

        TextView historyButton = label("☷", 23, TEXT, false);
        historyButton.setGravity(Gravity.CENTER);
        historyButton.setContentDescription("Chat history");
        header.addView(historyButton, new LinearLayout.LayoutParams(dp(42), dp(44)));
        historyButton.setOnClickListener(v -> showConversationPicker());

        TextView newChat = label("＋", 24, TEXT, false);
        newChat.setGravity(Gravity.CENTER);
        newChat.setContentDescription("New chat");
        header.addView(newChat, new LinearLayout.LayoutParams(dp(42), dp(44)));
        newChat.setOnClickListener(v -> startNewChat(true));

        TextView deviceInfo = label("ID", 11, MUTED, true);
        deviceInfo.setGravity(Gravity.CENTER);
        deviceInfo.setContentDescription("Copy this device ID");
        header.addView(deviceInfo, new LinearLayout.LayoutParams(dp(34), dp(44)));
        deviceInfo.setOnClickListener(v -> showDeviceId());

        root.addView(header);

        View divider = new View(this);
        divider.setBackgroundColor(0xFF282A30);
        root.addView(divider, new LinearLayout.LayoutParams(-1, dp(1)));

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setClipToPadding(false);
        messages = new LinearLayout(this);
        messages.setOrientation(LinearLayout.VERTICAL);
        messages.setPadding(0, dp(18), 0, dp(20));
        scroll.addView(messages, new ScrollView.LayoutParams(-1, -2));
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        status = label("Ready", 11, MUTED, false);
        status.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams statusP = new LinearLayout.LayoutParams(-1, -2);
        statusP.bottomMargin = dp(7);
        root.addView(status, statusP);

        quota = label("Daily usage limits apply", 10, 0xFF777B85, false);
        quota.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams quotaP = new LinearLayout.LayoutParams(-1, -2);
        quotaP.bottomMargin = dp(8);
        root.addView(quota, quotaP);

        LinearLayout composer = new LinearLayout(this);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        composer.setPadding(dp(8), dp(5), dp(6), dp(5));
        GradientDrawable composerBg = new GradientDrawable();
        composerBg.setColor(SURFACE);
        composerBg.setCornerRadius(dp(26));
        composer.setBackground(composerBg);

        mic = new ImageButton(this);
        mic.setImageResource(android.R.drawable.ic_btn_speak_now);
        mic.setColorFilter(0xFFB9BBC4);
        mic.setBackgroundColor(Color.TRANSPARENT);
        mic.setContentDescription("Voice input");
        composer.addView(mic, new LinearLayout.LayoutParams(dp(42), dp(44)));
        mic.setOnClickListener(v -> startVoice());

        input = new EditText(this);
        input.setSingleLine(false);
        input.setMaxLines(4);
        input.setMinLines(1);
        input.setTextColor(TEXT);
        input.setHintTextColor(0xFF898D97);
        input.setHint("Ask GRIMI anything");
        input.setTextSize(15);
        input.setBackgroundColor(Color.TRANSPARENT);
        input.setPadding(dp(8), dp(8), dp(5), dp(8));
        input.setImeOptions(android.view.inputmethod.EditorInfo.IME_ACTION_SEND);
        composer.addView(input, new LinearLayout.LayoutParams(0, -2, 1));

        send = new ImageButton(this);
        send.setImageResource(android.R.drawable.ic_menu_send);
        send.setColorFilter(Color.WHITE);
        GradientDrawable sendBg = new GradientDrawable();
        sendBg.setColor(0xFF8F70D5);
        sendBg.setShape(GradientDrawable.OVAL);
        send.setBackground(sendBg);
        send.setContentDescription("Send message");
        composer.addView(send, new LinearLayout.LayoutParams(dp(42), dp(42)));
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

    private void addMessage(String role, String content) {
        boolean assistant = role.equals("assistant");
        LinearLayout block = new LinearLayout(this);
        block.setOrientation(LinearLayout.VERTICAL);

        if (!assistant) {
            TextView bubble = label(content, 15, TEXT, false);
            bubble.setGravity(Gravity.START);
            bubble.setPadding(dp(15), dp(11), dp(15), dp(11));
            GradientDrawable bubbleBg = new GradientDrawable();
            bubbleBg.setColor(USER_BUBBLE);
            bubbleBg.setCornerRadius(dp(20));
            bubble.setBackground(bubbleBg);
            LinearLayout line = new LinearLayout(this);
            line.setGravity(Gravity.END);
            line.addView(bubble, new LinearLayout.LayoutParams(-2, -2));
            block.addView(line);
        } else {
            LinearLayout assistantHeader = new LinearLayout(this);
            assistantHeader.setGravity(Gravity.CENTER_VERTICAL);
            TextView mark = label("✦", 16, ACCENT, true);
            assistantHeader.addView(mark, new LinearLayout.LayoutParams(dp(26), dp(28)));
            assistantHeader.addView(label("GRIMI", 12, 0xFFD6C5FA, true));
            block.addView(assistantHeader);

            TextView answer = new TextView(this);
            answer.setText(renderMarkdown(cleanAnswer(content)));
            answer.setTextColor(TEXT);
            answer.setTextSize(15.5f);
            answer.setLineSpacing(dp(4), 1.0f);
            answer.setLinkTextColor(ACCENT);
            answer.setTextIsSelectable(true);
            answer.setPadding(dp(2), dp(5), dp(2), dp(5));
            block.addView(answer, new LinearLayout.LayoutParams(-1, -2));

            TextView copy = label("Copy", 12, MUTED, true);
            copy.setPadding(dp(4), dp(7), dp(12), dp(7));
            copy.setOnClickListener(v -> {
                ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                clipboard.setPrimaryClip(ClipData.newPlainText("GRIMI answer", cleanAnswer(content)));
                Toast.makeText(this, "Answer copied", Toast.LENGTH_SHORT).show();
            });
            block.addView(copy);
            TextView regenerate = label("Regenerate", 12, MUTED, true);
            regenerate.setPadding(dp(12), dp(7), dp(8), dp(7));
            regenerate.setOnClickListener(v -> regenerateLastAnswer());
            LinearLayout actions = new LinearLayout(this);
            actions.setGravity(Gravity.CENTER_VERTICAL);
            actions.addView(copy);
            actions.addView(regenerate);
            block.removeView(copy);
            block.addView(actions);
        }

        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.bottomMargin = assistant ? dp(22) : dp(16);
        block.setLayoutParams(params);
        messages.addView(block);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
    }

    // Remove accidental model-emitted horizontal rules before the first sentence or between sections.
    private String cleanAnswer(String raw) {
        if (raw == null) return "";
        StringBuilder out = new StringBuilder();
        String[] lines = raw.replace("\r", "").split("\n");
        for (String original : lines) {
            String line = original.trim();
            if (line.matches("[-—–_*]{3,}")) continue;
            line = line.replaceFirst("^[-—–]{3,}\\s*(?=[A-Za-z0-9])", "");
            if (line.matches("[|\\s:=-]{3,}")) continue;
            if (out.length() > 0) out.append('\n');
            out.append(line);
        }
        return out.toString().trim();
    }

    // A small native Markdown renderer keeps headings, lists, code and emphasis readable without a web view.
    private Spanned renderMarkdown(String markdown) {
        StringBuilder html = new StringBuilder();
        boolean inCode = false, inUl = false, inOl = false, inQuote = false;
        String[] lines = markdown.split("\n");
        for (String raw : lines) {
            String line = raw.trim();
            if (line.startsWith("```")) {
                if (inUl) { html.append("</ul>"); inUl = false; }
                if (inOl) { html.append("</ol>"); inOl = false; }
                if (inQuote) { html.append("</blockquote>"); inQuote = false; }
                html.append(inCode ? "</code></pre>" : "<pre><code>");
                inCode = !inCode;
                continue;
            }
            if (inCode) {
                html.append(escapeHtml(raw)).append("<br>");
                continue;
            }
            if (line.isEmpty()) {
                if (inUl) { html.append("</ul>"); inUl = false; }
                if (inOl) { html.append("</ol>"); inOl = false; }
                if (inQuote) { html.append("</blockquote>"); inQuote = false; }
                html.append("<br>");
                continue;
            }
            if (line.matches("[-—–_*]{3,}") || line.matches("\\|?\\s*:?-{3,}:?\\s*(\\|\\s*:?-{3,}:?\\s*)+\\|?")) continue;
            if (line.startsWith("|")) {
                String[] cells = line.split("\\|");
                StringBuilder row = new StringBuilder();
                for (String cell : cells) {
                    String value = cell.trim();
                    if (!value.isEmpty() && !value.matches(":?-{2,}:?")) {
                        if (row.length() > 0) row.append("  ·  ");
                        row.append(escapeHtml(value));
                    }
                }
                if (row.length() > 0) html.append("<p>").append(row).append("</p>");
                continue;
            }
            if (inUl && !line.matches("^[-*+]\\s+.*")) { html.append("</ul>"); inUl = false; }
            if (inOl && !line.matches("^\\d+[.)]\\s+.*")) { html.append("</ol>"); inOl = false; }
            if (line.startsWith(">")) {
                if (!inQuote) { html.append("<blockquote>"); inQuote = true; }
                html.append(inlineMarkdown(escapeHtml(line.substring(1).trim()))).append("<br>");
                continue;
            } else if (inQuote) { html.append("</blockquote>"); inQuote = false; }
            if (line.matches("^#{1,6}\\s+.*")) {
                int level = 0; while (level < line.length() && line.charAt(level) == '#') level++;
                String text = inlineMarkdown(escapeHtml(line.substring(level).trim()));
                html.append("<h").append(Math.min(level + 1, 6)).append(">").append(text)
                        .append("</h").append(Math.min(level + 1, 6)).append(">");
            } else if (line.matches("^[-*+]\\s+.*")) {
                if (!inUl) { html.append("<ul>"); inUl = true; }
                html.append("<li>").append(inlineMarkdown(escapeHtml(line.replaceFirst("^[-*+]\\s+", "")))).append("</li>");
            } else if (line.matches("^\\d+[.)]\\s+.*")) {
                if (!inOl) { html.append("<ol>"); inOl = true; }
                html.append("<li>").append(inlineMarkdown(escapeHtml(line.replaceFirst("^\\d+[.)]\\s+", "")))).append("</li>");
            } else {
                html.append("<p>").append(inlineMarkdown(escapeHtml(line))).append("</p>");
            }
        }
        if (inUl) html.append("</ul>");
        if (inOl) html.append("</ol>");
        if (inQuote) html.append("</blockquote>");
        if (inCode) html.append("</code></pre>");
        if (android.os.Build.VERSION.SDK_INT >= 24)
            return Html.fromHtml(html.toString(), Html.FROM_HTML_MODE_COMPACT);
        return Html.fromHtml(html.toString());
    }

    private String inlineMarkdown(String text) {
        return text.replaceAll("\\*\\*(.+?)\\*\\*", "<b>$1</b>")
                .replaceAll("(?<!\\*)\\*([^*]+)\\*(?!\\*)", "<i>$1</i>")
                .replaceAll("`([^`]+)`", "<tt>$1</tt>");
    }

    private String escapeHtml(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    private void submit() {
        if (requestInProgress) return;
        String prompt = input.getText().toString().trim();
        if (prompt.isEmpty()) return;
        input.setText("");
        ((InputMethodManager)getSystemService(Context.INPUT_METHOD_SERVICE))
                .hideSoftInputFromWindow(input.getWindowToken(), 0);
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
            persistCurrentConversation();
        } catch (Exception ignored) {}
    }

    private void persistCurrentConversation() {
        try {
            JSONObject current = findConversation(currentChatId);
            if (current == null) {
                current = new JSONObject();
                current.put("id", currentChatId == null ? UUID.randomUUID().toString() : currentChatId);
                currentChatId = current.getString("id");
                current.put("title", "New chat");
                conversations.put(current);
            }
            JSONArray savedMessages = new JSONArray();
            int firstSaved = Math.max(0, history.length() - 30);
            for (int i = firstSaved; i < history.length(); i++) {
                JSONObject message = history.optJSONObject(i);
                if (message != null) savedMessages.put(message);
            }
            current.put("messages", savedMessages);
            for (int i = 0; i < history.length(); i++) {
                JSONObject item = history.optJSONObject(i);
                if (item != null && "user".equals(item.optString("role"))) {
                    String title = item.optString("content", "New chat").replaceAll("\\s+", " ").trim();
                    if (title.length() > 38) title = title.substring(0, 38) + "…";
                    current.put("title", title);
                    break;
                }
            }
            while (conversations.length() > 30) conversations.remove(0);
            chatPrefs.edit().putString("conversations", conversations.toString())
                    .putString("current_chat_id", currentChatId).apply();
        } catch (Exception ignored) {}
    }

    private JSONObject findConversation(String id) {
        if (id == null) return null;
        for (int i = 0; i < conversations.length(); i++) {
            JSONObject item = conversations.optJSONObject(i);
            if (item != null && id.equals(item.optString("id"))) return item;
        }
        return null;
    }

    private boolean restoreCurrentConversation() {
        JSONObject current = findConversation(currentChatId);
        if (current == null) return false;
        JSONArray saved = current.optJSONArray("messages");
        if (saved == null || saved.length() == 0) return false;
        int first = Math.max(0, saved.length() - 30);
        for (int i = first; i < saved.length(); i++) {
            JSONObject item = saved.optJSONObject(i);
            if (item == null) continue;
            String role = item.optString("role", "");
            String content = item.optString("content", "");
            if (("user".equals(role) || "assistant".equals(role)) && !content.isEmpty()) {
                history.put(item);
                addMessage(role, content);
            }
        }
        status.setText("Ready");
        return true;
    }

    private void startNewChat(boolean showGreeting) {
        if (history.length() > 0) persistCurrentConversation();
        while (history.length() > 0) history.remove(0);
        messages.removeAllViews();
        currentChatId = UUID.randomUUID().toString();
        try {
            JSONObject item = new JSONObject();
            item.put("id", currentChatId);
            item.put("title", "New chat");
            item.put("messages", new JSONArray());
            conversations.put(item);
            persistCurrentConversation();
        } catch (Exception ignored) {}
        addMessage("assistant", showGreeting ? "New chat. What can I help you with?" : "Hey, I'm GRIMI. What would you like to work on?");
        status.setText("Ready");
    }

    private void showConversationPicker() {
        if (conversations.length() == 0) {
            Toast.makeText(this, "No saved conversations yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        ArrayList<JSONObject> items = new ArrayList<>();
        ArrayList<String> titles = new ArrayList<>();
        for (int i = conversations.length() - 1; i >= 0; i--) {
            JSONObject item = conversations.optJSONObject(i);
            if (item == null) continue;
            items.add(item);
            titles.add(item.optString("title", "New chat"));
        }
        new android.app.AlertDialog.Builder(this)
                .setTitle("Your conversations")
                .setItems(titles.toArray(new String[0]), (dialog, which) -> {
                    JSONObject selected = items.get(which);
                    currentChatId = selected.optString("id", null);
                    while (history.length() > 0) history.remove(0);
                    messages.removeAllViews();
                    JSONArray saved = selected.optJSONArray("messages");
                    if (saved != null) {
                        for (int i = 0; i < saved.length(); i++) {
                            JSONObject item = saved.optJSONObject(i);
                            if (item == null) continue;
                            String role = item.optString("role", "");
                            String content = item.optString("content", "");
                            if (("user".equals(role) || "assistant".equals(role)) && !content.isEmpty()) {
                                history.put(item);
                                addMessage(role, content);
                            }
                        }
                    }
                    chatPrefs.edit().putString("current_chat_id", currentChatId).apply();
                    status.setText("Ready");
                })
                .setNegativeButton("Close", null)
                .show();
    }

    private void regenerateLastAnswer() {
        if (requestInProgress || history.length() < 2) return;
        JSONObject last = history.optJSONObject(history.length() - 1);
        if (last == null || !"assistant".equals(last.optString("role"))) {
            Toast.makeText(this, "There is no answer to regenerate yet.", Toast.LENGTH_SHORT).show();
            return;
        }
        history.remove(history.length() - 1);
        persistCurrentConversation();
        messages.removeAllViews();
        for (int i = 0; i < history.length(); i++) {
            JSONObject item = history.optJSONObject(i);
            if (item != null) addMessage(item.optString("role"), item.optString("content"));
        }
        sendRequest();
    }

    private void sendRequest() {
        requestInProgress = true;
        send.setEnabled(false);
        mic.setEnabled(false);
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
                InputStream stream = code >= 200 && code < 300
                        ? connection.getInputStream() : connection.getErrorStream();
                if (stream == null) throw new IOException("GRIMI AI returned an empty server response (HTTP " + code + ").");
                StringBuilder raw = new StringBuilder();
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, "UTF-8"))) {
                    String line;
                    while ((line = reader.readLine()) != null) raw.append(line);
                }
                JSONObject response;
                try {
                    response = new JSONObject(raw.toString());
                } catch (Exception parseError) {
                    throw new IOException("GRIMI AI returned an unreadable response (HTTP " + code + ").");
                }

                if (code < 200 || code >= 300) {
                    String error = response.optString("error", "GRIMI AI request failed (HTTP " + code + ").");
                    int deviceRemaining = response.optInt("device_remaining", -1);
                    int globalRemaining = response.optInt("global_remaining", -1);
                    boolean bonusAvailable = response.optBoolean("bonus_available", false);
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) return;
                        addMessage("assistant", error);
                        if (deviceRemaining >= 0 && globalRemaining >= 0) {
                            quota.setText("Remaining today · this device: " + deviceRemaining
                                    + " · everyone: " + globalRemaining
                                    + (bonusAvailable ? " · one-time bonus ready" : ""));
                        }
                        status.setText(code == 429 ? "Usage limit reached" : "AI service unavailable");
                        requestInProgress = false;
                        send.setEnabled(true);
                        mic.setEnabled(true);
                    });
                    return;
                }

                String answer = response.optString("answer", "").trim();
                if (answer.isEmpty()) throw new IOException("GRIMI AI returned an empty answer. Please try again.");
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    addMessage("assistant", answer);
                    remember("assistant", answer);
                    quota.setText("Remaining today · this device: " + response.optInt("device_remaining")
                            + " · everyone: " + response.optInt("global_remaining")
                            + (response.optBoolean("bonus_available") ? " · one-time bonus ready" : ""));
                    status.setText("Ready");
                    requestInProgress = false;
                    send.setEnabled(true);
                    mic.setEnabled(true);
                });
            } catch (Exception e) {
                String error = e.getMessage() == null ? "Could not reach GRIMI AI. Check your internet connection and try again." : e.getMessage();
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    addMessage("assistant", error);
                    status.setText("Connection unavailable");
                    requestInProgress = false;
                    send.setEnabled(true);
                    mic.setEnabled(true);
                });
            } finally {
                if (connection != null) connection.disconnect();
            }
        }).start();
    }

    private void showDeviceId() {
        new android.app.AlertDialog.Builder(this)
                .setTitle("This device's GRIMI ID")
                .setMessage(deviceId + "\n\nThis ID identifies your GRIMI installation. Share it only when requesting support or your one-time bonus.")
                .setPositiveButton("Copy ID", (dialog, which) -> {
                    ClipboardManager clipboard = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    clipboard.setPrimaryClip(ClipData.newPlainText("GRIMI device ID", deviceId));
                    Toast.makeText(this, "Device ID copied", Toast.LENGTH_SHORT).show();
                })
                .setNegativeButton("Close", null)
                .show();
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
            public void onEndOfSpeech() { status.setText("Processing voice…"); }
            public void onError(int e) { status.setText("Ready"); }
            public void onResults(Bundle results) {
                ArrayList<String> matches = results.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION);
                if (matches != null && !matches.isEmpty()) {
                    input.setText(matches.get(0));
                    submit();
                } else status.setText("Ready");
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
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    @Override protected void onDestroy() {
        if (recognizer != null) { recognizer.destroy(); recognizer = null; }
        super.onDestroy();
    }
}