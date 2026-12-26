package com.fongmi.android.tv.ui.custom;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Path;
import android.graphics.Shader;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;

import com.bumptech.glide.Glide;
import com.bumptech.glide.load.resource.drawable.DrawableTransitionOptions;
import com.fongmi.android.tv.R;
import com.fongmi.android.tv.bean.Vod;
import com.fongmi.android.tv.databinding.ViewBannerBinding;
import com.fongmi.android.tv.ui.theme.ThemeBackdropDrawable;
import com.fongmi.android.tv.ui.theme.TvSkin;
import com.fongmi.android.tv.utils.ResUtil;
import com.google.android.material.shape.CutCornerTreatment;
import com.google.android.material.shape.RoundedCornerTreatment;
import com.google.android.material.shape.ShapeAppearanceModel;

import java.util.ArrayList;
import java.util.List;

/**
 * 首页 Banner：大图轮播 + 主题化遮罩/标签/标题/播放按钮/指示点。
 * 样式全部取自 {@link TvSkin}，六套主题对应 tv-styles.html 的 banner 规范。
 */
public class BannerView extends FrameLayout {

    public interface Callback {
        void onBannerPlay(Vod item);
    }

    private static final long INTERVAL = 6000;

    private final ViewBannerBinding binding;
    private final List<Vod> items = new ArrayList<>();
    private final Runnable rotate = this::next;
    private final Path clipPath = new Path();

    private TvSkin skin;
    private Callback callback;
    private int index;
    private boolean clipChamfer;

    public BannerView(@NonNull Context context) {
        this(context, null);
    }

