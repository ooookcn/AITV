package com.fongmi.android.tv.ui.theme;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.StateListDrawable;
import android.widget.TextView;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.setting.Setting;
import com.fongmi.android.tv.utils.ResUtil;

public class TvSkin {

    public static final int DEFAULT = 0;
    public static final int GOLD = 1;
    public static final int CYBER = 2;
    public static final int AURORA = 3;
    public static final int JADE = 4;
    public static final int AMETHYST = 5;
    public static final int COUNT = 6;

    private static final int BLACK_20 = 0x33000000;
    private static final int BLACK_30 = 0x4D000000;
    private static final int BLACK_40 = 0x66000000;
    private static final int BLACK_60 = 0x99000000;
    private static final int WHITE = 0xFFFFFFFF;

    private static final TvSkin[] ALL = new TvSkin[COUNT];

    public final int id;
    public final int nameRes;
    public final int accent;
    public final int accent2;
    public final int onAccent;
    public final int text;
    public final int muted;
    public final int[] gradient;
    public final int bgTop;
    public final int bgBottom;
    public final int glow;
    public final int panel;
    public final int panelStroke;
    public final int pillNormal;
    public final int pillNormalStroke;
    public final int pillFocusedStroke;
    public final int previewBg;
    public final int pillRadiusDp;
    public final int cardRadiusDp;
    public final int panelRadiusDp;
    public final int bannerRadiusDp;
    public final int scrimBottom;
    public final int scrimSide;
    public final int tagBg;
    public final boolean chamfer;
    public final boolean isDefault;

    private final ColorStateList pillColors;

    public static TvSkin get() {
        return of(Setting.getSkin());
    }

    public static TvSkin of(int id) {
        if (id < 0 || id >= COUNT) id = DEFAULT;
        if (ALL[id] == null) ALL[id] = new TvSkin(id);
        return ALL[id];
    }

    public static String name(int id) {
        if (id < 0 || id >= COUNT) id = DEFAULT;
        return ResUtil.getString(nameRes(id));
    }

    private static int nameRes(int id) {
        switch (id) {
            case GOLD:
                return R.string.skin_gold;
            case CYBER:
                return R.string.skin_cyber;
            case AURORA:
                return R.string.skin_aurora;
            case JADE:
                return R.string.skin_jade;
            case AMETHYST:
                return R.string.skin_amethyst;
            default:
                return R.string.skin_default;
        }
    }

