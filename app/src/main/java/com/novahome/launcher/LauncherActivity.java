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
    private TextView grimiShortcut, orbitShortcut, updatesShortcut, shareShortcut, suiteShortcut, lifeShortcut, musicShortcut;
    private android.speech.tts.TextToSpeech seasonalTts;

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
        android.content.SharedPreferences authPrefs = getSharedPreferences("grimy_suite", MODE_PRIVATE);
        String sessionToken = authPrefs.getString("access_token", "");
        String sessionEmail = authPrefs.getString("email", "");
        if (sessionToken.isEmpty() || !"leonelsquare7@gmail.com".equalsIgnoreCase(sessionEmail)) {
            authPrefs.edit().clear().apply();
            Intent gate = new Intent(this, LoginActivity.class);
            gate.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(gate);
            finish();
            return;
        }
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
        FrameLayout.LayoutParams centerParams = new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        splash.addView(center, centerParams);
        View splashLights = createChristmasLights();
        FrameLayout.LayoutParams lightsParams = new FrameLayout.LayoutParams(-1, dp(54), Gravity.TOP);
        splash.addView(splashLights, lightsParams);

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
        progress.setAlpha(0.78f);
        LinearLayout.LayoutParams progressParams = new LinearLayout.LayoutParams(dp(92), dp(3));
        progressParams.topMargin = dp(34);
        center.addView(progress, progressParams);

        // A subtle foreground snowfall ties the launch sequence to the festive
        // home screen; this decorative view never consumes touch input.
        View splashSnow = createSnowfallOverlay();
        splashSnow.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        splashSnow.setClickable(false);
        splashSnow.setFocusable(false);
        splash.addView(splashSnow, new FrameLayout.LayoutParams(-1, -1));

        emblem.setScaleX(0.58f);
        emblem.setScaleY(0.58f);
        emblem.setAlpha(0f);
        name.setAlpha(0f);
        name.setTranslationY(dp(12));
        tagline.setAlpha(0f);
        progress.setAlpha(0f);

        emblem.animate().alpha(1f).scaleX(1f).scaleY(1f).translationY(0f).setDuration(1050)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.45f)).start();
        name.animate().alpha(1f).translationY(0f).setStartDelay(360).setDuration(720)
                .setInterpolator(new android.view.animation.DecelerateInterpolator(1.35f)).start();
        tagline.animate().alpha(1f).setStartDelay(700).setDuration(620)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
        progress.animate().alpha(0.78f).setStartDelay(900).setDuration(500)
                .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();

        splash.setAlpha(1f);
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (isFinishing() || isDestroyed()) return;
            initializeMainApp();
            View content = findViewById(android.R.id.content);
            if (content != null) {
                content.setAlpha(0f);
                content.animate().alpha(1f).setDuration(300)
                        .setInterpolator(new android.view.animation.DecelerateInterpolator()).start();
            }
        }, 2050);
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
        applyPersonalization();
        updateManager.showWhatsNewIfNeeded();
        new Handler(Looper.getMainLooper()).postDelayed(() -> updateManager.check(false), 1200);
    }

    private void buildShell() {
        compactAtBuild = NexoraTheme.isCompact(this);
        root = vertical();
        root.setBackground(isFestivePeriod() ? new ChristmasSnowDrawable() : new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFF060812,0xFF10101D}));
        root.setPadding(dp(10), dp(4), dp(10), dp(6));

        // Keep the complete launcher inside a full-screen host so festive snow can
        // be drawn above cards without intercepting taps or scroll gestures.
        FrameLayout shellFrame = new FrameLayout(this);
        shellFrame.setBackgroundColor(BG);
        shellFrame.addView(root, new FrameLayout.LayoutParams(-1, -1));
        setContentView(shellFrame);
        if (isFestivePeriod()) {
            View homeLights = createChristmasLights();
            root.addView(homeLights, new LinearLayout.LayoutParams(-1, dp(42)));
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
        modeChooser.setPadding(dp(18), dp(20), dp(18), dp(28));

        welcomeLabel = text("Welcome", 22, NexoraTheme.getAccent(this), true);
        welcomeLabel.setGravity(Gravity.CENTER);
        modeChooser.addView(welcomeLabel);

        TextView intro = text("Pick what you want to do", 13, MUTED, false);
        intro.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(-1, -2);
        ip.topMargin = dp(8);
        modeChooser.addView(intro, ip);

        versionLabel = text("v" + getVersionName() + " · Personalization preview", 12, NexoraTheme.getAccent(this), false);
        versionLabel.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams vp = new LinearLayout.LayoutParams(-1, -2);
        vp.topMargin = dp(6);
        modeChooser.addView(versionLabel, vp);

        TextView coming = primaryAction("✨  WHAT'S COMING");
        LinearLayout.LayoutParams cp = new LinearLayout.LayoutParams(-1, dp(62));
        cp.topMargin = dp(28);
        modeChooser.addView(coming, cp);
        coming.setOnClickListener(v -> startActivity(new Intent(this, GrimyPhoneComingActivity.class)));

        TextView movies = primaryAction("🎬  WATCH MOVIES");
        LinearLayout.LayoutParams mp = new LinearLayout.LayoutParams(-1, dp(58));
        mp.topMargin = dp(12);
        modeChooser.addView(movies, mp);
        movies.setOnClickListener(v -> showComingSoon());

        grimiShortcut = primaryAction("✦  GRIMI AI ASSISTANT");
        LinearLayout.LayoutParams gp = new LinearLayout.LayoutParams(-1, dp(58));
        gp.topMargin = dp(12);
        modeChooser.addView(grimiShortcut, gp);
        grimiShortcut.setOnClickListener(v -> startActivity(new Intent(this, GrimiAiActivity.class)));

        orbitShortcut = primaryAction("◈  ORBIT ASSISTANT");
        LinearLayout.LayoutParams orbitLp = new LinearLayout.LayoutParams(-1, dp(58));
        orbitLp.topMargin = dp(12);
        modeChooser.addView(orbitShortcut, orbitLp);
        orbitShortcut.setOnClickListener(v -> startActivity(new Intent(this, OrbitActivity.class)));

        musicShortcut = primaryAction("♫  NEXORA MUSIC");
        LinearLayout.LayoutParams musicParams = new LinearLayout.LayoutParams(-1, dp(62));
        musicParams.topMargin = dp(12);
        modeChooser.addView(musicShortcut, musicParams);
        musicShortcut.setOnClickListener(v -> {
            v.animate().cancel();
            v.animate().scaleX(0.96f).scaleY(0.96f).setDuration(90)
                    .withEndAction(() -> v.animate().scaleX(1f).scaleY(1f).setDuration(180)
                            .setInterpolator(new android.view.animation.OvershootInterpolator(1.4f)).start()).start();
            startActivity(new Intent(this, MusicPlayerActivity.class));
        });
        animateMusicShortcut(musicShortcut);

        updatesShortcut = action("🎁  CHECK FOR UPDATES");
        LinearLayout.LayoutParams up = new LinearLayout.LayoutParams(-1, dp(54));
        up.topMargin = dp(12);
        modeChooser.addView(updatesShortcut, up);
        updatesShortcut.setOnClickListener(v -> { if (updateManager != null) updateManager.check(true); });

        shareShortcut = action("↗  GRIMY SHARE");
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, dp(54));
        sp.topMargin = dp(10);
        modeChooser.addView(shareShortcut, sp);
        shareShortcut.setOnClickListener(v -> startActivity(new Intent(this, GrimyShareActivity.class)));

        suiteShortcut = action("✦  GRIMY SUITE");
        LinearLayout.LayoutParams suiteParams = new LinearLayout.LayoutParams(-1, dp(54));
        suiteParams.topMargin = dp(10);
        modeChooser.addView(suiteShortcut, suiteParams);
        suiteShortcut.setOnClickListener(v -> startActivity(new Intent(this, GrimySuiteActivity.class)));

        lifeShortcut = primaryAction("✧  NEXORA LIFE");
        LinearLayout.LayoutParams lifeParams = new LinearLayout.LayoutParams(-1, dp(58));
        lifeParams.topMargin = dp(10);
        modeChooser.addView(lifeShortcut, lifeParams);
        lifeShortcut.setOnClickListener(v -> startActivity(new Intent(this, NexoraLifeActivity.class)));
        mainActionButtons = new TextView[]{coming, movies, grimiShortcut, orbitShortcut, musicShortcut, updatesShortcut, shareShortcut, suiteShortcut, lifeShortcut};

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

    private void pauseMusicShortcutAnimation() {
        if (musicShortcut == null) return;
        Object tag = musicShortcut.getTag();
        if (tag instanceof android.animation.ValueAnimator) {
            android.animation.ValueAnimator animator = (android.animation.ValueAnimator) tag;
            if (animator.isRunning()) animator.pause();
        }
    }

    private void resumeMusicShortcutAnimation() {
        if (musicShortcut == null || !musicShortcut.isShown()) return;
        Object tag = musicShortcut.getTag();
        if (tag instanceof android.animation.ValueAnimator) {
            android.animation.ValueAnimator animator = (android.animation.ValueAnimator) tag;
            if (animator.isPaused()) animator.resume();
            else if (!animator.isStarted()) animator.start();
        }
    }

    private void applyPersonalization() {
        int accent = NexoraTheme.getAccent(this);
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);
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
        if (musicShortcut != null) musicShortcut.setVisibility(View.VISIBLE);
    }

    private void showComingSoon() {
        new AlertDialog.Builder(this).setTitle("Watch Movies")
                .setMessage("Coming soon.")
                .setPositiveButton("OK", null).show();
    }

    private void showModeChooser() {
        if (modeChooser != null) modeChooser.setVisibility(View.VISIBLE);
        if (movieWebView != null) movieWebView.setVisibility(View.GONE);
    }

    private void showMenu() {
        android.content.SharedPreferences authPrefs = getSharedPreferences("grimy_suite", MODE_PRIVATE);
        boolean isAdmin = !authPrefs.getString("access_token", "").isEmpty()
                && "leonelsquare7@gmail.com".equalsIgnoreCase(authPrefs.getString("email", ""));
        String[] items = isAdmin ? new String[] {
                "Home", "What's Coming · Grimy Phone", "Watch Movies · Coming Soon", "GRIMI AI Assistant", "Orbit assistant", "Check for app updates",
                "Device Community", "GRIMY Control Center", "GRIMY SHARE", "GRIMY SUITE", "Orbit Intelligence Studio",
                "NEXORA Life", "Personalize NEXORA", "About NEXORA", "Notification Admin", "Sign out"
        } : new String[] {
                "Home", "What's Coming · Grimy Phone", "Watch Movies · Coming Soon", "GRIMI AI Assistant", "Orbit assistant", "Check for app updates",
                "Device Community", "GRIMY Control Center", "GRIMY SHARE", "GRIMY SUITE", "Orbit Intelligence Studio",
                "NEXORA Life", "Personalize NEXORA", "About NEXORA", "Sign out"
        };
        new AlertDialog.Builder(this).setTitle("NEXORA").setItems(items, (d, which) -> {
            if (which == 0) showModeChooser();
            else if (which == 1) startActivity(new Intent(this, GrimyPhoneComingActivity.class));
            else if (which == 2) showComingSoon();
            else if (which == 3) startActivity(new Intent(this, GrimiAiActivity.class));
            else if (which == 4) startActivity(new Intent(this, OrbitActivity.class));
            else if (which == 5 && updateManager != null) updateManager.check(true);
            else if (which == 6) startActivity(new Intent(this, DeviceCommunityActivity.class));
            else if (which == 7) startActivity(new Intent(this, GrimyFeaturesActivity.class));
            else if (which == 8) startActivity(new Intent(this, GrimyShareActivity.class));
            else if (which == 9) startActivity(new Intent(this, GrimySuiteActivity.class));
            else if (which == 10) startActivity(new Intent(this, OrbitStudioActivity.class));
            else if (which == 11) startActivity(new Intent(this, NexoraLifeActivity.class));
            else if (which == 12) startActivity(new Intent(this, PersonalizationActivity.class));
            else if (which == 13) new AlertDialog.Builder(this).setTitle("NEXORA")
                    .setMessage("NEXORA " + getVersionName() + " — personalization foundation, Orbit, GRIMI AI, Share, Suite.")
                    .setPositiveButton("OK", null).show();
            else if (isAdmin && which == 14) startActivity(new Intent(this, NotificationAdminActivity.class));
            else if ((!isAdmin && which == 14) || (isAdmin && which == 15)) {
                authPrefs.edit().clear().apply();
                startActivity(new Intent(this, LoginActivity.class));
                finish();
            }
        }).show();
    }


    /**
     * Lightweight foreground snowfall. Unlike the background drawable, this
     * layer remains visible over opaque feature cards while passing all touch
     * input through to the controls and ScrollView underneath.
     */
    private View createSnowfallOverlay() {
        return new View(this) {
            private final android.graphics.Paint flakes =
                    new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final float[] x = new float[30];
            private final float[] y = new float[30];
            private final float[] radius = new float[30];
            private final float[] speed = new float[30];
            private android.animation.ValueAnimator drift;

            {
                for (int i = 0; i < x.length; i++) {
                    x[i] = ((i * 47f) % 997f) / 997f;
                    y[i] = ((i * 83f) % 991f) / 991f;
                    radius[i] = 0.8f + (i % 4) * 0.45f;
                    speed[i] = 0.10f + (i % 5) * 0.035f;
                }
                setLayerType(View.LAYER_TYPE_HARDWARE, null);
            }

            @Override protected void onAttachedToWindow() {
                super.onAttachedToWindow();
                if (drift == null) {
                    drift = android.animation.ValueAnimator.ofFloat(0f, 1f);
                    drift.setDuration(18000L);
                    drift.setRepeatCount(android.animation.ValueAnimator.INFINITE);
                    drift.setInterpolator(new android.view.animation.LinearInterpolator());
                    drift.addUpdateListener(a -> invalidate());
                    drift.start();
                }
            }

            @Override protected void onDetachedFromWindow() {
                if (drift != null) {
                    drift.cancel();
                    drift = null;
                }
                super.onDetachedFromWindow();
            }

            @Override protected void onDraw(android.graphics.Canvas canvas) {
                super.onDraw(canvas);
                float w = getWidth(), h = getHeight();
                if (w <= 0f || h <= 0f) return;
                float phase = drift == null ? 0f : (float) drift.getAnimatedValue();
                for (int i = 0; i < x.length; i++) {
                    float px = x[i] * w
                            + (float) Math.sin((phase * Math.PI * 2.0) + i * 0.8) * dp(7);
                    float py = ((y[i] + phase * speed[i] * 18f) % 1.08f) * h;
                    int alpha = 78 + (i % 5) * 18;
                    flakes.setColor(android.graphics.Color.argb(alpha, 245, 248, 255));
                    canvas.drawCircle(px, py, dp(Math.max(1, Math.round(radius[i]))), flakes);
                    if (i % 4 == 0) {
                        flakes.setColor(android.graphics.Color.argb(24, 220, 230, 255));
                        canvas.drawCircle(px, py, dp(5), flakes);
                    }
                }
            }
        };
    }

    private View createChristmasLights() {
        return new View(this) {
            private final android.graphics.Paint paint = new android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG);
            private final int[] colors = new int[]{0xFFFF526B, 0xFF59E39A, 0xFFFFD36A, 0xFF7CB8FF, 0xFFFF6FCF};
            private android.animation.ValueAnimator twinkle;
            @Override protected void onAttachedToWindow() {
                super.onAttachedToWindow();
                if (twinkle == null) {
                    twinkle = android.animation.ValueAnimator.ofFloat(0f, 1f);
                    twinkle.setDuration(2400L);
                    twinkle.setRepeatCount(android.animation.ValueAnimator.INFINITE);
                    twinkle.setInterpolator(new android.view.animation.LinearInterpolator());
                    twinkle.addUpdateListener(a -> invalidate());
                    twinkle.start();
                }
            }
            @Override protected void onDetachedFromWindow() {
                if (twinkle != null) { twinkle.cancel(); twinkle = null; }
                super.onDetachedFromWindow();
            }
            @Override protected void onDraw(android.graphics.Canvas canvas) {
                super.onDraw(canvas);
                float w = getWidth();
                if (w <= 0f) return;
                float phase = twinkle == null ? 0f : (float) twinkle.getAnimatedValue();
                android.graphics.Path wire = new android.graphics.Path();
                wire.moveTo(0f, dp(9));
                wire.quadTo(w * 0.5f, dp(30), w, dp(9));
                paint.setStyle(android.graphics.Paint.Style.STROKE);
                paint.setStrokeWidth(dp(1));
                paint.setColor(0xFF9A8064);
                paint.setAlpha(210);
                canvas.drawPath(wire, paint);
                paint.setStyle(android.graphics.Paint.Style.FILL);
                for (int i = 0; i < 11; i++) {
                    float x = dp(9) + (w - dp(18)) * i / 10f;
                    float t = i / 10f;
                    float y = dp(9) + dp(21) * (1f - Math.abs(2f * t - 1f));
                    paint.setColor(0xFFB79A76);
                    canvas.drawRoundRect(x - dp(1), y - dp(1), x + dp(1), y + dp(6), dp(1), dp(1), paint);
                    float pulse = 0.70f + 0.30f * (float)Math.sin((phase * Math.PI * 2.0) + i * 1.13);
                    paint.setColor(colors[i % colors.length]);
                    paint.setAlpha(45);
                    canvas.drawCircle(x, y + dp(10), dp(9), paint);
                    paint.setAlpha(Math.max(125, Math.min(255, (int)(255f * pulse))));
                    canvas.drawCircle(x, y + dp(10), dp(4), paint);
                    paint.setColor(0xCCFFFFFF);
                    paint.setAlpha((int)(105f * pulse));
                    canvas.drawCircle(x - dp(1), y + dp(8), dp(1), paint);
                }
            }
        };
    }

