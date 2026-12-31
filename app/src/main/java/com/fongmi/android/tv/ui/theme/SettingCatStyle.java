package com.fongmi.android.tv.ui.theme;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AdapterView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.appcompat.widget.LinearLayoutCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.utils.ResUtil;

/**
 * SettingCatStyle —— 将设置页行统一为「接口管理（猫源）」的卡片样式：
 * 强调色半透明底 + 强调色描边 + 10dp 圆角 + 左侧强调色圆点。
 */
public final class SettingCatStyle {

    private static final int KEY = R.id.cat_style_tag;
    private static final String DOT = "dot";

    /** 接口管理子页面：蓝色卡片 */
    public static final int ACCENT_BLUE = 0xFF2EBDFF;
    /** 增强功能子页面：紫色卡片 */
    public static final int ACCENT_PURPLE = 0xFFB57CFF;
    /** 全局美化子页面：绿色卡片 */
    public static final int ACCENT_GREEN = 0xFF5BE39A;

    private SettingCatStyle() {
    }

    public static void apply(View root) {
        apply(root, Skin.get().accent);
    }

    public static void apply(View root, int accent) {
        if (root == null) return;
        walk(root, accent);
    }

    private static void walk(View view, int accent) {
        if (view == null) return;
        if (isRow(view)) {
            styleRow(view, accent);
        }
        if (!(view instanceof ViewGroup)) return;
        if (view instanceof RecyclerView || view instanceof AdapterView) return;
        ViewGroup group = (ViewGroup) view;
        for (int i = 0; i < group.getChildCount(); i++) {
            walk(group.getChildAt(i), accent);
        }
    }

    private static boolean isRow(View view) {
        if (view instanceof TextView || view instanceof android.widget.ImageView) return false;
        if (Boolean.TRUE.equals(view.getTag(KEY))) return false;
        boolean horizontal = (view instanceof LinearLayoutCompat
                && ((LinearLayoutCompat) view).getOrientation() == LinearLayoutCompat.HORIZONTAL)
                || (view instanceof LinearLayout
                && ((LinearLayout) view).getOrientation() == LinearLayout.HORIZONTAL);
        if (!horizontal) return false;
        Drawable bg = view.getBackground();
        if (bg == null) return false;
        if (sameBackground(bg, "shape_item")
                || sameBackground(bg, "selector_item")
                || sameBackground(bg, "shape_item_normal")) return true;
        // 资源 ConstantState 可能不共享，按原背景类型兜底识别设置行
        return bg instanceof GradientDrawable || bg instanceof android.graphics.drawable.StateListDrawable;
    }

    private static boolean sameBackground(Drawable bg, String name) {
        try {
            View owner = bg.getCallback() instanceof View ? (View) bg.getCallback() : null;
            android.content.res.Resources res = owner != null ? owner.getResources()
                    : com.fongmi.android.tv.App.get().getResources();
            String pkg = owner != null ? owner.getContext().getPackageName()
                    : com.fongmi.android.tv.App.get().getPackageName();
            int id = res.getIdentifier(name, "drawable", pkg);
            if (id == 0) return false;
            Drawable orig = res.getDrawable(id);
            return bg.getConstantState() != null && orig.getConstantState() != null
                    && bg.getConstantState().equals(orig.getConstantState());
        } catch (Exception ignored) {
            return false;
        }
    }

    private static void styleRow(View row, int accent) {
        row.setTag(KEY, Boolean.TRUE);
        int radius = ResUtil.dp2px(10);
        int stroke = ResUtil.dp2px(1);
        GradientDrawable content = new GradientDrawable();
        content.setShape(GradientDrawable.RECTANGLE);
        content.setCornerRadius(radius);
        content.setColor(alpha(accent, 0x26));
        content.setStroke(stroke, alpha(accent, 0xCC));

        GradientDrawable mask = new GradientDrawable();
        mask.setShape(GradientDrawable.RECTANGLE);
        mask.setCornerRadius(radius);
        mask.setColor(0xFFFFFFFF);

        row.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33FFFFFF), content, mask));
        row.setPadding(ResUtil.dp2px(12), ResUtil.dp2px(10), ResUtil.dp2px(12), ResUtil.dp2px(10));
        if (row instanceof LinearLayoutCompat && ((LinearLayoutCompat) row).getOrientation() == LinearLayoutCompat.HORIZONTAL) {
            addDot((LinearLayoutCompat) row, accent);
        } else if (row instanceof LinearLayout && ((LinearLayout) row).getOrientation() == LinearLayout.HORIZONTAL) {
            addDot((LinearLayout) row, accent);
        }
    }

    private static void addDot(LinearLayoutCompat row, int accent) {
        for (int i = 0; i < row.getChildCount(); i++) {
            if (DOT.equals(row.getChildAt(i).getTag(KEY))) return;
        }
        View dot = makeDot(row.getContext(), accent);
        LinearLayoutCompat.LayoutParams lp = new LinearLayoutCompat.LayoutParams(
                ResUtil.dp2px(8), ResUtil.dp2px(8));
        lp.setMarginEnd(ResUtil.dp2px(10));
        lp.gravity = Gravity.CENTER_VERTICAL;
        dot.setLayoutParams(lp);
        row.addView(dot, 0);
    }

    private static void addDot(LinearLayout row, int accent) {
        for (int i = 0; i < row.getChildCount(); i++) {
            if (DOT.equals(row.getChildAt(i).getTag(KEY))) return;
        }
        View dot = makeDot(row.getContext(), accent);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ResUtil.dp2px(8), ResUtil.dp2px(8));
        lp.setMarginEnd(ResUtil.dp2px(10));
        lp.gravity = Gravity.CENTER_VERTICAL;
        dot.setLayoutParams(lp);
        row.addView(dot, 0);
    }

    private static View makeDot(android.content.Context context, int accent) {
        View dot = new View(context);
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(accent);
        dot.setBackground(d);
        dot.setTag(KEY, DOT);
        return dot;
    }

    private static int alpha(int color, int a) {
        return (color & 0x00FFFFFF) | (a << 24);
    }
}
