package com.novahome.launcher;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.Gravity;
import android.view.View;
import android.widget.*;
import org.json.JSONObject;
import java.io.*;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/** Private cloud sharing. A random, expiring code lets a remote recipient retrieve a file. */
public final class GrimyShareActivity extends Activity {
    private static final String ENDPOINT = "https://grdiscsxmmhlyoaxjnko.supabase.co/functions/v1/grimy-share";
    private static final String API_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";
    private static final int PICK_FILE = 4101, SAVE_FILE = 4102;
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private TextView status, selected;
    private EditText codeInput;
    private Uri chosenFile, saveTarget;
    private String chosenName = "shared-file", chosenMime = "application/octet-stream";
    private long chosenSize = 0L;
    private String pendingCode = "";

    @Override protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(0xFF070710);
        getWindow().setNavigationBarColor(0xFF070710);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(20), dp(36), dp(20), dp(20));
        root.setBackgroundColor(0xFF070710);
        setContentView(root);

        TextView back = label("‹   GRIMY SHARE", 22, 0xFFE8C56A, true);
        root.addView(back);
        back.setOnClickListener(v -> finish());
        root.addView(label("Send photos, music, videos and documents to anyone, anywhere.", 14, 0xFFC4C0CC, false),
                params(-1, -2, 0, 12));

        TextView offline = button("⚡  OFFLINE SHARE · NEARBY DEVICES");
        root.addView(offline, params(-1, 52, 0, 16));
        offline.setOnClickListener(v -> startActivity(new Intent(this, OfflineShareActivity.class)));

        TextView sendTitle = label("SEND A FILE", 13, 0xFFE8C56A, true);
        root.addView(sendTitle, params(-1, -2, 0, 26));
        selected = label("No file selected", 14, 0xFFECEAF2, false);
        root.addView(selected, params(-1, -2, 0, 8));
        TextView pick = button("＋  CHOOSE PHOTO, MUSIC OR FILE");
        root.addView(pick, params(-1, 54, 0, 10));
        pick.setOnClickListener(v -> chooseFile());
        TextView send = button("UPLOAD & CREATE SHARE CODE");
        root.addView(send, params(-1, 54, 0, 10));
        send.setOnClickListener(v -> uploadAndShare());

        root.addView(label("RECEIVE A FILE", 13, 0xFFE8C56A, true), params(-1, -2, 0, 28));
        codeInput = new EditText(this);
        codeInput.setSingleLine(true);
        codeInput.setHint("Enter GRIMY share code");
        codeInput.setHintTextColor(0xFF8D8998);
        codeInput.setTextColor(0xFFFFFFFF);
        codeInput.setPadding(dp(14), dp(10), dp(14), dp(10));
        codeInput.setBackground(round(0xFF171724, 0xFF5C5031));
        root.addView(codeInput, params(-1, 54, 0, 8));
        TextView receive = button("VERIFY CODE & SAVE FILE");
        root.addView(receive, params(-1, 54, 0, 8));
        receive.setOnClickListener(v -> chooseSaveLocation());

        status = label("Private cloud transfer · share codes expire after 48 hours · maximum 50 MB per file.", 12, 0xFFAAA5B5, false);
        root.addView(status, params(-1, -2, 0, 18));
    }

    private void chooseFile() {
        Intent i = new Intent(Intent.ACTION_OPEN_DOCUMENT);
        i.setType("*/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        startActivityForResult(i, PICK_FILE);
    }

    private void uploadAndShare() {
        if (chosenFile == null) { toast("Choose a file first."); return; }
        if (chosenSize > 50L * 1024L * 1024L) { toast("Files must be 50 MB or smaller."); return; }
        setBusy(true, "Preparing secure upload…");
        io.execute(() -> {
            try {
                JSONObject create = new JSONObject();
                create.put("action", "create");
                create.put("file_name", chosenName);
                create.put("content_type", chosenMime);
                create.put("size_bytes", chosenSize);
                JSONObject created = post(create);
                String uploadUrl = created.getString("upload_url");
                pendingCode = created.getString("share_code");
                String id = created.getString("share_id");

                HttpURLConnection upload = (HttpURLConnection) new URL(uploadUrl).openConnection();
                upload.setRequestMethod("PUT");
                upload.setDoOutput(true);
                upload.setConnectTimeout(20000);
                upload.setReadTimeout(90000);
                upload.setRequestProperty("Content-Type", chosenMime);
                upload.setChunkedStreamingMode(64 * 1024);
                try (InputStream in = getContentResolver().openInputStream(chosenFile);
                     OutputStream out = upload.getOutputStream()) {
                    if (in == null) throw new IOException("Unable to read selected file.");
                    byte[] buffer = new byte[64 * 1024]; int n;
                    while ((n = in.read(buffer)) != -1) out.write(buffer, 0, n);
                }
                int uploadCode = upload.getResponseCode();
                String uploadError = readResponse(upload, uploadCode);
                upload.disconnect();
                if (uploadCode < 200 || uploadCode >= 300) throw new IOException("Upload failed (" + uploadCode + "): " + uploadError);

                JSONObject done = new JSONObject();
                done.put("action", "complete");
                done.put("share_id", id);
                post(done);
                String code = pendingCode;
                runOnUiThread(() -> {
                    setBusy(false, "Upload complete. Your friend can receive this file from anywhere with internet.");
                    new AlertDialog.Builder(this).setTitle("Your GRIMY share code")
                            .setMessage(code + "\n\nValid for 48 hours. Share this code with your recipient.")
                            .setPositiveButton("SHARE CODE", (d,w) -> {
                                Intent share = new Intent(Intent.ACTION_SEND);
                                share.setType("text/plain");
                                share.putExtra(Intent.EXTRA_TEXT, "Download my file using GRIMY SHARE. Code: " + code + " (expires in 48 hours).");
                                startActivity(Intent.createChooser(share, "Send GRIMY share code"));
                            }).setNegativeButton("CLOSE", null).show();
                });
            } catch (Exception e) { runOnUiThread(() -> setBusy(false, "Transfer failed: " + safe(e.getMessage()))); }
        });
    }

    private void chooseSaveLocation() {
        String code = codeInput.getText().toString().trim().toUpperCase();
        if (code.length() < 8) { toast("Enter a valid share code."); return; }
        pendingCode = code;
        Intent i = new Intent(Intent.ACTION_CREATE_DOCUMENT);
        i.setType("*/*");
        i.addCategory(Intent.CATEGORY_OPENABLE);
        i.putExtra(Intent.EXTRA_TITLE, "grimy-shared-file");
        startActivityForResult(i, SAVE_FILE);
    }

    private void downloadTo(Uri destination) {
        setBusy(true, "Checking share code…");
        io.execute(() -> {
            try {
                JSONObject req = new JSONObject();
                req.put("action", "resolve");
                req.put("share_code", pendingCode);
                JSONObject resolved = post(req);
                String downloadUrl = resolved.getString("download_url");
                String fileName = resolved.optString("file_name", "grimy-shared-file");
                HttpURLConnection conn = (HttpURLConnection) new URL(downloadUrl).openConnection();
                conn.setConnectTimeout(20000); conn.setReadTimeout(90000);
                int statusCode = conn.getResponseCode();
                if (statusCode < 200 || statusCode >= 300) throw new IOException("Download failed (" + statusCode + ").");
                try (InputStream in = conn.getInputStream(); OutputStream out = getContentResolver().openOutputStream(destination, "w")) {
                    if (out == null) throw new IOException("Could not open destination.");
                    byte[] b = new byte[64 * 1024]; int n;
                    while ((n = in.read(b)) != -1) out.write(b, 0, n);
                } finally { conn.disconnect(); }
                runOnUiThread(() -> setBusy(false, "File received successfully: " + fileName));
            } catch (Exception e) { runOnUiThread(() -> setBusy(false, "Could not receive file: " + safe(e.getMessage()))); }
        });
    }

    private JSONObject post(JSONObject body) throws Exception {
        HttpURLConnection c = (HttpURLConnection) new URL(ENDPOINT).openConnection();
        c.setRequestMethod("POST"); c.setDoOutput(true); c.setConnectTimeout(20000); c.setReadTimeout(30000);
        c.setRequestProperty("Content-Type", "application/json");
        c.setRequestProperty("apikey", API_KEY);
        c.setRequestProperty("Authorization", "Bearer " + API_KEY);
        try (OutputStream out = c.getOutputStream()) { out.write(body.toString().getBytes("UTF-8")); }
        int statusCode = c.getResponseCode();
        String raw = readResponse(c, statusCode);
        c.disconnect();
        JSONObject result = new JSONObject(raw);
        if (statusCode < 200 || statusCode >= 300) throw new IOException(result.optString("error", "Server error " + statusCode));
        return result;
    }

    private String readResponse(HttpURLConnection c, int code) throws Exception {
        InputStream stream = code >= 400 ? c.getErrorStream() : c.getInputStream();
        if (stream == null) return "";
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (InputStream in = stream) { byte[] b = new byte[4096]; int n; while ((n=in.read(b))!=-1) bytes.write(b,0,n); }
        return bytes.toString("UTF-8");
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        if (request == PICK_FILE) {
            chosenFile = data.getData();
            getContentResolver().takePersistableUriPermission(chosenFile, data.getFlags() & (Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION));
            chosenMime = getContentResolver().getType(chosenFile);
            if (chosenMime == null) chosenMime = "application/octet-stream";
            chosenName = displayName(chosenFile);
            try (android.content.res.AssetFileDescriptor afd = getContentResolver().openAssetFileDescriptor(chosenFile, "r")) {
                chosenSize = afd == null ? 0 : afd.getLength();
            } catch (Exception ignored) { chosenSize = 0; }
            selected.setText(chosenName + (chosenSize > 0 ? " · " + (chosenSize / 1024) + " KB" : ""));
            if (chosenSize == 0) toast("File size could not be read; the server will still enforce its 50 MB limit.");
        } else if (request == SAVE_FILE) downloadTo(data.getData());
    }

    private String displayName(Uri uri) {
        try (Cursor c = getContentResolver().query(uri, null, null, null, null)) {
            if (c != null && c.moveToFirst()) { int i=c.getColumnIndex(OpenableColumns.DISPLAY_NAME); if(i>=0)return c.getString(i); }
        } catch (Exception ignored) {}
        return "grimy-shared-file";
    }
    private void setBusy(boolean busy, String message) { status.setText(message); }
    private String safe(String s) { return s == null ? "Unknown error" : s; }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }
    private TextView label(String s,int size,int color,boolean bold){TextView t=new TextView(this);t.setText(s);t.setTextSize(size);t.setTextColor(color);if(bold)t.setTypeface(null,1);return t;}
    private TextView button(String s){TextView t=label(s,14,0xFF1A1208,true);t.setGravity(Gravity.CENTER);t.setBackground(round(0xFFE2BD61,0xFFE2BD61));t.setClickable(true);return t;}
    private android.graphics.drawable.GradientDrawable round(int color,int stroke){android.graphics.drawable.GradientDrawable d=new android.graphics.drawable.GradientDrawable();d.setColor(color);d.setCornerRadius(dp(16));d.setStroke(dp(1),stroke);return d;}
    private LinearLayout.LayoutParams params(int w,int h,int top,int bottom){LinearLayout.LayoutParams p=new LinearLayout.LayoutParams(w<0?w:dp(w),h<0?h:dp(h));p.topMargin=dp(top);p.bottomMargin=dp(bottom);return p;}
    private int dp(int v){return Math.round(v*getResources().getDisplayMetrics().density);}
    @Override protected void onDestroy(){io.shutdownNow();super.onDestroy();}
}
