package com.fongmi.android.tv.ui.custom;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fongmi.android.tv.ui.theme.Skin;
import com.fongmi.android.tv.utils.ResUtil;

import java.util.Random;

/**
 * Banner 主题签名装饰层：鎏金四角线、赛博霓虹框/网格、极光光斑、
 * 翡翠墨山/月亮/印章位、紫晶星空/棱光、赤焰/海蓝辉光等。
 */
public class BannerDecor extends View {

    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private float[] stars;

    @Nullable
    private Skin skin;

    public BannerDecor(Context context) {
        super(context);
    }

    public BannerDecor(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public void setSkin(@Nullable Skin skin) {
        this.skin = skin;
        setLayerType(skin != null && skin.id == Skin.CYBER ? LAYER_TYPE_SOFTWARE : LAYER_TYPE_HARDWARE, null);
        buildStars();
        invalidate();
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        buildStars();
    }

    private void buildStars() {
        if (skin == null || getWidth() <= 0) return;
        Random rnd = new Random(skin.id * 1009L + getWidth() * 31L + getHeight());
        int count = skin.id == Skin.AMETHYST ? 16 : 0;
        stars = new float[count * 4];
        for (int i = 0; i < count; i++) {
            stars[i * 4] = rnd.nextFloat() * getWidth();
            stars[i * 4 + 1] = rnd.nextFloat() * getHeight() * 0.62f;
            stars[i * 4 + 2] = ResUtil.dp2px(1) * (0.7f + rnd.nextFloat() * 0.9f);
            stars[i * 4 + 3] = 0.35f + rnd.nextFloat() * 0.6f;
        }
    }

    @Override
    protected void onDraw(@NonNull Canvas canvas) {
        super.onDraw(canvas);
        if (skin == null) return;
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;
        switch (skin.id) {
            case Skin.GOLD:
                drawGold(canvas, w, h);
                break;
            case Skin.CYBER:
                drawCyber(canvas, w, h);
                break;
            case Skin.AURORA:
                drawAurora(canvas, w, h);
                break;
            case Skin.JADE:
                drawJade(canvas, w, h);
                break;
            case Skin.AMETHYST:
                drawAmethyst(canvas, w, h);
                break;
            case Skin.CRIMSON:
                drawCrimson(canvas, w, h);
                break;
            case Skin.OCEAN:
                drawOcean(canvas, w, h);
                break;
            default:
                drawFrame(canvas, w, h, ResUtil.dp2px(16), 0, 1f, 0x1AFFFFFF);
                break;
        }
    }

    private void drawFrame(Canvas canvas, int w, int h, float radius, float insetDp, float widthDp, int color) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(ResUtil.dp2px(widthDp <= 0 ? 1 : (int) widthDp));
        paint.setColor(color);
        float inset = ResUtil.dp2px((int) insetDp);
        rect.set(inset, inset, w - inset, h - inset);
        canvas.drawRoundRect(rect, radius - inset, radius - inset, paint);
    }

    /** 鎏金：内框 + 四角装饰线 */
    private void drawGold(Canvas canvas, int w, int h) {
        float f = ResUtil.dp2px(4);
        float r = ResUtil.dp2px(3);
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(ResUtil.dp2px(1));
        paint.setColor(0x8CD4AF37);
        rect.set(f, f, w - f, h - f);
        canvas.drawRoundRect(rect, r, r, paint);
        float arm = ResUtil.dp2px(11);
        float sw = ResUtil.dp2px(2) * 0.75f;
        float d = ResUtil.dp2px(2);
        paint.setStrokeWidth(sw);
        paint.setShader(new LinearGradient(0, 0, w, h, 0xFFF7E3A1, 0xFFB8862F, Shader.TileMode.CLAMP));
        // 四角 L 形线
        canvas.drawLine(d, d, d + arm, d, paint);
        canvas.drawLine(d, d, d, d + arm, paint);
        canvas.drawLine(w - d, d, w - d - arm, d, paint);
        canvas.drawLine(w - d, d, w - d, d + arm, paint);
        canvas.drawLine(d, h - d, d + arm, h - d, paint);
        canvas.drawLine(d, h - d, d, h - d - arm, paint);
        canvas.drawLine(w - d, h - d, w - d - arm, h - d, paint);
        canvas.drawLine(w - d, h - d, w - d, h - d - arm, paint);
        paint.setShader(null);
    }