    public BannerView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        binding = ViewBannerBinding.inflate(android.view.LayoutInflater.from(context), this);
    }

    public void setCallback(Callback callback) {
        this.callback = callback;
    }

    /** banner 当前可见且有轮播数据（不可见时焦点链必须跳过它） */
    public boolean isAvailable() {
        return getVisibility() == VISIBLE && !items.isEmpty();
    }

    /** 焦点是否在"立即播放"上 */
    public boolean isPlayFocused() {
        return binding != null && binding.play.hasFocus();
    }

    /** 把焦点直接落到"立即播放"；由 HomeActivity 在 D-pad 分发层调用，绕过列表的几何搜索 */
    public boolean requestPlayFocus() {
        if (!isAvailable()) return false;
        if (!binding.play.requestFocus()) post(() -> binding.play.requestFocus());
        return true;
    }

    public void clear() {
        removeCallbacks(rotate);
        items.clear();
        setVisibility(GONE);
    }

    public void setItems(List<Vod> list, Callback callback) {
        this.callback = callback;
        applySkin();
        items.clear();
        for (Vod vod : list) {
            if (vod != null && !vod.isAction() && !TextUtils.isEmpty(vod.getPic())) items.add(vod);
            if (items.size() >= 6) break;
        }
        if (items.isEmpty()) {
            clear();
            return;
        }
        setVisibility(VISIBLE);
        index = 0;
        show(false);
        binding.play.setOnFocusChangeListener((v, hasFocus) -> {
            if (hasFocus) removeCallbacks(rotate);
            else schedule();
        });
        schedule();
    }

    private void applySkin() {
        skin = TvSkin.get();
        clipChamfer = skin.chamfer;
        float radius = ResUtil.dp2px(skin.bannerRadiusDp);
        if (skin.chamfer) {
            float cut = skin.chamferCut();
            ShapeAppearanceModel model = ShapeAppearanceModel.builder()
                    .setTopLeftCorner(new CutCornerTreatment(cut))
                    .setTopRightCorner(new RoundedCornerTreatment(0f))
                    .setBottomLeftCorner(new RoundedCornerTreatment(0f))
                    .setBottomRightCorner(new CutCornerTreatment(cut))
                    .build();
            binding.bannerImage.setShapeAppearanceModel(model);
        } else {
            binding.bannerImage.setShapeAppearanceModel(ShapeAppearanceModel.builder().setAllCornerSizes(radius).build());
        }
        binding.maskBottom.setBackground(skin.bannerMaskBottom());
        binding.maskSide.setBackground(skin.bannerMaskSide());
        binding.tag.setBackground(skin.bannerTag());
        binding.tag.setTextColor(skin.chamfer ? skin.accent2 : skin.accent);
        binding.tag.setLetterSpacing(skin.id == TvSkin.CYBER ? 0.22f : skin.id == TvSkin.GOLD ? 0.34f : 0.28f);
        binding.tag.setPadding(ResUtil.dp2px(12), ResUtil.dp2px(5), ResUtil.dp2px(12), ResUtil.dp2px(5));
        binding.title.setTextColor(0xFFFFFFFF);
        if (skin.id == TvSkin.CYBER) binding.title.setShadowLayer(ResUtil.dp2px(10), 0, 0, 0xCC27E6FF);
        else binding.title.setShadowLayer(0, 0, 0, 0);
        binding.info.setTextColor(0xFFDFE3F2);
        // 背景比可点击区域内缩一圈，视觉更精致；聚焦/悬停时整体换成"AITV 独家臻选"标签样式（深色描边 + 主题色字）
        int inset = ResUtil.dp2px(4);
        int tagColor = skin.chamfer ? skin.accent2 : skin.accent;
        StateListDrawable playBg = new StateListDrawable();
        playBg.addState(new int[]{android.R.attr.state_focused}, new android.graphics.drawable.InsetDrawable(skin.bannerTag(), inset, inset, inset, inset));
        playBg.addState(new int[]{android.R.attr.state_hovered}, new android.graphics.drawable.InsetDrawable(skin.bannerTag(), inset, inset, inset, inset));
        playBg.addState(new int[]{0}, new android.graphics.drawable.InsetDrawable(skin.bannerPlay(), inset, inset, inset, inset));
        ColorStateList playColors = new ColorStateList(new int[][]{new int[]{android.R.attr.state_focused}, new int[]{android.R.attr.state_hovered}, new int[]{0}}, new int[]{tagColor, tagColor, skin.onAccent});
        styleButton(binding.play, playBg, playColors, R.drawable.ic_banner_play, playColors);
    }

    private void styleButton(com.google.android.material.textview.MaterialTextView view, android.graphics.drawable.Drawable bg, ColorStateList colors, int iconRes, ColorStateList iconColors) {
        view.setBackground(bg);
        view.setTextColor(colors);
        view.setPadding(ResUtil.dp2px(26), ResUtil.dp2px(11), ResUtil.dp2px(26), ResUtil.dp2px(11));
        android.graphics.drawable.Drawable icon = ContextCompat.getDrawable(getContext(), iconRes);
        if (icon != null) {
            icon = icon.mutate();
            DrawableCompat.setTintList(icon, iconColors);
            view.setCompoundDrawablesRelativeWithIntrinsicBounds(icon, null, null, null);
            view.setCompoundDrawablePadding(ResUtil.dp2px(8));
        }
    }

    private void schedule() {
        removeCallbacks(rotate);
        if (items.size() > 1) postDelayed(rotate, INTERVAL);
    }

    private void next() {
        if (items.isEmpty()) return;
        index = (index + 1) % items.size();
        show(true);
        schedule();
    }

    private void show(boolean animate) {
        Vod vod = items.get(index);
        // 影视源海报多为竖版小图，放大到横幅会糊；改用独立高清图源（1920×600，按片名固定 seed），
        // 加载失败/无网络时回退到按主题程序绘制的高清背景
        int seed = Math.abs(String.valueOf(vod.getName()).hashCode());
        String url = "https://picsum.photos/seed/aitv" + seed + "/1920/600";
        ThemeBackdropDrawable fallback = new ThemeBackdropDrawable(skin, seed);
        Glide.with(this).load(url)
                .placeholder(fallback)
                .error(fallback)
                .transition(DrawableTransitionOptions.withCrossFade(animate ? 450 : 0))
                .centerCrop()
                .into(binding.bannerImage);
        binding.title.setText(vod.getName());
        binding.info.setText(buildInfo(vod));
        binding.play.setOnClickListener(v -> {
            if (callback != null) callback.onBannerPlay(vod);
        });
        binding.title.post(this::applyTitleShader);
        buildDots();
    }

    private String buildInfo(Vod vod) {
        List<String> parts = new ArrayList<>();
        if (!TextUtils.isEmpty(vod.getRemarks())) parts.add(vod.getRemarks());
        if (!TextUtils.isEmpty(vod.getYear())) parts.add(vod.getYear());
        if (!TextUtils.isEmpty(vod.getArea())) parts.add(vod.getArea());
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) sb.append("    ·    ");
            sb.append(parts.get(i));
        }
        return sb.toString();
    }

    private void applyTitleShader() {
        if (skin == null || skin.id != TvSkin.AMETHYST) {
            binding.title.getPaint().setShader(null);
            binding.title.invalidate();
            return;
        }
        float width = Math.max(binding.title.getWidth(), binding.title.getPaint().measureText(String.valueOf(binding.title.getText())));
        binding.title.getPaint().setShader(new LinearGradient(0, 0, width, 0,
                new int[]{0xFFFFFFFF, 0xFFE9B8FF, 0xFFF0A86B}, new float[]{0.3f, 0.55f, 0.9f}, Shader.TileMode.CLAMP));
        binding.title.invalidate();
    }

    private void buildDots() {
        binding.dots.removeAllViews();
        for (int i = 0; i < items.size(); i++) {
            View dot = new View(getContext());
            dot.setBackground(skin.bannerDot(i == index));
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                    i == index ? ResUtil.dp2px(36) : ResUtil.dp2px(22), ResUtil.dp2px(3));
            params.gravity = Gravity.CENTER_VERTICAL;
            if (i > 0) params.setMarginStart(ResUtil.dp2px(8));
            dot.setLayoutParams(params);
            binding.dots.addView(dot);
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        clipPath.reset();
        if (clipChamfer) {
            float c = skin == null ? 0 : skin.chamferCut();
            clipPath.moveTo(c, 0);
            clipPath.lineTo(w, 0);
            clipPath.lineTo(w, h - c);
            clipPath.lineTo(w - c, h);
            clipPath.lineTo(0, h);
            clipPath.lineTo(0, c);
            clipPath.close();
        }
    }

    @Override
    protected void dispatchDraw(Canvas canvas) {
        if (clipChamfer) {
            int save = canvas.save();
            canvas.clipPath(clipPath);
            super.dispatchDraw(canvas);
            canvas.restoreToCount(save);
        } else {
            super.dispatchDraw(canvas);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        schedule();
    }

    @Override
    protected void onDetachedFromWindow() {
        removeCallbacks(rotate);
        super.onDetachedFromWindow();
    }
}
