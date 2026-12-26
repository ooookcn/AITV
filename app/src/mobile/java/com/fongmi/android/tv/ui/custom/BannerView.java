package com.fongmi.android.tv.ui.custom;

import android.content.Context;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Outline;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextUtils;
import android.text.style.ForegroundColorSpan;
import android.text.style.StyleSpan;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewOutlineProvider;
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
import com.fongmi.android.tv.ui.theme.Skin;
import com.fongmi.android.tv.ui.theme.ThemeShape;
import com.fongmi.android.tv.utils.ResUtil;
import com.google.android.material.shape.ShapeAppearanceModel;

import java.util.ArrayList;
import java.util.List;

/**
 * 手机版首页 Banner：大图轮播 + 八套主题签名样式（标签/标题/评分/播放键/指示点/装饰层）。
 * 六秒自动轮播，触摸整卡即播放。
 */
public class BannerView extends FrameLayout {

    public interface Callback {
        void onBannerPlay(Vod item);
    }

    private static final long INTERVAL = 6000;

    private final ViewBannerBinding binding;
    private final List<Vod> items = new ArrayList<>();
    private final Runnable rotate = this::next;

    private Skin skin;
    private Callback callback;
    private int index;
    private int metaStrong;
    private int metaNormal;
    private int dotInactive;
    private int[] dotActive;
    private float dotRadius;
    private boolean dotDiamond;

    public BannerView(@NonNull Context context) {
        this(context, null);
    }

