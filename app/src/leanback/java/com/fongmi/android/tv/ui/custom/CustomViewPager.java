package com.fongmi.android.tv.ui.custom;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.ViewConfiguration;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.viewpager.widget.ViewPager;

/**
 * 定制 ViewPager：
 * 1. setCurrentItem 动画默认关闭（保持原行为）
 * 2. 重写 onInterceptTouchEvent：只有明确判断为水平滑动时才拦截，
 *    垂直手势（上划/下划）交给子 View（SwipeRefreshLayout + VerticalGridView）处理，
 *    避免手机上划时事件被吞导致回弹感。
 */
public class CustomViewPager extends ViewPager {

    private float mInitialX;
    private float mInitialY;
    private boolean mIsDragging;
    private final int mTouchSlop;

    public CustomViewPager(@NonNull Context context) {
        super(context);
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    public CustomViewPager(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        mTouchSlop = ViewConfiguration.get(context).getScaledTouchSlop();
    }

    @Override
    public void setCurrentItem(int item) {
        super.setCurrentItem(item, false);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        switch (ev.getAction()) {
            case MotionEvent.ACTION_DOWN:
                mInitialX = ev.getX();
                mInitialY = ev.getY();
                mIsDragging = false;
                break;
            case MotionEvent.ACTION_MOVE:
                if (mIsDragging) return true;
                float dx = Math.abs(ev.getX() - mInitialX);
                float dy = Math.abs(ev.getY() - mInitialY);
                // 只有水平位移明显大于垂直位移，且超过 touchSlop，才拦截
                if (dx > mTouchSlop && dx > dy * 1.2f) {
                    mIsDragging = true;
                } else if (dy > dx) {
                    // 垂直手势 → 交给子 View（SwipeRefreshLayout / VerticalGridView）
                    return false;
                }
                break;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                mIsDragging = false;
                break;
        }
        return super.onInterceptTouchEvent(ev);
    }
}
