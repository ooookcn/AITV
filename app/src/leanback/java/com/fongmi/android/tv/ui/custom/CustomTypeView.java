package com.fongmi.android.tv.ui.custom;

import android.content.Context;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.view.KeyEvent;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.fongmi.android.tv.App;
import com.google.android.material.textview.MaterialTextView;

/**
 * 分类 TAB (在标准 RecyclerView + LinearLayoutManager.HORIZONTAL 中使用)：
 * - 左右键 → LinearLayoutManager 自己管（一次按键切换 ✅）
 * - OK/Enter → listener.onConfirm()（跳转 VodActivity）
 * - 上键   → listener.onRefresh()（冷却刷新）
 * - 鼠标点击 → listener.onRefresh()（预览 + selected）
 * - 焦点变化 → TypeAdapter 的 OnFocusChangeListener 调 onRefresh()（预览 + selected）
 */
public class CustomTypeView extends MaterialTextView {

    private Listener listener;
    private boolean coolDown;

    public CustomTypeView(@NonNull Context context) {
        super(context);
    }

    public CustomTypeView(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    @Override
    public boolean dispatchKeyEvent(KeyEvent event) {
        if (event.getAction() != KeyEvent.ACTION_DOWN) return super.dispatchKeyEvent(event);
        int keyCode = event.getKeyCode();
        // OK/Enter → 跳转 VodActivity
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            if (listener != null) listener.onConfirm();
            return true;
        }
        // 上键 → 冷却刷新（和焦点变化触发的 onRefresh 做同样的事）
        if (keyCode == KeyEvent.KEYCODE_DPAD_UP && !coolDown) {
            App.post(() -> coolDown = false, 3000);
            if (listener != null) listener.onRefresh();
            coolDown = true;
            return true;
        }
        // 左右键、下键不消费，交给父 RecyclerView 的 LayoutManager 处理焦点切换
        return false;
    }

    @Override
    protected void onFocusChanged(boolean focused, int direction, Rect previouslyFocusedRect) {
        super.onFocusChanged(focused, direction, previouslyFocusedRect);
        App.post(() -> coolDown = false, 500);
        if (focused) coolDown = true;
    }

    @Override
    public boolean performClick() {
        // 触屏/鼠标点击分类 TAB → 跳转 VodActivity（和 OK/Enter 行为一致）
        if (listener != null) listener.onConfirm();
        return super.performClick();
    }

    public interface Listener {
        /** 上键 / 鼠标点击 / 焦点移动 → 预览 */
        void onRefresh();
        /** OK/确认键 → 跳转 VodActivity */
        void onConfirm();
    }
}
