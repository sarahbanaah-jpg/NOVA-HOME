package com.novahome.launcher;

import android.app.*;
import android.content.*;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.*;
import android.view.*;
import android.webkit.*;
import android.widget.*;

public class LauncherActivity extends Activity {
    private static final int BG = 0xFF060812, MUTED = 0xFFC9B8A0;
    private UpdateManager updateManager;
    private WebView movieWebView;
    private ProgressBar movieProgress;
    private LinearLayout root, modeChooser;
    private TextView pageTitle, welcomeLabel, versionLabel;
    private TextView[] mainActionButtons;
    private boolean compactAtBuild;
    private TextView grimiShortcut, orbitShortcut, updatesShortcut, shareShortcut, suiteShortcut, lifeShortcut, musicShortcut, vpnShortcut, controlCenterShortcut;
    private android.speech.tts.TextToSpeech seasonalTts;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        showOpeningAnimation();
    }

    private void showOpeningAnimation() {
        final FrameLayout splash = new FrameLayout(this);
        splash.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF080916, 0xFF151027, 0xFF070810}));
        setContentView(splash);

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER);
        splash.addView(center, new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER));

        if (isFestivePeriod()) {
            View splashLights = createChristmasLights();
            splash.addView(splashLights, new FrameLayout.LayoutParams(-1, dp(54), Gravity.TOP));
        }

        FrameLayout emblem = new FrameLayout(this);
        GradientDrawable emblemBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFFB99AFF, 0xFF7750D8, 0xFF33205F});
        emblemBg.setShape(GradientDrawable.OVAL);
        emblemBg.setStroke(dp(2), 0x99FFFFFF);
        emblem.setBackground(emblemBg);
        emblem.setElevation(dp(18));
        TextView mark = text("N", 58, Color.WHITE, true);
        mark.setGravity(Gravity.CENTER);
        emblem.addView(mark, new FrameLayout.LayoutParams(-1, -1));
        LinearLayout.LayoutParams emblemParams = new LinearLayout.LayoutParams(dp(132), dp(132));
        emblemParams.bottomMargin = dp(28);
        center.addView(emblem, emblemParams);

        TextView name = text("NEXORA", 30, Color.WHITE, true);
        name.setGravity(Gravity.CENTER);
        name.setLetterSpacing(0.24f);
        center.addView(name);

        TextView tagline = text("YOUR WORLD. YOUR FLOW.", 11, 0xFFC8B8F4, true);
        tagline.setGravity(Gravity.CENTER);
        tagline.setLetterSpacing(0.20f);
        LinearLayout.LayoutParams taglineParams = new LinearLayout.LayoutParams(-1, -2);
        taglineParams.topMargin = dp(10);
        center.addView(tagline, taglineParams);

        ProgressBar progress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(92), dp(3));
        progressParams.topMargin = dp(34);
        center.addView(progress, progressParams);

        if (isFestivePeriod()) {
            View splashSnow = createSnowfallOverlay();
            splashSnow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            splashSnow.setClickable(false);
            splashSnow.setFocusable(false);
            splash.addView(splashSnow, new FrameLayout.LayoutParams(-1, -1));
        }

        emblem.setScaleX(0.58f);
        emblem.setScaleY(0.58f);
        emblem.setAlpha(0f);
        name.setAlpha(0f);
        name.setTranslationY(dp(12));
        tagline.setAlpha(0f);
        progress.setAlpha(0f);

        // Multi-phase smooth open (4.7)
        emblem.animate().alpha(1f).scaleX(1.04f).scaleY(1.04f).setDuration(700)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.2f))
                .withEndAction(() -> emblem.animate().scaleX(1f).scaleY(1f).setDuration(380)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(1.15f)).start())
                .start();
        name.animate().alpha(1f).translationY(0f).setStartDelay(420).setDuration(640)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.4f)).start();
        tagline.animate().alpha(1f).setStartDelay(720).setDuration(560)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        progress.animate().alpha(0.78f).setStartDelay(900).setDuration(480)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();

        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            initializeMainApp();
            View content = findViewById(android.R.id.content);
            if (content != null) {
                content.setAlpha(0f);
                content.setTranslationY(dp(10));
                content.animate().alpha(1f).translationY(0f).setDuration(420)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator(1.35f)).start();
            }
            if (modeChooser != null) {
                try { NexoraFeaturePack.staggerIn(modeChooser, NexoraFeaturePack.reducedMotion(this)); } catch (Exception ignored) {}
            }
        }, 1750);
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
        if (isFestivePeriod()) addSeasonalBanner();
        maybeSpeakSeasonalGreeting();
        applyPersonalization();
        updateManager.showWhatsNewIfNeeded();
        new Handler(Looper.getMainLooper()).postDelayed(() -> updateManager.check(false), 1200);
    }

    private void buildShell() {
        android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
        int screenWidthDp = Math.round(metrics.widthPixels / metrics.density);
        int screenHeightDp = Math.round(metrics.heightPixels / metrics.density);
        compactAtBuild = NexoraTheme.isCompact(this) || screenWidthDp < 400 || screenHeightDp < 760;
        final int primaryHeight = compactAtBuild ? 52 : 58;
        final int featuredHeight = compactAtBuild ? 54 : 62;
        final int utilityHeight = compactAtBuild ? 48 : 54;
        final int actionGap = compactAtBuild ? 8 : 12;
        root = vertical();
        root.setBackground(isFestivePeriod() ? new ChristmasSnowDrawable()
                : new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF060812, 0xFF10101D}));
        root.setPadding(dp(compactAtBuild ? 8 : 10), dp(4), dp(compactAtBuild ? 8 : 10), dp(6));

        FrameLayout shellFrame = new FrameLayout(this);
        shellFrame.setBackgroundColor(BG);
        shellFrame.addView(root, new FrameLayout.LayoutParams(-1, -1));
        setContentView(shellFrame);
        if (isFestivePeriod()) {
            root.addView(createChristmasLights(), new LinearLayout.LayoutParams(-1, dp(42)));
        }

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(8), dp(4), dp(4), dp(8));
        pageTitle = text("NEXORA", 20, NexoraTheme.getAccent(this), true);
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
        modeChooser.setGravity(Gravity.TOP | Gravity.CENTER_HORIZONTAL);
        modeChooser.setPadding(dp(compactAtBuild ? 12 : 18), dp(compactAtBuild ? 12 : 20),
                dp(compactAtBuild ? 12 : 18), dp(compactAtBuild ? 20 : 28));

        welcomeLabel = text(NexoraFeaturePack.greeting(), 22, NexoraTheme.getAccent(this), true);
        welcomeLabel.setGravity(Gravity.CENTER);
        modeChooser.addView(welcomeLabel);

        TextView intro = text("Pick what you want to do", 13, MUTED, false);
        intro.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = dp(8);
        modeChooser.addView(intro, ip);

        versionLabel = text("v" + getVersionName() + " · Feature Pack", 12, NexoraTheme.getAccent(this), false);
        versionLabel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.topMargin = dp(6);
        modeChooser.addView(versionLabel, vp);

        TextView tip = text("💡  " + NexoraFeaturePack.dailyTip(), 12, MUTED, false);
        tip.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams tipLp = new LinearLayout.LayoutParams(-1, -2);
        tipLp.topMargin = dp(actionGap);
        modeChooser.addView(tip, tipLp);

        TextView coming = primaryAction("✨  WHAT'S COMING");
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, dp(featuredHeight));
        cp.topMargin = dp(compactAtBuild ? 12 : 22);
        modeChooser.addView(coming, cp);
        coming.setOnClickListener(v -> { NexoraFeaturePack.tick(this); startActivity(new Intent(this, GrimyPhoneComingActivity.class)); });

        TextView movies = primaryAction("🎬  WATCH MOVIES");
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, dp(primaryHeight));
        mp.topMargin = dp(actionGap);
        modeChooser.addView(movies, mp);
        movies.setOnClickListener(v -> showComingSoon());

        grimiShortcut = primaryAction("✦  GRIMI AI ASSISTANT");
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, dp(primaryHeight));
        gp.topMargin = dp(actionGap);
        modeChooser.addView(grimiShortcut, gp);
        grimiShortcut.setOnClickListener(v -> startActivity(new Intent(this, GrimiAiActivity.class)));

        orbitShortcut = primaryAction("◈  ORBIT ASSISTANT");
        LinearLayout.LayoutParams orbitLp = new LinearLayout.LayoutParams(-1, dp(primaryHeight));
        orbitLp.topMargin = dp(actionGap);
        modeChooser.addView(orbitShortcut, orbitLp);
        orbitShortcut.setOnClickListener(v -> startActivity(new Intent(this, OrbitActivity.class)));

        musicShortcut = primaryAction("♫  NEXORA MUSIC");
        LinearLayout.LayoutParams musicParams = new LinearLayout.LayoutParams(-1, dp(featuredHeight));
        musicParams.topMargin = dp(actionGap);
        modeChooser.addView(musicShortcut, musicParams);
        musicShortcut.setOnClickListener(v -> {
            NexoraFeaturePack.tick(this);
            NexoraFeaturePack.press(v);
            startActivity(new Intent(this, MusicPlayerActivity.class));
            try { overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out); } catch (Exception ignored) {}
        });
        animateMusicShortcut(musicShortcut);

        updatesShortcut = action("🎁  CHECK FOR UPDATES");
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(-1, dp(utilityHeight));
        up.topMargin = dp(actionGap);
        modeChooser.addView(updatesShortcut, up);
        updatesShortcut.setOnClickListener(v -> { if (updateManager != null) updateManager.check(true); });

        shareShortcut = action("↗  GRIMY SHARE");
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(utilityHeight));
        sp.topMargin = dp(actionGap);
        modeChooser.addView(shareShortcut, sp);
        shareShortcut.setOnClickListener(v -> startActivity(new Intent(this, GrimyShareActivity.class)));

        suiteShortcut = action("✦  GRIMY SUITE");
        LinearLayout.LayoutParams suiteParams = new LinearLayout.LayoutParams(-1, dp(utilityHeight));
        suiteParams.topMargin = dp(actionGap);
        modeChooser.addView(suiteShortcut, suiteParams);
        suiteShortcut.setOnClickListener(v -> startActivity(new Intent(this, GrimySuiteActivity.class)));

        lifeShortcut = primaryAction("✧  NEXORA LIFE");
        LinearLayout.LayoutParams lifeParams = new LinearLayout.LayoutParams(-1, dp(primaryHeight));
        lifeParams.topMargin = dp(actionGap);
        modeChooser.addView(lifeShortcut, lifeParams);
        lifeShortcut.setOnClickListener(v -> startActivity(new Intent(this, NexoraLifeActivity.class)));

        vpnShortcut = action("◉  GRIMY VPN");
        LinearLayout.LayoutParams vpnParams = new LinearLayout.LayoutParams(-1, dp(utilityHeight));
        vpnParams.topMargin = dp(actionGap);
        modeChooser.addView(vpnShortcut, vpnParams);
        vpnShortcut.setOnClickListener(v -> startActivity(new Intent(this, GrimyVpnActivity.class)));

        controlCenterShortcut = action("⚙  NEXORA CONTROL CENTER");
        LinearLayout.LayoutParams ccParams = new LinearLayout.LayoutParams(-1, dp(utilityHeight));
        ccParams.topMargin = dp(actionGap);
        modeChooser.addView(controlCenterShortcut, ccParams);
        controlCenterShortcut.setOnClickListener(v -> startActivity(new Intent(this, NexoraControlCenterActivity.class)));

        TextView featuresBtn = action("✦  FEATURE PACK 4.7");
        LinearLayout.LayoutParams featParams = new LinearLayout.LayoutParams(-1, dp(utilityHeight));
        featParams.topMargin = dp(actionGap);
        modeChooser.addView(featuresBtn, featParams);
        featuresBtn.setOnClickListener(v -> {
            NexoraFeaturePack.tick(this);
            startActivity(new Intent(this, FeaturesActivity.class));
            try { overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out); } catch (Exception ignored) {}
        });

        mainActionButtons = new TextView[]{coming, movies, grimiShortcut, orbitShortcut, musicShortcut, updatesShortcut, shareShortcut, suiteShortcut, lifeShortcut, vpnShortcut, controlCenterShortcut, featuresBtn};

        ScrollView homeScroll = new ScrollView(this);
        homeScroll.setFillViewport(true);
        homeScroll.setClipToPadding(false);
        homeScroll.setVerticalScrollBarEnabled(false);
        homeScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        homeScroll.setSmoothScrollingEnabled(true);
        homeScroll.addView(modeChooser, new ScrollView.LayoutParams(-1, -2));
        root.addView(homeScroll, new LinearLayout.LayoutParams(-1, 0, 1));

        movieWebView = new WebView(this);
        movieWebView.setBackgroundColor(Color.BLACK);
        movieWebView.setVisibility(View.GONE);
        root.addView(movieWebView, new LinearLayout.LayoutParams(-1, 0, 1));

        if (isFestivePeriod()) {
            View snowfall = createSnowfallOverlay();
            snowfall.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            snowfall.setClickable(false);
            snowfall.setFocusable(false);
            shellFrame.addView(snowfall, new FrameLayout.LayoutParams(-1, -1));
        }
    }

    private void animateMusicShortcut(TextView button) {
        if (NexoraFeaturePack.reducedMotion(this)) return;
        button.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        button.setElevation(dp(5));
        android.animation.ValueAnimator glow = android.animation.ValueAnimator.ofFloat(0.97f, 1.0f);
        glow.setDuration(1900L);
        glow.setRepeatMode(android.animation.ValueAnimator.REVERSE);
        glow.setRepeatCount(android.animation.ValueAnimator.INFINITE);
        glow.setInterpolator(new android.view.animation.AccelerateDecelerateInterpolator());
        glow.addUpdateListener(a -> {
            float value = (float) a.getAnimatedValue();
            button.setAlpha(0.94f + (value - 0.97f) * 2.0f);
            button.setScaleX(value);
            button.setScaleY(value);
        });
        button.setTag(glow);
        if (button.isShown()) glow.start();
    }

    private void applyPersonalization() {
        int accent = NexoraTheme.getAccent(this);
        if (pageTitle != null) pageTitle.setTextColor(accent);
        if (welcomeLabel != null) welcomeLabel.setTextColor(accent);
        if (versionLabel != null) versionLabel.setTextColor(accent);
        if (mainActionButtons != null) {
            for (TextView button : mainActionButtons) {
                GradientDrawable background = new GradientDrawable();
                background.setColor(0xCC171523);
                background.setCornerRadius(dp(18));
                background.setStroke(dp(2), accent);
                button.setBackground(background);
            }
        }
        if (grimiShortcut != null) grimiShortcut.setVisibility(NexoraTheme.isShortcutEnabled(this, NexoraTheme.keyAi()) ? View.VISIBLE : View.GONE);
        if (orbitShortcut != null) orbitShortcut.setVisibility(NexoraTheme.isShortcutEnabled(this, NexoraTheme.keyOrbit()) ? View.VISIBLE : View.GONE);
        if (updatesShortcut != null) updatesShortcut.setVisibility(NexoraTheme.isShortcutEnabled(this, NexoraTheme.keyUpdates()) ? View.VISIBLE : View.GONE);
        if (shareShortcut != null) shareShortcut.setVisibility(NexoraTheme.isShortcutEnabled(this, NexoraTheme.keyShare()) ? View.VISIBLE : View.GONE);
        if (suiteShortcut != null) suiteShortcut.setVisibility(NexoraTheme.isShortcutEnabled(this, NexoraTheme.keySuite()) ? View.VISIBLE : View.GONE);
    }

    private void showComingSoon() {
        if (movieWebView == null) {
            new AlertDialog.Builder(this).setTitle("Watch Movies")
                    .setMessage("The movie browser is unavailable on this device.")
                    .setPositiveButton("OK", null).show();
            return;
        }
        modeChooser.setVisibility(View.GONE);
        movieWebView.setVisibility(View.VISIBLE);
        movieWebView.getSettings().setJavaScriptEnabled(true);
        movieWebView.getSettings().setDomStorageEnabled(true);
        movieWebView.setWebViewClient(new WebViewClient());
        movieWebView.loadUrl("https://freemovieboxhd.com");
    }

    private void showModeChooser() {
        if (modeChooser != null) modeChooser.setVisibility(View.VISIBLE);
        if (movieWebView != null) movieWebView.setVisibility(View.GONE);
    }

    private void showMenu() {
        String[] items = new String[] {
                "Home", "Feature Pack 4.7", "What's Coming", "GRIMI AI", "Orbit", "Music",
                "Check updates", "Share", "Suite", "Life", "Personalize", "About",
                "GRIMY VPN", "Control Center", "GRIMY FEATURES", "DEVICE COMMUNITY",
                "ORBIT STUDIO", "OFFLINE SHARE"
        };
        new AlertDialog.Builder(this).setTitle("NEXORA").setItems(items, (d, which) -> {
            if (which == 0) showModeChooser();
            else if (which == 1) startActivity(new Intent(this, FeaturesActivity.class));
            else if (which == 2) startActivity(new Intent(this, GrimyPhoneComingActivity.class));
            else if (which == 3) startActivity(new Intent(this, GrimiAiActivity.class));
            else if (which == 4) startActivity(new Intent(this, OrbitActivity.class));
            else if (which == 5) startActivity(new Intent(this, MusicPlayerActivity.class));
            else if (which == 6 && updateManager != null) updateManager.check(true);
            else if (which == 7) startActivity(new Intent(this, GrimyShareActivity.class));
            else if (which == 8) startActivity(new Intent(this, GrimySuiteActivity.class));
            else if (which == 9) startActivity(new Intent(this, NexoraLifeActivity.class));
            else if (which == 10) startActivity(new Intent(this, PersonalizationActivity.class));
            else if (which == 11) new AlertDialog.Builder(this).setTitle("NEXORA")
                    .setMessage("NEXORA " + getVersionName() + "\nYour world. Your flow.")
                    .setPositiveButton("OK", null).show();
            else if (which == 12) startActivity(new Intent(this, GrimyVpnActivity.class));
            else if (which == 13) startActivity(new Intent(this, NexoraControlCenterActivity.class));
            else if (which == 14) startActivity(new Intent(this, GrimyFeaturesActivity.class));
            else if (which == 15) startActivity(new Intent(this, DeviceCommunityActivity.class));
            else if (which == 16) startActivity(new Intent(this, OrbitStudioActivity.class));
            else if (which == 17) startActivity(new Intent(this, OfflineShareActivity.class));
        }).show();
    }

    private boolean isFestivePeriod() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        int m = c.get(java.util.Calendar.MONTH), d = c.get(java.util.Calendar.DAY_OF_MONTH);
        return m == 11 || (m == 0 && d <= 2);
    }

    private int seasonalKind() {
        java.util.Calendar c = java.util.Calendar.getInstance();
        int month = c.get(java.util.Calendar.MONTH), day = c.get(java.util.Calendar.DAY_OF_MONTH);
        if (month == 11 && day <= 26) return 1;
        if ((month == 11 && day >= 27) || (month == 0 && day <= 2)) return 2;
        return 0;
    }

    private String seasonalMessage() {
        int kind = seasonalKind();
        if (kind == 1) return "Merry Christmas from NEXORA";
        if (kind == 2) return "Happy New Year from NEXORA";
        return "";
    }

    private void addSeasonalBanner() {
        int kind = seasonalKind();
        if (kind == 0 || root == null) return;
        LinearLayout banner = new LinearLayout(this);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setPadding(dp(14), dp(12), dp(14), dp(12));
        GradientDrawable bg = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF24352F, 0xFF3A2635, 0xFF28213B});
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(1), 0x66D7B66D);
        banner.setBackground(bg);
        TextView icon = text(kind == 1 ? "🎄" : "🎆", 24, Color.WHITE, true);
        banner.addView(icon, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout words = vertical();
        LinearLayout.LayoutParams wp = new LinearLayout.LayoutParams(0, -2, 1f);
        wp.leftMargin = dp(8);
        banner.addView(words, wp);
        words.addView(text(seasonalMessage(), 14, Color.WHITE, true));
        words.addView(text(kind == 1 ? "Warm wishes, joy and little moments."
                : "Fresh beginnings and brighter days ahead.", 11, 0xFFE8DCC8, false));
        TextView sound = text("♫", 21, 0xFFFFD995, true);
        sound.setGravity(Gravity.CENTER);
        banner.addView(sound, new LinearLayout.LayoutParams(dp(42), dp(42)));
        LinearLayout.LayoutParams bp = new LinearLayout.LayoutParams(-1, -2);
        bp.leftMargin = dp(8);
        bp.rightMargin = dp(8);
        bp.bottomMargin = dp(8);
        int index = Math.min(1, root.getChildCount());
        root.addView(banner, index, bp);
        banner.setOnClickListener(v -> {
            android.content.SharedPreferences prefs = getSharedPreferences("nexora_seasonal", MODE_PRIVATE);
            boolean enabled = prefs.getBoolean("audio_enabled", true);
            prefs.edit().putBoolean("audio_enabled", !enabled).apply();
            if (!enabled) speakSeasonalGreeting(true);
            else toast("Seasonal voice greetings muted.");
        });
        banner.setContentDescription("Seasonal greeting. Tap to toggle spoken greetings.");
    }

    private void maybeSpeakSeasonalGreeting() {
        if (seasonalKind() == 0) return;
        android.content.SharedPreferences prefs = getSharedPreferences("nexora_seasonal", MODE_PRIVATE);
        if (!prefs.getBoolean("audio_enabled", true)) return;
        java.util.Calendar c = java.util.Calendar.getInstance();
        int year = c.get(java.util.Calendar.YEAR), day = c.get(java.util.Calendar.DAY_OF_YEAR);
        String key = "spoken_" + year + "_" + day;
        if (prefs.getBoolean(key, false)) return;
        android.media.AudioManager audio = (android.media.AudioManager) getSystemService(AUDIO_SERVICE);
        if (audio == null || audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC) == 0
                || audio.getRingerMode() != android.media.AudioManager.RINGER_MODE_NORMAL) return;
        prefs.edit().putBoolean(key, true).apply();
        speakSeasonalGreeting(false);
    }

    private void speakSeasonalGreeting(boolean userRequested) {
        final String greeting = seasonalMessage() + ". Wishing you warmth, happiness and beautiful moments.";
        if (seasonalTts != null) {
            seasonalTts.stop();
            seasonalTts.shutdown();
            seasonalTts = null;
        }
        seasonalTts = new android.speech.tts.TextToSpeech(this, status -> {
            if (status == android.speech.tts.TextToSpeech.SUCCESS && seasonalTts != null) {
                int result = seasonalTts.setLanguage(java.util.Locale.getDefault());
                if (result == android.speech.tts.TextToSpeech.LANG_MISSING_DATA
                        || result == android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED) {
                    seasonalTts.setLanguage(java.util.Locale.ENGLISH);
                }
                seasonalTts.speak(greeting, android.speech.tts.TextToSpeech.QUEUE_FLUSH,
                        null, "nexora-seasonal-greeting");
            }
        });
    }

    private View createChristmasLights() {
        TextView lights = text("✦  ·  ✧  ·  ✦  ·  ✧  ·  ✦", 14, 0xFFE8C56A, true);
        lights.setGravity(Gravity.CENTER);
        return lights;
    }

    private View createSnowfallOverlay() {
        View v = new View(this);
        v.setBackgroundColor(0x00000000);
        return v;
    }

    private String getVersionName() {
        try { return getPackageManager().getPackageInfo(getPackageName(), 0).versionName; }
        catch (Exception e) { return "4.7.0"; }
    }

    private LinearLayout vertical() {
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        return l;
    }

    private TextView text(String s, float size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(s); t.setTextSize(size); t.setTextColor(color);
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
        t.setClickable(true); t.setFocusable(true);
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
        t.setClickable(true); t.setFocusable(true);
        return t;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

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
        if (movieWebView != null) { movieWebView.destroy(); movieWebView = null; }
        if (seasonalTts != null) { try { seasonalTts.shutdown(); } catch (Exception ignored) {} }
        super.onDestroy();
    }
}
