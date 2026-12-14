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
    private static final String KEY_API = "xai_api_key";
    private static final String KEY_VOICE = "orbit_voice_out";
    private static final String KEY_HANDS_FREE = "orbit_hands_free";
    private static final String XAI_URL = "https://api.x.ai/v1/chat/completions";
    private static final String MODEL = "grok-2-latest";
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF030712);
        getWindow().setNavigationBarColor(0xFF030712);
        voiceOut = prefs().getBoolean(KEY_VOICE, true);
        handsFree = prefs().getBoolean(KEY_HANDS_FREE, false);
        tts = new TextToSpeech(this, this);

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
        titles.addView(label("Jarvis full · 4.5.3", 12, 0xFF7A8BA8, false));
        header.addView(titles, new LinearLayout.LayoutParams(0, -2, 1));
        TextView perms = chip("SETUP", false);
        perms.setOnClickListener(v -> showPermissionHub());
        header.addView(perms, new LinearLayout.LayoutParams(dp(64), dp(42)));
        TextView gear = chip("⚙", false);
        gear.setOnClickListener(v -> showKeyDialog());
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
        addBubble("Orbit", "4.5.3: media, brightness, timer/alarm, clipboard, dial, share, floating bubble. SETUP for Accessibility + Overlay.", false);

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

    private String statusText() {
        return "● " + (OrbitAccessibilityService.isConnected() ? "Phone control ON" : "Phone control OFF")
                + (handsFree ? " · hands-free" : "");
    }

    @Override protected void onResume() {
        super.onResume();
        if (statusLine != null) statusLine.setText(statusText());
    }

    @Override public void onInit(int status) {
        ttsReady = status == TextToSpeech.SUCCESS;
        if (ttsReady && tts != null) {
            tts.setLanguage(Locale.getDefault());
            tts.setSpeechRate(1.05f);
            tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String utteranceId) {}
                @Override public void onError(String utteranceId) {}
                @Override public void onDone(String utteranceId) {
                    if (handsFree) main.postDelayed(() -> startVoiceInput(), 400);
                }
            });
        }
    }

    private void startVoiceInput() {
        if (Build.VERSION.SDK_INT >= 23 && checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC); return;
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
        if (requestCode == REQ_MIC && grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) startVoiceInput();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_SPEECH && resultCode == RESULT_OK && data != null) {
            ArrayList<String> results = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
            if (results != null && !results.isEmpty()) { input.setText(results.get(0)); send(); }
        }
    }

    private void send() {
        if (busy) return;
        String text = input.getText() == null ? "" : input.getText().toString().trim();
        if (text.isEmpty()) return;
        String cleaned = text.replaceAll("(?i)^(hey\\s+)?(orbit|jarvis|ok\\s+orbit)[,\\s]*", "").trim();
        if (cleaned.isEmpty()) cleaned = text;
        String handled = tryLocalCommand(cleaned);
        if (handled != null) {
            input.setText(""); addBubble("You", text, true); addBubble("Orbit", handled, false); speak(handled); return;
        }
        String key = apiKey();
        if (key.isEmpty()) { toast("Add API key in ⚙"); showKeyDialog(); return; }
        input.setText(""); addBubble("You", text, true);
        String screen = OrbitAccessibilityService.readScreenText(400);
        String userMsg = cleaned;
        if (screen != null && screen.length() > 10) userMsg = cleaned + "\n\n[Screen]: " + screen;
        history.add(new String[]{"user", userMsg});
        busy = true; sendBtn.setAlpha(0.5f); micBtn.setAlpha(0.5f);
        TextView thinking = addBubble("Orbit", "Working…", false);
        new Thread(() -> {
            try {
                String reply = callGrok(key);
                history.add(new String[]{"assistant", reply});
                main.post(() -> {
                    thinking.setText(reply); busy = false; sendBtn.setAlpha(1f); micBtn.setAlpha(1f);
                    scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN)); speak(reply);
                });
            } catch (Exception e) {
                String msg = e.getMessage() == null ? "Failed" : e.getMessage();
                main.post(() -> { thinking.setText("Sorry — " + msg); busy = false; sendBtn.setAlpha(1f); micBtn.setAlpha(1f); });
            }
        }, "orbit-chat").start();
    }

    private String tryLocalCommand(String text) {
        String lower = text.toLowerCase(Locale.ROOT).trim();
        if (containsAny(lower, "what can you do", "help", "commands"))
            return "Apps · volume · torch · battery · play/pause/next · brightness · timer/alarm · clipboard · dial · share · bubble · click/type/scroll/read · Home/Back. SETUP first.";
        if (containsAny(lower, "hands free", "hands-free")) {
            handsFree = !handsFree; prefs().edit().putBoolean(KEY_HANDS_FREE, handsFree).apply();
            if (statusLine != null) statusLine.setText(statusText());
            return handsFree ? "Hands-free on." : "Hands-free off.";
        }
        if (containsAny(lower, "stop talking", "be quiet", "mute voice")) {
            voiceOut = false; handsFree = false;
            prefs().edit().putBoolean(KEY_VOICE, false).putBoolean(KEY_HANDS_FREE, false).apply();
            if (tts != null) tts.stop(); return "Voice off.";
        }
        if (containsAny(lower, "battery")) return batteryStatus();
        if (containsAny(lower, "what time", "current time"))
            return "It's " + new SimpleDateFormat("h:mm a", Locale.getDefault()).format(new Date()) + ".";
        if (containsAny(lower, "volume up", "louder")) { adjustVolume(AudioManager.ADJUST_RAISE); return "Volume up."; }
        if (containsAny(lower, "volume down", "quieter")) { adjustVolume(AudioManager.ADJUST_LOWER); return "Volume down."; }
        if (containsAny(lower, "mute") && !lower.contains("unmute")) { adjustVolume(AudioManager.ADJUST_MUTE); return "Muted."; }
        if (containsAny(lower, "unmute")) { adjustVolume(AudioManager.ADJUST_UNMUTE); return "Unmuted."; }
        if (containsAny(lower, "play music", "resume music") || lower.equals("play")) { mediaKey(KeyEvent.KEYCODE_MEDIA_PLAY); return "Play."; }
        if (containsAny(lower, "pause music", "stop music") || lower.equals("pause")) { mediaKey(KeyEvent.KEYCODE_MEDIA_PAUSE); return "Pause."; }
        if (containsAny(lower, "next song", "next track", "skip")) { mediaKey(KeyEvent.KEYCODE_MEDIA_NEXT); return "Next track."; }
        if (containsAny(lower, "previous song", "previous track")) { mediaKey(KeyEvent.KEYCODE_MEDIA_PREVIOUS); return "Previous track."; }
        if (containsAny(lower, "brightness up", "brighter")) return setBrightnessDelta(40);
        if (containsAny(lower, "brightness down", "dimmer")) return setBrightnessDelta(-40);
        if (containsAny(lower, "max brightness")) return setBrightnessValue(255);
        if (containsAny(lower, "flashlight", "torch")) {
            boolean on = lower.contains("off") ? false : lower.contains("on") ? true : !torchOn;
            if (setTorch(on)) { torchOn = on; return on ? "Flashlight on." : "Flashlight off."; }
            return "Could not control flashlight.";
        }
        Matcher timerM = Pattern.compile("(?i)(?:set\\s+)?(?:a\\s+)?timer\\s+(?:for\\s+)?(\\d+)\\s*(seconds?|secs?|minutes?|mins?|hours?|hrs?)?").matcher(lower);
        if (timerM.find()) {
            int n = Integer.parseInt(timerM.group(1));
            String unit = timerM.group(2) == null ? "minutes" : timerM.group(2);
            int secs = n;
            if (unit.startsWith("min")) secs = n * 60;
            else if (unit.startsWith("hour") || unit.startsWith("hr")) secs = n * 3600;
            try {
                startActivity(new Intent(AlarmClock.ACTION_SET_TIMER).putExtra(AlarmClock.EXTRA_LENGTH, secs).putExtra(AlarmClock.EXTRA_SKIP_UI, false));
                return "Timer for " + n + " " + unit + ".";
            } catch (Exception e) { return "No timer app."; }
        }
        Matcher alarmM = Pattern.compile("(?i)(?:set\\s+)?(?:an\\s+)?alarm\\s+(?:for\\s+)?(\\d{1,2})(?::(\\d{2}))?\\s*(am|pm)?").matcher(lower);
        if (alarmM.find()) {
            int h = Integer.parseInt(alarmM.group(1));
            int m = alarmM.group(2) != null ? Integer.parseInt(alarmM.group(2)) : 0;
            String ap = alarmM.group(3);
            if (ap != null) { if (ap.equals("pm") && h < 12) h += 12; if (ap.equals("am") && h == 12) h = 0; }
            try {
                startActivity(new Intent(AlarmClock.ACTION_SET_ALARM).putExtra(AlarmClock.EXTRA_HOUR, h).putExtra(AlarmClock.EXTRA_MINUTES, m).putExtra(AlarmClock.EXTRA_SKIP_UI, false));
                return "Alarm set.";
            } catch (Exception e) { return "No alarm app."; }
        }
        if (containsAny(lower, "read clipboard", "what's on clipboard", "whats on clipboard")) {
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null && cm.hasPrimaryClip() && cm.getPrimaryClip() != null && cm.getPrimaryClip().getItemCount() > 0) {
                CharSequence t = cm.getPrimaryClip().getItemAt(0).coerceToText(this);
                if (t != null && t.length() > 0) return "Clipboard: " + t;
            }
            return "Clipboard empty.";
        }
        if (lower.startsWith("copy ")) {
            String content = text.replaceFirst("(?i)^copy(?:\\s+to\\s+clipboard)?\\s+", "").trim();
            ClipboardManager cm = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
            if (cm != null) { cm.setPrimaryClip(ClipData.newPlainText("orbit", content)); return "Copied."; }
            return "Could not copy.";
        }
        Matcher dialM = Pattern.compile("(?i)(?:call|dial|phone)\\s+(\\+?[\\d\\s\\-]{5,})").matcher(lower);
        if (dialM.find()) {
            String num = dialM.group(1).replaceAll("[\\s\\-]", "");
            startActivity(new Intent(Intent.ACTION_DIAL, Uri.parse("tel:" + num)));
            return "Dialer opened for " + num + ". Confirm to call.";
        }
        if (lower.startsWith("share ")) {
            Intent i = new Intent(Intent.ACTION_SEND); i.setType("text/plain"); i.putExtra(Intent.EXTRA_TEXT, text.substring(6).trim());
            startActivity(Intent.createChooser(i, "Share via")); return "Share sheet opened.";
        }
        if (containsAny(lower, "show floating bubble", "show bubble", "floating orb")) {
            if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
                openOverlaySettings(); return "Allow overlay, then say show bubble again.";
            }
            startService(new Intent(this, OrbitBubbleService.class));
            return "Floating Orbit on. Drag it; tap to open me.";
        }
        if (containsAny(lower, "hide floating bubble", "hide bubble")) {
            stopService(new Intent(this, OrbitBubbleService.class)); return "Bubble hidden.";
        }
        if (containsAny(lower, "go home", "home screen")) {
            if (OrbitAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_HOME)) return "Home.";
            startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
            return "Home.";
        }
        if (containsAny(lower, "go back", "press back")) {
            if (OrbitAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_BACK)) return "Back."; return needA11y();
        }
        if (containsAny(lower, "recent apps", "recents")) {
            if (OrbitAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_RECENTS)) return "Recents."; return needA11y();
        }
        if (containsAny(lower, "open notifications")) {
            if (OrbitAccessibilityService.perform(AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS)) return "Notifications."; return needA11y();
        }
        Matcher clickM = Pattern.compile("(?i)^(?:click|tap|press)\\s+(?:on\\s+)?[\"']?(.+?)[\"']?$").matcher(lower);
        if (clickM.matches()) {
            if (!OrbitAccessibilityService.isConnected()) return needA11y();
            String label = clickM.group(1).trim();
            return OrbitAccessibilityService.clickByText(label) ? "Clicked \"" + label + "\"." : "Couldn't find \"" + label + "\".";
        }
        Matcher typeM = Pattern.compile("(?i)^(?:type|write|enter)\\s+[\"']?(.+?)[\"']?$").matcher(text.trim());
        if (typeM.matches()) {
            if (!OrbitAccessibilityService.isConnected()) return needA11y();
            return OrbitAccessibilityService.typeText(typeM.group(1).trim()) ? "Typed." : "Focus a text field first.";
        }
        if (containsAny(lower, "scroll down")) {
            if (!OrbitAccessibilityService.isConnected()) return needA11y();
            return OrbitAccessibilityService.scroll(true) ? "Scrolled down." : "Nothing to scroll.";
        }
        if (containsAny(lower, "scroll up")) {
            if (!OrbitAccessibilityService.isConnected()) return needA11y();
            return OrbitAccessibilityService.scroll(false) ? "Scrolled up." : "Nothing to scroll.";
        }
        if (containsAny(lower, "read the screen", "read screen", "what's on screen")) {
            if (!OrbitAccessibilityService.isConnected()) return needA11y();
            String screen = OrbitAccessibilityService.readScreenText(600);
            if (screen == null || screen.isEmpty()) return "No readable text.";
            if (screen.length() > 280) screen = screen.substring(0, 277) + "…";
            return "On screen: " + screen;
        }
        if (containsAny(lower, "open settings")) { startActivity(new Intent(Settings.ACTION_SETTINGS)); return "Settings."; }
        if (containsAny(lower, "wifi settings")) { startActivity(new Intent(Settings.ACTION_WIFI_SETTINGS)); return "Wi‑Fi settings."; }
        if (containsAny(lower, "open camera")) {
            try { startActivity(new Intent(android.provider.MediaStore.ACTION_IMAGE_CAPTURE)); return "Camera."; }
            catch (Exception e) { String r = openAppByName("camera"); if (r != null) return r; }
        }
        if (lower.startsWith("open ") || lower.startsWith("launch ")) {
            String name = lower.replaceFirst("^(open|launch)\\s+", "").trim();
            String r = openAppByName(name); if (r != null) return r;
        }
        if (containsAny(lower, "whatsapp")) { String r = openAppByName("whatsapp"); if (r != null) return r; }
        if (containsAny(lower, "youtube")) { String r = openAppByName("youtube"); if (r != null) return r; }
        if (lower.startsWith("search ") || lower.startsWith("google ")) {
            String q = lower.replaceFirst("^(search|google)\\s+", "").trim();
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=" + Uri.encode(q))));
            return "Searching for " + q + ".";
        }
        if (containsAny(lower, "enable accessibility", "phone control")) {
            openAccessibilitySettings(); return "Enable Orbit in Accessibility.";
        }
        return null;
    }

    private void mediaKey(int keyCode) {
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (am == null) return;
        long t = System.currentTimeMillis();
        am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_DOWN, keyCode, 0));
        am.dispatchMediaKeyEvent(new KeyEvent(t, t, KeyEvent.ACTION_UP, keyCode, 0));
    }

    private String setBrightnessDelta(int delta) {
        try {
            if (Build.VERSION.SDK_INT >= 23 && !Settings.System.canWrite(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName())));
                return "Allow modify system settings, then retry.";
            }
            int cur = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, 128);
            Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, Math.max(1, Math.min(255, cur + delta)));
            return "Brightness adjusted.";
        } catch (Exception e) { return "Could not change brightness."; }
    }

    private String setBrightnessValue(int value) {
        try {
            if (Build.VERSION.SDK_INT >= 23 && !Settings.System.canWrite(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_WRITE_SETTINGS, Uri.parse("package:" + getPackageName())));
                return "Allow modify system settings, then retry.";
            }
            Settings.System.putInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS, Math.max(1, Math.min(255, value)));
            return "Brightness set.";
        } catch (Exception e) { return "Could not change brightness."; }
    }

    private String needA11y() { return "Enable Orbit Phone Control in SETUP → Accessibility."; }

    private String batteryStatus() {
        try {
            BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
            int pct = bm != null ? bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) : -1;
            Intent bat = registerReceiver(null, new android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            int status = bat != null ? bat.getIntExtra(BatteryManager.EXTRA_STATUS, -1) : -1;
            boolean charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL;
            if (pct < 0) return "Battery unavailable.";
            return "Battery is at " + pct + "%" + (charging ? " and charging." : ".");
        } catch (Exception e) { return "Could not read battery."; }
    }

    private void adjustVolume(int direction) {
        AudioManager am = (AudioManager) getSystemService(AUDIO_SERVICE);
        if (am != null) am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI);
    }

    private boolean setTorch(boolean on) {
        try {
            CameraManager cm = (CameraManager) getSystemService(CAMERA_SERVICE);
            if (cm == null) return false;
            for (String id : cm.getCameraIdList()) {
                try { cm.setTorchMode(id, on); return true; } catch (CameraAccessException ignored) {}
            }
        } catch (Exception ignored) {}
        return false;
    }

    private String openAppByName(String name) {
        if (name == null || name.isEmpty()) return null;
        name = name.toLowerCase(Locale.ROOT).replace("app", "").trim();
        String[][] aliases = {
                {"whatsapp", "com.whatsapp"}, {"youtube", "com.google.android.youtube"},
                {"chrome", "com.android.chrome"}, {"instagram", "com.instagram.android"},
                {"tiktok", "com.zhiliaoapp.musically"}, {"telegram", "org.telegram.messenger"},
                {"gmail", "com.google.android.gm"}, {"maps", "com.google.android.apps.maps"},
                {"spotify", "com.spotify.music"}, {"camera", "com.android.camera"},
                {"settings", "com.android.settings"}, {"facebook", "com.facebook.katana"}
        };
        PackageManager pm = getPackageManager();
        for (String[] a : aliases) {
            if (name.contains(a[0]) || a[0].contains(name)) {
                Intent launch = pm.getLaunchIntentForPackage(a[1]);
                if (launch != null) { launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); startActivity(launch); return "Opening " + a[0] + "."; }
            }
        }
        Intent main = new Intent(Intent.ACTION_MAIN, null);
        main.addCategory(Intent.CATEGORY_LAUNCHER);
        List<ResolveInfo> list = pm.queryIntentActivities(main, 0);
        ResolveInfo best = null;
        for (ResolveInfo ri : list) {
            CharSequence label = ri.loadLabel(pm);
            if (label == null) continue;
            String l = label.toString().toLowerCase(Locale.ROOT);
            if (l.equals(name) || l.contains(name) || name.contains(l)) { best = ri; if (l.equals(name)) break; }
        }
        if (best != null) {
            Intent launch = new Intent(Intent.ACTION_MAIN);
            launch.addCategory(Intent.CATEGORY_LAUNCHER);
            launch.setComponent(new ComponentName(best.activityInfo.packageName, best.activityInfo.name));
            launch.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(launch);
            return "Opening " + best.loadLabel(pm) + ".";
        }
        return "Couldn't find app \"" + name + "\".";
    }

    private static boolean containsAny(String hay, String... needles) {
        for (String n : needles) if (hay.contains(n)) return true;
        return false;
    }

    private void speak(String text) {
        if (!voiceOut || !ttsReady || tts == null || text == null) return;
        String say = text.length() > 320 ? text.substring(0, 317) + "…" : text;
        tts.speak(say, TextToSpeech.QUEUE_FLUSH, null, "orbit-reply");
    }

    private String callGrok(String key) throws Exception {
        JSONArray messages = new JSONArray();
        messages.put(new JSONObject().put("role", "system").put("content", "You are Orbit, Jarvis-style AI in NEXORA. Brief and efficient."));
        int start = Math.max(0, history.size() - 10);
        for (int i = start; i < history.size(); i++) {
            String[] h = history.get(i);
            messages.put(new JSONObject().put("role", h[0]).put("content", h[1]));
        }
        JSONObject body = new JSONObject().put("model", MODEL).put("messages", messages).put("temperature", 0.7);
        HttpURLConnection c = (HttpURLConnection) new URL(XAI_URL).openConnection();
        c.setConnectTimeout(20000); c.setReadTimeout(60000);
        c.setRequestMethod("POST"); c.setDoOutput(true);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("Authorization", "Bearer " + key);
        c.setRequestProperty("User-Agent", "NEXORA-Orbit/4.5.3");
        byte[] payload = body.toString().getBytes(StandardCharsets.UTF_8);
        try (OutputStream os = c.getOutputStream()) { os.write(payload); }
        int code = c.getResponseCode();
        BufferedReader reader = new BufferedReader(new InputStreamReader(
                code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream(), StandardCharsets.UTF_8));
        StringBuilder sb = new StringBuilder(); String line;
        while ((line = reader.readLine()) != null) sb.append(line); reader.close();
        if (code < 200 || code >= 300) {
            if (code == 401 || code == 403) throw new Exception("API key rejected.");
            if (code == 429) throw new Exception("Rate limit.");
            throw new Exception("Orbit error (" + code + ")");
        }
        JSONObject res = new JSONObject(sb.toString());
        JSONArray choices = res.optJSONArray("choices");
        if (choices == null || choices.length() == 0) throw new Exception("Empty reply");
        return choices.getJSONObject(0).getJSONObject("message").optString("content", "").trim();
    }

    private void showPermissionHub() {
        boolean mic = Build.VERSION.SDK_INT < 23 || checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED;
        boolean a11y = OrbitAccessibilityService.isConnected();
        boolean overlay = Build.VERSION.SDK_INT < 23 || Settings.canDrawOverlays(this);
        boolean write = Build.VERSION.SDK_INT < 23 || Settings.System.canWrite(this);
        String msg = "Permissions:\n\n" + (mic ? "✓" : "○") + " Microphone\n" + (a11y ? "✓" : "○") + " Accessibility\n"
                + (overlay ? "✓" : "○") + " Overlay (bubble)\n" + (write ? "✓" : "○") + " Write settings (brightness)\n";
        new AlertDialog.Builder(this).setTitle("Orbit · SETUP").setMessage(msg)
                .setPositiveButton("Mic", (d, w) -> {
                    if (Build.VERSION.SDK_INT >= 23) requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQ_MIC);
                })
                .setNeutralButton("Accessibility", (d, w) -> openAccessibilitySettings())
                .setNegativeButton("Overlay", (d, w) -> openOverlaySettings()).show();
    }

    private void openAccessibilitySettings() {
        try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        catch (Exception e) { toast("Settings → Accessibility → Orbit"); }
    }

    private void openOverlaySettings() {
        try {
            if (Build.VERSION.SDK_INT >= 23)
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
        } catch (Exception e) { toast("Settings → Display over other apps"); }
    }

    private void showKeyDialog() {
        final EditText field = new EditText(this);
        field.setHint("xAI API key"); field.setTextColor(Color.WHITE); field.setHintTextColor(0xFF5A6A80);
        field.setBackgroundColor(0xFF0C1220); field.setPadding(dp(14), dp(12), dp(14), dp(12));
        field.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        String existing = apiKey(); if (!existing.isEmpty()) field.setText(existing);
        new AlertDialog.Builder(this).setTitle("Orbit · API key").setMessage("Stored only on this phone.").setView(field)
                .setPositiveButton("Save", (d, w) -> {
                    String k = field.getText() == null ? "" : field.getText().toString().trim();
                    prefs().edit().putString(KEY_API, k).apply(); toast(k.isEmpty() ? "Cleared" : "Saved");
                }).setNegativeButton("Cancel", null)
                .setNeutralButton("Clear", (d, w) -> { prefs().edit().remove(KEY_API).apply(); toast("Cleared"); }).show();
    }

    private TextView addBubble(String who, String text, boolean mine) {
        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL); wrap.setPadding(0, dp(6), 0, dp(6));
        wrap.setGravity(mine ? Gravity.END : Gravity.START);
        TextView whoTv = label(who, 11, mine ? 0xFF9B78FF : 0xFF5CE1FF, true);
        whoTv.setPadding(dp(4), 0, dp(4), dp(2)); wrap.addView(whoTv);
        TextView bubble = label(text, 14, 0xFFE8EEF8, false);
        bubble.setPadding(dp(14), dp(10), dp(14), dp(10));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(mine ? 0xFF1A1530 : 0xFF0C1220); bg.setCornerRadius(dp(16));
        bg.setStroke(dp(1), mine ? 0x559B78FF : 0x555CE1FF); bubble.setBackground(bg);
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-2, -2);
        bp.setMargins(mine ? dp(36) : 0, 0, mine ? 0 : dp(36), 0);
        wrap.addView(bubble, bp); chatLog.addView(wrap);
        scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN)); return bubble;
    }

    private SharedPreferences prefs() { return getSharedPreferences(PREF, MODE_PRIVATE); }
    private String apiKey() { String k = prefs().getString(KEY_API, ""); return k == null ? "" : k.trim(); }
    private TextView label(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(s); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD); return t;
    }
    private TextView chip(String s, boolean primary) {
        TextView t = label(s, 13, primary ? 0xFF031018 : Color.WHITE, true);
        t.setGravity(Gravity.CENTER); t.setBackground(rounded(primary ? 0xFF5CE1FF : 0xFF0C1220, 0x665CE1FF, 14));
        t.setClickable(true); t.setFocusable(true); return t;
    }
    private GradientDrawable rounded(int fill, int stroke, int radiusDp) {
        GradientDrawable g = new GradientDrawable(); g.setColor(fill); g.setCornerRadius(dp(radiusDp)); g.setStroke(dp(1), stroke); return g;
    }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onDestroy() {
        if (tts != null) { tts.stop(); tts.shutdown(); tts = null; }
        if (torchOn) setTorch(false);
        super.onDestroy();
    }
}
