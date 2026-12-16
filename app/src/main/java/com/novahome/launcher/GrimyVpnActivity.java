package com.novahome.launcher;

import android.app.Activity;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;

/**
 * GRIMY VPN setup screen.
 *
 * This first integration safely hands a user-selected .ovpn profile to the
 * installed OpenVPN client. NEXORA does not implement a VPN tunnel itself and
 * never reports a connected state based only on opening/importing a profile.
 */
public final class GrimyVpnActivity extends Activity {
    private static final int BG = 0xFF07060C;
    private static final int PANEL = 0xFF15121F;
    private static final int TEXT = 0xFFF7F3FF;
    private static final int MUTED = 0xFFAAA2BA;
    private static final int PINK = 0xFFFF5CB8;
    private static final int VIOLET = 0xFF9B75FF;
    private static final int PICK_PROFILE = 7104;
    private static final int MAX_PROFILE_BYTES = 256 * 1024;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        buildScreen();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(BG);
        scroll.setVerticalScrollBarEnabled(false);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(30), dp(22), dp(32));
        scroll.addView(root);
        setContentView(scroll);

        TextView back = label("‹  NEXORA", 15, MUTED, true);
        back.setPadding(0, dp(8), 0, dp(18));
        back.setOnClickListener(v -> finish());
        root.addView(back);

        TextView title = label("GRIMY VPN", 29, TEXT, true);
        title.setLetterSpacing(0.06f);
        root.addView(title);
        TextView subtitle = label("Private connectivity, clearly controlled.", 13, MUTED, false);
        LinearLayout.LayoutParams subp = lp(-1, -2, 6);
        root.addView(subtitle, subp);

        LinearLayout hero = card();
        LinearLayout.LayoutParams hp = lp(-1, -2, 24);
        root.addView(hero, hp);
        TextView eyebrow = label("AVAILABLE TEST PROFILE", 10, VIOLET, true);
        eyebrow.setLetterSpacing(0.12f);
        hero.addView(eyebrow);
        TextView server = label("🇺🇸  US16 · Virginia, United States", 18, TEXT, true);
        hero.addView(server, lp(-1, -2, 12));
        hero.addView(label("Shared test gateway · OpenVPN TCP · Port 443", 12, MUTED, false),
                lp(-1, -2, 7));
        TextView note = label("This is a third-party shared VPN gateway, not a GRIMY-owned server. Availability, speed and account credentials are controlled by the gateway operator.", 12, MUTED, false);
        hero.addView(note, lp(-1, -2, 14));

        TextView supportButton = button("REQUEST VPN ACCESS ON WHATSAPP");
        root.addView(supportButton, lp(-1, 54, 18));
        supportButton.setOnClickListener(v -> {
            String message = "Hello GRIMY VPN Support,\\n\\nI would like to request access credentials for GRIMY VPN.\\n\\nPlease assist me with obtaining my username and password so I can connect through NEXORA.\\n\\nThank you.";
            Uri target = Uri.parse("https://wa.me/254702580567?text=" + Uri.encode(message));
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, target));
            } catch (Exception e) {
                Toast.makeText(this, "WhatsApp link could not be opened.", Toast.LENGTH_LONG).show();
            }
        });

        TextView importButton = button("IMPORT US16 PROFILE");
        root.addView(importButton, lp(-1, 54, 18));
        importButton.setOnClickListener(v -> openProfilePicker());

        LinearLayout how = card();
        root.addView(how, lp(-1, -2, 20));
        how.addView(label("HOW IT WORKS", 13, TEXT, true));
        how.addView(label("1. Choose the supplied US16 OpenVPN profile.\n2. NEXORA securely hands the file to OpenVPN Connect.\n3. Enter the gateway username and password in OpenVPN Connect, then connect there.", 12, MUTED, false),
                lp(-1, -2, 10));

        LinearLayout status = card();
        root.addView(status, lp(-1, -2, 14));
        status.addView(label("CONNECTION STATUS", 13, TEXT, true));
        status.addView(label("Managed by OpenVPN Connect. NEXORA does not yet control or monitor the VPN tunnel, so this screen will not claim that you are connected.", 12, MUTED, false),
                lp(-1, -2, 9));

        TextView privacy = label("Privacy checks: your US IPv4 routing was verified in your test screenshot. IPv6 and DNS leak checks are still outstanding. Avoid sensitive activity until those checks are complete.", 11, 0xFFFFD58A, false);
        root.addView(privacy, lp(-1, -2, 18));
    }

    private void openProfilePicker() {
        Intent pick = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        pick.addCategory(Intent.CATEGORY_OPENABLE);
        pick.setType("*/*");
        pick.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try {
            startActivityForResult(pick, PICK_PROFILE);
        } catch (Exception e) {
            Toast.makeText(this, "Android file picker is unavailable.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode != PICK_PROFILE || resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri source = data.getData();
        String name = displayName(source);
        if (name == null || !name.toLowerCase(java.util.Locale.ROOT).endsWith(".ovpn")) {
            Toast.makeText(this, "Please select an .ovpn configuration file.", Toast.LENGTH_LONG).show();
            return;
        }
        handOffProfile(source, name);
    }

    private String displayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) {
                int i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (i >= 0) return c.getString(i);
            }
        } catch (Exception ignored) {}
        String last = uri.getLastPathSegment();
        return last == null ? null : last;
    }

    private void handOffProfile(Uri source, String name) {
        File folder = new File(getCacheDir(), "updates/grimy-vpn");
        if (!folder.exists() && !folder.mkdirs()) {
            Toast.makeText(this, "Could not prepare a private temporary import folder.", Toast.LENGTH_LONG).show();
            return;
        }
        File copy = new File(folder, "grimy-vpn-profile.ovpn");
        long total = 0;
        try (InputStream in = getContentResolver().openInputStream(source);
             FileOutputStream out = new FileOutputStream(copy, false)) {
            if (in == null) throw new IllegalStateException("The selected file could not be opened.");
            byte[] buffer = new byte[8192];
            int read;
            while ((read = in.read(buffer)) != -1) {
                total += read;
                if (total > MAX_PROFILE_BYTES) throw new IllegalArgumentException("OpenVPN profiles must be under 256 KB.");
                out.write(buffer, 0, read);
            }
            out.flush();
        } catch (Exception e) {
            copy.delete();
            String message = e.getMessage() == null ? "Could not read the selected profile." : e.getMessage();
            Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            return;
        }

        try {
            Uri shared = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", copy);
            Intent open = new Intent(Intent.ACTION_VIEW);
            open.setDataAndType(shared, "application/x-openvpn-profile");
            open.setPackage("net.openvpn.openvpn");
            open.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(open);
            Toast.makeText(this, "Profile handed to OpenVPN Connect. Complete the import there.", Toast.LENGTH_LONG).show();
        } catch (Exception noDirectHandler) {
            try {
                Uri shared = FileProvider.getUriForFile(this, getPackageName() + ".fileprovider", copy);
                Intent open = new Intent(Intent.ACTION_VIEW);
                open.setDataAndType(shared, "application/x-openvpn-profile");
                open.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(open, "Import with an OpenVPN app"));
            } catch (Exception noHandler) {
                Toast.makeText(this, "OpenVPN Connect was not found. Install it, then try importing again.", Toast.LENGTH_LONG).show();
            }
        }
    }

    private LinearLayout card() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(17), dp(17), dp(17), dp(17));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(PANEL);
        bg.setCornerRadius(dp(19));
        bg.setStroke(dp(1), 0x445B4A8A);
        box.setBackground(bg);
        return box;
    }

    private TextView button(String text) {
        TextView t = label(text, 14, 0xFF100A18, true);
        t.setGravity(Gravity.CENTER);
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{PINK, VIOLET});
        bg.setCornerRadius(dp(17));
        t.setBackground(bg);
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    private TextView label(String value, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private LinearLayout.LayoutParams lp(int width, int height, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                width < 0 ? width : dp(width), height < 0 ? height : dp(height));
        p.topMargin = dp(top);
        return p;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
