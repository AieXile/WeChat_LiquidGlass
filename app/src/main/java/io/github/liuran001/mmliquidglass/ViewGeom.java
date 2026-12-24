package io.github.liuran001.mmliquidglass;

import android.graphics.drawable.Drawable;
import android.view.View;

/* JADX INFO: loaded from: classes.dex */
final class ViewGeom {
    private static final int[] sAnchor = new int[2];

    private ViewGeom() {
    }

    static void replaceBackground(View view, Drawable drawable) {
        int paddingStart = view.getPaddingStart();
        int paddingTop = view.getPaddingTop();
        int paddingEnd = view.getPaddingEnd();
        int paddingBottom = view.getPaddingBottom();
        view.setBackground(drawable);
        if (paddingStart == view.getPaddingStart()
                && paddingTop == view.getPaddingTop()
                && paddingEnd == view.getPaddingEnd()
                && paddingBottom == view.getPaddingBottom()) {
            return;
        }
        view.setPaddingRelative(paddingStart, paddingTop, paddingEnd, paddingBottom);
    }

    static boolean unscaledScreenPos(View view, int[] iArr) {
        float left = 0.0f;
        float top = 0.0f;
        while (view.getParent() instanceof View) {
            View view2 = (View) view.getParent();
            left += (view.getLeft() + view.getTranslationX()) - view2.getScrollX();
            top += (view.getTop() + view.getTranslationY()) - view2.getScrollY();
            view = view2;
        }
        int[] iArr2 = sAnchor;
        view.getLocationOnScreen(iArr2);
        iArr[0] = Math.round(iArr2[0] + left);
        iArr[1] = Math.round(iArr2[1] + top);
        return true;
    }

    static boolean positionIn(View view, View view2, int[] iArr) {
        if (view == null || view2 == null) {
            return false;
        }
        float left = 0.0f;
        float top = 0.0f;
        while (view != null && view != view2) {
            left += view.getLeft();
            top += view.getTop();
            Object parent = view.getParent();
            view = parent instanceof View ? (View) parent : null;
        }
        if (view != view2) {
            return false;
        }
        iArr[0] = Math.round(left);
        iArr[1] = Math.round(top);
        return true;
    }

    static boolean drawingPositionIn(View view, View view2, float[] fArr) {
        float x = 0.0f;
        float y = 0.0f;
        while (view != view2) {
            if (!(view.getParent() instanceof View)) {
                return false;
            }
            View view3 = (View) view.getParent();
            x += view.getX();
            y += view.getY();
            if (view3 != view2) {
                x -= view3.getScrollX();
                y -= view3.getScrollY();
            }
            view = view3;
        }
        fArr[0] = x;
        fArr[1] = y;
        return true;
    }

    static float cumulativeScale(View view) {
        float fAbs = 1.0f;
        while (view != null) {
            fAbs *= Math.abs(view.getScaleX());
            Object parent = view.getParent();
            view = parent instanceof View ? (View) parent : null;
        }
        if (fAbs < 0.01f) {
            return 1.0f;
        }
        return fAbs;
    }
}
