package com.novahome.launcher;

import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.animation.ValueAnimator;
import android.media.session.MediaController;
import android.media.MediaMetadata;
import android.media.session.MediaSessionManager;
import android.media.session.PlaybackState;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.service.notification.NotificationListenerService;
import android.service.notification.StatusBarNotification;
import android.view.Gravity;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.content.SharedPreferences;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.ImageView;
import android.widget.SeekBar;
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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * NEXORA ISLAND: local-only notification and battery island with GRIMI AI entry.
 * Android notification access and draw-over-apps permission are user controlled.
 */
public final class NexoraIslandService extends NotificationListenerService {
    private static final String SUPABASE_URL = "https://grdiscsxmmhlyoaxjnko.supabase.co";
    private static final String SUPABASE_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private WindowManager windowManager;
    private LinearLayout island;
    private WindowManager.LayoutParams layout;
    private boolean expanded;
    private TextView headline, mark, expandHint;
    private boolean unread;
    private android.app.Dialog blurDialog;
    private IslandLens lens;
    private boolean peeking, torchOn, batterySeen;
    private int barFrame;
    private TextView detail;
    private TextView status;
    private EditText aiInput;
    private LinearLayout actions;
    private ScrollView actionScroll;
    private String latestNotificationKey;
    private String latestTitle = "NEXORA ISLAND";
    private String latestText = "Your phone, in one living pill.";
    private String originalNotificationTitle = "NEXORA ISLAND";
    private String originalNotificationText = "Your phone, in one living pill.";
    private Notification.Action[] latestActions;
    private boolean batteryReceiverRegistered;
    private boolean preferenceListenerRegistered;
    private final SharedPreferences.OnSharedPreferenceChangeListener islandPrefsListener = (prefs, key) -> {
        if (layout == null || island == null) return;
        if ("island_offset".equals(key)) layout.y = topPx();
        if ("island_width".equals(key) && !expanded) layout.width = compactWidthPx();
        if ("island_height".equals(key) && !expanded) layout.height = compactHeightPx();
        if ("island_height".equals(key)) try { pushLayout(); } catch (Exception ignored) {}
        if ("glass_bend".equals(key)) island.invalidate();
        if ("glass_bend".equals(key) && lens != null) lens.invalidateSelf();
        if ("liquid_glass".equals(key)) {
            detachMediaSessions();
            removeIsland();
            showIsland();
            attachMediaSessions();
        }
        try { pushLayout(); } catch (Exception ignored) {}
        if ("media_controls".equals(key)) {
            refreshMedia();
            updateMediaTicker();
        }
        if ("hide_previews".equals(key)) {
            boolean hidePreview = prefs.getBoolean(key, false);
            latestTitle = hidePreview ? "New notification" : originalNotificationTitle;
            latestText = hidePreview ? "Open the app to view it" : originalNotificationText;
            if (headline != null && !expanded) refreshCompact();
            if (detail != null) detail.setText(latestText);
            renderNotificationActions();
        }
        if ("reduced_motion".equals(key) && island != null) island.animate().cancel();
    };
    private PendingIntent latestIntent;
    private int batteryLevel = -1;
    private boolean charging;
    private MediaSessionManager mediaSessionManager;
    private MediaController mediaController;
    private MediaController.Callback mediaCallback;
    private LinearLayout mediaPanel;
    private ImageView mediaArt;
    private TextView mediaTitle, mediaArtist, mediaPlay;
    private SeekBar mediaSeek;
    private boolean trackingMediaSeek;
    private final Runnable mediaTicker = new Runnable() {
        @Override public void run() {
            updateMediaProgress();
            if (mediaController != null
                    && getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("media_controls", true)) {
                main.postDelayed(this, 1000);
            }
        }
    };

