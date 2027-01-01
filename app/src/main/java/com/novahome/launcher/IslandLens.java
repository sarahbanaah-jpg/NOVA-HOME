package com.novahome.launcher;

import android.accessibilityservice.AccessibilityService;
import android.app.KeyguardManager;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RuntimeShader;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.hardware.HardwareBuffer;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.view.View;
import android.view.accessibility.AccessibilityWindowInfo;

/**
 * Refracting glass for Android 14+. Captures only the app window behind the island (never the
 * island itself) and bends it at the rim. Frames stay in memory and are replaced, never saved.
 */
final class IslandLens extends Drawable {
    private static final String SHADER =
            "uniform shader content;\n"
            + "uniform float2 size;\n"
            + "uniform float2 origin;\n"
            + "uniform float radius;\n"
            + "uniform float bezel;\n"
            + "uniform float strength;\n"
            + "uniform float dim;\n"
            + "float sdf(float2 p) {\n"
            + "  float2 q = abs(p - size * 0.5) - (size * 0.5 - float2(radius));\n"
            + "  return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;\n"
            + "}\n"
            + "half4 main(float2 p) {\n"
            + "  float d = sdf(p);\n"
            + "  float2 n = normalize(float2(sdf(p + float2(1.0, 0.0)) - sdf(p - float2(1.0, 0.0)),\n"
            + "      sdf(p + float2(0.0, 1.0)) - sdf(p - float2(0.0, 1.0))) + float2(0.00001));\n"
            + "  float t = clamp(1.0 + d / bezel, 0.0, 1.0);\n"
            + "  float bend = t * t * strength;\n"
            + "  float2 s = origin + p - n * bend;\n"
            + "  half3 c = half3(content.eval(s - n * bend * 0.1).r, content.eval(s).g, content.eval(s + n * bend * 0.1).b);\n"
            + "  half3 soft = (content.eval(s + float2(3.0, 3.0)).rgb + content.eval(s + float2(-3.0, 3.0)).rgb\n"
            + "      + content.eval(s + float2(3.0, -3.0)).rgb + content.eval(s + float2(-3.0, -3.0)).rgb) * 0.25;\n"
            + "  c = mix(c, soft, 0.35);\n"
            + "  c = mix(c, half3(0.05, 0.06, 0.1), dim);\n"
            + "  float rim = smoothstep(-4.0, -0.5, d);\n"
            + "  c += half3(rim * (0.15 + 0.45 * abs(dot(n, float2(-0.45, -0.89)))));\n"
            + "  float a = 1.0 - smoothstep(-0.5, 0.5, d);\n"
            + "  return half4(c * a, a);\n"
            + "}\n";

    private final AccessibilityService service;
    private final View host;
    private final Runnable onFirstFrame;
    private final Handler main = new Handler(Looper.getMainLooper());
    private final RuntimeShader shader = new RuntimeShader(SHADER);
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Rect window = new Rect();
    private final int[] at = new int[2];
    private Bitmap frame;
    private float radius;
    private boolean dense, running;

    private final Runnable tick = new Runnable() {
        @Override public void run() {
            if (!running) return;
            capture();
            main.postDelayed(this, 340);
        }
    };

    IslandLens(AccessibilityService service, View host, Runnable onFirstFrame) {
        this.service = service;
        this.host = host;
        this.onFirstFrame = onFirstFrame;
    }

    void start() { running = true; main.post(tick); }

    void stop() { running = false; main.removeCallbacks(tick); frame = null; }

    boolean ready() { return frame != null; }

    void setLook(float cornerRadius, boolean open) {
        radius = cornerRadius;
        dense = open;
        invalidateSelf();
    }

    private void capture() {
        PowerManager power = (PowerManager) service.getSystemService(Context.POWER_SERVICE);
        KeyguardManager keyguard = (KeyguardManager) service.getSystemService(Context.KEYGUARD_SERVICE);
        if (!power.isInteractive() || keyguard.isKeyguardLocked()) return;
        try {
            AccessibilityWindowInfo target = null;
            for (AccessibilityWindowInfo info : service.getWindows()) {
                if (info.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                if (target == null) target = info;
                if (info.isActive()) { target = info; break; }
            }
            if (target == null) return;
            Rect bounds = new Rect();
            target.getBoundsInScreen(bounds);
            service.takeScreenshotOfWindow(target.getId(), service.getMainExecutor(),
                    new AccessibilityService.TakeScreenshotCallback() {
                        @Override public void onSuccess(AccessibilityService.ScreenshotResult result) {
                            HardwareBuffer buffer = result.getHardwareBuffer();
                            Bitmap hardware = Bitmap.wrapHardwareBuffer(buffer, result.getColorSpace());
                            Bitmap copy = hardware == null ? null : hardware.copy(Bitmap.Config.ARGB_8888, false);
                            buffer.close();
                            if (copy == null || !running) return;
                            boolean first = frame == null;
                            frame = copy;
                            window.set(bounds);
                            shader.setInputShader("content",
                                    new BitmapShader(copy, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
                            if (first) onFirstFrame.run();
                            invalidateSelf();
                        }
                        // Protected screens and too-frequent requests keep the previous frame.
                        @Override public void onFailure(int errorCode) {}
                    });
        } catch (Exception ignored) {}
    }

    @Override public void draw(Canvas canvas) {
        Rect b = getBounds();
        if (frame == null || b.isEmpty()) return;
        float density = host.getResources().getDisplayMetrics().density;
        host.getLocationOnScreen(at);
        shader.setFloatUniform("size", b.width(), b.height());
        shader.setFloatUniform("origin", at[0] - window.left, at[1] - window.top);
        shader.setFloatUniform("radius", Math.min(radius, b.height() / 2f));
        shader.setFloatUniform("bezel", 18f * density);
        shader.setFloatUniform("strength", density * service.getSharedPreferences("nexora_island", Context.MODE_PRIVATE)
                .getInt("glass_bend", 28));
        shader.setFloatUniform("dim", dense ? 0.55f : 0.08f);
        paint.setShader(shader);
        canvas.drawRect(b, paint);
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); }
    @Override public void setColorFilter(ColorFilter filter) { paint.setColorFilter(filter); }
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
