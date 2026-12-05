package com.novahome.launcher;

import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Environment;
import android.provider.Settings;
import androidx.core.content.FileProvider;
import org.json.JSONObject;
import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.security.MessageDigest;
import java.util.Locale;

/** Private beta downloader. It never touches the public stable release feed. */
public final class BetaReleaseManager {
    public interface Listener {
        void onMessage(String message);
        void onProgress(int percent);
        void onReady(String version);
    }
    private static final String ENDPOINT =
        "https://grdiscsxmmhlyoaxjnko.supabase.co/functions/v1/nova-beta-release";
    private static final String PACKAGE_ID = "com.novahome.launcher";
    private final Activity activity;
    private final BetaAccessManager access;

    public BetaReleaseManager(Activity activity, BetaAccessManager access) {
        this.activity = activity;
        this.access = access;
    }

    public void checkAndDownload(Listener listener) {
        new Thread(() -> {
            HttpURLConnection connection = null;
            try {
                String token = access.getAccessToken();
                if (token == null || token.isEmpty()) {
                    post(() -> listener.onMessage("Sign in and obtain beta approval first."));
                    return;
                }
                JSONObject request = new JSONObject();
                request.put("package_id", PACKAGE_ID);
                request.put("current_version_code", installedVersionCode());
                request.put("device_hash", access.deviceHash());

                connection = (HttpURLConnection) new URL(ENDPOINT).openConnection();
                connection.setRequestMethod("POST");
                connection.setConnectTimeout(15000);
                connection.setReadTimeout(20000);
                connection.setDoOutput(true);
                connection.setRequestProperty("Authorization", "Bearer " + token);
                connection.setRequestProperty("apikey", "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI");
                connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
                try (java.io.OutputStream out = connection.getOutputStream()) {
                    out.write(request.toString().getBytes("UTF-8"));
                }
                int status = connection.getResponseCode();
                InputStream responseStream = status >= 200 && status < 300
                    ? connection.getInputStream() : connection.getErrorStream();
                String response = readText(responseStream);
                if (status < 200 || status >= 300) {
                    JSONObject error = new JSONObject(response);
                    String state = error.optString("status", "");
                    post(() -> listener.onMessage(state.isEmpty()
                        ? error.optString("error", "Beta access was denied.")
                        : "Beta access: " + state.replace('_', ' ') + "."));
                    return;
                }
                JSONObject metadata = new JSONObject(response);
                if (!metadata.optBoolean("allowed", false)) {
                    post(() -> listener.onMessage("Beta access was not approved."));
                    return;
                }
                if (!metadata.optBoolean("update_available", false)) {
                    String state = metadata.optString("status", "no_beta_release");
                    post(() -> listener.onMessage("No beta update available: " + state.replace('_', ' ') + "."));
                    return;
                }
                String url = metadata.optString("download_url", "");
                String version = metadata.optString("version_name", "");
                long expectedCode = metadata.optLong("version_code", -1);
                String expectedHash = metadata.optString("sha256", "").toLowerCase(Locale.ROOT);
                String expectedSigner = metadata.optString("signing_cert_sha256", "").toLowerCase(Locale.ROOT);
                Uri downloadUri = Uri.parse(url);
                if (!"beta".equals(metadata.optString("channel", "")) ||
                    !PACKAGE_ID.equals(metadata.optString("package_id", "")) ||
                    !"https".equalsIgnoreCase(downloadUri.getScheme()) ||
                    !"grdiscsxmmhlyoaxjnko.supabase.co".equalsIgnoreCase(downloadUri.getHost()) ||
                    !downloadUri.getPath().startsWith("/storage/v1/object/sign/grimy-beta-apks/") ||
                    version.isEmpty() || expectedCode <= installedVersionCode() ||
                    !expectedHash.matches("^[0-9a-f]{64}$") ||
                    !expectedSigner.matches("^[0-9a-f]{64}$")) {
                    throw new SecurityException("Beta release metadata failed validation.");
                }
                String installedSigner = signerFingerprint(activity.getPackageManager()
                    .getPackageInfo(PACKAGE_ID, signingFlags()));
                if (!expectedSigner.equals(installedSigner)) {
                    throw new SecurityException("Beta signing certificate does not match this installation.");
                }
                post(() -> listener.onMessage("Approved beta found · downloading " + version + "…"));
                File target = new File(activity.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                    "grimy-private-beta.apk");
                downloadAndVerify(url, target, expectedHash, expectedSigner, expectedCode, listener);
                post(() -> {
                    listener.onProgress(100);
                    listener.onReady(version);
                    install(target, listener);
                });
            } catch (Exception e) {
                String message = e instanceof SecurityException ? e.getMessage()
                    : "Beta update failed safely: " + (e.getMessage() == null ? "network error" : e.getMessage());
                post(() -> listener.onMessage(message));
            } finally {
                if (connection != null) connection.disconnect();
            }
        }).start();
    }

