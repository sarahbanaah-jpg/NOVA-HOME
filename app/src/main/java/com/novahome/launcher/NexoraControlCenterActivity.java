package com.novahome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.security.KeyStore;
import java.util.ArrayList;
import java.util.List;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

/**
 * Local-first NEXORA Control Center. It does not change account, updater,
 * package identity, signing, or Supabase behavior.
 */
public final class NexoraControlCenterActivity extends Activity {
    private static final int BG = 0xFF080812;
    private static final int CARD = 0xFF171426;
    private static final int MUTED = 0xFFB8B2C9;
    private static final int PURPLE = 0xFFC6A7FF;
    private static final String PREFS = "nexora_control_center";
    private static final String INBOX = "local_inbox";
    private static final String KEY_ALIAS = "nexora_local_vault_v1";
    private static final int PICK_VAULT_FILE = 6101;
    private static final int EXPORT_VAULT_FILE = 6102;
    private static final int EXPORT_DIAGNOSTICS = 6103;
    private static final int MAX_VAULT_BYTES = 10 * 1024 * 1024;

    private LinearLayout root;
    private File pendingExport;

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        recordInboxEvent("Control Center opened");
        buildScreen();
    }

    private void buildScreen() {
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setVerticalScrollBarEnabled(false);
        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(24), dp(20), dp(36));
        root.setBackgroundColor(BG);
        scroll.addView(root);
        setContentView(scroll);

        TextView back = button("‹  HOME", false);
        back.setOnClickListener(v -> finish());
        root.addView(back, params(-2, 42, 0, 16));

        root.addView(text("NEXORA / CONTROL CENTER", 11, PURPLE, true));
        TextView title = text("Your app,\nin your control.", 30, Color.WHITE, true);
        LinearLayout.LayoutParams tp = params(-1, -2, 10, 8);
        root.addView(title, tp);
        root.addView(text("Six practical tools. Local-first, transparent and optional.", 13, MUTED, false));

        addCard("01  APP HEALTH", "Version, Android level, storage and basic app diagnostics.",
                "VIEW APP HEALTH", this::showHealth);
        addCard("02  PERMISSION MANAGER", "See permission states and open Android's app settings.",
                "REVIEW PERMISSIONS", this::showPermissions);
        addCard("03  NOTIFICATION INBOX", "A local history of NEXORA push announcements and Control Center events.",
                "OPEN INBOX", this::showInbox);
        addCard("04  NETWORK QUALITY", "Check active connection type and validated internet access.",
                "CHECK CONNECTION", this::showNetwork);
        addCard("05  PERSONAL DATA CONTROL", "Review local app storage and export a minimal diagnostics report.",
                "MANAGE LOCAL DATA", this::showDataControls);
        addCard("06  SECURE FILE VAULT", "Encrypt selected files locally with an Android Keystore key.",
                "OPEN SECURE VAULT", this::showVault);

        TextView footer = text("No data is uploaded by this screen. Vault files stay in app-private storage. Uninstalling NEXORA removes its local vault key and encrypted files.", 11, MUTED, false);
        LinearLayout.LayoutParams fp = params(-1, -2, 20, 0);
        root.addView(footer, fp);
    }

    private void addCard(String heading, String description, String action, Runnable click) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(16), dp(16), dp(16), dp(15));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF211B32, CARD});
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0x554D3C69);
        card.setBackground(bg);
        LinearLayout.LayoutParams cp = params(-1, -2, 14, 0);
        root.addView(card, cp);
        card.addView(text(heading, 12, PURPLE, true));
        TextView body = text(description, 13, MUTED, false);
        card.addView(body, params(-1, -2, 8, 12));
        TextView button = button(action, true);
        card.addView(button, params(-1, 44, 0, 0));
        button.setOnClickListener(v -> click.run());
    }

    private void showHealth() {
        long total = getFilesDir().getTotalSpace();
        long free = getFilesDir().getFreeSpace();
        String version = "Unknown";
        try {
            PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            version = info.versionName + " (" + (Build.VERSION.SDK_INT >= 28
                    ? info.getLongVersionCode() : info.versionCode) + ")";
        } catch (Exception ignored) {}
        String report = "NEXORA app health\n"
                + "Version: " + version + "\n"
                + "Package: " + getPackageName() + "\n"
                + "Android: " + Build.VERSION.RELEASE + " (API " + Build.VERSION.SDK_INT + ")\n"
                + "Device: " + Build.MANUFACTURER + " " + Build.MODEL + "\n"
                + "Available storage on device: " + formatBytes(free) + "\n"
                + "Storage volume total: " + formatBytes(total) + "\n"
                + "Network: " + networkSummary();
        showTextDialog("APP HEALTH", report);
    }

    private void showPermissions() {
        String[] permissions = new String[] {
                android.Manifest.permission.CAMERA,
                android.Manifest.permission.RECORD_AUDIO,
                android.Manifest.permission.ACCESS_FINE_LOCATION,
                android.Manifest.permission.READ_MEDIA_AUDIO,
                android.Manifest.permission.POST_NOTIFICATIONS,
                android.Manifest.permission.BLUETOOTH_CONNECT
        };
        StringBuilder report = new StringBuilder();
        for (String permission : permissions) {
            if (Build.VERSION.SDK_INT < 33 && permission.equals(android.Manifest.permission.POST_NOTIFICATIONS)) continue;
            if (Build.VERSION.SDK_INT < 31 && permission.equals(android.Manifest.permission.BLUETOOTH_CONNECT)) continue;
            if (Build.VERSION.SDK_INT < 33 && permission.equals(android.Manifest.permission.READ_MEDIA_AUDIO)) continue;
            boolean granted = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED;
            report.append(permission.substring(permission.lastIndexOf('.') + 1))
                    .append(": ").append(granted ? "Granted" : "Not granted").append('\n');
        }
        report.append("\nNEXORA does not request permissions from this screen. Open Android settings to review or change them.");
        new AlertDialog.Builder(this).setTitle("PERMISSION MANAGER")
                .setMessage(report.toString())
                .setNegativeButton("CLOSE", null)
                .setPositiveButton("ANDROID SETTINGS", (d, w) -> {
                    Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName()));
                    startActivity(intent);
                }).show();
    }

    private void showInbox() {
        JSONArray entries = getInbox();
        StringBuilder report = new StringBuilder();
        if (entries.length() == 0) report.append("Your local inbox is empty.");
        for (int i = entries.length() - 1; i >= 0; i--) {
            JSONObject item = entries.optJSONObject(i);
            if (item == null) continue;
            report.append("• ").append(item.optString("message", "NEXORA event"))
                    .append("\n  ").append(item.optString("time", "")).append("\n\n");
        }
        new AlertDialog.Builder(this).setTitle("NOTIFICATION INBOX")
                .setMessage(report.toString())
                .setNegativeButton("CLOSE", null)
                .setNeutralButton("CLEAR HISTORY", (d, w) -> {
                    getPrefs().edit().remove(INBOX).apply();
                    Toast.makeText(this, "Local inbox cleared", Toast.LENGTH_SHORT).show();
                    recordInboxEvent("Local inbox cleared");
                }).show();
    }

    private void showNetwork() {
        showTextDialog("NETWORK QUALITY", networkSummary()
                + "\n\nThis is a connectivity check, not a speed test. It does not inspect browsing activity or collect location.");
    }

    private String networkSummary() {
        try {
            ConnectivityManager cm = (ConnectivityManager) getSystemService(Context.CONNECTIVITY_SERVICE);
            if (cm == null) return "Connectivity service unavailable";
            Network active = cm.getActiveNetwork();
            if (active == null) return "Disconnected";
            NetworkCapabilities caps = cm.getNetworkCapabilities(active);
            if (caps == null) return "Network state unavailable";
            String type;
            if (caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) type = "Wi-Fi";
            else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) type = "Mobile data";
            else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) type = "Ethernet";
            else if (caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH)) type = "Bluetooth";
            else type = "Other network";
            boolean internet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET);
            boolean validated = Build.VERSION.SDK_INT >= 23
                    && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED);
            return type + "\nInternet capability: " + (internet ? "Available" : "Unavailable")
                    + "\nValidated internet: " + (validated ? "Yes" : "Not confirmed");
        } catch (SecurityException e) {
            return "Android did not allow access to network state.";
        } catch (Exception e) {
            return "Network state could not be read.";
        }
    }

    private void showDataControls() {
        long bytes = directoryBytes(getFilesDir());
        long cache = directoryBytes(getCacheDir());
        String message = "App-private files: " + formatBytes(bytes)
                + "\nCache files: " + formatBytes(cache)
                + "\n\nExport creates a small report containing app version, Android version, storage totals and connection type. It does not include account data, tokens, file contents or Supabase records."
                + "\n\nTo clear all NEXORA data, use Android App info > Storage. That action can sign you out and delete local settings and vault files.";
        String[] actions = {"EXPORT DIAGNOSTICS REPORT", "CLEAR LOCAL INBOX", "DELETE ALL VAULT FILES", "OPEN ANDROID APP SETTINGS"};
        new AlertDialog.Builder(this).setTitle("PERSONAL DATA CONTROL")
                .setMessage(message)
                .setItems(actions, (dialog, which) -> {
                    if (which == 0) createDiagnosticsExport();
                    else if (which == 1) {
                        getPrefs().edit().remove(INBOX).apply();
                        Toast.makeText(this, "Local inbox cleared", Toast.LENGTH_SHORT).show();
                    } else if (which == 2) {
                        new AlertDialog.Builder(this).setTitle("DELETE VAULT FILES?")
                                .setMessage("This deletes encrypted files stored by NEXORA. It cannot be undone.")
                                .setNegativeButton("CANCEL", null)
                                .setPositiveButton("DELETE", (confirm, choice) -> {
                                    File[] vaultFiles = vaultDirectory().listFiles();
                                    int deleted = 0;
                                    if (vaultFiles != null) for (File file : vaultFiles) if (file.isFile() && file.delete()) deleted++;
                                    Toast.makeText(this, deleted + " vault file(s) deleted", Toast.LENGTH_SHORT).show();
                                }).show();
                    } else {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.parse("package:" + getPackageName())));
                    }
                })
                .setNegativeButton("CLOSE", null).show();
    }

    private void createDiagnosticsExport() {
        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("application/json");
        intent.putExtra(Intent.EXTRA_TITLE, "nexora-diagnostics.json");
        startActivityForResult(intent, EXPORT_DIAGNOSTICS);
    }

    private void showVault() {
        File dir = vaultDirectory();
        File[] files = dir.listFiles();
        List<File> available = new ArrayList<>();
        if (files != null) for (File file : files) if (file.isFile()) available.add(file);
        String[] labels = new String[available.size()];
        for (int i = 0; i < available.size(); i++) {
            String name = available.get(i).getName();
            int split = name.indexOf('_');
            labels[i] = split >= 0 ? name.substring(split + 1) : name;
        }
        String[] actions = {"ENCRYPT A FILE", "EXPORT / DECRYPT A FILE", "DELETE VAULT FILE"};
        new AlertDialog.Builder(this).setTitle("SECURE FILE VAULT")
                .setItems(actions, (dialog, which) -> {
                    if (which == 0) pickVaultFile();
                    else if (available.isEmpty()) Toast.makeText(this, "Vault is empty", Toast.LENGTH_SHORT).show();
                    else chooseVaultFile(available, which == 1);
                })
                .setNeutralButton("CLOSE", null).show();
    }

    private void pickVaultFile() {
        Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType("*/*");
        startActivityForResult(intent, PICK_VAULT_FILE);
    }

    private void chooseVaultFile(List<File> files, boolean export) {
        String[] names = new String[files.size()];
        for (int i = 0; i < files.size(); i++) {
            String name = files.get(i).getName();
            int split = name.indexOf('_');
            names[i] = split >= 0 ? name.substring(split + 1) : name;
        }
        new AlertDialog.Builder(this).setTitle(export ? "CHOOSE FILE TO EXPORT" : "CHOOSE FILE TO DELETE")
                .setItems(names, (d, which) -> {
                    File selected = files.get(which);
                    if (export) {
                        pendingExport = selected;
                        Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("application/octet-stream");
                        intent.putExtra(Intent.EXTRA_TITLE, names[which]);
                        startActivityForResult(intent, EXPORT_VAULT_FILE);
                    } else {
                        if (selected.delete()) Toast.makeText(this, "Vault file deleted", Toast.LENGTH_SHORT).show();
                        else Toast.makeText(this, "Could not delete vault file", Toast.LENGTH_SHORT).show();
                    }
                }).setNegativeButton("CANCEL", null).show();
    }

    @Override protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();
        try {
            if (requestCode == PICK_VAULT_FILE) {
                encryptIntoVault(uri);
            } else if (requestCode == EXPORT_VAULT_FILE && pendingExport != null) {
                decryptFromVault(pendingExport, uri);
                pendingExport = null;
            } else if (requestCode == EXPORT_DIAGNOSTICS) {
                writeDiagnostics(uri);
            }
        } catch (Exception e) {
            Toast.makeText(this, "Operation failed. No file was changed.", Toast.LENGTH_LONG).show();
        }
    }

    private void encryptIntoVault(Uri source) throws Exception {
        byte[] plain;
        try (InputStream in = getContentResolver().openInputStream(source)) {
            if (in == null) throw new IllegalStateException("Cannot open selected file");
            plain = readLimited(in, MAX_VAULT_BYTES);
        }
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.ENCRYPT_MODE, getVaultKey());
        byte[] encrypted = cipher.doFinal(plain);
        byte[] iv = cipher.getIV();
        ByteBuffer payload = ByteBuffer.allocate(4 + iv.length + encrypted.length);
        payload.putInt(iv.length).put(iv).put(encrypted);
        String displayName = "document_" + System.currentTimeMillis() + ".vault";
        File target = new File(vaultDirectory(), displayName);
        try (FileOutputStream out = new FileOutputStream(target)) {
            out.write(payload.array());
            out.getFD().sync();
        }
        java.util.Arrays.fill(plain, (byte) 0);
        Toast.makeText(this, "File encrypted in your local vault", Toast.LENGTH_LONG).show();
        recordInboxEvent("A file was encrypted into the local vault");
    }

    private void decryptFromVault(File source, Uri destination) throws Exception {
        byte[] payload;
        try (FileInputStream in = new FileInputStream(source)) {
            payload = readLimited(in, MAX_VAULT_BYTES + 128);
        }
        ByteBuffer buffer = ByteBuffer.wrap(payload);
        if (buffer.remaining() < 4) throw new IllegalArgumentException("Invalid vault file");
        int ivLength = buffer.getInt();
        if (ivLength < 12 || ivLength > 16 || buffer.remaining() <= ivLength)
            throw new IllegalArgumentException("Invalid vault header");
        byte[] iv = new byte[ivLength];
        buffer.get(iv);
        byte[] encrypted = new byte[buffer.remaining()];
        buffer.get(encrypted);
        Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
        cipher.init(Cipher.DECRYPT_MODE, getVaultKey(), new GCMParameterSpec(128, iv));
        byte[] plain = cipher.doFinal(encrypted);
        try (OutputStream out = getContentResolver().openOutputStream(destination, "w")) {
            if (out == null) throw new IllegalStateException("Cannot write destination");
            out.write(plain);
            out.flush();
        } finally {
            java.util.Arrays.fill(plain, (byte) 0);
        }
        Toast.makeText(this, "Vault file decrypted to your chosen location", Toast.LENGTH_LONG).show();
    }

    private SecretKey getVaultKey() throws Exception {
        KeyStore store = KeyStore.getInstance("AndroidKeyStore");
        store.load(null);
        if (store.containsAlias(KEY_ALIAS)) return (SecretKey) store.getKey(KEY_ALIAS, null);
        KeyGenerator generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore");
        generator.init(new KeyGenParameterSpec.Builder(KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build());
        return generator.generateKey();
    }

    private void writeDiagnostics(Uri uri) throws Exception {
        JSONObject report = new JSONObject();
        report.put("appVersion", getPackageVersion());
        report.put("androidRelease", Build.VERSION.RELEASE);
        report.put("androidApi", Build.VERSION.SDK_INT);
        report.put("appPrivateBytes", directoryBytes(getFilesDir()));
        report.put("cacheBytes", directoryBytes(getCacheDir()));
        report.put("network", networkSummary());
        try (OutputStream out = getContentResolver().openOutputStream(uri, "w")) {
            if (out == null) throw new IllegalStateException("Cannot write report");
            out.write(report.toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
        }
        Toast.makeText(this, "Diagnostics report exported", Toast.LENGTH_SHORT).show();
    }

    private String getPackageVersion() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Exception e) { return "unknown"; }
    }

    private void recordInboxEvent(String message) {
        appendInboxEntry(this, message);
    }

    static void recordPushNotification(Context context, String title, String body) {
        String safeTitle = title == null || title.trim().isEmpty() ? "NEXORA announcement" : title.trim();
        String safeBody = body == null ? "" : body.trim();
        appendInboxEntry(context, safeBody.isEmpty() ? safeTitle : safeTitle + " — " + safeBody);
    }

    private static void appendInboxEntry(Context context, String message) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        JSONArray old;
        try { old = new JSONArray(prefs.getString(INBOX, "[]")); }
        catch (Exception e) { old = new JSONArray(); }
        JSONArray updated = new JSONArray();
        int start = Math.max(0, old.length() - 49);
        for (int i = start; i < old.length(); i++) updated.put(old.opt(i));
        JSONObject item = new JSONObject();
        try {
            item.put("message", message);
            item.put("time", java.text.DateFormat.getDateTimeInstance().format(new java.util.Date()));
            updated.put(item);
            prefs.edit().putString(INBOX, updated.toString()).apply();
        } catch (Exception ignored) {}
    }

    private JSONArray getInbox() {
        try { return new JSONArray(getPrefs().getString(INBOX, "[]")); }
        catch (Exception e) { return new JSONArray(); }
    }

    private SharedPreferences getPrefs() {
        return getSharedPreferences(PREFS, MODE_PRIVATE);
    }

    private File vaultDirectory() {
        File dir = new File(getFilesDir(), "secure_vault");
        if (!dir.exists() && !dir.mkdirs()) throw new IllegalStateException("Cannot create vault");
        return dir;
    }

    private byte[] readLimited(InputStream in, int max) throws Exception {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        byte[] chunk = new byte[8192];
        int total = 0, count;
        while ((count = in.read(chunk)) != -1) {
            total += count;
            if (total > max) throw new IllegalArgumentException("File exceeds 10 MB limit");
            out.write(chunk, 0, count);
        }
        return out.toByteArray();
    }

    private long directoryBytes(File dir) {
        if (dir == null || !dir.exists()) return 0;
        if (dir.isFile()) return dir.length();
        long sum = 0;
        File[] children = dir.listFiles();
        if (children != null) for (File child : children) sum += directoryBytes(child);
        return sum;
    }

    private String formatBytes(long bytes) {
        if (bytes < 1024) return bytes + " B";
        if (bytes < 1024 * 1024) return String.format(java.util.Locale.US, "%.1f KB", bytes / 1024d);
        return String.format(java.util.Locale.US, "%.1f MB", bytes / (1024d * 1024d));
    }

    private void showTextDialog(String title, String message) {
        new AlertDialog.Builder(this).setTitle(title).setMessage(message)
                .setPositiveButton("CLOSE", null).show();
    }

    private TextView button(String value, boolean primary) {
        TextView view = text(value, 12, primary ? 0xFF120D1B : Color.WHITE, true);
        view.setGravity(Gravity.CENTER);
        view.setPadding(dp(14), 0, dp(14), 0);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(primary ? PURPLE : 0xFF211B32);
        bg.setCornerRadius(dp(14));
        if (!primary) bg.setStroke(dp(1), 0x665B4A8A);
        view.setBackground(bg);
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private TextView text(String value, float size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(null, Typeface.BOLD);
        return view;
    }

    private LinearLayout.LayoutParams params(int width, int height, int top, int bottom) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height);
        p.topMargin = dp(top);
        p.bottomMargin = dp(bottom);
        return p;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