    public BannerView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        binding = ViewBannerBinding.inflate(LayoutInflater.from(context), this);
        TypedValue outValue = new TypedValue();
        context.getTheme().resolveAttribute(android.R.attr.selectableItemBackground, outValue, true);
        setForeground(ContextCompat.getDrawable(context, outValue.resourceId));
        setClickable(true);
        setFocusable(true);
    }

    public void setCallback(Callback callback) {
        this.callback = callback;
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
        schedule();
    }

    private int dp(float v) {
        return ResUtil.dp2px((int) v);
    }

    private void applySkin() {
        skin = Skin.get();
        binding.decor.setSkin(skin);
        float radius = dp(skin.bannerRadiusDp);
        if (skin.chamfer) {
            ThemeShape.chamfer(this, dp(13));
            binding.bannerImage.setShapeAppearanceModel(ShapeAppearanceModel.builder().setAllCornerSizes(0f).build());
        } else {
            ThemeShape.clearClip(this);
            setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });
            setClipToOutline(true);
            binding.bannerImage.setShapeAppearanceModel(ShapeAppearanceModel.builder().setAllCornerSizes(radius).build());
        }
        applyMask();
        applyImageFilter();
        applyCaptionPanel();
        applyTag();
        applyTitle();
        applyPlay();
        applyDotsStyle();
        // 赛博 SYSID
        if (skin.id == Skin.CYBER) {
            binding.sysid.setVisibility(VISIBLE);
            binding.sysid.setText("AITV//FEED-06 ● LIVE");
            binding.sysid.setTextColor(0xFF67E8FF);
            binding.sysid.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9);
            binding.sysid.setLetterSpacing(0.26f);
            binding.sysid.setShadowLayer(dp(6), 0, 0, 0xE622EAFF);
        } else {
            binding.sysid.setVisibility(GONE);
        }
    }

    private GradientDrawable rounded() {
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.RECTANGLE);
        return d;
    }

    private void applyMask() {
        int[] colors;
        switch (skin.id) {
            case Skin.GOLD:
                colors = new int[]{0x1F50340C, 0x661C1105, 0xF0160D03};
                break;
            case Skin.CYBER:
                colors = new int[]{0x0004020E, 0x73060316, 0xEB04020E};
                break;
            case Skin.AURORA:
                colors = new int[]{0x00080C1A, 0x1F080C1A, 0x8C080C1A};
                break;
            case Skin.JADE:
                colors = new int[]{0x1A04100C, 0x73061812, 0xE604100C};
                break;
            case Skin.AMETHYST:
                colors = new int[]{0x000E0620, 0x6B14082C, 0xEB0E0620};
                break;
            case Skin.CRIMSON:
                colors = new int[]{0x0018060D, 0x66220E16, 0xF518060D};
                break;
            case Skin.OCEAN:
                colors = new int[]{0x00050D1C, 0x660A1828, 0xA6050D1C};
                break;
            default:
                colors = new int[]{0x0005060B, 0x8005060B, 0xE605060B};
                break;
        }
        GradientDrawable mask = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, colors);
        if (!skin.chamfer) mask.setCornerRadius(dp(skin.bannerRadiusDp));
        binding.maskBottom.setBackground(mask);
    }

    private void applyImageFilter() {
        android.graphics.ColorMatrix cm;
        switch (skin.id) {
            case Skin.CYBER:
                cm = new android.graphics.ColorMatrix();
                cm.setSaturation(1.35f);
                postContrastBrightness(cm, 1.08f, 0.85f);
                break;
            case Skin.AURORA:
                cm = new android.graphics.ColorMatrix();
                cm.setSaturation(0.85f);
                postContrastBrightness(cm, 1f, 0.6f);
                break;
            case Skin.JADE:
                // 墨韵：去饱和 + 压暗 + 偏青绿
                cm = new android.graphics.ColorMatrix(new float[]{
                        0.55f, 0f, 0f, 0f, 0f,
                        0f, 0.72f, 0f, 0f, 0.08f,
                        0f, 0f, 0.58f, 0f, 0.04f,
                        0f, 0f, 0f, 1f, 0f});
                postContrastBrightness(cm, 1f, 0.72f);
                break;
            case Skin.AMETHYST:
                cm = new android.graphics.ColorMatrix();
                postContrastBrightness(cm, 1f, 0.7f);
                break;
            case Skin.CRIMSON:
                cm = new android.graphics.ColorMatrix();
                postContrastBrightness(cm, 1f, 0.85f);
                break;
            case Skin.OCEAN:
                cm = new android.graphics.ColorMatrix();
                postContrastBrightness(cm, 1f, 0.95f);
                break;
            default:
                binding.bannerImage.setColorFilter(null);
                return;
        }
        binding.bannerImage.setColorFilter(new android.graphics.ColorMatrixColorFilter(cm));
    }

    private void postContrastBrightness(android.graphics.ColorMatrix cm, float contrast, float brightness) {
        float scale = contrast * brightness;
        float offset = (1f - contrast) * 128f * brightness;
        android.graphics.ColorMatrix adj = new android.graphics.ColorMatrix(new float[]{
                scale, 0, 0, 0, offset,
                0, scale, 0, 0, offset,
                0, 0, scale, 0, offset,
                0, 0, 0, 1, 0});
        cm.postConcat(adj);
    }

    /** 极光 / 海蓝：毛玻璃信息面板 */
    private void applyCaptionPanel() {
        GradientDrawable panel = null;
        if (skin.id == Skin.AURORA) {
            panel = rounded();
            panel.setColor(0x6B12182A);
            panel.setStroke(dp(1), 0x29FFFFFF);
            panel.setCornerRadius(dp(16));
            binding.caption.setPadding(dp(11), dp(10), dp(11), dp(10));
        } else if (skin.id == Skin.OCEAN) {
            panel = rounded();
            panel.setColor(0x66081426);
            panel.setStroke(dp(1), 0x3338B6FF);
            panel.setCornerRadius(dp(16));
            binding.caption.setPadding(dp(11), dp(10), dp(11), dp(10));
        } else {
            binding.caption.setPadding(dp(12), dp(34), dp(12), dp(11));
        }
        binding.caption.setBackground(panel);
    }

    private void applyTag() {
        GradientDrawable tagBg = rounded();
        int tagColor;
        boolean seal = false;
        float padV = 4, padH = 10;
        switch (skin.id) {
            case Skin.GOLD:
                tagBg.setOrientation(GradientDrawable.Orientation.TL_BR);
                tagBg.setColors(new int[]{0xFFF7E3A1, 0xFFD4AF37, 0xFF9A6F1E});
                tagBg.setCornerRadius(dp(99));
                tagColor = 0xFF2A1C05;
                break;
            case Skin.CYBER:
                tagBg.setColor(0x73001E32);
                tagBg.setStroke(dp(1), 0xFF22EAFF);
                tagBg.setCornerRadius(dp(2));
                tagColor = 0xFFBFF7FF;
                break;
            case Skin.AURORA:
                tagBg.setColor(0x1FFFFFFF);
                tagBg.setStroke(dp(1), 0x73A0FFE6);
                tagBg.setCornerRadius(dp(99));
                tagColor = 0xFFBFFCE9;
                break;
            case Skin.JADE:
                tagColor = 0xFFA7ECCD;
                tagBg = null;
                seal = true;
                padV = 0;
                padH = 0;
                break;
            case Skin.AMETHYST:
                tagBg.setColor(0x597846C8);
                tagBg.setStroke(dp(1), 0x73E9D5FF);
                tagBg.setCornerRadius(dp(99));
                tagColor = 0xFFF1E6FF;
                break;
            case Skin.CRIMSON:
                tagBg.setColor(0x66330A14);
                tagBg.setStroke(dp(1), 0x99FF8AA0);
                tagBg.setCornerRadius(dp(99));
                tagColor = 0xFFFFD9DE;
                break;
            case Skin.OCEAN:
                tagBg.setColor(0x552078C8);
                tagBg.setStroke(dp(1), 0x807DD3FC);
                tagBg.setCornerRadius(dp(99));
                tagColor = 0xFFDFF1FF;
                break;
            default:
                tagBg.setColor(0x8010121A);
                tagBg.setStroke(dp(1), 0x80E8EAF2);
                tagBg.setCornerRadius(dp(99));
                tagColor = 0xFFEEF1FB;
                break;
        }
        binding.tag.setBackground(tagBg);
        binding.tag.setTextColor(tagColor);
        binding.tag.setLetterSpacing(seal ? 0.28f : 0.2f);
        binding.tag.setPadding(dp(padH), dp(padV), dp(padH), dp(padV));
        if (skin.chamfer) ThemeShape.chamfer(binding.tag, dp(6));
        else ThemeShape.clearClip(binding.tag);
        binding.seal.setVisibility(seal ? VISIBLE : GONE);
        if (seal) {
            GradientDrawable sealBg = new GradientDrawable(GradientDrawable.Orientation.TL_BR, new int[]{0xFFC0443A, 0xFF8F271F});
            sealBg.setCornerRadius(dp(4));
            sealBg.setStroke(dp(1), 0x59FFE6DC);
            binding.seal.setBackground(sealBg);
            binding.seal.setTypeface(Typeface.SERIF, Typeface.BOLD);
            binding.seal.setRotation(-3f);
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) binding.tag.getLayoutParams();
            lp.setMarginStart(dp(6));
            binding.tag.setLayoutParams(lp);
        } else {
            LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) binding.tag.getLayoutParams();
            lp.setMarginStart(0);
            binding.tag.setLayoutParams(lp);
        }
    }

    private void applyTitle() {
        binding.title.setTypeface(skin.serif ? Typeface.SERIF : Typeface.DEFAULT, Typeface.BOLD);
        binding.title.setLetterSpacing(skin.serif ? 0.06f : 0.03f);
        binding.title.getPaint().setShader(null);
        binding.title.setShadowLayer(0, 0, 0, 0);
        switch (skin.id) {
            case Skin.GOLD:
                binding.title.setTextColor(0xFFF7E3A1);
                binding.title.post(() -> titleShader(new int[]{0xFF8A5A1E, 0xFFF7E3A1, 0xFFFFFBE8, 0xFFD4AF37, 0xFF8A5A1E}));
                break;
            case Skin.CYBER:
                binding.title.setTextColor(0xFFEAFCFF);
                binding.title.setShadowLayer(dp(8), 0, 0, 0xB322EAFF);
                break;
            case Skin.AURORA:
                binding.title.setTextColor(0xFFF5FFFC);
                binding.title.setShadowLayer(dp(10), 0, 0, 0x4D78FFE6);
                break;
            case Skin.JADE:
                binding.title.setTextColor(0xFFEAFFF4);
                binding.titleBar.setVisibility(VISIBLE);
                GradientDrawable bar = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xFF8FF0C4, 0xFF2F9E6F});
                bar.setCornerRadius(dp(2));
                binding.titleBar.setBackground(bar);
                break;
            case Skin.AMETHYST:
                binding.title.setTextColor(0xFFE9D5FF);
                binding.title.post(() -> titleShader(new int[]{0xFFE9D5FF, 0xFFF0ABFC, 0xFFFCD34D, 0xFFC4B5FD, 0xFFE9D5FF}));
                break;
            case Skin.CRIMSON:
                binding.title.setTextColor(0xFFFFFFFF);
                binding.title.setShadowLayer(dp(10), 0, 0, 0x80FF4D6D);
                break;
            case Skin.OCEAN:
                binding.title.setTextColor(0xFFF2FAFF);
                binding.title.setShadowLayer(dp(10), 0, 0, 0x8038B6FF);
                break;
            default:
                binding.title.setTextColor(0xFFFFFFFF);
                break;
        }
        if (skin.id != Skin.JADE) binding.titleBar.setVisibility(GONE);
    }

    private void titleShader(int[] colors) {
        float tw = binding.title.getPaint().measureText(String.valueOf(binding.title.getText()));
        if (tw <= 0) return;
        binding.title.getPaint().setShader(new LinearGradient(0, 0, tw, 0, colors, null, Shader.TileMode.CLAMP));
        binding.title.invalidate();
    }

    private void applyPlay() {
        GradientDrawable bg = rounded();
        int textColor;
        boolean chamferPlay = false;
        float radiusDp = 99;
        switch (skin.id) {
            case Skin.GOLD:
                bg.setOrientation(GradientDrawable.Orientation.TL_BR);
                bg.setColors(new int[]{0xFFF7E3A1, 0xFFD4AF37});
                textColor = 0xFF2A1C05;
                break;
            case Skin.CYBER:
                bg.setOrientation(GradientDrawable.Orientation.TL_BR);
                bg.setColors(new int[]{0xFFA5F3FC, 0xFF22D3EE});
                textColor = 0xFF04222E;
                chamferPlay = true;
                break;
            case Skin.AURORA:
                bg.setColor(0x29A0FFE6);
                bg.setStroke(dp(1), 0x99A0FFE6);
                textColor = 0xFFDFFFF6;
                break;
            case Skin.JADE:
                bg.setColor(0x8C103226);
                bg.setStroke(dp(1), 0xFF4FD1A5);
                textColor = 0xFFBFF7DF;
                radiusDp = 5;
                break;
            case Skin.AMETHYST:
                bg.setOrientation(GradientDrawable.Orientation.TL_BR);
                bg.setColors(new int[]{0xFFA855F7, 0xFFEC4899});
                textColor = 0xFFFFFFFF;
                break;
            case Skin.CRIMSON:
                bg.setOrientation(GradientDrawable.Orientation.TL_BR);
                bg.setColors(new int[]{0xFFFF5A6E, 0xFFFF9A4D});
                textColor = 0xFFFFFFFF;
                break;
            case Skin.OCEAN:
                bg.setColor(0x2938B6FF);
                bg.setStroke(dp(1), 0x997DD3FC);
                textColor = 0xFFFFFFFF;
                break;
            default:
                bg.setColor(0xF0FFFFFF);
                textColor = 0xFF0E1018;
                break;
        }
        bg.setCornerRadius(dp(radiusDp));
        binding.play.setBackground(bg);
        binding.play.setTextColor(textColor);
        binding.play.setLetterSpacing(0.06f);
        binding.play.setPadding(dp(10), dp(5), dp(11), dp(5));
        if (chamferPlay) ThemeShape.chamfer(binding.play, dp(8));
        else ThemeShape.clearClip(binding.play);
        Drawable icon = ContextCompat.getDrawable(getContext(), R.drawable.ic_banner_play);
        if (icon != null) {
            icon = DrawableCompat.wrap(icon.mutate());
            DrawableCompat.setTint(icon, textColor);
            int s = dp(10);
            icon.setBounds(0, 0, s, s);
            binding.play.setCompoundDrawablesRelative(icon, null, null, null);
            binding.play.setCompoundDrawablePadding(dp(5));
        }
    }

    private void applyDotsStyle() {
        dotDiamond = false;
        dotRadius = dp(99);
        switch (skin.id) {
            case Skin.GOLD:
                dotInactive = 0x4DD4AF37;
                dotActive = new int[]{0xFFF7E3A1, 0xFFD4AF37};
                break;
            case Skin.CYBER:
                dotInactive = 0x6622EAFF;
                dotActive = new int[]{0xFFFF2BD6, 0xFFFF2BD6};
                dotRadius = 0;
                break;
            case Skin.AURORA:
                dotInactive = 0x59FFFFFF;
                dotActive = new int[]{0xFF34FFD9, 0xFF7C5CFF};
                break;
            case Skin.JADE:
                dotInactive = 0x598FF0C4;
                dotActive = new int[]{0xFF57E3AC, 0xFF57E3AC};
                dotRadius = dp(1);
                dotDiamond = true;
                break;
            case Skin.AMETHYST:
                dotInactive = 0x4DE9D5FF;
                dotActive = new int[]{0xFFA855F7, 0xFFEC4899};
                break;
            case Skin.CRIMSON:
                dotInactive = 0x59FFFFFF;
                dotActive = new int[]{0xFFFFB45E, 0xFFFF5A6E};
                break;
            case Skin.OCEAN:
                dotInactive = 0x59FFFFFF;
                dotActive = new int[]{0xFF38B6FF, 0xFF2DE2C0};
                break;
            default:
                dotInactive = 0x59FFFFFF;
                dotActive = new int[]{0xFFF4F6FF, 0xFFF4F6FF};
                break;
        }
        switch (skin.id) {
            case Skin.CYBER:
                metaStrong = 0xFF22EAFF;
                metaNormal = 0xFFBFEAFF;
                break;
            case Skin.AURORA:
                metaStrong = 0xFF7EF5CF;
                metaNormal = 0xFFCFEEE7;
                break;
            case Skin.JADE:
                metaStrong = 0xFF8FF0C4;
                metaNormal = 0xFFBFE8D4;
                break;
            case Skin.AMETHYST:
                metaStrong = 0xFFF0ABFC;
                metaNormal = 0xFFE4D8F7;
                break;
            case Skin.CRIMSON:
                metaStrong = 0xFFFF8FA3;
                metaNormal = 0xFFF0D2D8;
                break;
            case Skin.OCEAN:
                metaStrong = 0xFF5ED0FF;
                metaNormal = 0xFFCFE6F5;
                break;
            case Skin.GOLD:
                metaStrong = 0xFFF2CF7A;
                metaNormal = 0xFFE7D3A2;
                break;
            default:
                metaStrong = 0xFFF6D78A;
                metaNormal = 0xFFD7DCEE;
                break;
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
        // 影视源海报多为竖版小图，放大到横幅会糊；改用独立高清图源（按片名固定 seed），
        // 加载失败/无网络时回退到按皮肤程序绘制的渐变背景
        int seed = Math.abs(String.valueOf(vod.getName()).hashCode());
        String url = "https://picsum.photos/seed/aitv" + seed + "/960/480";
        GradientDrawable fallback = new GradientDrawable(GradientDrawable.Orientation.TL_BR, skin.gradient);
        if (!skin.chamfer) fallback.setCornerRadius(dp(skin.bannerRadiusDp));
        Glide.with(this).load(url)
                .placeholder(fallback)
                .error(fallback)
                .transition(DrawableTransitionOptions.withCrossFade(animate ? 450 : 0))
                .centerCrop()
                .into(binding.bannerImage);
        binding.title.setText(vod.getName());
        if (skin.id == Skin.GOLD) {
            binding.title.post(() -> titleShader(new int[]{0xFF8A5A1E, 0xFFF7E3A1, 0xFFFFFBE8, 0xFFD4AF37, 0xFF8A5A1E}));
        } else if (skin.id == Skin.AMETHYST) {
            binding.title.post(() -> titleShader(new int[]{0xFFE9D5FF, 0xFFF0ABFC, 0xFFFCD34D, 0xFFC4B5FD, 0xFFE9D5FF}));
        }
        binding.meta.setText(buildMeta(vod));
        setOnClickListener(v -> {
            if (callback != null) callback.onBannerPlay(vod);
        });
        buildDots();
    }

    private CharSequence buildMeta(Vod vod) {
        List<String> parts = new ArrayList<>();
        if (!TextUtils.isEmpty(vod.getRemarks())) parts.add(vod.getRemarks());
        if (!TextUtils.isEmpty(vod.getYear())) parts.add(vod.getYear());
        if (!TextUtils.isEmpty(vod.getArea())) parts.add(vod.getArea());
        SpannableStringBuilder sb = new SpannableStringBuilder();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                int start = sb.length();
                sb.append("  ·  ");
                sb.setSpan(new ForegroundColorSpan(metaNormal), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            }
            int start = sb.length();
            sb.append(parts.get(i));
            Object color = new ForegroundColorSpan(i == 0 ? metaStrong : metaNormal);
            sb.setSpan(color, start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            if (i == 0) sb.setSpan(new StyleSpan(Typeface.BOLD), start, sb.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        return sb;
    }

    private void buildDots() {
        binding.dots.removeAllViews();
        for (int i = 0; i < items.size(); i++) {
            View dot = new View(getContext());
            boolean active = i == index;
            GradientDrawable d = rounded();
            d.setCornerRadius(dotRadius);
            if (active && dotActive != null && dotActive.length >= 2 && dotActive[0] != dotActive[1]) {
                d.setOrientation(GradientDrawable.Orientation.LEFT_RIGHT);
                d.setColors(dotActive);
            } else {
                d.setColor(active ? (dotActive == null ? Color.WHITE : dotActive[0]) : dotInactive);
            }
            if (dotDiamond) dot.setRotation(45f);
            dot.setBackground(d);
            int w = active ? (skin.id == Skin.CYBER ? dp(11) : skin.id == Skin.JADE ? dp(10) : dp(14)) : dp(5);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(w, dp(5));
            params.gravity = Gravity.CENTER_VERTICAL;
            if (i > 0) params.setMarginStart(dp(5));
            dot.setLayoutParams(params);
            binding.dots.addView(dot);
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
