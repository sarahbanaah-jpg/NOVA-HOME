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
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;

public final class NexoraIslandSetupActivity extends Activity {
    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFF08090D);
        getWindow().setNavigationBarColor(0xFF08090D);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(42), dp(22), dp(24));
        root.setBackgroundColor(0xFF08090D);
        setContentView(root);
        TextView title = label("NEXORA ISLAND", 25, Color.WHITE, true);
        root.addView(title);
        TextView intro = label("A living pill for notifications, charging and GRIMI AI — available above your other apps when Android permissions are enabled.", 14, 0xFFAAA5B5, false);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2); ip.topMargin = dp(12); root.addView(intro, ip);
        addButton(root, "1  ·  ALLOW DISPLAY OVER OTHER APPS", () -> {
            if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this))
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
            else openNotificationAccess();
        });
        addButton(root, "2  ·  ENABLE NOTIFICATION ACCESS", this::openNotificationAccess);
        addButton(root, "3  ·  OPEN NEXORA ISLAND", () -> {
            if (Build.VERSION.SDK_INT >= 23 && !Settings.canDrawOverlays(this)) {
                startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())));
                return;
            }
            startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS"));
            finish();
        });
        TextView privacy = label("Notification titles and previews are processed locally by this feature. GRIMI prompts are sent to the existing NEXORA AI endpoint when you choose to send them. You can revoke access in Android Settings at any time.", 12, 0xFF858090, false);
        LinearLayout.LayoutParams pp = new LinearLayout.LayoutParams(-1, -2); pp.topMargin = dp(24); root.addView(privacy, pp);
    }
    private void openNotificationAccess() {
        try { startActivity(new Intent("android.settings.ACTION_NOTIFICATION_LISTENER_SETTINGS")); }
        catch (Exception e) { startActivity(new Intent(Settings.ACTION_SETTINGS)); }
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
