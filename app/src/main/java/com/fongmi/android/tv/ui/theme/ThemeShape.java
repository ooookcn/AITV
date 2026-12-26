package com.fongmi.android.tv.ui.theme;

import android.graphics.Outline;
import android.graphics.Path;
import android.os.Build;
import android.view.View;
import android.view.ViewOutlineProvider;

public class ThemeShape {

    private static final int R_ID_CHAMFER = 0x5F010801;

    /** 将 View 裁剪为切角多边形（赛博霓虹签名） */
    public static void chamfer(View view, float sizePx) {
        view.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View v, Outline outline) {
                int w = v.getWidth();
                int h = v.getHeight();
                float c = Math.min(sizePx, Math.min(w, h) / 2f);
                if (c <= 0f) {
                    outline.setRect(0, 0, w, h);
                    return;
                }
                Path path = new Path();
                path.moveTo(c, 0);
                path.lineTo(w, 0);
                path.lineTo(w, h - c);
                path.lineTo(w - c, h);
                path.lineTo(0, h);
                path.lineTo(0, c);
                path.close();
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    outline.setPath(path);
                } else {
                    outline.setConvexPath(path);
                }
            }
        });
        view.setClipToOutline(true);
        if (view.getTag(R_ID_CHAMFER) == null) {
            view.setTag(R_ID_CHAMFER, Boolean.TRUE);
            view.addOnLayoutChangeListener((v, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom) -> {
                if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) v.invalidateOutline();
            });
        }
        view.invalidateOutline();
    }

    public static void clearClip(View view) {
        view.setClipToOutline(false);
        view.setOutlineProvider(ViewOutlineProvider.BACKGROUND);
    }
}
