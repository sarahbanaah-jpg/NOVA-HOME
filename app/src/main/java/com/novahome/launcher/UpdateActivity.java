package com.novahome.launcher;

import android.app.Activity;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

/**
 * Full-screen in-app update experience (same pattern as MediaHub Pro).
 * Users never open GitHub in a browser. Download + progress stay inside the app,
 * then Android's package installer is launched.
 */
public class UpdateActivity extends Activity {

    public static final String EXTRA_VERSION = "nova_update_version";
    public static final String EXTRA_APK_URL = "nova_update_apk_url";
    public static final String EXTRA_NOTES = "nova_update_notes";
    public static final String EXTRA_SIZE = "nova_update_size";
    public static final String EXTRA_SHA256 = "nova_update_sha256";
    public static final String EXTRA_MANDATORY = "nova_update_mandatory";

    private TextView statusText;
    private ProgressBar progressBar;
    private TextView progressLabel;
    private TextView updateButton;
    private TextView laterButton;
    private boolean downloading = false;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private String version;
    private String apkUrl;
    private String expectedSha256;
    private boolean mandatory;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(0xFF05040A);
        getWindow().setNavigationBarColor(0xFF05040A);

        version = intentString(EXTRA_VERSION, "");
        apkUrl = intentString(EXTRA_APK_URL, null);
        String notes = intentString(EXTRA_NOTES, "");
        long sizeBytes = getIntent().getLongExtra(EXTRA_SIZE, 0L);
        expectedSha256 = intentString(EXTRA_SHA256, "");
        mandatory = getIntent().getBooleanExtra(EXTRA_MANDATORY, false);

