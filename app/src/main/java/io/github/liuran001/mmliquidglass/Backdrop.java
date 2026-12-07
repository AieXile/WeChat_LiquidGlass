package io.github.liuran001.mmliquidglass;

import android.annotation.TargetApi;
import android.graphics.Canvas;
import android.graphics.RecordingCanvas;
import android.graphics.Rect;
import android.view.View;
import android.view.ViewGroup;
import java.lang.reflect.Method;

/* JADX INFO: loaded from: classes.dex */
final class Backdrop {
    private static Method sDrawChild;
    private static boolean sDrawChildResolved;
    private static final int[] sPos = new int[2];
    private static final Rect sVisible = new Rect();
    private static final Object[] sArgs = new Object[3];

    private Backdrop() {
    }

    @TargetApi(29)
    static void draw(RecordingCanvas recordingCanvas, ViewGroup viewGroup, boolean z, int i, int i2, int i3, int i4) {
        boolean zDrawRedrawn;
        boolean z2;
        recordingCanvas.drawColor(z ? -15658735 : -526345);
        Method methodDrawChild = drawChild();
        if (methodDrawChild != null) {
            try {
                zDrawRedrawn = drawRecorded(recordingCanvas, viewGroup, methodDrawChild, i, i2, i3, i4);
                z2 = true;
            } catch (Throwable th) {
                sDrawChild = null;
                LiquidGlassModule.logErr("recorded page capture failed, redrawing pages", th);
                zDrawRedrawn = false;
                z2 = false;
            }
        } else {
            zDrawRedrawn = false;
            z2 = false;
        }
        if (!z2) {
            zDrawRedrawn = drawRedrawn(recordingCanvas, viewGroup, i, i2, i3, i4);
        }
        if (zDrawRedrawn) {
            return;
        }
        drawPager(recordingCanvas, viewGroup, i, i2);
    }

    private static boolean drawRecorded(Canvas canvas, ViewGroup viewGroup, Method method, int i, int i2, int i3, int i4) throws ReflectiveOperationException {
        boolean z;
        int[] iArr = sPos;
        ViewGeom.unscaledScreenPos(viewGroup, iArr);
        float scrollX = (iArr[0] - viewGroup.getScrollX()) - i;
        float scrollY = (iArr[1] - viewGroup.getScrollY()) - i2;
        float f = -scrollX;
        float f2 = -scrollY;
        float f3 = i3 + f;
        float f4 = i4 + f2;
        Object[] objArr = sArgs;
        objArr[0] = canvas;
        objArr[2] = Long.valueOf(viewGroup.getDrawingTime());
        int iSave = canvas.save();
        try {
            canvas.translate(scrollX, scrollY);
            canvas.clipRect(f, f2, f3, f4);
            int i5 = 0;
            boolean z2 = false;
            while (i5 < viewGroup.getChildCount()) {
                View childAt = viewGroup.getChildAt(i5);
                if (childAt.getVisibility() != View.VISIBLE) {
                    z = z2;
                } else {
                    float left = childAt.getLeft() + childAt.getTranslationX();
                    float top = childAt.getTop() + childAt.getTranslationY();
                    if (left < f3 && top < f4 && childAt.getWidth() + left > f && childAt.getHeight() + top > f2) {
                        if (childAt.getAnimation() != null) {
                            int iSave2 = canvas.save();
                            canvas.translate(left, top);
                            childAt.draw(canvas);
                            canvas.restoreToCount(iSave2);
                        } else {
                            objArr[1] = childAt;
                            method.invoke(viewGroup, objArr);
                        }
                    }
                    z = true;
                }
                i5++;
                z2 = z;
            }
            return z2;
        } finally {
            canvas.restoreToCount(iSave);
            objArr[0] = null;
            objArr[1] = null;
            objArr[2] = null;
        }
    }

    private static boolean drawRedrawn(Canvas canvas, ViewGroup viewGroup, int i, int i2, int i3, int i4) {
        boolean z = false;
        for (int i5 = 0; i5 < viewGroup.getChildCount(); i5++) {
            View childAt = viewGroup.getChildAt(i5);
            if (childAt.getVisibility() == View.VISIBLE) {
                Rect rect = sVisible;
                if (childAt.getGlobalVisibleRect(rect) && !rect.isEmpty()) {
                    int[] iArr = sPos;
                    childAt.getLocationOnScreen(iArr);
                    float f = iArr[0] - i;
                    float f2 = iArr[1] - i2;
                    int iSave = canvas.save();
                    canvas.translate(f, f2);
                    float f3 = -f;
                    float f4 = -f2;
                    canvas.clipRect(f3, f4, i3 + f3, i4 + f4);
                    childAt.draw(canvas);
                    canvas.restoreToCount(iSave);
                    z = true;
                }
            }
        }
        return z;
    }

    private static void drawPager(Canvas canvas, ViewGroup viewGroup, int i, int i2) {
        int[] iArr = sPos;
        viewGroup.getLocationOnScreen(iArr);
        int iSave = canvas.save();
        canvas.translate(iArr[0] - i, iArr[1] - i2);
        viewGroup.draw(canvas);
        canvas.restoreToCount(iSave);
    }

    private static Method drawChild() {
        if (!sDrawChildResolved) {
            sDrawChildResolved = true;
            try {
                Method declaredMethod = ViewGroup.class.getDeclaredMethod("drawChild", Canvas.class, View.class, Long.TYPE);
                declaredMethod.setAccessible(true);
                sDrawChild = declaredMethod;
            } catch (Throwable th) {
                LiquidGlassModule.logErr("ViewGroup.drawChild out of reach, pages are redrawn", th);
            }
        }
        return sDrawChild;
    }
}
