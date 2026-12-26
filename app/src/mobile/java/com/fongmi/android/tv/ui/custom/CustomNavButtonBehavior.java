package com.fongmi.android.tv.ui.custom;

import android.content.Context;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.coordinatorlayout.widget.CoordinatorLayout;
import androidx.core.view.ViewCompat;

public class CustomNavButtonBehavior extends CoordinatorLayout.Behavior<View> {

    public CustomNavButtonBehavior() {
        super();
    }

    public CustomNavButtonBehavior(Context context, AttributeSet attrs) {
        super(context, attrs);
    }

    @Override
    public boolean onStartNestedScroll(@NonNull CoordinatorLayout coordinatorLayout, @NonNull View child, @NonNull View directTargetChild, @NonNull View target, int axes, int type) {
        return axes == ViewCompat.SCROLL_AXIS_VERTICAL || super.onStartNestedScroll(coordinatorLayout, child, directTargetChild, target, axes, type);
    }

    @Override
    public void onNestedScroll(@NonNull CoordinatorLayout coordinatorLayout, @NonNull View child, @NonNull View target, int dxConsumed, int dyConsumed, int dxUnconsumed, int dyUnconsumed, int type, @NonNull int[] consumed) {
        super.onNestedScroll(coordinatorLayout, child, target, dxConsumed, dyConsumed, dxUnconsumed, dyUnconsumed, type, consumed);
        if ("top".equals(child.getTag())) {
            if (dyConsumed > 0 && child.getVisibility() == View.INVISIBLE) {
                show(child);
            } else if (dyConsumed < 0 && child.getVisibility() == View.VISIBLE) {
                hide(child);
            }
        } else {
            if (dyConsumed > 0 && child.getVisibility() == View.VISIBLE) {
                hide(child);
            } else if (dyConsumed < 0 && child.getVisibility() == View.INVISIBLE) {
                show(child);
            }
        }
    }

    private void show(View child) {
        child.animate().cancel();
        child.setVisibility(View.VISIBLE);
        child.setAlpha(0f);
        child.setScaleX(0.8f);
        child.setScaleY(0.8f);
        child.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(150).start();
    }

    private void hide(View child) {
        child.animate().cancel();
        child.animate().alpha(0f).scaleX(0.8f).scaleY(0.8f).setDuration(150).withEndAction(() -> child.setVisibility(View.INVISIBLE)).start();
    }
}
