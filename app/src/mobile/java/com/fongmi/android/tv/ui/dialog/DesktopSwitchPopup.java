package com.fongmi.android.tv.ui.dialog;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.PopupWindow;
import android.widget.TextView;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.databinding.PopupDesktopSwitchBinding;
import com.fongmi.android.tv.setting.WebHomeSkin;
import com.fongmi.android.tv.utils.DesktopSwitcher;
import com.fongmi.android.tv.utils.ResUtil;

public class DesktopSwitchPopup {

    private static final int WHITE = Color.WHITE;
    private static final float INACTIVE_ALPHA = 0.82f;

    private final Activity mActivity;
    private final View mAnchor;
    private final Runnable mOnApplied;
    private PopupDesktopSwitchBinding mBinding;
    private PopupWindow mPopup;
    private boolean mDismissed;

    public static void show(Activity activity, View anchor) {
        new DesktopSwitchPopup(activity, anchor, null).showInternal();
    }

    public static void show(Activity activity, View anchor, Runnable onApplied) {
        new DesktopSwitchPopup(activity, anchor, onApplied).showInternal();
    }

    private DesktopSwitchPopup(Activity activity, View anchor, Runnable onApplied) {
        mActivity = activity;
        mAnchor = anchor;
        mOnApplied = onApplied;
    }

    private void showInternal() {
        mBinding = PopupDesktopSwitchBinding.inflate(LayoutInflater.from(mActivity), null, false);
        mPopup = new PopupWindow(mBinding.root, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT, true);
        mPopup.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
        mPopup.setOutsideTouchable(true);
        mPopup.setAnimationStyle(0);
        mPopup.setOnDismissListener(() -> mDismissed = true);
        mBinding.root.setOnClickListener(v -> dismiss());
        mBinding.itemAitv.setOnClickListener(v -> select(WebHomeSkin.DEFAULT));
        mBinding.itemEclipse.setOnClickListener(v -> select(WebHomeSkin.ECLIPSE));
        mBinding.itemHtml.setOnClickListener(v -> select(WebHomeSkin.CUSTOM));
        render();
        mPopup.showAtLocation(mAnchor, Gravity.TOP | Gravity.START, 0, 0);
        mBinding.root.post(this::layout);
        mBinding.root.postDelayed(this::animateIn, 16);
    }

    private void select(int mode) {
        if (WebHomeSkin.getMode() == mode) {
            dismiss();
            return;
        }
        if (DesktopSwitcher.apply(mode)) {
            if (mOnApplied != null) mOnApplied.run();
            dismiss();
        }
    }

    private void render() {
        int mode = WebHomeSkin.getMode();
        renderItem(mBinding.itemAitv, mBinding.bubbleAitv, mBinding.iconAitv, mBinding.labelAitv, mode == WebHomeSkin.DEFAULT, R.drawable.shape_desktop_pop_bubble_aitv, R.drawable.shape_desktop_pop_bubble_aitv_selected);
        renderItem(mBinding.itemEclipse, mBinding.bubbleEclipse, mBinding.iconEclipse, mBinding.labelEclipse, mode == WebHomeSkin.ECLIPSE, R.drawable.shape_desktop_pop_bubble_eclipse, R.drawable.shape_desktop_pop_bubble_eclipse_selected);
        renderItem(mBinding.itemHtml, mBinding.bubbleHtml, mBinding.iconHtml, mBinding.labelHtml, mode == WebHomeSkin.CUSTOM, R.drawable.shape_desktop_pop_bubble_html, R.drawable.shape_desktop_pop_bubble_html_selected);
    }

    private void renderItem(View item, View bubble, ImageView icon, TextView label, boolean selected, int normalRes, int selectedRes) {
        bubble.setBackgroundResource(selected ? selectedRes : normalRes);
        icon.setColorFilter(WHITE);
        label.setTextColor(WHITE);
        item.setAlpha(selected ? 1f : INACTIVE_ALPHA);
    }

    private void layout() {
        if (mDismissed || mBinding == null) return;
        int[] anchorPos = new int[2];
        int[] rootPos = new int[2];
        mAnchor.getLocationOnScreen(anchorPos);
        mBinding.root.getLocationOnScreen(rootPos);
        float cx = anchorPos[0] - rootPos[0] + mAnchor.getWidth() / 2f;
        float cy = anchorPos[1] - rootPos[1] + mAnchor.getHeight() / 2f;
        place(mBinding.itemAitv, cx + ResUtil.dp2px(6), cy - ResUtil.dp2px(80));
        place(mBinding.itemEclipse, cx - ResUtil.dp2px(20), cy - ResUtil.dp2px(140));
        place(mBinding.itemHtml, cx - ResUtil.dp2px(92), cy - ResUtil.dp2px(168));
    }

    private void place(View item, float centerX, float centerY) {
        item.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int radius = ResUtil.dp2px(28);
        int left = (int) (centerX - radius);
        int top = (int) (centerY - radius);
        FrameLayout.LayoutParams params = (FrameLayout.LayoutParams) item.getLayoutParams();
        params.leftMargin = left;
        params.topMargin = top;
        item.setLayoutParams(params);
        item.setPivotX(radius);
        item.setPivotY(radius);
    }

    private void animateIn() {
        if (mDismissed || mBinding == null) return;
        float rise = ResUtil.dp2px(18);
        OvershootInterpolator interpolator = new OvershootInterpolator(1.5f);
        animateItem(mBinding.itemAitv, interpolator, rise, 0);
        animateItem(mBinding.itemEclipse, interpolator, rise, 60);
        animateItem(mBinding.itemHtml, interpolator, rise, 120);
    }

    private void animateItem(View item, OvershootInterpolator interpolator, float rise, long delay) {
        item.setScaleX(0.25f);
        item.setScaleY(0.25f);
        item.setAlpha(0f);
        item.setTranslationY(rise);
        item.animate().scaleX(1f).scaleY(1f).alpha(renderAlpha(item)).translationY(0f)
                .setInterpolator(interpolator)
                .setStartDelay(delay)
                .setDuration(240)
                .withLayer()
                .start();
    }

    private float renderAlpha(View item) {
        return item == mBinding.itemAitv && WebHomeSkin.getMode() == WebHomeSkin.DEFAULT ? 1f
                : item == mBinding.itemEclipse && WebHomeSkin.getMode() == WebHomeSkin.ECLIPSE ? 1f
                : item == mBinding.itemHtml && WebHomeSkin.getMode() == WebHomeSkin.CUSTOM ? 1f
                : INACTIVE_ALPHA;
    }

    private void dismiss() {
        if (mDismissed || mPopup == null) return;
        mDismissed = true;
        PopupWindow popup = mPopup;
        mBinding.root.animate().alpha(0f).setDuration(140).withEndAction(popup::dismiss).start();
    }
}
