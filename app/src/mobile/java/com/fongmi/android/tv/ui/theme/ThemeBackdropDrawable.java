package com.fongmi.android.tv.ui.theme;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import androidx.annotation.Nullable;

import java.util.Random;

/**
 * Banner 无网络/高清图源加载失败时的兜底背景：按当前主题程序化绘制的电影感场景。
 * 全矢量绘制，任何分辨率都清晰；同一 seed 生成稳定构图。
 */
public class ThemeBackdropDrawable extends Drawable {

    private final TvSkin skin;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Random random;

    public ThemeBackdropDrawable(TvSkin skin, int seed) {
        this.skin = skin;
        this.random = new Random(0xA17L + seed * 31L);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        paint.setShader(new LinearGradient(0, b.top, 0, b.bottom,
                new int[]{skin.bgTop, skin.bgBottom}, null, Shader.TileMode.CLAMP));
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        int w = b.width();
        int h = b.height();
        // 底色
        canvas.drawRect(b, paint);
        switch (skin.id) {
            case TvSkin.CYBER:
                drawCyber(canvas, b, w, h);
                break;
            case TvSkin.AURORA:
                drawAurora(canvas, b, w, h);
                break;
            case TvSkin.JADE:
                drawJade(canvas, b, w, h);
                break;
            case TvSkin.AMETHYST:
                drawAmethyst(canvas, b, w, h);
                break;
            case TvSkin.GOLD:
                drawGold(canvas, b, w, h);
                break;
            default:
                drawDefault(canvas, b, w, h);
                break;
        }
    }

    private void blob(Canvas canvas, float cx, float cy, float radius, int color, int alpha) {
        Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        p.setShader(new RadialGradient(cx, cy, radius, withAlpha(color, alpha), withAlpha(color, 0), Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, radius, p);
    }

    private int withAlpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    private void drawCyber(Canvas canvas, Rect b, int w, int h) {
        blob(canvas, w * 0.82f, -h * 0.15f, w * 0.55f, skin.accent2, 70);
        blob(canvas, w * 0.12f, h * 1.1f, w * 0.5f, skin.accent, 55);
        Paint line = new Paint();
        line.setColor(withAlpha(skin.accent, 26));
        line.setStrokeWidth(2f);
        float step = h / 9f;
        for (float y = step; y < h; y += step) canvas.drawLine(0, y, w, y, line);
        float stepX = w / 22f;
        for (float x = stepX; x < w; x += stepX) canvas.drawLine(x, 0, x, h, line);
        Paint scan = new Paint();
        scan.setColor(withAlpha(skin.accent, 10));
        for (int y = 0; y < h; y += 4) canvas.drawRect(0, y, w, y + 1, scan);
    }

    private void drawAurora(Canvas canvas, Rect b, int w, int h) {
        blob(canvas, w * 0.2f, -h * 0.2f, w * 0.7f, 0xFF2FE6B8, 90);
        blob(canvas, w * 0.85f, -h * 0.1f, w * 0.65f, 0xFF7A5CFF, 80);
        blob(canvas, w * 0.5f, h * 1.2f, w * 0.6f, skin.accent, 55);
    }

    private void drawJade(Canvas canvas, Rect b, int w, int h) {
        blob(canvas, w * 0.5f, -h * 0.25f, w * 0.7f, skin.accent, 42);
        blob(canvas, w * 0.92f, h * 1.05f, w * 0.5f, skin.accent2, 34);
        Paint p1 = new Paint(Paint.ANTI_ALIAS_FLAG);
        p1.setColor(0xCC0A140F);
        ridge(canvas, p1, w, h, 0.62f, 70);
        Paint p2 = new Paint(Paint.ANTI_ALIAS_FLAG);
        p2.setColor(0xF2070D09);
        ridge(canvas, p2, w, h, 0.78f, 46);
    }

    private void ridge(Canvas canvas, Paint paint, int w, int h, float baseRatio, int amp) {
        float base = h * baseRatio;
        path.reset();
        path.moveTo(0, h);
        path.lineTo(0, base);
        float x = 0;
        while (x < w) {
            float peak = base - (random.nextFloat() * 0.5f + 0.5f) * amp;
            path.lineTo(x + w * 0.06f, peak);
            x += w * 0.12f;
            path.lineTo(x, base);
        }
        path.lineTo(w, h);
        path.close();
        canvas.drawPath(path, paint);
    }

    private void drawAmethyst(Canvas canvas, Rect b, int w, int h) {
        blob(canvas, w * 0.72f, -h * 0.2f, w * 0.6f, skin.accent, 75);
        blob(canvas, w * 0.15f, h * 1.1f, w * 0.5f, skin.accent2, 45);
        Paint star = new Paint(Paint.ANTI_ALIAS_FLAG);
        for (int i = 0; i < 70; i++) {
            float x = random.nextFloat() * w;
            float y = random.nextFloat() * h * 0.8f;
            int a = 90 + random.nextInt(165);
            star.setColor(withAlpha(0xFFE3D4FF, a));
            canvas.drawCircle(x, y, random.nextFloat() * 2.2f + 0.6f, star);
        }
    }

    private void drawGold(Canvas canvas, Rect b, int w, int h) {
        blob(canvas, w * 0.5f, -h * 0.35f, w * 0.85f, 0xFFC49A3C, 50);
        Paint vignette = new Paint(Paint.ANTI_ALIAS_FLAG);
        vignette.setShader(new RadialGradient(w / 2f, h / 2f, h * 1.3f, 0x00000000, 0x99000000, Shader.TileMode.CLAMP));
        canvas.drawRect(b, vignette);
    }

    private void drawDefault(Canvas canvas, Rect b, int w, int h) {
        blob(canvas, w * 0.5f, -h * 0.3f, w * 0.7f, skin.accent, 26);
    }

    @Override
    public void setAlpha(int alpha) {
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
    }

    @Override
    public int getOpacity() {
        return PixelFormat.OPAQUE;
    }
}
