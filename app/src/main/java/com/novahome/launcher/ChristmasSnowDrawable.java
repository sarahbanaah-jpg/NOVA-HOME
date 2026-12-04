package com.novahome.launcher;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.SystemClock;

/**
 * Lightweight animated winter background used behind every NOVA GUARD screen.
 * Draws only decorative snow; it does not intercept touches or affect app logic.
 */
public final class ChristmasSnowDrawable extends Drawable implements Runnable {
    private static final int FLAKE_COUNT = 85;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float[] x = new float[FLAKE_COUNT];
    private final float[] y = new float[FLAKE_COUNT];
    private final float[] radius = new float[FLAKE_COUNT];
    private final float[] speed = new float[FLAKE_COUNT];
    private final int[] colors = {
        Color.rgb(10, 10, 22),
        Color.rgb(21, 13, 28),
        Color.rgb(13, 13, 26)
    };
    private boolean initialized;
    private boolean scheduled;

    public ChristmasSnowDrawable() {
        for (int i = 0; i < FLAKE_COUNT; i++) {
            x[i] = ((i * 41f) % 997f) / 997f;
            y[i] = ((i * 67f) % 991f) / 991f;
            radius[i] = 1.0f + (i % 5) * 0.65f;
            speed[i] = 0.45f + (i % 7) * 0.16f;
        }
    }

    @Override
    public void draw(Canvas canvas) {
        float width = getBounds().width();
        float height = getBounds().height();
        if (width <= 0 || height <= 0) return;

        paint.setShader(new LinearGradient(0, 0, 0, height, colors, null, Shader.TileMode.CLAMP));
        canvas.drawRect(getBounds(), paint);
        paint.setShader(null);

        for (int i = 0; i < FLAKE_COUNT; i++) {
            float px = getBounds().left + x[i] * width;
            float py = getBounds().top + y[i] * height;
            int alpha = 105 + (i % 6) * 20;
            paint.setColor(Color.argb(alpha, 255, 255, 255));
            canvas.drawCircle(px, py, radius[i], paint);
        }
        scheduleNextFrame();
    }

    @Override
    public void run() {
        scheduled = false;
        if (!isVisible()) return;
        for (int i = 0; i < FLAKE_COUNT; i++) {
            y[i] += speed[i] / Math.max(1f, getBounds().height()) * 16f;
            if (y[i] > 1f) {
                y[i] = -0.02f;
                x[i] = ((i * 41f + (SystemClock.uptimeMillis() % 997)) % 997f) / 997f;
            }
        }
        invalidateSelf();
        scheduleNextFrame();
    }

    private void scheduleNextFrame() {
        if (!scheduled && isVisible()) {
            scheduled = true;
            scheduleSelf(this, SystemClock.uptimeMillis() + 33L);
        }
    }

    @Override
    protected void onBoundsChange(android.graphics.Rect bounds) {
        initialized = true;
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

    @Override
    public void setAlpha(int alpha) {
        paint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(android.graphics.ColorFilter colorFilter) {
        paint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return android.graphics.PixelFormat.OPAQUE;
    }
}
