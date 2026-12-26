package com.fongmi.android.tv.ui.theme;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import androidx.annotation.Nullable;

/**
 * 赛博霓虹主题专用：切角多边形（左上、右下 45° 切角），支持实色/渐变填充与描边。
 * 对应 HTML 中 clip-path: polygon(1.4cqw 0,100% 0,100% calc(100% - 1.4cqw),
 * calc(100% - 1.4cqw) 100%,0 100%,0 1.4cqw)。
 */
public class ChamferDrawable extends Drawable {

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final Rect rect = new Rect();
    private final int[] colors;
    private final int strokeWidth;
    private final int cut;

    public ChamferDrawable(int fillColor, int strokeColor, int strokeWidth, int cut) {
        this.colors = null;
        this.strokeWidth = strokeWidth;
        this.cut = cut;
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setColor(fillColor);
        setupStroke(strokeColor);
    }

    public ChamferDrawable(int[] gradientColors, int strokeColor, int strokeWidth, int cut) {
        this.colors = gradientColors;
        this.strokeWidth = strokeWidth;
        this.cut = cut;
        fillPaint.setStyle(Paint.Style.FILL);
        setupStroke(strokeColor);
    }

    private void setupStroke(int strokeColor) {
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(strokeWidth);
        strokePaint.setColor(strokeColor);
        strokePaint.setStrokeJoin(Paint.Join.MITER);
        strokePaint.setStrokeCap(Paint.Cap.BUTT);
    }

    @Override
    protected void onBoundsChange(Rect b) {
        rect.set(b);
        if (colors != null) {
            fillPaint.setShader(new LinearGradient(b.left, b.top, b.right, b.bottom, colors, null, Shader.TileMode.CLAMP));
        }
        float inset = strokeWidth / 2f;
        float l = b.left + inset;
        float t = b.top + inset;
        float r = b.right - inset;
        float bo = b.bottom - inset;
        float c = Math.min(cut, Math.min(b.width(), b.height()) / 2f);
        path.reset();
        path.moveTo(l + c, t);
        path.lineTo(r, t);
        path.lineTo(r, bo - c);
        path.lineTo(r - c, bo);
        path.lineTo(l, bo);
        path.lineTo(l, t + c);
        path.close();
    }

    @Override
    public void draw(Canvas canvas) {
        canvas.drawPath(path, fillPaint);
        if (strokeWidth > 0) canvas.drawPath(path, strokePaint);
    }

    @Override
    public void setAlpha(int alpha) {
        fillPaint.setAlpha(alpha);
        strokePaint.setAlpha(alpha);
        invalidateSelf();
    }

    @Override
    public void setColorFilter(@Nullable ColorFilter colorFilter) {
        fillPaint.setColorFilter(colorFilter);
        strokePaint.setColorFilter(colorFilter);
        invalidateSelf();
    }

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }
}