    private void downloadAndVerify(String url, File target, String expectedHash,
                                   String expectedSigner, long expectedCode,
                                   Listener listener) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
        try {
            c.setConnectTimeout(15000);
            c.setReadTimeout(30000);
            c.setInstanceFollowRedirects(false);
            c.setRequestProperty("Cache-Control", "no-store");
            if (c.getResponseCode() != 200) throw new java.io.IOException("Private APK download was unavailable.");
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            long total = c.getContentLength(), done = 0;
            File parent = target.getParentFile();
            if (parent != null && !parent.exists() && !parent.mkdirs()) throw new java.io.IOException("Cannot create download folder.");
            try (InputStream in = c.getInputStream(); FileOutputStream out = new FileOutputStream(target)) {
                byte[] buffer = new byte[64 * 1024];
                int n;
                while ((n = in.read(buffer)) != -1) {
                    out.write(buffer, 0, n);
                    digest.update(buffer, 0, n);
                    done += n;
                    if (total > 0) {
                        int progress = (int) Math.min(99, done * 100 / total);
                        post(() -> listener.onProgress(progress));
                    }
                }
                out.getFD().sync();
            }
            if (!expectedHash.equals(hex(digest.digest()))) throw new SecurityException("APK SHA-256 check failed. The file was deleted.");
            PackageInfo archive = activity.getPackageManager().getPackageArchiveInfo(target.getAbsolutePath(), signingFlags());
            if (archive == null || !PACKAGE_ID.equals(archive.packageName)) throw new SecurityException("APK package ID is incorrect.");
            long archiveCode = Build.VERSION.SDK_INT >= 28 ? archive.getLongVersionCode() : archive.versionCode;
            if (archiveCode != expectedCode || archiveCode <= installedVersionCode()) throw new SecurityException("APK version code is invalid.");
            String archiveSigner = signerFingerprint(archive);
            if (!expectedSigner.equals(archiveSigner)) throw new SecurityException("APK signing certificate verification failed.");
        } catch (Exception e) {
            if (target.exists()) target.delete();
            throw e;
        } finally {
            c.disconnect();
        }
    }

    private void install(File apk, Listener listener) {
        if (Build.VERSION.SDK_INT >= 26 && !activity.getPackageManager().canRequestPackageInstalls()) {
            Intent settings = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:" + activity.getPackageName()));
            activity.startActivity(settings);
            post(() -> listener.onMessage("Enable GRIMY MOVIES install permission, return to the app, then check beta updates again."));
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(activity,
                activity.getPackageName() + ".fileprovider", apk);
            Intent intent = new Intent(Intent.ACTION_VIEW);
            intent.setDataAndType(uri, "application/vnd.android.package-archive");
            intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        } catch (Exception e) {
            post(() -> listener.onMessage("Android installer could not be opened: " + e.getMessage()));
        }
    }

    private int signingFlags() {
        return Build.VERSION.SDK_INT >= 28 ? PackageManager.GET_SIGNING_CERTIFICATES : PackageManager.GET_SIGNATURES;
    }

    private long installedVersionCode() throws Exception {
        PackageInfo p = activity.getPackageManager().getPackageInfo(PACKAGE_ID, 0);
        return Build.VERSION.SDK_INT >= 28 ? p.getLongVersionCode() : p.versionCode;
    }

    private String signerFingerprint(PackageInfo info) throws Exception {
        android.content.pm.Signature[] signatures;
        if (Build.VERSION.SDK_INT >= 28 && info.signingInfo != null) {
            signatures = info.signingInfo.getApkContentsSigners();
        } else {
            signatures = info.signatures;
        }
        if (signatures == null || signatures.length == 0) throw new SecurityException("APK signer information is missing.");
        return hex(MessageDigest.getInstance("SHA-256").digest(signatures[0].toByteArray()));
    }

    private String readText(InputStream in) throws Exception {
        if (in == null) return "{}";
        try (InputStream stream = in; java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream()) {
            byte[] b = new byte[4096]; int n;
            while ((n = stream.read(b)) != -1) out.write(b, 0, n);
            return out.toString("UTF-8");
        }
    }

    private String hex(byte[] bytes) {
        StringBuilder out = new StringBuilder();
        for (byte b : bytes) out.append(String.format(Locale.ROOT, "%02x", b & 0xff));
        return out.toString();
    }

    private void post(Runnable task) {
        activity.runOnUiThread(() -> { if (!activity.isFinishing()) task.run(); });
    }
}