    /** 赛博：青品色光 + 透视网格 + 霓虹切角虚线框 */
    private void drawCyber(Canvas canvas, int w, int h) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, 0, w, h,
                new int[]{0x4700DCFF, Color.TRANSPARENT, 0x47FF00C8},
                new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        // 透视网格地板
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(ResUtil.dp2px(1) * 0.7f);
        float floorTop = h * 0.62f;
        for (int i = 1; i <= 5; i++) {
            float t = i / 6f;
            float y = floorTop + (h - floorTop) * t * t;
            paint.setColor(0x6622EAFF);
            canvas.drawLine(0, y, w, y, paint);
        }
        for (int i = -3; i <= 3; i++) {
            float bx = w / 2f + i * w * 0.22f;
            paint.setColor(0x59FF2BD6);
            canvas.drawLine(w / 2f, floorTop, bx, h, paint);
        }
        // 霓虹切角框（辉光 + 虚线本体）
        float inset = ResUtil.dp2px(5);
        float cut = ResUtil.dp2px(8);
        path.reset();
        path.moveTo(inset + cut, inset);
        path.lineTo(w - inset, inset);
        path.lineTo(w - inset, h - inset - cut);
        path.lineTo(w - inset - cut, h - inset);
        path.lineTo(inset, h - inset);
        path.lineTo(inset, inset + cut);
        path.close();
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(ResUtil.dp2px(2) * 0.75f);
        paint.setShader(new LinearGradient(0, 0, w, h, 0xFF22EAFF, 0xFFFF2BD6, Shader.TileMode.CLAMP));
        paint.setShadowLayer(ResUtil.dp2px(6), 0, 0, 0xFF22EAFF);
        paint.setPathEffect(new android.graphics.DashPathEffect(new float[]{ResUtil.dp2px(10), ResUtil.dp2px(7)}, 0));
        canvas.drawPath(path, paint);
        paint.setShadowLayer(0, 0, 0, 0);
        paint.setPathEffect(null);
        paint.setShader(null);
    }

    /** 极光：青/紫模糊光斑 */
    private void drawAurora(Canvas canvas, int w, int h) {
        blob(canvas, w * 0.22f, h * 0.05f, w * 0.75f, 0x9934FFD9);
        blob(canvas, w * 0.95f, h * 0.12f, w * 0.62f, 0x997C5CFF);
        drawFrame(canvas, w, h, ResUtil.dp2px(22), 0, 1f, 0x1AFFFFFF);
    }

    private void blob(Canvas canvas, float x, float y, float r, int color) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(x, y, r,
                new int[]{color, Color.TRANSPARENT}, new float[]{0f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawRect(x - r, y - r, x + r, y + r, paint);
        paint.setShader(null);
    }

    /** 翡翠：月亮 + 墨山 + 描边 */
    private void drawJade(Canvas canvas, int w, int h) {
        float cx = w - ResUtil.dp2px(27);
        float cy = ResUtil.dp2px(22);
        float mr = ResUtil.dp2px(11);
        blob(canvas, cx, cy, mr * 2.1f, 0x40B4FFDC);
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new RadialGradient(cx - mr * 0.3f, cy - mr * 0.3f, mr,
                new int[]{0xFFF4FFE9, 0xFFCDECCF, 0xFFB8DCC2}, null, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, mr, paint);
        paint.setShader(null);
        // 墨色山峦
        float mh = w * 0.33f;
        float top = h - mh;
        float sx = w / 320f;
        paint.setColor(0x8C0A261C);
        canvas.drawPath(scalePath(inkPath1(), sx, mh / 100f, top), paint);
        paint.setColor(0xEB061812);
        canvas.drawPath(scalePath(inkPath2(), sx, mh / 100f, top), paint);
        drawFrame(canvas, w, h, ResUtil.dp2px(11), 0, 1f, 0x2496E6C3);
    }

    private Path ink1;
    private Path ink2;

    private Path inkPath1() {
        if (ink1 == null) {
            ink1 = new Path();
            ink1.moveTo(0, 78);
            ink1.lineTo(40, 52);
            ink1.lineTo(72, 70);
            ink1.lineTo(118, 40);
            ink1.lineTo(160, 66);
            ink1.lineTo(205, 46);
            ink1.lineTo(248, 72);
            ink1.lineTo(285, 54);
            ink1.lineTo(320, 74);
            ink1.lineTo(320, 100);
            ink1.lineTo(0, 100);
            ink1.close();
        }
        return ink1;
    }

    private Path inkPath2() {
        if (ink2 == null) {
            ink2 = new Path();
            ink2.moveTo(0, 88);
            ink2.lineTo(46, 66);
            ink2.lineTo(92, 84);
            ink2.lineTo(140, 60);
            ink2.lineTo(190, 82);
            ink2.lineTo(238, 64);
            ink2.lineTo(286, 86);
            ink2.lineTo(320, 72);
            ink2.lineTo(320, 100);
            ink2.lineTo(0, 100);
            ink2.close();
        }
        return ink2;
    }

    private Path scalePath(Path src, float sx, float sy, float dy) {
        path.reset();
        android.graphics.Matrix matrix = new android.graphics.Matrix();
        matrix.setScale(sx, sy);
        matrix.postTranslate(0, dy);
        src.transform(matrix, path);
        return path;
    }

    /** 紫晶：粉紫光晕 + 星空 + 棱光 */
    private void drawAmethyst(Canvas canvas, int w, int h) {
        paint.reset();
        paint.setAntiAlias(true);
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, 0, w * 0.4f, h,
                new int[]{0x595A28A0, 0x801E0846}, null, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, w, h, paint);
        paint.setShader(null);
        blob(canvas, w * 0.82f, -h * 0.05f, w * 0.75f, 0x42EC4899);
        if (stars != null) {
            for (int i = 0; i < stars.length; i += 4) {
                paint.setColor(i % 8 == 0 ? 0xCCF0ABFC : Color.argb((int) (stars[i + 3] * 255), 255, 255, 255));
                canvas.drawCircle(stars[i], stars[i + 1], stars[i + 2], paint);
            }
        }
        paint.setColor(0x24FFFFFF);
        path.reset();
        float f1 = ResUtil.dp2px(10);
        float s1 = ResUtil.dp2px(70);
        path.moveTo(f1, f1 + ResUtil.dp2px(18));
        path.lineTo(f1 + s1, f1 + ResUtil.dp2px(18));
        path.lineTo(f1, f1 + s1 + ResUtil.dp2px(18));
        path.close();
        canvas.drawPath(path, paint);
        float f2 = w - ResUtil.dp2px(56);
        path.reset();
        float s2 = ResUtil.dp2px(48);
        path.moveTo(f2 + s2, ResUtil.dp2px(20));
        path.lineTo(f2, ResUtil.dp2px(20));
        path.lineTo(f2 + s2, ResUtil.dp2px(20) + s2);
        path.close();
        canvas.drawPath(path, paint);
        drawFrame(canvas, w, h, ResUtil.dp2px(16), 0, 1f, 0x33E9D5FF);
    }

    /** 赤焰：顶部红粉辉光 + 描边 */
    private void drawCrimson(Canvas canvas, int w, int h) {
        blob(canvas, w * 0.85f, -h * 0.1f, w * 0.8f, 0x4DFF4D6D);
        blob(canvas, w * 0.12f, h * 1.05f, w * 0.55f, 0x33FF9A4D);
        drawFrame(canvas, w, h, ResUtil.dp2px(16), 0, 1f, 0x2FFF5A6E);
    }

    /** 海蓝：青蓝光斑 + 描边 */
    private void drawOcean(Canvas canvas, int w, int h) {
        blob(canvas, w * 0.18f, -h * 0.1f, w * 0.7f, 0x5938B6FF);
        blob(canvas, w * 0.9f, h * 0.2f, w * 0.6f, 0x472DE2C0);
        drawFrame(canvas, w, h, ResUtil.dp2px(18), 0, 1f, 0x3338B6FF);
    }
}
