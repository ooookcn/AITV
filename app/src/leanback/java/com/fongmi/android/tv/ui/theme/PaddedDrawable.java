package com.fongmi.android.tv.ui.theme;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

/**
 * 包装一个 Drawable：自身铺满整个 View 边界绘制（描边/底色都贴着 View 外沿），
 * 但 getPadding 返回固定内边距把文字内容向内推。
 * 效果等同于 shape XML 中的 <padding> 标签（背景铺满 + 文字留白），
 * 不能用 InsetDrawable：它会把背景一起内缩，导致描边框不随 padding 变大。
 */
public class PaddedDrawable extends Drawable implements Drawable.Callback {

    private final Drawable inner;
    private final int pl;
    private final int pt;
    private final int pr;
    private final int pb;

    public PaddedDrawable(Drawable inner, int pl, int pt, int pr, int pb) {
        this.inner = inner;
        this.pl = pl;
        this.pt = pt;
        this.pr = pr;
        this.pb = pb;
        this.inner.setCallback(this);
    }

    @Override
    public void draw(Canvas canvas) {
        inner.draw(canvas);
    }

    @Override
    protected void onBoundsChange(Rect bounds) {
        inner.setBounds(bounds);
    }

    @Override
    public boolean getPadding(Rect padding) {
        padding.set(pl, pt, pr, pb);
        return true;
    }

    @Override
    public void setChangingConfigurations(int configs) {
        inner.setChangingConfigurations(configs);
    }

    @Override
    public void setDither(boolean dither) {
        inner.setDither(dither);
    }

    @Override
    public void setFilterBitmap(boolean filter) {
        inner.setFilterBitmap(filter);
    }

    @Override
    public boolean setVisible(boolean visible, boolean restart) {
        inner.setVisible(visible, restart);
        return super.setVisible(visible, restart);
    }

    @Override
    public int getOpacity() {
        return inner.getOpacity();
    }

    @Override
    public void setAlpha(int alpha) {
        inner.setAlpha(alpha);
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
        inner.setColorFilter(colorFilter);
    }

    @Override
    public boolean isStateful() {
        return inner.isStateful();
    }

    @Override
    protected boolean onStateChange(int[] state) {
        return inner.setState(state);
    }

    @Override
    public Drawable getCurrent() {
        return inner.getCurrent();
    }

    @Override
    protected boolean onLevelChange(int level) {
        inner.setLevel(level);
        return true;
    }

    @Override
    public int getIntrinsicWidth() {
        return inner.getIntrinsicWidth();
    }

    @Override
    public int getIntrinsicHeight() {
        return inner.getIntrinsicHeight();
    }

    @Override
    public int getMinimumWidth() {
        return inner.getMinimumWidth();
    }

    @Override
    public int getMinimumHeight() {
        return inner.getMinimumHeight();
    }

    @Override
    public Drawable mutate() {
        inner.mutate();
        return this;
    }

    @Override
    public void invalidateDrawable(Drawable who) {
        invalidateSelf();
    }

    @Override
    public void scheduleDrawable(Drawable who, Runnable what, long when) {
        scheduleSelf(what, when);
    }

    @Override
    public void unscheduleDrawable(Drawable who, Runnable what) {
        unscheduleSelf(what);
    }
}