    private void updateMediaTicker() {
        main.removeCallbacks(mediaTicker);
        if (mediaController != null
                && getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("media_controls", true)) {
            main.post(mediaTicker);
        }
    }
    private final MediaSessionManager.OnActiveSessionsChangedListener mediaSessionsChanged =
            controllers -> main.post(() -> chooseMediaController(controllers));
    private boolean settingsReceiverRegistered;
    private final BroadcastReceiver settingsChangedReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (island != null && layout != null && layout.type != windowType()) {
                detachMediaSessions();
                removeIsland();
                showIsland();
                attachMediaSessions();
                updateMediaTicker();
            }
            if (island == null) showIsland();
            if (layout != null && island != null) {
                SharedPreferences prefs = getSharedPreferences("nexora_island", MODE_PRIVATE);
                layout.y = topPx();
                if (!expanded) {
                    layout.width = compactWidthPx();
                    layout.height = compactHeightPx();
                }
                try { pushLayout(); } catch (Exception ignored) {}
                refreshMedia();
                refreshCompact();
            }
        }
    };
    private final BroadcastReceiver batteryReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context context, Intent intent) {
            if (intent == null) return;
            if (Intent.ACTION_SCREEN_OFF.equals(intent.getAction())) {
                if (expanded) toggleExpanded();
                return;
            }
            int level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100);
            int plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0);
            if (level >= 0 && scale > 0) batteryLevel = Math.round(level * 100f / scale);
            boolean wasCharging = charging;
            boolean known = batterySeen;
            batterySeen = true;
            charging = plugged != 0;
            refreshCompact();
            if (known && charging && !wasCharging) peek("\u26a1 Charging  \u00b7  " + batteryLevel + "%");
        }
    };

    @Override public void onListenerConnected() {
        super.onListenerConnected();
        main.post(() -> {
            if (!preferenceListenerRegistered) {
                getSharedPreferences("nexora_island", MODE_PRIVATE).registerOnSharedPreferenceChangeListener(islandPrefsListener);
                preferenceListenerRegistered = true;
            }
            if (!batteryReceiverRegistered) {
                try {
                    IntentFilter batteryFilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
                    batteryFilter.addAction(Intent.ACTION_SCREEN_OFF);
                    registerReceiver(batteryReceiver, batteryFilter);
                    batteryReceiverRegistered = true;
                } catch (Exception ignored) {}
            }
            if (!settingsReceiverRegistered) {
                try {
                    IntentFilter settingsFilter = new IntentFilter("com.novahome.launcher.NEXORA_ISLAND_SETTINGS_CHANGED");
                    if (Build.VERSION.SDK_INT >= 33) registerReceiver(settingsChangedReceiver, settingsFilter, Context.RECEIVER_NOT_EXPORTED);
                    else registerReceiver(settingsChangedReceiver, settingsFilter);
                    settingsReceiverRegistered = true;
                } catch (Exception ignored) {}
            }
            showIsland();
            detachMediaSessions();
            attachMediaSessions();
            updateMediaTicker();
        });
    }

    @Override public void onListenerDisconnected() {
        detachMediaSessions();
        main.removeCallbacks(mediaTicker);
        if (preferenceListenerRegistered) {
            getSharedPreferences("nexora_island", MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(islandPrefsListener);
            preferenceListenerRegistered = false;
        }
        removeIsland();
        if (batteryReceiverRegistered) {
            try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
            batteryReceiverRegistered = false;
        }
        if (settingsReceiverRegistered) {
            try { unregisterReceiver(settingsChangedReceiver); } catch (Exception ignored) {}
            settingsReceiverRegistered = false;
        }
        super.onListenerDisconnected();
        // NotificationListenerService is system-bound; ask Android to rebind it if
        // the system disconnects it. Never try to launch it as an ordinary service.
        if (Build.VERSION.SDK_INT >= 24) {
            main.postDelayed(() -> {
                try {
                    NotificationListenerService.requestRebind(
                            new ComponentName(getPackageName(), NexoraIslandService.class.getName()));
                } catch (Exception ignored) {}
            }, 1500);
        }
    }

    @Override public void onNotificationPosted(StatusBarNotification sbn) {
        if (sbn == null || sbn.getPackageName().equals(getPackageName())) return;
        Notification n = sbn.getNotification();
        if (n == null || (n.flags & Notification.FLAG_ONGOING_EVENT) != 0 && n.extras == null) return;
        CharSequence title = n.extras == null ? null : n.extras.getCharSequence(Notification.EXTRA_TITLE);
        CharSequence text = n.extras == null ? null : n.extras.getCharSequence(Notification.EXTRA_TEXT);
        String app = sbn.getPackageName();
        if (app == null) return;
        try {
            CharSequence label = getPackageManager().getApplicationLabel(
                    getPackageManager().getApplicationInfo(app, 0));
            if (title == null || title.length() == 0) title = label;
        } catch (Exception ignored) {}
        boolean hidePreview = getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("hide_previews", false);
        originalNotificationTitle = title == null ? "Notification" : title.toString();
        originalNotificationText = text == null ? "New activity" : text.toString();
        latestTitle = hidePreview ? "New notification" : originalNotificationTitle;
        latestText = hidePreview ? "Open the app to view it" : originalNotificationText;
        latestIntent = n.contentIntent;
        latestNotificationKey = sbn.getKey();
        main.post(() -> {
            unread = !expanded;
            refreshCompact();
            if (detail != null) detail.setText(latestText);
            if (actions != null) buildNotificationActions(n);
            if ((n.flags & Notification.FLAG_ONGOING_EVENT) == 0) peek(latestTitle + "\n" + latestText);
        });
    }

    @Override public void onNotificationRemoved(StatusBarNotification sbn) {
        // The island intentionally keeps the latest alert until dismissed by the user.
    }

    private void showIsland() {
        if (island != null || Build.VERSION.SDK_INT < 23) return;
        OrbitAccessibilityService accessibility = OrbitAccessibilityService.get();
        if (accessibility == null && !Settings.canDrawOverlays(this)) return;
        Context host = accessibility != null ? accessibility : this;
        windowManager = (WindowManager) host.getSystemService(WINDOW_SERVICE);
        island = new LinearLayout(this);
        island.setOrientation(LinearLayout.VERTICAL);
        island.setPadding(dp(12), dp(4), dp(12), dp(4));
        applyLook();
        island.setElevation(dp(28));
                LinearLayout top = new LinearLayout(this);
        top.setGravity(Gravity.CENTER_VERTICAL);
        mark = text("◈", 17, 0xFFC9A9FF, true);
        top.addView(mark, new LinearLayout.LayoutParams(dp(26), dp(28)));
        headline = text(latestTitle, 12, Color.WHITE, true);
        top.addView(headline, new LinearLayout.LayoutParams(0, dp(28), 1));
        expandHint = text("", 11, 0xFFC9A9FF, true);
        top.addView(expandHint, new LinearLayout.LayoutParams(dp(40), dp(28)));
        expandHint.setGravity(Gravity.CENTER);
        island.addView(top);
        detail = text(latestText, 11, 0xFFB9B5C4, false);
        detail.setMaxLines(2);
        detail.setVisibility(View.GONE);
        detail.setOnClickListener(v -> {
            if (!expanded && !(peeking && latestIntent != null)) {
                toggleExpanded();
                return;
            }
            if (latestIntent != null) {
                try { latestIntent.send(); } catch (PendingIntent.CanceledException ignored) {}
            }
        });
        island.addView(detail);
        actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.VERTICAL);
        actions.setVisibility(View.GONE);
        actionScroll = new ScrollView(this);
        actionScroll.setFillViewport(false);
        actionScroll.setClipToPadding(false);
        actionScroll.setVisibility(View.GONE);
        actionScroll.addView(actions, new android.widget.FrameLayout.LayoutParams(-1, -2));
        island.addView(actionScroll, new LinearLayout.LayoutParams(-1, 0, 1f));
        addQuickTools();
        TextView aiLabel = text("✦  ASK GRIMI", 11, 0xFFC9A9FF, true);
        aiLabel.setPadding(0, dp(12), 0, dp(5));
        actions.addView(aiLabel);
        LinearLayout composer = new LinearLayout(this);
        composer.setGravity(Gravity.CENTER_VERTICAL);
        aiInput = new EditText(this);
        aiInput.setSingleLine(true);
        aiInput.setTextSize(13);
        aiInput.setTextColor(Color.WHITE);
        aiInput.setHintTextColor(0xFF898493);
        aiInput.setHint("Ask your island AI…");
        aiInput.setPadding(dp(10), 0, dp(8), 0);
        aiInput.setBackground(panel(0xFF191821, 0xFF393544, 18));
        composer.addView(aiInput, new LinearLayout.LayoutParams(0, dp(42), 1));
        TextView send = text("➤", 16, Color.WHITE, true);
        send.setGravity(Gravity.CENTER);
        send.setBackground(panel(0xFF8D6BE0, 0xFFAA91F2, 22));
        LinearLayout.LayoutParams sendLp = new LinearLayout.LayoutParams(dp(42), dp(42));
        sendLp.leftMargin = dp(8);
        composer.addView(send, sendLp);
        send.setOnClickListener(v -> askGrimi());
        actions.addView(composer);
        status = text("GRIMI is ready · private on this device", 10, 0xFF8F899C, false);
        status.setPadding(0, dp(7), 0, 0);
        actions.addView(status);
        addMediaControls();
        GestureDetector islandGestures = new GestureDetector(this, new GestureDetector.SimpleOnGestureListener() {
            @Override public boolean onDown(MotionEvent event) { return true; }
            @Override public boolean onSingleTapUp(MotionEvent event) { toggleExpanded(); return true; }
            @Override public void onLongPress(MotionEvent event) { if (!expanded) toggleExpanded(); }
            @Override public boolean onFling(MotionEvent start, MotionEvent end, float velocityX, float velocityY) {
                float dx = end.getX() - start.getX();
                float dy = end.getY() - start.getY();
                if (Math.abs(dy) > Math.abs(dx) && Math.abs(dy) > dp(35)) {
                    if (dy < 0 && expanded) toggleExpanded();
                    else if (dy > 0 && !expanded) toggleExpanded();
                    return true;
                }
                if (Math.abs(dx) > dp(55) && Math.abs(velocityX) > dp(150) && dx < 0
                        && latestNotificationKey != null) {
                    try { cancelNotification(latestNotificationKey); } catch (Exception ignored) {}
                    latestNotificationKey = null;
                    unread = false;
                    latestIntent = null;
                    latestActions = null;
                    originalNotificationTitle = "NEXORA ISLAND";
                    originalNotificationText = "You're all caught up.";
                    latestTitle = originalNotificationTitle;
                    latestText = originalNotificationText;
                    renderNotificationActions();
                    refreshCompact();
                    if (detail != null) detail.setText(latestText);
                    return true;
                }
                return false;
            }
        });
        View.OnTouchListener touch = (view, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_OUTSIDE) {
                if (expanded) toggleExpanded();
                return false;
            }
            jelly(event);
            return islandGestures.onTouchEvent(event);
        };
        top.setOnTouchListener(touch);
        island.setOnTouchListener(touch);

        int type = windowType();
        layout = new WindowManager.LayoutParams(compactWidthPx(), compactHeightPx(), type,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
                        | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                        | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                        | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
                PixelFormat.TRANSLUCENT);
        if (accessibility != null) layout.flags |= WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS;
        if (Build.VERSION.SDK_INT >= 30) {
            layout.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS;
        }
        layout.gravity = Gravity.TOP | Gravity.CENTER_HORIZONTAL;
        layout.y = topPx();
        try {
            attachWindow(host);
            if (lensSupported()) {
                lens = new IslandLens(accessibility, island, this::applyLook);
                lens.start();
            }
            refreshCompact();
        } catch (Exception e) {
            blurDialog = null;
            island = null;
        }
    }

    private void toggleExpanded() {
        if (island == null || layout == null) return;
        KeyguardManager keyguard = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        if (!expanded && keyguard != null && keyguard.isKeyguardLocked()) return;
        expanded = !expanded;
        main.removeCallbacks(endPeek);
        main.removeCallbacks(barTicker);
        peeking = false;
        if (detail != null) {
            detail.setMaxLines(2);
            detail.setGravity(Gravity.START);
            detail.setText(latestText);
        }
        if (expanded) {
            mark.setCompoundDrawables(null, null, null, null);
            unread = false;
            mark.setText("◈");
            expandHint.setText("⌃");
        }
        applyLook();
        int targetWidth = expanded ? Math.min(dp(360), getResources().getDisplayMetrics().widthPixels - dp(20)) : compactWidthPx();
        int targetHeight = expanded ? dp(390) : compactHeightPx();
        int startWidth = layout.width, startHeight = layout.height;
        layout.flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN
                | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL
                | WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH
                | (layout.type == windowType() && OrbitAccessibilityService.isConnected()
                        ? WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS : 0)
                | (expanded ? 0 : WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        detail.setVisibility(expanded ? View.VISIBLE : View.GONE);
        if (actionScroll != null) actionScroll.setVisibility(expanded ? View.VISIBLE : View.GONE);
        boolean reducedMotion = getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("reduced_motion", false);
        if (reducedMotion) {
            layout.width = targetWidth;
            layout.height = targetHeight;
            try { pushLayout(); } catch (Exception ignored) {}
        } else try {
            ValueAnimator morph = ValueAnimator.ofFloat(0f, 1f);
            morph.setDuration(460);
            morph.setInterpolator(new android.view.animation.OvershootInterpolator(1.5f));
            morph.addUpdateListener(a -> {
                float p = (Float) a.getAnimatedValue();
                layout.width = Math.round(startWidth + (targetWidth - startWidth) * p);
                layout.height = Math.round(startHeight + (targetHeight - startHeight) * p);
                try { pushLayout(); } catch (Exception ignored) {}
            });
            morph.start();
        } catch (Exception ignored) {
            layout.width = targetWidth; layout.height = targetHeight;
            try { pushLayout(); } catch (Exception ignoredAgain) {}
        }
        if (expanded) {
            headline.setText("NEXORA ISLAND");
        } else {
            refreshCompact();
            try { ((InputMethodManager)getSystemService(INPUT_METHOD_SERVICE))
                    .hideSoftInputFromWindow(aiInput.getWindowToken(), 0); } catch (Exception ignored) {}
        }
    }

    /** Accessibility overlays sit above the status bar, so the pill can wrap the camera. */
    private int windowType() {
        if (OrbitAccessibilityService.isConnected()) return WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY;
        return Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;
    }

    /**
     * Glass finish: tinted body, light sheen along the top and a bright rim. Overlay windows
     * cannot blur only the area behind themselves, so the glass is drawn, not refracted.
     */
    private void applyLook() {
        if (island == null) return;
        float radius = dp(expanded ? 32 : 18);
        if (!getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("liquid_glass", true)) {
            GradientDrawable black = new GradientDrawable();
            black.setColor(Color.BLACK);
            black.setCornerRadius(radius);
            island.setBackground(black);
            return;
        }
        // The open panel is denser so that text stays readable over bright apps.
        if (lens != null && lens.ready()) {
            lens.setLook(radius, expanded);
            island.setBackground(lens);
            return;
        }
        boolean blur = blurDialog != null;
        int[] tint = blur
                ? (expanded ? new int[]{0x99343A52, 0x8A0E1018, 0x99282440} : new int[]{0x554A5270, 0x330C0E16, 0x55463A68})
                : expanded
                ? new int[]{0xF2343A52, 0xEB0E1018, 0xF2282440}
                : new int[]{0xC04A5270, 0x990C0E16, 0xC0463A68};
        GradientDrawable body = new GradientDrawable(GradientDrawable.Orientation.TL_BR, tint);
        body.setCornerRadius(radius);
        GradientDrawable sheen = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
                new int[]{0x59FFFFFF, 0x0DFFFFFF, 0x00FFFFFF, 0x26FFFFFF});
        sheen.setCornerRadius(radius);
        GradientDrawable rim = new GradientDrawable();
        rim.setColor(Color.TRANSPARENT);
        rim.setCornerRadius(radius);
        rim.setStroke(Math.max(1, dp(1)), 0x8CFFFFFF);
        LayerDrawable glass = new LayerDrawable(new android.graphics.drawable.Drawable[]{body, sheen, rim});
        if (blur && Build.VERSION.SDK_INT >= 31) {
            island.setBackground(null);
            island.setElevation(0);
            blurDialog.getWindow().setBackgroundDrawable(glass);
            blurDialog.getWindow().setBackgroundBlurRadius(dp(24));
        } else island.setBackground(glass);
    }

    private int compactHeightPx() {
        return dp(getSharedPreferences("nexora_island", MODE_PRIVATE).getInt("island_height", 36));
    }

    private int compactWidthPx() {
        int chosen = dp(getSharedPreferences("nexora_island", MODE_PRIVATE).getInt("island_width", 190));
        return Math.min(chosen, getResources().getDisplayMetrics().widthPixels - dp(20));
    }

    /** Android 12+ can blur only what is behind a dialog window. Many budget phones switch this off. */
    private boolean blurSupported() {
        if (Build.VERSION.SDK_INT < 31 || lensSupported()) return false;
        WindowManager manager = (WindowManager) getSystemService(WINDOW_SERVICE);
        return manager.isCrossWindowBlurEnabled()
                && getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("liquid_glass", true);
    }

    private boolean lensSupported() {
        return Build.VERSION.SDK_INT >= 34 && OrbitAccessibilityService.isConnected()
                && getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("liquid_glass", true);
    }

    private void attachWindow(Context host) {
        if (!blurSupported()) {
            windowManager.addView(island, layout);
            return;
        }
        blurDialog = new android.app.Dialog(host, android.R.style.Theme_Translucent_NoTitleBar);
        android.view.Window window = blurDialog.getWindow();
        window.setType(layout.type);
        window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND);
        blurDialog.setCancelable(false);
        blurDialog.setContentView(island, new android.view.ViewGroup.LayoutParams(-1, -1));
        window.setAttributes(layout);
        applyLook();
        blurDialog.show();
    }

    private void pushLayout() {
        if (blurDialog != null) blurDialog.getWindow().setAttributes(layout);
        else windowManager.updateViewLayout(island, layout);
    }

    private void detachWindow() {
        if (blurDialog != null) {
            blurDialog.dismiss();
            blurDialog = null;
        } else windowManager.removeView(island);
    }

    /** Briefly grows the closed pill to show one line under the camera. */
    private void peek(String line) {
        KeyguardManager keyguard = (KeyguardManager) getSystemService(KEYGUARD_SERVICE);
        if (island == null || layout == null || detail == null || expanded
                || (keyguard != null && keyguard.isKeyguardLocked())) return;
        main.removeCallbacks(endPeek);
        peeking = true;
        detail.setMaxLines(2);
        detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
        detail.setGravity(Gravity.CENTER);
        detail.setText(line);
        detail.setVisibility(View.VISIBLE);
        layout.width = Math.max(compactWidthPx(),
                Math.min(dp(320), getResources().getDisplayMetrics().widthPixels - dp(20)));
        layout.height = compactHeightPx() + dp(42);
        try { pushLayout(); } catch (Exception ignored) {}
        pulse();
        main.postDelayed(endPeek, 5000);
    }

    private final Runnable endPeek = new Runnable() {
        @Override public void run() {
            if (!peeking) return;
            peeking = false;
            if (expanded || island == null || layout == null || detail == null) return;
            detail.setVisibility(View.GONE);
            detail.setText(latestText);
            layout.width = compactWidthPx();
            layout.height = compactHeightPx();
            try { pushLayout(); } catch (Exception ignored) {}
        }
    };

    private final Runnable barTicker = new Runnable() {
        @Override public void run() { refreshCompact(); }
    };

    private boolean musicPlaying() {
        if (mediaController == null
                || !getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("media_controls", true)) return false;
        PlaybackState state = mediaController.getPlaybackState();
        return state != null && state.getState() == PlaybackState.STATE_PLAYING;
    }

    private void showArt(boolean show) {
        android.graphics.Bitmap art = null;
        if (show && mediaController != null && mediaController.getMetadata() != null) {
            art = mediaController.getMetadata().getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (art == null) art = mediaController.getMetadata().getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        }
        if (art == null) {
            mark.setCompoundDrawables(null, null, null, null);
            if (show) mark.setText("\u266b");
            return;
        }
        androidx.core.graphics.drawable.RoundedBitmapDrawable round =
                androidx.core.graphics.drawable.RoundedBitmapDrawableFactory.create(getResources(),
                        android.graphics.Bitmap.createScaledBitmap(art, dp(22), dp(22), true));
        round.setCircular(true);
        round.setBounds(0, 0, dp(22), dp(22));
        mark.setText("");
        mark.setCompoundDrawables(round, null, null, null);
    }

    private void addQuickTools() {
        LinearLayout row = new LinearLayout(this);
        TextView torch = tool(row, "Torch");
        torch.setOnClickListener(v -> {
            try {
                android.hardware.camera2.CameraManager cameras =
                        (android.hardware.camera2.CameraManager) getSystemService(CAMERA_SERVICE);
                for (String id : cameras.getCameraIdList()) {
                    Boolean flash = cameras.getCameraCharacteristics(id)
                            .get(android.hardware.camera2.CameraCharacteristics.FLASH_INFO_AVAILABLE);
                    if (flash != null && flash) {
                        cameras.setTorchMode(id, !torchOn);
                        torchOn = !torchOn;
                        torch.setText(torchOn ? "Torch on" : "Torch");
                        break;
                    }
                }
            } catch (Exception e) {
                Toast.makeText(this, "Torch is not available right now.", Toast.LENGTH_SHORT).show();
            }
        });
        for (int minutes : new int[]{1, 5, 10}) {
            tool(row, minutes + " min").setOnClickListener(v -> {
                try {
                    startActivity(new Intent(android.provider.AlarmClock.ACTION_SET_TIMER)
                            .putExtra(android.provider.AlarmClock.EXTRA_LENGTH, minutes * 60)
                            .putExtra(android.provider.AlarmClock.EXTRA_SKIP_UI, true)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                    toggleExpanded();
                } catch (Exception e) {
                    Toast.makeText(this, "No clock app accepted the timer.", Toast.LENGTH_SHORT).show();
                }
            });
        }
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.topMargin = dp(10);
        actions.addView(row, rowLp);
    }

    private TextView tool(LinearLayout row, String name) {
        TextView button = text(name, 12, Color.WHITE, true);
        button.setGravity(Gravity.CENTER);
        button.setBackground(panel(0x66302C42, 0x55FFFFFF, 14));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1f);
        lp.leftMargin = dp(3);
        lp.rightMargin = dp(3);
        row.addView(button, lp);
        return button;
    }

    /** App overlays draw behind the status icons, so without accessibility the pill goes under the bar. */
    private int topPx() {
        int offset = dp(getSharedPreferences("nexora_island", MODE_PRIVATE).getInt("island_offset", 4));
        if (OrbitAccessibilityService.isConnected()) return offset;
        int id = getResources().getIdentifier("status_bar_height", "dimen", "android");
        return offset + (id > 0 ? getResources().getDimensionPixelSize(id) : dp(28));
    }

    /** Squashes on press and springs back. */
    private void jelly(MotionEvent event) {
        if (island == null || expanded
                || getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("reduced_motion", false)) return;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            island.animate().cancel();
            island.animate().scaleX(0.95f).scaleY(0.86f).setDuration(90).start();
        } else if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
            island.animate().cancel();
            island.animate().scaleX(1f).scaleY(1f).setDuration(420)
                    .setInterpolator(new android.view.animation.OvershootInterpolator(3f)).start();
        }
    }

    /** The middle stays empty because the camera is there. */
    private void refreshCompact() {
        if (headline == null || expanded) return;
        headline.setText("");
        boolean low = batteryLevel >= 0 && batteryLevel <= 20;
        boolean playing = musicPlaying();
        main.removeCallbacks(barTicker);
        mark.setText(charging ? "\u26a1" : "\u25c8");
        showArt(playing);
        if (playing) {
            String[] bars = {"\u2582\u2585\u2587", "\u2585\u2587\u2583", "\u2587\u2583\u2585", "\u2583\u2586\u2582"};
            expandHint.setText(bars[barFrame++ % bars.length]);
            if (!getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("reduced_motion", false)) {
                main.postDelayed(barTicker, 260);
            }
        } else expandHint.setText(charging || low ? batteryLevel + "%" : unread ? "\u25cf" : "");
    }

    private void pulse() {
        if (island == null || getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("reduced_motion", false)) return;
        island.animate().cancel();
        island.setScaleX(0.94f); island.setScaleY(0.94f);
        island.animate().scaleX(1f).scaleY(1f).setDuration(260).start();
    }

    private void buildNotificationActions(Notification n) {
        latestActions = n == null ? null : n.actions;
        renderNotificationActions();
    }

    private void renderNotificationActions() {
        if (actions == null) return;
        for (int i = actions.getChildCount() - 1; i >= 4; i--) actions.removeViewAt(i);
        if (getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("hide_previews", false)
                || latestActions == null) return;

        // Expose at most two actions explicitly supplied by the source notification.
        int count = Math.min(2, latestActions.length);
        for (int i = 0; i < count; i++) {
            Notification.Action action = latestActions[i];
            if (action == null || action.actionIntent == null) continue;
            TextView button = text(action.title == null ? "Open" : action.title.toString(), 11, 0xFFE5DDF4, true);
            button.setPadding(dp(8), dp(7), dp(8), dp(7));
            button.setBackground(panel(0xFF211E2B, 0xFF484153, 12));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
            lp.topMargin = dp(5);
            actions.addView(button, lp);
            button.setOnClickListener(v -> {
                try { action.actionIntent.send(); } catch (PendingIntent.CanceledException ignored) {}
            });
        }
    }

    private void askGrimi() {
        String prompt = aiInput == null ? "" : aiInput.getText().toString().trim();
        if (prompt.isEmpty()) return;
        if (!getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("ai_enabled", true)) {
            status.setText("GRIMI AI is disabled in Island settings.");
            return;
        }
        aiInput.setText("");
        status.setText("GRIMI is thinking…");
        io.execute(() -> {
            String answer = requestGrimi(prompt);
            main.post(() -> {
                if (status == null) return;
                status.setText(answer);
                detail.setText(answer);
                if (!expanded) toggleExpanded();
            });
        });
    }

    private String requestGrimi(String prompt) {
        HttpURLConnection c = null;
        try {
            SharedPreferences prefs = getSharedPreferences("grimi_ai", MODE_PRIVATE);
            String deviceId = prefs.getString("device_id", null);
            if (deviceId == null || deviceId.trim().isEmpty()) {
                deviceId = java.util.UUID.randomUUID().toString();
                prefs.edit().putString("device_id", deviceId).apply();
            }
            c = (HttpURLConnection)new URL(SUPABASE_URL + "/functions/v1/grimi-ai").openConnection();
            c.setRequestMethod("POST"); c.setConnectTimeout(10000); c.setReadTimeout(30000);
            c.setDoOutput(true); c.setRequestProperty("Content-Type", "application/json; charset=utf-8");
            c.setRequestProperty("Accept", "application/json"); c.setRequestProperty("apikey", SUPABASE_KEY);
            JSONObject body = new JSONObject(); body.put("device_id", deviceId);
            JSONArray messages = new JSONArray(); JSONObject message = new JSONObject();
            message.put("role", "user"); message.put("content", prompt); messages.put(message);
            body.put("messages", messages);
            try (OutputStream out = c.getOutputStream()) { out.write(body.toString().getBytes(StandardCharsets.UTF_8)); }
            int code = c.getResponseCode();
            InputStream stream = code >= 200 && code < 300 ? c.getInputStream() : c.getErrorStream();
            StringBuilder raw = new StringBuilder();
            if (stream != null) try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line; while ((line = reader.readLine()) != null && raw.length() < 50000) raw.append(line);
            }
            JSONObject result = new JSONObject(raw.toString());
            if (code < 200 || code >= 300) return result.optString("error", "GRIMI is temporarily unavailable.");
            String answer = result.optString("answer", "").trim();
            return answer.isEmpty() ? "GRIMI returned an empty reply." : answer;
        } catch (Exception e) { return "GRIMI could not connect. Check your internet and try again."; }
        finally { if (c != null) c.disconnect(); }
    }

    private void addMediaControls() {
        mediaPanel = new LinearLayout(this);
        mediaPanel.setOrientation(LinearLayout.VERTICAL);
        mediaPanel.setPadding(dp(10), dp(9), dp(10), dp(8));
        mediaPanel.setBackground(panel(0xCC201C2C, 0x668C78B7, 18));
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        mediaArt = new ImageView(this);
        mediaArt.setScaleType(ImageView.ScaleType.CENTER_CROP);
        mediaArt.setBackground(panel(0xFF302A3D, 0x667F6BA8, 12));
        row.addView(mediaArt, new LinearLayout.LayoutParams(dp(44), dp(44)));
        LinearLayout meta = new LinearLayout(this);
        meta.setOrientation(LinearLayout.VERTICAL);
        meta.setPadding(dp(9), 0, dp(5), 0);
        mediaTitle = text("Nothing playing", 11, Color.WHITE, true);
        mediaArtist = text("Start music in any app", 10, 0xFFB9B5C4, false);
        meta.addView(mediaTitle);
        meta.addView(mediaArtist);
        row.addView(meta, new LinearLayout.LayoutParams(0, -2, 1f));
        mediaPlay = text("▶", 16, Color.WHITE, true);
        mediaPlay.setGravity(Gravity.CENTER);
        mediaPanel.addView(row);
        LinearLayout transport = new LinearLayout(this);
        transport.setGravity(Gravity.CENTER);
        TextView previous = text("‹", 21, 0xFFE6DDF6, true);
        TextView next = text("›", 21, 0xFFE6DDF6, true);
        previous.setGravity(Gravity.CENTER);
        next.setGravity(Gravity.CENTER);
        transport.addView(previous, new LinearLayout.LayoutParams(dp(42), dp(28)));
        transport.addView(mediaPlay, new LinearLayout.LayoutParams(dp(42), dp(28)));
        transport.addView(next, new LinearLayout.LayoutParams(dp(42), dp(28)));
        mediaPanel.addView(transport);
        mediaSeek = new SeekBar(this);
        mediaSeek.setMax(1000);
        mediaSeek.setPadding(0, 0, 0, 0);
        mediaPanel.addView(mediaSeek, new LinearLayout.LayoutParams(-1, dp(22)));
        mediaPlay.setOnClickListener(v -> {
            if (mediaController == null) return;
            PlaybackState state = mediaController.getPlaybackState();
            if (state != null && state.getState() == PlaybackState.STATE_PLAYING)
                mediaController.getTransportControls().pause();
            else mediaController.getTransportControls().play();
            main.postDelayed(this::refreshMedia, 180);
        });
        previous.setOnClickListener(v -> { if (mediaController != null) mediaController.getTransportControls().skipToPrevious(); });
        next.setOnClickListener(v -> { if (mediaController != null) mediaController.getTransportControls().skipToNext(); });
        mediaSeek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seek, int progress, boolean fromUser) {
                trackingMediaSeek = fromUser;
            }
            @Override public void onStartTrackingTouch(SeekBar seek) { trackingMediaSeek = true; }
            @Override public void onStopTrackingTouch(SeekBar seek) {
                trackingMediaSeek = false;
                if (mediaController != null) {
                    long duration = mediaDuration();
                    if (duration > 0) mediaController.getTransportControls().seekTo(duration * seek.getProgress() / 1000L);
                }
            }
        });
        mediaPanel.setVisibility(View.GONE);
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, -2);
        mp.topMargin = dp(10);
        actions.addView(mediaPanel, mp);
    }

    private void attachMediaSessions() {
        try {
            mediaSessionManager = (MediaSessionManager) getSystemService(MEDIA_SESSION_SERVICE);
            if (mediaSessionManager == null) return;
            mediaSessionManager.addOnActiveSessionsChangedListener(mediaSessionsChanged,
                    new ComponentName(this, NexoraIslandService.class));
            chooseMediaController(mediaSessionManager.getActiveSessions(
                    new ComponentName(this, NexoraIslandService.class)));
        } catch (SecurityException ignored) {
            // Active-session access is granted by Android only while this listener is enabled.
        } catch (Exception ignored) {}
    }

    private void detachMediaSessions() {
        try {
            if (mediaSessionManager != null)
                mediaSessionManager.removeOnActiveSessionsChangedListener(mediaSessionsChanged);
        } catch (Exception ignored) {}
        if (mediaController != null && mediaCallback != null) {
            try { mediaController.unregisterCallback(mediaCallback); } catch (Exception ignored) {}
        }
        mediaController = null;
        mediaCallback = null;
        mediaSessionManager = null;
    }

    private void chooseMediaController(java.util.List<MediaController> controllers) {
        MediaController chosen = null;
        if (controllers != null) {
            for (MediaController candidate : controllers) {
                if (candidate == null) continue;
                PlaybackState state = candidate.getPlaybackState();
                if (chosen == null) chosen = candidate;
                if (state != null && state.getState() == PlaybackState.STATE_PLAYING) {
                    chosen = candidate;
                    break;
                }
            }
        }
        if (mediaController == chosen) {
            refreshMedia();
            updateMediaTicker();
            return;
        }
        if (mediaController != null && mediaCallback != null) {
            try { mediaController.unregisterCallback(mediaCallback); } catch (Exception ignored) {}
        }
        mediaController = chosen;
        mediaCallback = null;
        if (chosen != null) {
            mediaCallback = new MediaController.Callback() {
                @Override public void onMetadataChanged(MediaMetadata metadata) { main.post(NexoraIslandService.this::refreshMedia); }
                @Override public void onPlaybackStateChanged(PlaybackState state) { main.post(NexoraIslandService.this::refreshMedia); }
                @Override public void onSessionDestroyed() { main.post(() -> { mediaController = null; refreshMedia(); }); }
            };
            try { chosen.registerCallback(mediaCallback, main); } catch (Exception ignored) {}
        }
        refreshMedia();
        updateMediaTicker();
    }

    private long mediaDuration() {
        try {
            MediaMetadata metadata = mediaController == null ? null : mediaController.getMetadata();
            return metadata == null ? 0 : metadata.getLong(MediaMetadata.METADATA_KEY_DURATION);
        } catch (Exception e) { return 0; }
    }

    private void refreshMedia() {
        main.post(this::refreshCompact);
        if (mediaPanel == null) return;
        if (!getSharedPreferences("nexora_island", MODE_PRIVATE).getBoolean("media_controls", true)) {
            mediaPanel.setVisibility(View.GONE);
            return;
        }
        if (mediaController == null) {
            mediaPanel.setVisibility(View.GONE);
            return;
        }
        MediaMetadata metadata = mediaController.getMetadata();
        PlaybackState state = mediaController.getPlaybackState();
        if (metadata == null && state == null) {
            mediaPanel.setVisibility(View.GONE);
            return;
        }
        mediaPanel.setVisibility(View.VISIBLE);
        String title = metadata == null ? null : metadata.getString(MediaMetadata.METADATA_KEY_TITLE);
        String artist = metadata == null ? null : metadata.getString(MediaMetadata.METADATA_KEY_ARTIST);
        mediaTitle.setText(title == null || title.trim().isEmpty() ? "Media playing" : title);
        mediaArtist.setText(artist == null ? mediaController.getPackageName() : artist);
        boolean playing = state != null && state.getState() == PlaybackState.STATE_PLAYING;
        mediaPlay.setText(playing ? "Ⅱ" : "▶");
        android.graphics.Bitmap art = null;
        if (metadata != null) {
            art = metadata.getBitmap(MediaMetadata.METADATA_KEY_ART);
            if (art == null) art = metadata.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART);
        }
        if (art != null) mediaArt.setImageBitmap(art);
        else mediaArt.setImageResource(android.R.drawable.ic_media_play);
        updateMediaProgress();
    }

    private void updateMediaProgress() {
        if (mediaController == null || mediaSeek == null || trackingMediaSeek) return;
        long duration = mediaDuration();
        PlaybackState state = mediaController.getPlaybackState();
        long position = state == null ? 0 : state.getPosition();
        if (state != null && state.getState() == PlaybackState.STATE_PLAYING) {
            long elapsed = Math.max(0, android.os.SystemClock.elapsedRealtime() - state.getLastPositionUpdateTime());
            position += (long) (elapsed * state.getPlaybackSpeed());
        }
        if (duration > 0) mediaSeek.setProgress((int) Math.min(1000, position * 1000L / duration));
    }

    private void removeIsland() {
        if (lens != null) {
            lens.stop();
            lens = null;
        }
        main.removeCallbacks(endPeek);
        main.removeCallbacks(barTicker);
        peeking = false;
        if (windowManager != null && island != null) try { detachWindow(); } catch (Exception ignored) {}
        island = null;
        layout = null;
        expanded = false;
        headline = null; detail = null; actions = null; actionScroll = null; status = null; aiInput = null; mediaPanel = null; mediaController = null; mediaCallback = null;
    }

    private GradientDrawable panel(int color, int stroke, int radius) { 
        GradientDrawable d = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xD63D3155, color});
        d.setCornerRadius(dp(radius));
        d.setStroke(dp(1), stroke);
        d.setGradientType(GradientDrawable.LINEAR_GRADIENT);
        return d;
    }
    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
    }
    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override public void onDestroy() {
        detachMediaSessions();
        main.removeCallbacks(mediaTicker);
        if (preferenceListenerRegistered) {
            getSharedPreferences("nexora_island", MODE_PRIVATE).unregisterOnSharedPreferenceChangeListener(islandPrefsListener);
            preferenceListenerRegistered = false;
        }
        removeIsland();
        if (batteryReceiverRegistered) {
            try { unregisterReceiver(batteryReceiver); } catch (Exception ignored) {}
            batteryReceiverRegistered = false;
        }
        if (settingsReceiverRegistered) {
            try { unregisterReceiver(settingsChangedReceiver); } catch (Exception ignored) {}
            settingsReceiverRegistered = false;
        }
        io.shutdownNow();
        super.onDestroy();
    }
}
