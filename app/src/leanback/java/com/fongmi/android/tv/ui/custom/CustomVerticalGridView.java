package com.fongmi.android.tv.ui.custom;

import android.content.Context;
import android.util.AttributeSet;
import android.util.Log;
import android.view.InputDevice;
import android.view.KeyEvent;
import android.view.MotionEvent;
import android.view.VelocityTracker;
import android.view.View;
import android.view.ViewConfiguration;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.FragmentActivity;
import androidx.leanback.widget.OnChildViewHolderSelectedListener;
import androidx.leanback.widget.VerticalGridView;
import androidx.recyclerview.widget.RecyclerView;

import com.fongmi.android.tv.R;
import com.fongmi.android.tv.utils.KeyUtil;

import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * TV 版 VerticalGridView 子类。
 *
 * 1. setMoveTop / header 显隐逻辑（原有，遥控器方向键使用）
 * 2. 手势拖动 / 鼠标滚轮：不使用 leanback 的自由滚动物理（它在边界会越界空白再被拉回，
 *    并且布局时会把位移还原，表现为卡住/回弹），而是把拖动距离换算成"行"，
 *    移动 leanback 的选中项来完成滚动。选中项移动由 leanback 自身钳制在 [0, itemCount-1]，
 *    到顶/到底即不动，绝不会回弹或空白。
 *
 * 遥控器（DPAD）行为保持不变。
 */
public class CustomVerticalGridView extends VerticalGridView {

    private static final String TAG = "AITV-Scroll";
    private static final boolean DEBUG = false;

    private final int touchSlop;
    private final int minFlingVelocity;
    private final int maxFlingVelocity;
    private final int dragStep;

    private VelocityTracker velocityTracker;
    private float downX;
    private float downY;
    private float lastY;
    private float dragAccum;
    private boolean dragging;

    private List<View> views;
    private boolean pressDown;
    private boolean pressUp;
    private boolean moveTop;

    public CustomVerticalGridView(@NonNull Context context) {
        this(context, null);
    }

    public CustomVerticalGridView(@NonNull Context context, @Nullable AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public CustomVerticalGridView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyle) {
        super(context, attrs, defStyle);
        setMoveTop(true);
        setOverScrollMode(OVER_SCROLL_NEVER);
        setScrollBarStyle(SCROLLBARS_OUTSIDE_OVERLAY);
        ViewConfiguration configuration = ViewConfiguration.get(context);
        touchSlop = configuration.getScaledTouchSlop();
        minFlingVelocity = configuration.getScaledMinimumFlingVelocity();
        maxFlingVelocity = configuration.getScaledMaximumFlingVelocity();
        // 拖动多少距离滚一行：取 64dp，且不超过整行高度的一半
        dragStep = Math.round(64 * context.getResources().getDisplayMetrics().density);
    }

    @Override
    protected void initAttributes(@NonNull Context context, @Nullable AttributeSet attrs) {
        super.initAttributes(context, attrs);
        setOnChildViewHolderSelectedListener(new OnChildViewHolderSelectedListener() {
            @Override
            public void onChildViewHolderSelected(@NonNull RecyclerView parent, @Nullable ViewHolder child, int position, int subposition) {
                if (pressDown && position == 1) hideHeader();
                if (pressUp && position == 0) showHeader();
            }
        });
    }

    public void setHeader(FragmentActivity activity, int... layoutIds) {
        if (activity != null) views = Arrays.stream(layoutIds).mapToObj(id -> (View) activity.findViewById(id)).filter(Objects::nonNull).toList();
    }

    public void setMoveTop(boolean moveTop) {
        this.moveTop = moveTop;
    }

    public void hideHeader() {
        if (views != null) for (View view : views) view.setVisibility(View.GONE);
    }

    public void showHeader() {
        if (views != null) for (View view : views) view.setVisibility(View.VISIBLE);
    }

    public boolean isHeaderVisible() {
        if (views == null) return false;
        for (View view : views) if (view.getId() == R.id.recycler && view.getVisibility() == View.VISIBLE) return true;
        return false;
    }

    @Override
    public boolean dispatchKeyEvent(@NonNull KeyEvent event) {
        if (!KeyUtil.isActionDown(event)) return super.dispatchKeyEvent(event);
        if (KeyUtil.isBackKey(event)) return moveTop && moveToTop();
        pressUp = KeyUtil.isUpKey(event);
        pressDown = KeyUtil.isDownKey(event);
        return super.dispatchKeyEvent(event);
    }

    public boolean moveToTop() {
        if (views == null || getSelectedPosition() == 0 || getAdapter() == null || getAdapter().getItemCount() == 0) return false;
        for (View view : views) if (view.getId() == R.id.recycler) view.requestFocus();
        scrollToPosition(0);
        showHeader();
        return true;
    }

    // ==================== 手势 / 滚轮 → 按行滚动 ====================