private boolean isFestivePeriod() {
        java.util.Calendar c=java.util.Calendar.getInstance();
        int m=c.get(java.util.Calendar.MONTH), d=c.get(java.util.Calendar.DAY_OF_MONTH);
        return m==11 || (m==0 && d<=2);
    }

    private int seasonalKind() {
        java.util.Calendar c=java.util.Calendar.getInstance();
        int m=c.get(java.util.Calendar.MONTH), d=c.get(java.util.Calendar.DAY_OF_MONTH);
        if(m==11 && d<=26) return 1;
        if((m==11 && d>=27) || (m==0 && d<=2)) return 2;
        return 0;
    }

    private String seasonalMessage() {
        int kind=seasonalKind();
        if(kind==1) return "Merry Christmas from NEXORA";
        if(kind==2) return "Happy New Year from NEXORA";
        return "";
    }

    private void addSeasonalBanner() {
        int kind=seasonalKind();
        if(kind==0) return;
        LinearLayout banner=new LinearLayout(this);
        banner.setGravity(Gravity.CENTER_VERTICAL);
        banner.setPadding(dp(14),dp(12),dp(14),dp(12));
        GradientDrawable bg=new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT,
                new int[]{0xFF24352F,0xFF3A2635,0xFF28213B});
        bg.setCornerRadius(dp(18)); bg.setStroke(dp(1),0x66D7B66D); banner.setBackground(bg);
        TextView icon=text(kind==1?"🎄":"🎆",24,Color.WHITE,true);
        banner.addView(icon,new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout words=new LinearLayout(this); words.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams wp=new LinearLayout.LayoutParams(0,-2,1f); wp.leftMargin=dp(8); banner.addView(words,wp);
        words.addView(text(seasonalMessage(),14,Color.WHITE,true));
        words.addView(text(kind==1?"Warm wishes, joy and little moments.":"Fresh beginnings and brighter days ahead.",11,0xFFE8DCC8,false));
        TextView sound=text("♫",21,0xFFFFD995,true); sound.setGravity(Gravity.CENTER);
        banner.addView(sound,new LinearLayout.LayoutParams(dp(42),dp(42)));
        LinearLayout.LayoutParams bp=new LinearLayout.LayoutParams(-1,-2); bp.leftMargin=dp(8); bp.rightMargin=dp(8); bp.bottomMargin=dp(8);
        root.addView(banner,1,bp);
        banner.setOnClickListener(v->{
            android.content.SharedPreferences prefs=getSharedPreferences("nexora_seasonal",MODE_PRIVATE);
            boolean enabled=prefs.getBoolean("audio_enabled",true);
            prefs.edit().putBoolean("audio_enabled",!enabled).apply();
            if(!enabled) speakSeasonalGreeting(true);
            else toast("Seasonal voice greetings muted.");
        });
        banner.setContentDescription("Seasonal greeting. Tap to toggle spoken greetings.");
    }

    private void maybeSpeakSeasonalGreeting() {
        if(seasonalKind()==0) return;
        android.content.SharedPreferences prefs=getSharedPreferences("nexora_seasonal",MODE_PRIVATE);
        if(!prefs.getBoolean("audio_enabled",true)) return;
        java.util.Calendar c=java.util.Calendar.getInstance();
        int year=c.get(java.util.Calendar.YEAR), day=c.get(java.util.Calendar.DAY_OF_YEAR);
        String key="spoken_"+year+"_"+day;
        if(prefs.getBoolean(key,false)) return;
        android.media.AudioManager audio=(android.media.AudioManager)getSystemService(AUDIO_SERVICE);
        if(audio==null || audio.getStreamVolume(android.media.AudioManager.STREAM_MUSIC)==0
                || audio.getRingerMode()!=android.media.AudioManager.RINGER_MODE_NORMAL) return;
        prefs.edit().putBoolean(key,true).apply();
        speakSeasonalGreeting(false);
    }

    private void speakSeasonalGreeting(boolean userRequested) {
        final String greeting=seasonalMessage()+". Wishing you warmth, happiness and beautiful moments.";
        if(seasonalTts!=null){seasonalTts.stop();seasonalTts.shutdown();seasonalTts=null;}
        seasonalTts=new android.speech.tts.TextToSpeech(this,status->{
            if(status==android.speech.tts.TextToSpeech.SUCCESS && seasonalTts!=null){
                int result=seasonalTts.setLanguage(java.util.Locale.getDefault());
                if(result==android.speech.tts.TextToSpeech.LANG_MISSING_DATA || result==android.speech.tts.TextToSpeech.LANG_NOT_SUPPORTED){
                    seasonalTts.setLanguage(java.util.Locale.ENGLISH);
                }
                seasonalTts.speak(greeting,android.speech.tts.TextToSpeech.QUEUE_FLUSH,null,"nexora-seasonal-greeting");
            }
        });
    }

        private String getVersionName() {
        try {
            android.content.pm.PackageInfo info = getPackageManager().getPackageInfo(getPackageName(), 0);
            return info.versionName == null ? "4.6.0" : info.versionName;
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {
            return "4.6.0";
        }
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
        bg.setStroke(dp(1), NexoraTheme.getAccent(this));
        t.setBackground(bg);
        t.setClickable(true); t.setFocusable(true);
        return t;
    }

    private TextView primaryAction(String s) {
        TextView t = text(s, 15, Color.WHITE, true);
        t.setGravity(Gravity.CENTER);
        t.setPadding(dp(16), dp(18), dp(16), dp(18));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(0xCC171523);
        bg.setCornerRadius(dp(18));
        bg.setStroke(dp(2), NexoraTheme.getAccent(this));
        t.setBackground(bg);
        t.setClickable(true); t.setFocusable(true);
        return t;
    }

    private int dp(int v) { return Math.round(v * getResources().getDisplayMetrics().density * (NexoraTheme.isCompact(this) ? 0.88f : 1.0f)); }
    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    @Override protected void onResume() {
        super.onResume();
        if (modeChooser != null && compactAtBuild != NexoraTheme.isCompact(this)) {
            recreate();
            return;
        }
        applyPersonalization();
        resumeMusicShortcutAnimation();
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

    @Override protected void onPause() {
        pauseMusicShortcutAnimation();
        super.onPause();
    }

    @Override protected void onDestroy() {
        if (musicShortcut != null && musicShortcut.getTag() instanceof android.animation.ValueAnimator) {
            android.animation.ValueAnimator animator = (android.animation.ValueAnimator) musicShortcut.getTag();
            animator.cancel();
            musicShortcut.setTag(null);
        }
        if (movieWebView != null) {
            movieWebView.destroy();
            movieWebView = null;
        }
        super.onDestroy();
    }
}