    private TvSkin(int id) {
        this.id = id;
        this.isDefault = id == DEFAULT;
        switch (id) {
            case GOLD:
                nameRes = R.string.skin_gold;
                accent = 0xFFE6C36B;
                accent2 = 0xFF9C7A24;
                onAccent = 0xFF241A08;
                text = 0xFFF6ECD4;
                muted = 0xFFB4A381;
                gradient = new int[]{0xFFF7E8BD, 0xFFD4AF37, 0xFF9C7A24};
                bgTop = 0xFF0C0906;
                bgBottom = 0xFF070503;
                glow = 0xFFD4AF37;
                panel = 0xCC181308;
                panelStroke = 0x55DFB450;
                pillNormal = 0xB81C160D;
                pillNormalStroke = 0x47DFBE6E;
                pillFocusedStroke = 0xFFFFF1C8;
                previewBg = 0xFF151008;
                pillRadiusDp = 2;
                cardRadiusDp = 3;
                panelRadiusDp = 4;
                bannerRadiusDp = 4;
                scrimBottom = 0xEB0B0906;
                scrimSide = 0xD90B0906;
                tagBg = 0x8C0B0906;
                chamfer = false;
                break;
            case CYBER:
                nameRes = R.string.skin_cyber;
                accent = 0xFF27E6FF;
                accent2 = 0xFFFF3DB7;
                onAccent = 0xFF04060E;
                text = 0xFFEAF6FF;
                muted = 0xFF8293BB;
                gradient = new int[]{0xFF27E6FF, 0xFF3A7BFF, 0xFFFF3DB7};
                bgTop = 0xFF060812;
                bgBottom = 0xFF0A1430;
                glow = 0xFF2E8BFF;
                panel = 0xCC0A0E22;
                panelStroke = 0xCC27E6FF;
                pillNormal = 0xCC0C1026;
                pillNormalStroke = 0x5950A0FF;
                pillFocusedStroke = 0xFF9FF6FF;
                previewBg = 0xFF0A1026;
                pillRadiusDp = 2;
                cardRadiusDp = 2;
                panelRadiusDp = 4;
                bannerRadiusDp = 2;
                scrimBottom = 0xF205060F;
                scrimSide = 0xE605060F;
                tagBg = 0x8005060F;
                chamfer = true;
                break;
            case AURORA:
                nameRes = R.string.skin_aurora;
                accent = 0xFF7CC8FF;
                accent2 = 0xFFB98CFF;
                onAccent = 0xFF06203A;
                text = 0xFFF6F9FF;
                muted = 0xFFA9BADD;
                gradient = new int[]{0xFF7CF0D4, 0xFF5AA9FF, 0xFFB98CFF};
                bgTop = 0xFF080D1C;
                bgBottom = 0xFF0A1228;
                glow = 0xFF5AA9FF;
                panel = 0xCC131C38;
                panelStroke = 0x66FFFFFF;
                pillNormal = 0x2EFFFFFF;
                pillNormalStroke = 0x38FFFFFF;
                pillFocusedStroke = 0xFFFFFFFF;
                previewBg = 0xFF101B36;
                pillRadiusDp = 24;
                cardRadiusDp = 16;
                panelRadiusDp = 24;
                bannerRadiusDp = 24;
                scrimBottom = 0xD9080C1A;
                scrimSide = 0xB3080C1A;
                tagBg = 0x24FFFFFF;
                chamfer = false;
                break;
            case JADE:
                nameRes = R.string.skin_jade;
                accent = 0xFF3FD8A6;
                accent2 = 0xFFD98E4B;
                onAccent = 0xFF06231A;
                text = 0xFFE8F2EA;
                muted = 0xFF97AE9F;
                gradient = new int[]{0xFF7DF2C8, 0xFF16A879, 0xFFD98E4B};
                bgTop = 0xFF0B1410;
                bgBottom = 0xFF080F0B;
                glow = 0xFF2FB384;
                panel = 0xCC0E1813;
                panelStroke = 0x553FD8A6;
                pillNormal = 0xC80F1812;
                pillNormalStroke = 0x4D78BEA0;
                pillFocusedStroke = 0xFFB6F7DC;
                previewBg = 0xFF0F1B14;
                pillRadiusDp = 14;
                cardRadiusDp = 10;
                panelRadiusDp = 16;
                bannerRadiusDp = 12;
                scrimBottom = 0xF0080F0C;
                scrimSide = 0xD1080F0C;
                tagBg = 0x800A120E;
                chamfer = false;
                break;
            case AMETHYST:
                nameRes = R.string.skin_amethyst;
                accent = 0xFFB59BFF;
                accent2 = 0xFFF0A86B;
                onAccent = 0xFF1B0B33;
                text = 0xFFF3ECFF;
                muted = 0xFFB4A5D2;
                gradient = new int[]{0xFFE9B8FF, 0xFF9B6BFF, 0xFFF0A86B};
                bgTop = 0xFF110920;
                bgBottom = 0xFF180E2B;
                glow = 0xFF9B6BFF;
                panel = 0xCC170E2A;
                panelStroke = 0x55B59BFF;
                pillNormal = 0xB81C112E;
                pillNormalStroke = 0x59B48CFF;
                pillFocusedStroke = 0xFFF0D9FF;
                previewBg = 0xFF1A1132;
                pillRadiusDp = 14;
                cardRadiusDp = 13;
                panelRadiusDp = 16;
                bannerRadiusDp = 18;
                scrimBottom = 0xF00E0719;
                scrimSide = 0xCC140826;
                tagBg = 0x80180C2A;
                chamfer = false;
                break;
            default:
                nameRes = R.string.skin_default;
                accent = 0xFFFFEB3B;
                accent2 = 0xFFF9A825;
                onAccent = 0xFF1C1C00;
                text = WHITE;
                muted = 0xFFEDEDED;
                gradient = new int[]{0xFFFFF59D, 0xFFFDD835, 0xFFF9A825};
                bgTop = 0xFF101010;
                bgBottom = 0xFF050505;
                glow = 0;
                panel = 0xCC121212;
                panelStroke = 0x33FFFFFF;
                pillNormal = BLACK_20;
                pillNormalStroke = 0x33FFFFFF;
                pillFocusedStroke = WHITE;
                previewBg = 0xFF141414;
                pillRadiusDp = 28;
                cardRadiusDp = 4;
                panelRadiusDp = 8;
                bannerRadiusDp = 12;
                scrimBottom = 0xF0101010;
                scrimSide = 0xB8101010;
                tagBg = 0x80000000;
                chamfer = false;
                break;
        }
        int active = isDefault ? accent : onAccent;
        pillColors = new ColorStateList(new int[][]{new int[]{android.R.attr.state_focused}, new int[]{android.R.attr.state_selected}, new int[]{android.R.attr.state_checked}, new int[0]}, new int[]{active, active, active, text});
    }