    /**
     * 子 view（海报卡片等）会请求父容器不要拦截触摸，导致手指按在海报上拖动时列表完全不滚动（卡住）。
     * 这里忽略该请求，保证垂直手势始终由本类接管。
     */
    @Override
    public void requestDisallowInterceptTouchEvent(boolean disallowIntercept) {
        super.requestDisallowInterceptTouchEvent(false);
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                lastY = downY;
                dragging = false;
                dragAccum = 0;
                trackVelocity(e);
                return false;
            case MotionEvent.ACTION_MOVE: {
                float dy = Math.abs(e.getY() - downY);
                float dx = Math.abs(e.getX() - downX);
                if (!dragging && dy > touchSlop && dy > dx) {
                    dragging = true;
                    lastY = e.getY();
                    dragAccum = 0;
                    if (DEBUG) Log.d(TAG, "intercept drag start dy=" + dy + " childCount=" + getChildCount() + " rowH=" + rowHeight() + " cols=" + columns() + " sel=" + getSelectedPosition() + " count=" + (getAdapter() == null ? -1 : getAdapter().getItemCount()));
                    return true;
                }
                return false;
            }
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                releaseVelocity();
                break;
        }
        return super.onInterceptTouchEvent(e);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = e.getX();
                downY = e.getY();
                lastY = downY;
                dragging = true;
                dragAccum = 0;
                trackVelocity(e);
                return true;
            case MotionEvent.ACTION_MOVE: {
                trackVelocity(e);
                float dy = lastY - e.getY();
                lastY = e.getY();
                handleDrag(dy);
                return true;
            }
            case MotionEvent.ACTION_UP: {
                trackVelocity(e);
                int velocityY = 0;
                if (velocityTracker != null) {
                    velocityTracker.computeCurrentVelocity(1000, maxFlingVelocity);
                    velocityY = Math.round(velocityTracker.getYVelocity());
                }
                releaseVelocity();
                dragging = false;
                dragAccum = 0;
                if (Math.abs(velocityY) >= minFlingVelocity) {
                    // 轻扫：按速度补几行，给出一点惯性，最多 3 行
                    int rows = Math.min(3, Math.abs(velocityY) / 1500);
                    if (rows > 0) stepRows(velocityY > 0 ? rows : -rows);
                }
                return true;
            }
            case MotionEvent.ACTION_CANCEL:
                releaseVelocity();
                dragging = false;
                dragAccum = 0;
                return true;
        }
        return super.onTouchEvent(e);
    }

    /**
     * 鼠标滚轮：一格滚动一行。
     */
    @Override
    public boolean dispatchGenericMotionEvent(MotionEvent e) {
        if (e.getActionMasked() == MotionEvent.ACTION_SCROLL && (e.getSource() & InputDevice.SOURCE_CLASS_POINTER) != 0) {
            float vscroll = e.getAxisValue(MotionEvent.AXIS_VSCROLL);
            if (vscroll != 0) {
                if (DEBUG) Log.d(TAG, "wheel vscroll=" + vscroll);
                stepRows(vscroll < 0 ? 1 : -1);
                return true;
            }
        }
        return super.dispatchGenericMotionEvent(e);
    }

    private void handleDrag(float dy) {
        float threshold = stepThreshold();
        if (threshold <= 0) return;
        dragAccum += dy;
        while (dragAccum >= threshold) {
            if (!stepRows(1)) {
                dragAccum = 0;
                return;
            }
            dragAccum -= threshold;
        }
        while (dragAccum <= -threshold) {
            if (!stepRows(-1)) {
                dragAccum = 0;
                return;
            }
            dragAccum += threshold;
        }
    }

    /**
     * 滚一行所需的拖动距离：64dp，最多不超过半行高，保证矮行也灵敏。
     */
    private int stepThreshold() {
        int row = rowHeight();
        if (row <= 0) return dragStep;
        return Math.min(dragStep, Math.max(1, row / 2));
    }

    /**
     * 上下移动若干行。行内列数由可见子 view 的宽度推算。
     *
     * @return 是否真的发生了移动（到边界时返回 false）
     */
    private boolean stepRows(int rows) {
        if (getAdapter() == null) return false;
        int count = getAdapter().getItemCount();
        if (count == 0) return false;
        int step = Math.max(1, columns()) * rows;
        int current = getSelectedPosition();
        int target = Math.max(0, Math.min(count - 1, current + step));
        if (target == current) return false;
        if (DEBUG) Log.d(TAG, "stepRows " + current + " -> " + target + " (cols=" + columns() + ")");
        setSelectedPosition(target);
        return true;
    }

    /**
     * 每行可见列数：用可见子 view 的宽度和水平间距推算，失败时退化为 1。
     */
    private int columns() {
        int childCount = getChildCount();
        if (childCount == 0) return 1;
        int childWidth = 0;
        for (int i = 0; i < childCount; i++) {
            View child = getChildAt(i);
            if (child.getWidth() > 0) {
                childWidth = child.getWidth() + getHorizontalSpacing();
                break;
            }
        }
        if (childWidth <= 0) return 1;
        int available = getWidth() - getPaddingLeft() - getPaddingRight();
        return Math.max(1, available / childWidth);
    }

    /**
     * 单行高度（含行间距），用于把拖动距离换算成行数。
     */
    private int rowHeight() {
        int childCount = getChildCount();
        if (childCount == 0) return 0;
        int h = 0;
        for (int i = 0; i < childCount; i++) {
            View child = getChildAt(i);
            if (child.getHeight() > 0) {
                h = child.getHeight() + getVerticalSpacing();
                break;
            }
        }
        return h;
    }

    private void trackVelocity(MotionEvent e) {
        if (velocityTracker == null) velocityTracker = VelocityTracker.obtain();
        velocityTracker.addMovement(e);
    }

    private void releaseVelocity() {
        if (velocityTracker != null) {
            velocityTracker.recycle();
            velocityTracker = null;
        }
    }
}