        String sizeLabel = sizeLabel(sizeBytes);
        String currentVersion = localVersionName();

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(0xFF05040A);
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(24), dp(56), dp(24), dp(40));
        scroll.addView(root);
        setContentView(scroll);

        root.addView(label("GRIMY MOVIES", 11, 0xFF9B78FF, true, 0.18f));

        TextView title = label(mandatory ? "Critical update required" : "Update available", 28, 0xFFFFF8FC, true, 0f);
        title.setPadding(0, dp(12), 0, dp(8));
        root.addView(title);

        TextView versions = label(
                "Current  v" + currentVersion + "\nLatest   v" + version
                        + (sizeLabel.isEmpty() ? "" : "  ·  " + sizeLabel),
                14, 0xFFC9B8C8, false, 0f);
        versions.setPadding(0, 0, 0, dp(20));
        root.addView(versions);

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(18), dp(18), dp(18), dp(18));
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(0xFF16121F);
        cardBg.setCornerRadius(dp(22));
        cardBg.setStroke(dp(1), 0x33FFFFFF);
        card.setBackground(cardBg);

        card.addView(label("WHAT'S NEW", 11, 0xFFB89CFF, true, 0.12f));
        TextView notesView = label(
                friendlyNotes(notes),
                14, 0xFFEFE6F0, false, 0f);
        notesView.setPadding(0, dp(10), 0, 0);
        notesView.setLineSpacing(4f, 1f);
        card.addView(notesView);
        root.addView(card);

        statusText = label("Ready to download", 13, 0xFF9B78FF, false, 0f);
        statusText.setPadding(0, dp(24), 0, dp(8));
        root.addView(statusText);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        progressBar.setVisibility(View.GONE);
        root.addView(progressBar);

        progressLabel = label("", 12, 0xFF8E7F93, false, 0f);
        progressLabel.setVisibility(View.GONE);
        progressLabel.setPadding(0, dp(6), 0, 0);
        root.addView(progressLabel);

        updateButton = actionButton("UPDATE NOW", 0xFF9B78FF);
        LinearLayout.LayoutParams ubp = new LinearLayout.LayoutParams(-1, -2);
        ubp.topMargin = dp(28);
        updateButton.setLayoutParams(ubp);
        updateButton.setOnClickListener(v -> {
            if (downloading) return;
            if (apkUrl == null || apkUrl.trim().isEmpty()) {
                toast("Update package not available yet.");
                return;
            }
            startDownload(apkUrl.trim());
        });
        root.addView(updateButton);

        laterButton = actionButton(mandatory ? "You must update to continue" : "REMIND ME LATER", 0x00000000);
        laterButton.setTextColor(0xFFC9B8C8);
        LinearLayout.LayoutParams lbp = new LinearLayout.LayoutParams(-1, -2);
        lbp.topMargin = dp(10);
        laterButton.setLayoutParams(lbp);
        laterButton.setOnClickListener(v -> {
            if (mandatory) {
                toast("This update is required.");
            } else {
                finish();
            }
        });
        root.addView(laterButton);

        TextView footer = label(
                "Updates install over your current app. Settings and local data stay intact.",
                12, 0xFF8E7F93, false, 0f);
        footer.setPadding(0, dp(24), 0, 0);
        root.addView(footer);
    }

    private void startDownload(String url) {
        downloading = true;
        updateButton.setEnabled(false);
        updateButton.setAlpha(0.5f);
        progressBar.setVisibility(View.VISIBLE);
        progressLabel.setVisibility(View.VISIBLE);
        statusText.setText("Downloading update…");
        progressBar.setIndeterminate(true);

        new Thread(() -> {
            File out = null;
            HttpURLConnection connection = null;
            try {
                File dir = new File(getCacheDir(), "updates");
                if (!dir.exists() && !dir.mkdirs()) {
                    throw new Exception("Could not create updates folder");
                }
                out = new File(dir, "grimy-movies-update.apk");
                if (out.exists()) out.delete();

                connection = (HttpURLConnection) new URL(url).openConnection();
                connection.setConnectTimeout(30_000);
                connection.setReadTimeout(180_000);
                connection.setInstanceFollowRedirects(true);
                connection.setRequestProperty("User-Agent", "GRIMY-MOVIES-Android/" + localVersionName());
                connection.setRequestProperty("Accept", "application/octet-stream");

                int code = connection.getResponseCode();
                if (code < 200 || code >= 300) {
                    throw new Exception("Download failed (HTTP " + code + ")");
                }

                long total = connection.getContentLengthLong();
                if (total < 0) total = 0;
                long downloaded = 0L;

                try (InputStream input = connection.getInputStream();
                     FileOutputStream output = new FileOutputStream(out)) {
                    byte[] buffer = new byte[64 * 1024];
                    int read;
                    while ((read = input.read(buffer)) != -1) {
                        output.write(buffer, 0, read);
                        downloaded += read;
                        final long d = downloaded;
                        final long t = total;
                        mainHandler.post(() -> {
                            if (t > 0) {
                                int pct = (int) Math.min(100, (d * 100L) / t);
                                progressBar.setIndeterminate(false);
                                progressBar.setProgress(pct);
                                progressLabel.setText(String.format(Locale.US,
                                        "%d%%  ·  %.1f / %.1f MB",
                                        pct,
                                        d / (1024.0 * 1024.0),
                                        t / (1024.0 * 1024.0)));
                            } else {
                                progressBar.setIndeterminate(true);
                                progressLabel.setText(String.format(Locale.US,
                                        "%.1f MB downloaded", d / (1024.0 * 1024.0)));
                            }
                        });
                    }
                }

                if (!out.exists() || out.length() < 200_000L) {
                    throw new Exception("Downloaded file is incomplete");
                }

                if (!verifyApk(out)) {
                    out.delete();
                    throw new Exception("Update verification failed. The APK was deleted.");
                }

                final File installFile = out;
                mainHandler.post(() -> {
                    statusText.setText("Verified · opening installer");
                    progressBar.setIndeterminate(false);
                    progressBar.setProgress(100);
                    progressLabel.setText("Download complete");
                    installApk(installFile);
                });
            } catch (Exception e) {
                if (out != null && out.exists()) out.delete();
                final String msg = e.getMessage() == null ? "Unknown error" : e.getMessage();
                mainHandler.post(() -> {
                    downloading = false;
                    statusText.setText("Download failed");
                    progressLabel.setText(msg);
                    updateButton.setEnabled(true);
                    updateButton.setAlpha(1f);
                    toast(msg);
                });
            } finally {
                if (connection != null) connection.disconnect();
            }
        }).start();
    }

    private boolean verifyApk(File file) {
        try {
            if (expectedSha256 != null && expectedSha256.matches("(?i)^[0-9a-f]{64}$")) {
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (InputStream in = new FileInputStream(file)) {
                    byte[] buffer = new byte[64 * 1024];
                    int count;
                    while ((count = in.read(buffer)) != -1) digest.update(buffer, 0, count);
                }
                StringBuilder actual = new StringBuilder();
                for (byte value : digest.digest()) {
                    actual.append(String.format(Locale.ROOT, "%02x", value & 0xff));
                }
                if (!actual.toString().equalsIgnoreCase(expectedSha256)) return false;
            }

            android.content.pm.PackageInfo archive =
                    getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(), 0);
            if (archive == null || !getPackageName().equals(archive.packageName)) return false;

            long archiveCode = Build.VERSION.SDK_INT >= 28
                    ? archive.getLongVersionCode()
                    : archive.versionCode;
            return archiveCode > localVersionCode();
        } catch (Exception e) {
            return false;
        }
    }

    private void installApk(File apkFile) {
        if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
            Intent settings = new Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:" + getPackageName()));
            startActivity(settings);
            statusText.setText("Allow install permission, then tap Update again");
            downloading = false;
            updateButton.setEnabled(true);
            updateButton.setAlpha(1f);
            toast("Allow GRIMY MOVIES to install updates, then return here.");
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(
                    this,
                    getPackageName() + ".fileprovider",
                    apkFile);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(intent);
            downloading = false;
        } catch (Exception e) {
            statusText.setText("Could not open installer");
            downloading = false;
            updateButton.setEnabled(true);
            updateButton.setAlpha(1f);
            toast(e.getMessage() == null ? "Install failed" : e.getMessage());
        }
    }

    private String localVersionName() {
        try {
            return getPackageManager().getPackageInfo(getPackageName(), 0).versionName;
        } catch (Exception e) {
            return "unknown";
        }
    }

    private long localVersionCode() {
        try {
            android.content.pm.PackageInfo p = getPackageManager().getPackageInfo(getPackageName(), 0);
            return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode;
        } catch (Exception e) {
            return 0;
        }
    }

    private static String sizeLabel(long sizeBytes) {
        if (sizeBytes <= 0L) return "";
        if (sizeBytes < 1024 * 1024) return (sizeBytes / 1024) + " KB";
        return String.format(Locale.US, "%.1f MB", sizeBytes / (1024.0 * 1024.0));
    }

    private String intentString(String key, String fallback) {
        String v = getIntent().getStringExtra(key);
        return v == null ? fallback : v;
    }

    private TextView label(String text, float size, int color, boolean bold, float tracking) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(color);
        tv.setTextSize(size);
        if (bold) tv.setTypeface(null, Typeface.BOLD);
        if (tracking > 0f) tv.setLetterSpacing(tracking);
        return tv;
    }

    private TextView actionButton(String text, int fillColor) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(15f);
        tv.setGravity(Gravity.CENTER);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(dp(20), dp(18), dp(20), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(fillColor == 0 ? 0x2216121F : fillColor);
        bg.setCornerRadius(dp(18));
        if (fillColor == 0) bg.setStroke(dp(1), 0x33FFFFFF);
        tv.setBackground(bg);
        tv.setClickable(true);
        tv.setFocusable(true);
        return tv;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private void toast(String message) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private static String friendlyNotes(String notes) {
        if (notes == null) return "Improvements and fixes for GRIMY MOVIES.";
        String[] lines = notes.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        StringBuilder out = new StringBuilder();
        java.util.LinkedHashSet<String> seen = new java.util.LinkedHashSet<>();
        for (String line : lines) {
            String t = line.trim();
            if (t.isEmpty()) continue;
            String lower = t.toLowerCase(java.util.Locale.ROOT);
            if (lower.contains("full changelog") || lower.contains("github.com/")
                    || lower.contains("sarahbanaah") || lower.contains("nova-home/compare")) continue;
            t = t.replace("**", "").replace("__", "").replace("`", "");
            while (t.startsWith("#")) t = t.substring(1).trim();
            if (t.startsWith("- ") || t.startsWith("* ")) t = "• " + t.substring(2).trim();
            if (t.isEmpty() || !seen.add(t)) continue;
            if (out.length() > 0) out.append('\n');
            out.append(t);
        }
        String cleaned = out.toString().trim();
        return cleaned.isEmpty() ? "Improvements and fixes for GRIMY MOVIES." : cleaned;
    }
}
