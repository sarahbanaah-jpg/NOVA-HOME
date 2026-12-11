package com.novahome.launcher;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/**
 * Premium Christmas night background: deep winter gradient, layered snowfall
 * with depth, soft horizontal drift, and sparse gold sparkles (glass / luxury look).
 */
public final class ChristmasSnowDrawable extends Drawable implements Runnable {
    private static final int FAR = 55;
    private static final int NEAR = 35;
    private static final int SPARKS = 18;
    private static final int TOTAL = FAR + NEAR + SPARKS;

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] x = new float[TOTAL];
    private final float[] y = new float[TOTAL];
    private final float[] r = new float[TOTAL];
    private final float[] vy = new float[TOTAL];
    private final float[] vx = new float[TOTAL];
    private final int[] kind = new int[TOTAL]; // 0 far, 1 near, 2 spark
    private boolean scheduled;
    private long startMs = SystemClock.uptimeMillis();

    public ChristmasSnowDrawable() {
        int i = 0;
        for (; i < FAR; i++) {
            kind[i] = 0;
            x[i] = ((i * 53f) % 1009f) / 1009f;
            y[i] = ((i * 71f) % 997f) / 997f;
            r[i] = 0.8f + (i % 4) * 0.35f;
            vy[i] = 0.28f + (i % 5) * 0.08f;
            vx[i] = ((i % 7) - 3) * 0.04f;
        }
        for (; i < FAR + NEAR; i++) {
            kind[i] = 1;
            x[i] = ((i * 41f) % 991f) / 991f;
            y[i] = ((i * 89f) % 983f) / 983f;
            r[i] = 1.6f + (i % 5) * 0.55f;
            vy[i] = 0.55f + (i % 6) * 0.14f;
            vx[i] = ((i % 5) - 2) * 0.07f;
        }
        for (; i < TOTAL; i++) {
            kind[i] = 2;
            x[i] = ((i * 37f) % 1009f) / 1009f;
            y[i] = ((i * 59f) % 997f) / 997f;
            r[i] = 1.1f + (i % 3) * 0.4f;
            vy[i] = 0.12f + (i % 4) * 0.05f;
            vx[i] = ((i % 6) - 2.5f) * 0.03f;
        }
    }

    @Override
    public void draw(Canvas canvas) {
        float w = getBounds().width();
        float h = getBounds().height();
        if (w <= 0 || h <= 0) return;

        // Luxury night: deep navy → pine shadow → warm ember floor
        paint.setShader(new LinearGradient(
                0, 0, 0, h,
                new int[]{
                        Color.rgb(6, 8, 18),
                        Color.rgb(14, 18, 32),
                        Color.rgb(22, 14, 28),
                        Color.rgb(28, 12, 18)
                },
                new float[]{0f, 0.45f, 0.78f, 1f},
                Shader.TileMode.CLAMP));
        canvas.drawRect(getBounds(), paint);
        paint.setShader(null);

        // Soft gold ambient glow near bottom (hearth feel)
        paint.setShader(new RadialGradient(
                w * 0.5f, h * 1.05f, h * 0.55f,
                new int[]{Color.argb(55, 255, 190, 90), Color.argb(0, 0, 0, 0)},
                null, Shader.TileMode.CLAMP));
        canvas.drawRect(getBounds(), paint);
        paint.setShader(null);

        // Soft top vignette
        paint.setShader(new LinearGradient(
                0, 0, 0, h * 0.25f,
                new int[]{Color.argb(70, 0, 0, 0), Color.argb(0, 0, 0, 0)},
                null, Shader.TileMode.CLAMP));
        canvas.drawRect(getBounds().left, getBounds().top, getBounds().right, getBounds().top + h * 0.25f, paint);
        paint.setShader(null);

        long t = SystemClock.uptimeMillis() - startMs;
        for (int i = 0; i < TOTAL; i++) {
            float px = getBounds().left + x[i] * w;
            float py = getBounds().top + y[i] * h;
            if (kind[i] == 2) {
                // Gold sparkles pulse
                float pulse = 0.45f + 0.55f * (float) Math.abs(Math.sin((t * 0.0025f) + i));
                int a = (int) (90 + 120 * pulse);
                paint.setColor(Color.argb(a, 255, 214, 120));
                canvas.drawCircle(px, py, r[i] * pulse, paint);
                paint.setColor(Color.argb(a / 3, 255, 240, 200));
                canvas.drawCircle(px, py, r[i] * 2.2f * pulse, paint);
            } else if (kind[i] == 0) {
                paint.setColor(Color.argb(90 + (i % 5) * 12, 220, 230, 255));
                canvas.drawCircle(px, py, r[i], paint);
            } else {
                paint.setColor(Color.argb(140 + (i % 4) * 18, 255, 255, 255));
                canvas.drawCircle(px, py, r[i], paint);
                // soft halo on near flakes
                paint.setColor(Color.argb(40, 255, 255, 255));
                canvas.drawCircle(px, py, r[i] * 2.4f, paint);
            }
        }
        scheduleNextFrame();
    }

    @Override
    public void run() {
        scheduled = false;
        if (!isVisible()) return;
        float h = Math.max(1f, getBounds().height());
        float w = Math.max(1f, getBounds().width());
        for (int i = 0; i < TOTAL; i++) {
            y[i] += vy[i] / h * 18f;
            x[i] += vx[i] / w * 18f;
            // gentle sway
            x[i] += (float) Math.sin((SystemClock.uptimeMillis() * 0.001f) + i) * 0.00035f;
            if (y[i] > 1.05f) {
                y[i] = -0.03f;
                x[i] = ((i * 41f + (SystemClock.uptimeMillis() % 1009)) % 1009f) / 1009f;
            }
            if (x[i] < -0.05f) x[i] = 1.04f;
            if (x[i] > 1.05f) x[i] = -0.04f;
        }
        invalidateSelf();
        scheduleNextFrame();
    }

    private void scheduleNextFrame() {
        if (!scheduled && isVisible()) {
            scheduled = true;
            scheduleSelf(this, SystemClock.uptimeMillis() + 32L);
        }
    }

    @Override
    protected void onBoundsChange(android.graphics.Rect bounds) {
        invalidateSelf();
    }

    @Override
    public boolean setVisible(boolean visible, boolean restart) {
        boolean changed = super.setVisible(visible, restart);
        if (visible) scheduleNextFrame();
        else {
            unscheduleSelf(this);
            scheduled = false;
        }
        return changed;
    }

    @Override public void setAlpha(int alpha) { paint.setAlpha(alpha); invalidateSelf(); }
    @Override public void setColorFilter(android.graphics.ColorFilter cf) { paint.setColorFilter(cf); invalidateSelf(); }
    @Override public int getOpacity() { return android.graphics.PixelFormat.OPAQUE; }
}
