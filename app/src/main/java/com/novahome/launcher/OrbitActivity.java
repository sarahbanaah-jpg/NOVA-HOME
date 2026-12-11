package com.novahome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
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
import java.util.ArrayList;
import java.util.List;

/**
 * ORBIT — in-app assistant for GRIMY MOVIES.
 * Talks to xAI Grok. API key is stored only on this device (SharedPreferences),
 * never hard-coded in the APK. For public distribution, use a backend proxy.
 */
public class OrbitActivity extends Activity {
    private static final String PREF = "orbit_prefs";
    private static final String KEY_API = "xai_api_key";
    private static final String XAI_URL = "https://api.x.ai/v1/chat/completions";
    private static final String MODEL = "grok-2-latest";

    private final Handler main = new Handler(Looper.getMainLooper());
    private final List<String[]> history = new ArrayList<>();
    private LinearLayout chatLog;
    private ScrollView scroll;
    private EditText input;
    private TextView sendBtn;
    private boolean busy;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF060812);
        getWindow().setNavigationBarColor(0xFF060812);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF060812);
        root.setPadding(dp(16), dp(40), dp(16), dp(16));
        setContentView(root);

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        TextView back = chip("←", false);
        back.setOnClickListener(v -> finish());
        header.addView(back, new LinearLayout.LayoutParams(dp(44), dp(44)));

        LinearLayout titles = new LinearLayout(this);
        titles.setOrientation(LinearLayout.VERTICAL);
        titles.setPadding(dp(12), 0, 0, 0);
        titles.addView(label("ORBIT", 20, 0xFFE8C56A, true));
        titles.addView(label("Your GRIMY assistant", 12, 0xFF9A8FA8, false));
        header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));

        TextView gear = chip("⚙", false);
        gear.setOnClickListener(v -> showKeyDialog());
        header.addView(gear, new LinearLayout.LayoutParams(dp(44), dp(44)));
        root.addView(header);

        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        chatLog = new LinearLayout(this);
        chatLog.setOrientation(LinearLayout.VERTICAL);
        chatLog.setPadding(0, dp(16), 0, dp(16));
        scroll.addView(chatLog);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));

        addBubble("Orbit", "Hi — I'm Orbit. Ask me anything, or say things like open movies, check for updates, or help with the app.", false);

        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(8), 0, 0);

        input = new EditText(this);
        input.setHint("Message Orbit…");
        input.setHintTextColor(0xFF6E6578);
        input.setTextColor(Color.WHITE);
        input.setTextSize(15);
        input.setBackground(rounded(0xFF151321, 0x33E8C56A, 18));
        input.setPadding(dp(14), dp(12), dp(14), dp(12));
        input.setMaxLines(4);
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        input.setImeOptions(EditorInfo.IME_ACTION_SEND);
        input.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) { send(); return true; }
            return false;
        });
        row.addView(input, new LinearLayout.LayoutParams(0, -2, 1));

        sendBtn = chip("Send", true);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(dp(72), dp(48));
        sp.leftMargin = dp(8);
        row.addView(sendBtn, sp);
        sendBtn.setOnClickListener(v -> send());
        root.addView(row);

        if (apiKey().isEmpty()) main.postDelayed(this::showKeyDialog, 400);
    }

    private void send() {
        if (busy) return;
        String text = input.getText() == null ? "" : input.getText().toString().trim();
        if (text.isEmpty()) return;

        String lower = text.toLowerCase();
        if (lower.contains("open movie") || lower.equals("movies") || lower.contains("watch movie")) {
            input.setText("");
            addBubble("You", text, true);
            addBubble("Orbit", "Opening Movies…", false);
            startActivity(new android.content.Intent(this, LauncherActivity.class)
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_CLEAR_TOP));
            return;
        }
        if (lower.contains("update")) {
            input.setText("");
            addBubble("You", text, true);
            addBubble("Orbit", "Use Check for updates on the home screen to install the latest version.", false);
            return;
        }

        String key = apiKey();
        if (key.isEmpty()) {
            toast("Add your Grok API key in ⚙ to chat with Orbit.");
            showKeyDialog();
            return;
        }

        input.setText("");
        addBubble("You", text, true);
        history.add(new String[]{"user", text});
        busy = true;
        sendBtn.setAlpha(0.5f);
        TextView thinking = addBubble("Orbit", "Thinking…", false);

        new Thread(() -> {
            try {
                String reply = callGrok(key, text);
                history.add(new String[]{"assistant", reply});
                main.post(() -> {
                    thinking.setText(reply);
                    busy = false;
                    sendBtn.setAlpha(1f);
                    scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
                });
            } catch (Exception e) {
                String msg = e.getMessage() == null ? "Request failed" : e.getMessage();
                main.post(() -> {
                    thinking.setText("Sorry — " + msg);
                    busy = false;
                    sendBtn.setAlpha(1f);
                });
            }
        }, "orbit-chat").start();
    }

    private String callGrok(String key, String userText) throws Exception {
        JSONArray messages = new JSONArray();
        messages.put(new JSONObject()
                .put("role", "system")
                .put("content", "You are Orbit, a helpful, concise assistant inside the GRIMY MOVIES Android app. "
                        + "Be friendly and brief. Help with movies, the app, general questions, and everyday tasks. "
                        + "Do not claim you can control the phone system beyond this app."));
        int start = Math.max(0, history.size() - 8);
        for (int i = start; i < history.size(); i++) {
            String[] h = history.get(i);
            messages.put(new JSONObject().put("role", h[0]).put("content", h[1]));
        }

        JSONObject body = new JSONObject()
                .put("model", MODEL)
                .put("messages", messages)
                .put("temperature", 0.7);

        HttpURLConnection c = (HttpURLConnection) new URL(XAI_URL).openConnection();
        c.setConnectTimeout(20000);
        c.setReadTimeout(60000);
        c.setRequestMethod("POST");
        c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Authorization", "Bearer " + key);
        c.setRequestProperty("User-Agent", "GRIMY-MOVIES-Orbit");

        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = c.getOutputStream()) { os.write(payload); }

        int code = c.getResponseCode();
        BufferedReader reader = new BufferedReader(new InputStreamReader(
                code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream(),
                StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder();
        String line;
        while ((line = reader.readLine()) != null) sb.append(line);
        reader.close();

        if (code < 200 || code >= 300) {
            if (code == 401 || code == 403) throw new Exception("API key rejected. Check ⚙ settings.");
            if (code == 429) throw new Exception("Rate limit hit. Try again in a moment.");
            throw new Exception("Orbit error (" + code + ")");
        }

        JSONObject res = new JSONObject(sb.toString());
        JSONArray choices = res.optJSONArray("choices");
        if (choices == null || choices.length() == 0) throw new Exception("Empty reply");
        return choices.getJSONObject(0).getJSONObject("message").optString("content", "").trim();
    }

    private void showKeyDialog() {
        final EditText field = new EditText(this);
        field.setHint("xai-… API key");
        field.setTextColor(Color.WHITE);
        field.setHintTextColor(0xFF6E6578);
        field.setBackgroundColor(0xFF151321);
        field.setPadding(dp(14), dp(12), dp(14), dp(12));
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        String existing = apiKey();
        if (!existing.isEmpty()) field.setText(existing);

        new AlertDialog.Builder(this)
                .setTitle("Orbit · Grok API key")
                .setMessage("Stored only on this phone. Never put a shared key in the APK. For all users, run a small server that holds your key.")
                .setView(field)
                .setPositiveButton("Save", (d, w) -> {
                    String k = field.getText() == null ? "" : field.getText().toString().trim();
                    prefs().edit().putString(KEY_API, k).apply();
                    toast(k.isEmpty() ? "Key cleared" : "Key saved on this device");
                })
                .setNegativeButton("Cancel", null)
                .setNeutralButton("Clear", (d, w) -> {
                    prefs().edit().remove(KEY_API).apply();
                    toast("Key cleared");
                })
                .show();
    }

    private TextView addBubble(String who, String text, boolean mine) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        wrap.setPadding(0, dp(6), 0, dp(6));
        wrap.setGravity(mine ? Gravity.END : Gravity.START);

        TextView whoTv = label(who, 11, mine ? 0xFF9B78FF : 0xFFE8C56A, true);
        whoTv.setPadding(dp(4), 0, dp(4), dp(2));
        wrap.addView(whoTv);

        TextView bubble = label(text, 14, 0xFFF5F0FA, false);
        bubble.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(mine ? 0xFF2A1F3D : 0xFF151321);
        bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), mine ? 0x449B78FF : 0x44E8C56A);
        bubble.setBackground(bg);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, -2);
        bp.setMargins(mine ? dp(40) : 0, 0, mine ? 0 : dp(40), 0);
        wrap.addView(bubble, bp);

        chatLog.addView(wrap);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
        return bubble;
    }

    private SharedPreferences prefs() { return getSharedPreferences(PREF, MODE_PRIVATE); }
    private String apiKey() {
        String k = prefs().getString(KEY_API, "");
        return k == null ? "" : k.trim();
    }

    private TextView label(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private TextView chip(String s, boolean primary) {
        TextView t = label(s, 14, primary ? 0xFF1A1208 : Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setBackground(rounded(primary ? 0xFFE8C56A : 0xFF151321, 0x55E8C56A, 14));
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
}
