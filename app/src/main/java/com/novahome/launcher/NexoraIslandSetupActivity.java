package com.novahome.launcher;

import android.app.Activity;
import android.content.ComponentName;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.SeekBar;
import android.widget.Toast;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

public final class NexoraIslandSetupActivity extends Activity {
    private TextView layerStatus;
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFF08090D);
        getWindow().setNavigationBarColor(0xFF08090D);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(42), dp(22), dp(24));
        root.setBackgroundColor(0xFF08090D);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.addView(root);
        setContentView(scroll);
        TextView title = label("NEXORA ISLAND", 25, Color.WHITE, true);
        root.addView(title);
        TextView intro = label("A living pill for notifications, charging and GRIMI AI — available above your other apps when Android permissions are enabled. Allow unrestricted battery use for the most reliable background behaviour.", 14, 0xFFAAA5B5, false);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2); ip.topMargin = dp(12); root.addView(intro, ip);
        layerStatus = label("", 13, Color.WHITE, true);
        layerStatus.setPadding(dp(12), dp(12), dp(12), dp(12));
        layerStatus.setBackground(panel());
        layerStatus.setOnClickListener(v -> openAccessibilitySettings());
        LinearLayout.LayoutParams layerLp = new LinearLayout.LayoutParams(-1, -2);
        layerLp.topMargin = dp(16);
        root.addView(layerStatus, layerLp);
        TextView settingsTitle = label("ISLAND EXPERIENCE", 11, 0xFFC9A9FF, true);
        LinearLayout.LayoutParams settingsLp = new LinearLayout.LayoutParams(-1, -2);
        settingsLp.topMargin = dp(22);
        root.addView(settingsTitle, settingsLp);
        addPreference(root, "Liquid glass", "See-through finish with a glossy rim. Turn off for solid black.", "liquid_glass", true);
        addPreference(root, "Reduce motion", "Turn off morph and pulse animations for a calmer interface.", "reduced_motion", false);
        addPreference(root, "Private notification previews", "Hide notification titles and message text in the island.", "hide_previews", false);
        addPreference(root, "Live media controls", "Show album art, playback, track skip and seeking when supported.", "media_controls", true);
        addPreference(root, "GRIMI AI in the island", "Allow prompts you explicitly send to the existing AI endpoint.", "ai_enabled", true);
        TextView offsetLabel = label("VERTICAL POSITION", 11, 0xFFC9A9FF, true);
        LinearLayout.LayoutParams offsetLp = new LinearLayout.LayoutParams(-1, -2);
        offsetLp.topMargin = dp(16);
        root.addView(offsetLabel, offsetLp);
        SeekBar offset = new SeekBar(this);
        offset.setMax(80);
        offset.setProgress(getSharedPreferences("nexora_island", MODE_PRIVATE).getInt("island_offset", 4));
        root.addView(offset, new LinearLayout.LayoutParams(-1, dp(42)));
        offset.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (fromUser) { getSharedPreferences("nexora_island", MODE_PRIVATE).edit().putInt("island_offset", value).apply(); notifyIslandSettingsChanged(); }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        TextView widthLabel = label("ISLAND WIDTH  ·  drag to resize", 11, 0xFFC9A9FF, true);
        LinearLayout.LayoutParams widthLp = new LinearLayout.LayoutParams(-1, -2);
        widthLp.topMargin = dp(10);
        root.addView(widthLabel, widthLp);
        SeekBar width = new SeekBar(this);
        width.setMax(230);
        width.setProgress(getSharedPreferences("nexora_island", MODE_PRIVATE).getInt("island_width", 190) - 110);
        root.addView(width, new LinearLayout.LayoutParams(-1, dp(42)));
        width.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int value, boolean fromUser) {
                if (fromUser) { getSharedPreferences("nexora_island", MODE_PRIVATE).edit().putInt("island_width", value + 110).apply(); notifyIslandSettingsChanged(); }
            }
            @Override public void onStartTrackingTouch(SeekBar bar) {}
            @Override public void onStopTrackingTouch(SeekBar bar) {}
        });
        addSlider(root, "ISLAND HEIGHT", "island_height", 32, 56, 36);
        addSlider(root, "GLASS BEND  \u00b7  Android 14+", "glass_bend", 0, 48, 28);
        if (Build.VERSION.SDK_INT >= 33) {
            addButton(root, "TURN OFF PHONE POP-UPS", () -> {
                try { startActivity(new Intent(Settings.ACTION_ALL_APPS_NOTIFICATION_SETTINGS)); }
                catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            });
        }
        addButton(root, "1  ·  ALLOW DISPLAY OVER OTHER APPS", () -> {
            if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            } else if (!hasNotificationAccess()) {
                openNotificationAccess();
            } else {
                notifyIslandSettingsChanged();
                Toast.makeText(this, "Overlay permission is already enabled.", Toast.LENGTH_SHORT).show();
            }
        });
        addButton(root, "2  ·  ENABLE NOTIFICATION ACCESS", () -> {
            if (hasNotificationAccess()) {
                Toast.makeText(this, "Notification access is already enabled.", Toast.LENGTH_SHORT).show();
            } else {
                openNotificationAccess();
            }
        });
        addButton(root, "3  ·  ENABLE ACCESSIBILITY ACCESS", () -> {
            if (hasAccessibilityAccess()) {
                Toast.makeText(this, "NEXORA accessibility is already enabled.", Toast.LENGTH_SHORT).show();
            } else {
                openAccessibilitySettings();
            }
        });
        addButton(root, "4  ·  REDUCE BACKGROUND RESTRICTIONS", () -> openBatterySettings());
        addButton(root, "5  ·  ACTIVATE NEXORA ISLAND", () -> {
            if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
                return;
            }
            if (!hasNotificationAccess()) {
                openNotificationAccess();
                return;
            }
            if (!hasAccessibilityAccess()) {
                openAccessibilitySettings();
                Toast.makeText(this, "Enable NEXORA in Accessibility settings, then return here.", Toast.LENGTH_LONG).show();
                return;
            }
            notifyIslandSettingsChanged();
            Toast.makeText(this, "NEXORA ISLAND is active above your apps.", Toast.LENGTH_LONG).show();
            finish();
        });
        TextView privacy = label("Notification titles and previews are processed locally by this feature. GRIMI prompts are sent to the existing NEXORA AI endpoint when you choose to send them. You can revoke access in Android Settings at any time.", 12, 0xFF858090, false);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2); pp.topMargin = dp(24); root.addView(privacy, pp);
    }
    private void addSlider(LinearLayout root, String name, String key, int min, int max, int fallback) {
        SharedPreferences prefs = getSharedPreferences("nexora_island", MODE_PRIVATE);
        TextView heading = label(name, 11, 0xFFC9A9FF, true);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.topMargin = dp(10);
        root.addView(heading, lp);
        SeekBar bar = new SeekBar(this);
        bar.setMax(max - min);
        bar.setProgress(prefs.getInt(key, fallback) - min);
        root.addView(bar, new LinearLayout.LayoutParams(-1, dp(42)));
        bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar seek, int value, boolean fromUser) {
                if (fromUser) {
                    prefs.edit().putInt(key, value + min).apply();
                    notifyIslandSettingsChanged();
                }
            }
            @Override public void onStartTrackingTouch(SeekBar seek) {}
            @Override public void onStopTrackingTouch(SeekBar seek) {}
        });
    }

    private void addPreference(LinearLayout root, String title, String subtitle, String key, boolean defaultValue) {
        SharedPreferences prefs = getSharedPreferences("nexora_island", MODE_PRIVATE);
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.VERTICAL);
        row.setPadding(dp(12), dp(9), dp(12), dp(9));
        row.setBackground(panel());
        TextView heading = label(title, 13, Color.WHITE, true);
        row.addView(heading);
        TextView description = label(subtitle, 10, 0xFFAAA5B5, false);
        LinearLayout.LayoutParams descLp = new LinearLayout.LayoutParams(-1, -2);
        descLp.topMargin = dp(3);
        row.addView(description, descLp);
        Switch toggle = new Switch(this);
        toggle.setChecked(prefs.getBoolean(key, defaultValue));
        LinearLayout.LayoutParams switchLp = new LinearLayout.LayoutParams(-2, -2);
        switchLp.gravity = Gravity.RIGHT;
        row.addView(toggle, switchLp);
        toggle.setOnCheckedChangeListener((button, checked) -> { prefs.edit().putBoolean(key, checked).apply(); notifyIslandSettingsChanged(); });
        LinearLayout.LayoutParams rowLp = new LinearLayout.LayoutParams(-1, -2);
        rowLp.topMargin = dp(8);
        root.addView(row, rowLp);
    }
    private GradientDrawable panel() {
        GradientDrawable d = new GradientDrawable();
        d.setColor(0xFF171421);
        d.setCornerRadius(dp(14));
        d.setStroke(dp(1), 0x665B4A8A);
        return d;
    }
    private void notifyIslandSettingsChanged() {
        Intent changed = new Intent("com.novahome.launcher.NEXORA_ISLAND_SETTINGS_CHANGED");
        changed.setPackage(getPackageName());
        sendBroadcast(changed);
    }
    @Override protected void onResume() {
        super.onResume();
        notifyIslandSettingsChanged();
        showLayerStatus();
        layerStatus.postDelayed(this::showLayerStatus, 1200);
    }
    private void showLayerStatus() {
        boolean front = OrbitAccessibilityService.isConnected();
        layerStatus.setText(front
                ? "\u2713  Island is IN FRONT of the status icons."
                        + (Build.VERSION.SDK_INT >= 34 ? "\nRefracting glass is available." : "\nRefracting glass needs Android 14 or later.")
                : "\u2717  Accessibility is not running, so the island sits below the status bar. Tap here, open NEXORA ISLAND and switch it off, then on.");
        layerStatus.setTextColor(front ? 0xFF6EE7A0 : 0xFFFFB454);
    }

    private boolean hasNotificationAccess() {
        String enabled = Settings.Secure.getString(
                getContentResolver(), "enabled_notification_listeners");
        if (enabled == null || enabled.isEmpty()) return false;
        String expected = new ComponentName(this, NexoraIslandService.class).flattenToString();
        for (String component : enabled.split(":")) {
            if (expected.equals(component)) return true;
        }
        return false;
    }

    private void openNotificationAccess() {
        try { startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); }
        catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }

    private boolean hasAccessibilityAccess() {
        String enabled = Settings.Secure.getString(
                getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
        if (enabled == null || enabled.isEmpty()) return false;
        String expected = new ComponentName(this, OrbitAccessibilityService.class).flattenToString();
        for (String component : enabled.split(":")) {
            if (expected.equalsIgnoreCase(component)) return true;
        }
        return false;
    }

    private void openAccessibilitySettings() {
        try { startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)); }
        catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
    }

    private void openBatterySettings() {
        try {
            startActivity(new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS));
        } catch (Exception e) {
            try { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
            catch (Exception ignored) {}
        }
        Toast.makeText(this,
                "If your phone offers it, set NEXORA to Unrestricted or Don't optimize.",
                Toast.LENGTH_LONG).show();
    }
    private void addButton(LinearLayout root, String value, Runnable action) {
        TextView button = label(value, 13, 0xFF100B18, true);
        button.setGravity(Gravity.CENTER); button.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFFC9A9FF,0xFFFF75BE});
        bg.setCornerRadius(dp(16)); button.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, dp(54)); lp.topMargin = dp(18); root.addView(button, lp);
        button.setOnClickListener(v -> action.run());
    }
    private TextView label(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this); t.setText(value); t.setTextSize(size); t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD); return t;
    }
    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
}
