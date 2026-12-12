package com.novahome.launcher;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;
import java.util.*;

public class LauncherActivity extends Activity {
    private static final int BG = 0xFF060812, VIOLET = 0xFF9B78FF, MUTED = 0xFFC9B8A0;
    private static final int XMAS_RED = 0xFFC43B4A, XMAS_GREEN = 0xFF1F6B4A, XMAS_GOLD = 0xFFE8C56A;
    private UpdateManager updateManager;
    private WebView movieWebView;
    private ProgressBar movieProgress;
    private LinearLayout root, modeChooser;
    private View movieCustomView;
    private WebChromeClient.CustomViewCallback movieCustomViewCallback;
    private int orientationBeforeMovieFullscreen = android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
    private static final String MOVIE_URL = "https://freemovieboxhd.com/movie/7899596263451514496?type=movie";
    private static final String AI_SITE_URL = "https://www.nuancelabs.ai/";
    private static final String AI_ACCESS_KEY = "2120212";
    private static final String AI_WHATSAPP_URL = "https://wa.me/254702678294?text=Hello%2C%20I%20would%20like%20to%20request%20the%20GRIMY%20MOVIES%20AI%20access%20key.";
    private boolean aiAccessGranted = false;
    private String currentBrowserUrl = "";

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        initializeMainApp();
    }

    private void initializeMainApp() {
        UpdateWorkScheduler.schedule(getApplicationContext());
        try { DeviceCommunityActivity.registerIfDue(getApplicationContext()); } catch (Exception ignored) {}
        buildShell();
        updateManager = new UpdateManager(this, new UpdateManager.Listener() {
            public void onMessage(String message) { toast(message); }
            public void onUpdateAvailable(String version, String notes, Runnable download) {}
            public void onDownloadProgress(int percent, long downloaded, long total) {}
            public void onDownloadComplete() {}
        });
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission("android.permission.POST_NOTIFICATIONS")
                != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{"android.permission.POST_NOTIFICATIONS"}, 92);
        }
        showModeChooser();
        updateManager.showWhatsNewIfNeeded();
        new Handler(Looper.getMainLooper()).postDelayed(() -> updateManager.check(false), 1200);
    }

    private void buildShell() {
        root = vertical();
        root.setBackground(new ChristmasSnowDrawable());
        root.setPadding(dp(10), dp(10), dp(10), dp(6));
        setContentView(root);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(8), dp(4), dp(4), dp(8));
        TextView pageTitle = text("GRIMY MOVIES", 20, XMAS_GOLD, true);
        toolbar.addView(pageTitle, new LinearLayout.LayoutParams(0, dp(46), 1));
        TextView menu = action("⋮");
        toolbar.addView(menu, new LinearLayout.LayoutParams(dp(48), dp(46)));
        menu.setOnClickListener(v -> showMenu());
        root.addView(toolbar);

        movieProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        movieProgress.setMax(100);
        movieProgress.setVisibility(View.GONE);
        root.addView(movieProgress, new LinearLayout.LayoutParams(-1, dp(3)));

        modeChooser = vertical();
        modeChooser.setGravity(Gravity.CENTER);
        modeChooser.setPadding(dp(18), dp(20), dp(18), dp(20));

        TextView welcome = text("🎄  MERRY CHRISTMAS  🎄", 22, XMAS_GOLD, true);
        welcome.setGravity(Gravity.CENTER);
        modeChooser.addView(welcome);

        TextView intro = text("A premium winter night · pick your moment", 13, MUTED, false);
        intro.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = dp(8);
        modeChooser.addView(intro, ip);

        TextView verLabel = text("v2.8.0 · Orbit", 12, XMAS_GOLD, false);
        verLabel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.topMargin = dp(6);
        modeChooser.addView(verLabel, vp);

        TextView movies = primaryAction("🎬  WATCH MOVIES");
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, dp(62));
        mp.topMargin = dp(28);
        modeChooser.addView(movies, mp);
        movies.setOnClickListener(v -> openMovieMode());

        TextView ai = action("✨  AI CHAT");
        LinearLayout.LayoutParams aip = new LinearLayout.LayoutParams(-1, dp(58));
        aip.topMargin = dp(12);
        modeChooser.addView(ai, aip);
        ai.setOnClickListener(v -> requestAiAccess());

        TextView grimi = primaryAction("✦  GRIMI AI ASSISTANT");
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, dp(58));
        gp.topMargin = dp(12);
        modeChooser.addView(grimi, gp);
        grimi.setOnClickListener(v -> startActivity(new Intent(this, GrimiAiActivity.class)));

        TextView orbit = primaryAction("◈  ORBIT ASSISTANT");
        LinearLayout.LayoutParams op = new LinearLayout.LayoutParams(-1, dp(58));
        op.topMargin = dp(12);
        modeChooser.addView(orbit, op);
        orbit.setOnClickListener(v -> startActivity(new Intent(this, OrbitActivity.class)));

        TextView updates = action("🎁  CHECK FOR UPDATES");
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(-1, dp(54));
        up.topMargin = dp(12);
        modeChooser.addView(updates, up);
        updates.setOnClickListener(v -> { if (updateManager != null) updateManager.check(true); });

        TextView community = action("❄️  DEVICE COMMUNITY");
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, dp(54));
        cp.topMargin = dp(10);
        modeChooser.addView(community, cp);
        community.setOnClickListener(v -> startActivity(new Intent(this, DeviceCommunityActivity.class)));

        root.addView(modeChooser, new LinearLayout.LayoutParams(-1, 0, 1));

        movieWebView = new WebView(this);
        movieWebView.setBackgroundColor(Color.BLACK);
        movieWebView.setVisibility(View.GONE);
        WebSettings settings = movieWebView.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        if (Build.VERSION.SDK_INT >= 26) settings.setSafeBrowsingEnabled(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(movieWebView, true);

        movieWebView.setWebViewClient(new WebViewClient() {
            @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return keepInside(request.getUrl());
            }
            @Override public boolean shouldOverrideUrlLoading(WebView view, String url) {
                return keepInside(Uri.parse(url));
            }
            @Override public void onPageStarted(WebView view, String url, android.graphics.Bitmap favicon) {
                movieProgress.setVisibility(View.VISIBLE);
                movieProgress.setProgress(8);
            }
            @Override public void onPageFinished(WebView view, String url) {
                movieProgress.setProgress(100);
                movieProgress.setVisibility(View.GONE);
                currentBrowserUrl = url == null ? "" : url;
            }
            @Override public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (request.isForMainFrame()) toast("Could not load this page. Check your internet connection.");
            }
            @Override public void onReceivedSslError(WebView view, SslErrorHandler handler, android.net.http.SslError error) {
                handler.cancel();
                toast("Secure connection failed.");
            }
        });
        movieWebView.setWebChromeClient(new WebChromeClient() {
            @Override public void onProgressChanged(WebView view, int progress) {
                movieProgress.setProgress(progress);
                movieProgress.setVisibility(progress >= 100 ? View.GONE : View.VISIBLE);
            }
            @Override public void onShowCustomView(View view, CustomViewCallback callback) {
                if (movieCustomView != null) { callback.onCustomViewHidden(); return; }
                orientationBeforeMovieFullscreen = getRequestedOrientation();
                setRequestedOrientation(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE);
                movieCustomView = view;
                movieCustomViewCallback = callback;
                setContentView(view);
                getWindow().getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY | View.SYSTEM_UI_FLAG_LAYOUT_STABLE);
            }
            @Override public void onHideCustomView() {
                if (movieCustomView == null) return;
                setContentView(root);
                getWindow().getDecorView().setSystemUiVisibility(0);
                movieCustomView = null;
                if (movieCustomViewCallback != null) movieCustomViewCallback.onCustomViewHidden();
                movieCustomViewCallback = null;
                setRequestedOrientation(orientationBeforeMovieFullscreen);
            }
        });
        root.addView(movieWebView, new LinearLayout.LayoutParams(-1, 0, 1));
    }

    private boolean keepInside(Uri uri) {
        if (uri == null) return false;
        String s = uri.toString();
        if (s.startsWith("http://") || s.startsWith("https://")) return false;
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, uri);
            startActivity(i);
            return true;
        } catch (Exception e) {
            return true;
        }
    }

    private void showModeChooser() {
        if (modeChooser != null) modeChooser.setVisibility(View.VISIBLE);
        if (movieWebView != null) {
            movieWebView.setVisibility(View.GONE);
            movieWebView.stopLoading();
        }
    }

    private void openMovieMode() {
        if (modeChooser != null) modeChooser.setVisibility(View.GONE);
        movieWebView.setVisibility(View.VISIBLE);
        movieWebView.loadUrl(MOVIE_URL);
    }

    private void requestAiAccess() {
        final EditText input = new EditText(this);
        input.setHint("Access key");
        input.setTextColor(Color.WHITE);
        input.setHintTextColor(MUTED);
        input.setBackgroundColor(0xFF151321);
        input.setPadding(dp(16), dp(12), dp(16), dp(12));
        new AlertDialog.Builder(this)
                .setTitle("AI Chat access")
                .setMessage("Enter your access key, or request one on WhatsApp.")
                .setView(input)
                .setPositiveButton("Open AI", (d, w) -> {
                    String key = input.getText() == null ? "" : input.getText().toString().trim();
                    if (AI_ACCESS_KEY.equals(key) || aiAccessGranted) {
                        aiAccessGranted = true;
                        if (modeChooser != null) modeChooser.setVisibility(View.GONE);
                        movieWebView.setVisibility(View.VISIBLE);
                        movieWebView.loadUrl(AI_SITE_URL);
                    } else {
                        toast("Incorrect key.");
                    }
                })
                .setNeutralButton("Request key", (d, w) -> {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(AI_WHATSAPP_URL)));
                    } catch (Exception e) {
                        toast("Could not open WhatsApp.");
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void showMenu() {
        String[] items = {
                "Home / choose section",
                "Watch movies",
                "AI Chat",
                "GRIMI AI assistant",
                "Orbit assistant",
                "Check for app updates",
                "Device Community",
                "About GRIMY MOVIES"
        };
        new AlertDialog.Builder(this).setTitle("GRIMY MOVIES").setItems(items, (d, which) -> {
            if (which == 0) showModeChooser();
            else if (which == 1) openMovieMode();
            else if (which == 2) requestAiAccess();
            else if (which == 3) startActivity(new Intent(this, GrimiAiActivity.class));
            else if (which == 4) startActivity(new Intent(this, OrbitActivity.class));
            else if (which == 5 && updateManager != null) updateManager.check(true);
            else if (which == 6) startActivity(new Intent(this, DeviceCommunityActivity.class));
            else if (which == 7) new AlertDialog.Builder(this)
                    .setTitle("GRIMY MOVIES")
                    .setMessage("GRIMY MOVIES 2.8.0\n\nMovies, AI Chat, and Orbit assistant.\nIn-app updates download without opening a browser.")
                    .setPositiveButton("OK", null).show();
        }).show();
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(null, Typeface.BOLD);
        return t;
    }

    private TextView action(String s) {
        TextView t = text(s, 15, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(16), dp(16), dp(16));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xCC12141F);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0x66E8C56A);
        t.setBackground(bg);
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    private TextView primaryAction(String s) {
        TextView t = text(s, 15, 0xFF1A1208, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(18), dp(16), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColors(new int[]{0xFFE8C56A, 0xFFC9A24A});
        bg.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
        bg.setCornerRadius(dp(18));
        t.setBackground(bg);
        t.setClickable(true);
        t.setFocusable(true);
        return t;
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    private void toast(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
    }

    @Override public void onBackPressed() {
        if (movieCustomView != null) {
            if (movieCustomViewCallback != null) movieCustomViewCallback.onCustomViewHidden();
            return;
        }
        if (movieWebView != null && movieWebView.getVisibility() == View.VISIBLE) {
            if (movieWebView.canGoBack()) {
                movieWebView.goBack();
                return;
            }
            showModeChooser();
            return;
        }
        super.onBackPressed();
    }

    @Override protected void onResume() {
        super.onResume();
        if (updateManager != null) {
            updateManager.resumeInstall();
            long now = System.currentTimeMillis();
            long last = getSharedPreferences("nova_update", 0).getLong("last_auto_check", 0L);
            if (now - last > 3L * 60L * 60L * 1000L) {
                getSharedPreferences("nova_update", 0).edit().putLong("last_auto_check", now).apply();
                updateManager.check(false);
            }
        }
    }

    @Override protected void onDestroy() {
        if (movieWebView != null) {
            movieWebView.stopLoading();
            movieWebView.setWebChromeClient(null);
            movieWebView.setWebViewClient(null);
            movieWebView.destroy();
            movieWebView = null;
        }
        super.onDestroy();
    }
}