    public String name() {
        return ResUtil.getString(nameRes);
    }

    private float px(int dp) {
        return ResUtil.dp2px(dp);
    }

    private static int alpha(int color, int alpha) {
        return (alpha << 24) | (color & 0x00FFFFFF);
    }

    private GradientDrawable rect(int color, int radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(color);
        drawable.setCornerRadius(px(radiusDp));
        return drawable;
    }

    private GradientDrawable gradient(int radiusDp) {
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.TL_BR, gradient);
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(px(radiusDp));
        return drawable;
    }

    // 背景铺满 View 边界，仅通过 getPadding 把文字向内推（等同 shape XML 的 <padding>）。
    // 不能用 InsetDrawable：它会把背景一起内缩，描边框永远不会随 padding 变大。
    private Drawable padded(Drawable drawable, int horizontalDp, int verticalDp) {
        int h = ResUtil.dp2px(horizontalDp);
        int v = ResUtil.dp2px(verticalDp);
        return new PaddedDrawable(drawable, h, v, h, v);
    }

    private Drawable pillPadded(Drawable drawable) {
        return padded(drawable, 8, 6);
    }

    private Drawable chipPadded(Drawable drawable) {
        return padded(drawable, 12, 8);
    }

    public Drawable pillBackground() {
        StateListDrawable selector = new StateListDrawable();
        selector.addState(new int[]{android.R.attr.state_focused}, pillFocused());
        selector.addState(new int[]{android.R.attr.state_selected}, pillSelected());
        selector.addState(new int[0], pillNormal());
        return selector;
    }

    public int chamferCut() {
        return ResUtil.dp2px(12);
    }

    private Drawable pillNormal() {
        Drawable drawable = chamfer
                ? new ChamferDrawable(pillNormal, pillNormalStroke, ResUtil.dp2px(1), chamferCut())
                : stroke(rect(pillNormal, pillRadiusDp), ResUtil.dp2px(1), pillNormalStroke);
        return pillPadded(drawable);
    }

    private Drawable pillSelected() {
        Drawable drawable;
        if (chamfer) {
            drawable = new ChamferDrawable(gradient, 0, 0, chamferCut());
        } else if (isDefault) {
            drawable = rect(BLACK_40, pillRadiusDp);
        } else {
            drawable = gradient(pillRadiusDp);
        }
        return pillPadded(drawable);
    }

    private Drawable pillFocused() {
        int focusedStroke = ResUtil.dp2px(2) + ResUtil.dp2px(1) / 2;
        Drawable drawable;
        if (chamfer) {
            drawable = new ChamferDrawable(gradient, pillFocusedStroke, focusedStroke, chamferCut());
        } else if (isDefault) {
            drawable = stroke(rect(BLACK_40, pillRadiusDp), focusedStroke, 0xFFE50914);
        } else {
            drawable = stroke(gradient(pillRadiusDp), focusedStroke, pillFocusedStroke);
        }
        return pillPadded(drawable);
    }

    private GradientDrawable stroke(GradientDrawable drawable, int widthPx, int color) {
        drawable.setStroke(widthPx, color);
        return drawable;
    }

    // ==================== Banner ====================

    public Drawable bannerMaskBottom() {
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0x00000000, 0x00000000, scrimBottom});
        drawable.setShape(GradientDrawable.RECTANGLE);
        // 非切角主题遮罩必须与 banner 同圆角，否则底部不透明渐变会盖住海报的圆角
        if (!chamfer) drawable.setCornerRadius(px(bannerRadiusDp));
        return drawable;
    }

    public Drawable bannerMaskSide() {
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{scrimSide, 0x00000000, 0x00000000});
        drawable.setShape(GradientDrawable.RECTANGLE);
        if (!chamfer) drawable.setCornerRadius(px(bannerRadiusDp));
        return drawable;
    }

    public Drawable bannerTag() {
        if (chamfer) return new ChamferDrawable(tagBg, accent2, ResUtil.dp2px(1), chamferCut());
        return stroke(rect(tagBg, pillRadiusDp), ResUtil.dp2px(1), accent);
    }

    public Drawable bannerPlay() {
        if (chamfer) return new ChamferDrawable(gradient, 0, 0, chamferCut());
        return gradient(pillRadiusDp);
    }

    public Drawable bannerGhost() {
        if (chamfer) return new ChamferDrawable(0x1AFFFFFF, 0x40FFFFFF, ResUtil.dp2px(1), chamferCut());
        return stroke(rect(0x1AFFFFFF, pillRadiusDp), ResUtil.dp2px(1), 0x40FFFFFF);
    }

    public Drawable bannerDot(boolean active) {
        GradientDrawable drawable = active && !isDefault
                ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{gradient[0], gradient[gradient.length - 1]})
                : rect(active ? accent : 0x4DFFFFFF, 3);
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(id == AMETHYST ? px(2) : px(3));
        return drawable;
    }

    public Drawable chipBackground() {
        StateListDrawable selector = new StateListDrawable();
        selector.addState(new int[]{android.R.attr.state_focused}, chipFocused());
        selector.addState(new int[]{android.R.attr.state_selected}, chipSelected());
        selector.addState(new int[0], chipNormal());
        return selector;
    }

    private Drawable chipNormal() {
        GradientDrawable drawable = isDefault ? rect(BLACK_30, cardRadiusDp) : rect(0x59000000, cardRadiusDp);
        if (!isDefault && pillNormalStroke != 0) drawable.setStroke(ResUtil.dp2px(1), pillNormalStroke);
        return chipPadded(drawable);
    }

    private Drawable chipSelected() {
        GradientDrawable drawable = isDefault ? rect(BLACK_60, cardRadiusDp) : gradient(cardRadiusDp);
        return chipPadded(drawable);
    }

    private Drawable chipFocused() {
        GradientDrawable drawable = isDefault ? rect(BLACK_60, cardRadiusDp) : gradient(cardRadiusDp);
        drawable.setStroke(ResUtil.dp2px(1) + ResUtil.dp2px(1) / 2, isDefault ? WHITE : pillFocusedStroke);
        return chipPadded(drawable);
    }

    public Drawable cardChipBackground() {
        StateListDrawable selector = new StateListDrawable();
        selector.addState(new int[]{android.R.attr.state_focused}, cardChipFocused());
        selector.addState(new int[]{android.R.attr.state_selected}, cardChipSelected());
        selector.addState(new int[0], chipNormal());
        return selector;
    }

    private Drawable cardChipSelected() {
        GradientDrawable drawable = isDefault ? rect(BLACK_60, cardRadiusDp) : rect(alpha(accent, 0x26), cardRadiusDp);
        if (!isDefault) drawable.setStroke(ResUtil.dp2px(1), accent);
        return chipPadded(drawable);
    }

    private Drawable cardChipFocused() {
        GradientDrawable drawable = isDefault ? rect(BLACK_60, cardRadiusDp) : rect(alpha(accent, 0x38), cardRadiusDp);
        drawable.setStroke(ResUtil.dp2px(1) + ResUtil.dp2px(1) / 2, isDefault ? WHITE : pillFocusedStroke);
        return chipPadded(drawable);
    }

    public Drawable rowBackground() {
        StateListDrawable selector = new StateListDrawable();
        selector.addState(new int[]{android.R.attr.state_focused}, rowFocused());
        selector.addState(new int[]{android.R.attr.state_selected}, rowSelected());
        selector.addState(new int[0], rowNormal());
        return selector;
    }

    private Drawable rowNormal() {
        GradientDrawable drawable = rect(panel, cardRadiusDp);
        return chipPadded(drawable);
    }

    private Drawable rowSelected() {
        GradientDrawable drawable = rect(panel, cardRadiusDp);
        return chipPadded(drawable);
    }

    private Drawable rowFocused() {
        // 渐变背景：panel → 混入 accent 色（微微泛主题色光晕）
        int blended = blendColor(panel, accent, 0.18f);
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{panel, blended});
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(px(cardRadiusDp));
        // 柔和描边：默认主题用 90% 白，非默认用 accent 色
        int strokeColor = isDefault ? 0xE6FFFFFF : accent;
        drawable.setStroke(ResUtil.dp2px(2), strokeColor);
        return chipPadded(drawable);
    }

    // 将 mix 按 ratio 比例混入 base（保留 base 的 alpha）
    private int blendColor(int base, int mix, float ratio) {
        int a = (base >> 24) & 0xFF;
        int r = (int) (((base >> 16) & 0xFF) * (1 - ratio) + ((mix >> 16) & 0xFF) * ratio);
        int g = (int) (((base >> 8) & 0xFF) * (1 - ratio) + ((mix >> 8) & 0xFF) * ratio);
        int b = (int) ((base & 0xFF) * (1 - ratio) + (mix & 0xFF) * ratio);
        return (a << 24) | (r << 16) | (g << 8) | b;
    }

    public Drawable panelBackground() {
        GradientDrawable drawable = rect(panel, panelRadiusDp);
        drawable.setStroke(ResUtil.dp2px(1), panelStroke);
        return drawable;
    }

    public Drawable windowScrim() {
        if (isDefault) return null;
        GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{bgTop, alpha(bgTop, 0xCC), bgBottom});
        base.setShape(GradientDrawable.RECTANGLE);
        GradientDrawable topGlow = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{alpha(glow, 0x3D), alpha(glow, 0x12), 0x00000000});
        topGlow.setShape(GradientDrawable.RECTANGLE);
        return new LayerDrawable(new Drawable[]{base, topGlow});
    }

    public Drawable headerBar() {
        if (isDefault) return null;
        GradientDrawable drawable = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, new int[]{accent, accent2});
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(px(2));
        drawable.setBounds(0, 0, ResUtil.dp2px(4), ResUtil.dp2px(22));
        return drawable;
    }

    public Drawable previewBackground(boolean selected) {
        GradientDrawable drawable = rect(previewBg, 12);
        drawable.setStroke(ResUtil.dp2px(selected ? 2 : 1), selected ? accent : 0x26FFFFFF);
        return drawable;
    }

    public Drawable previewStrip() {
        GradientDrawable drawable = isDefault ? new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, new int[]{0xFFFFF59D, 0xFFFDD835, 0xFFF9A825}) : new GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, gradient);
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setCornerRadius(px(3));
        return drawable;
    }

    public Drawable previewBlock(boolean active) {
        return rect(active ? accent : 0x29FFFFFF, 3);
    }

    public void stylePill(TextView view) {
        view.setBackground(pillBackground());
        view.setTextColor(pillColors);
    }

    public void styleChip(TextView view) {
        view.setBackground(chipBackground());
        view.setTextColor(pillColors);
    }

    public void styleHeader(TextView view) {
        Drawable bar = headerBar();
        view.setTextColor(isDefault ? WHITE : text);
        view.setCompoundDrawables(bar, null, null, null);
        view.setCompoundDrawablePadding(isDefault ? 0 : ResUtil.dp2px(10));
    }
}
