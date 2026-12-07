package io.github.liuran001.mmliquidglass;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.LinearLayout;
import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Method;
import java.util.HashMap;
import java.util.HashSet;

/* JADX INFO: loaded from: classes.dex */
final class TabBarBridge {
    private static final int MAX_TABS = 5;
    private static final int MIN_TABS = 3;
    private static final float MIN_TAB_HEIGHT_DP = 32.0f;
    private static volatile boolean sHooked;
    private static final HashMap<Class<?>, Method> sPageGetters = new HashMap<>();
    private static final HashSet<Class<?>> sNotAPager = new HashSet<>();

    private TabBarBridge() {
    }

    static void install(HostApp hostApp, ClassLoader classLoader) {
        if (sHooked) {
            return;
        }
        HashSet hashSet = new HashSet();
        int i = 0;
        for (String str : hostApp.tabViewClasses) {
            try {
                Class<?> clsLoadClass = classLoader.loadClass(str);
                int i2 = i;
                for (String str2 : hostApp.tabSwitchMethods) {
                    try {
                        Method methodSwitchMethod = switchMethod(clsLoadClass, str2);
                        boolean z = methodSwitchMethod.getDeclaringClass() != clsLoadClass;
                        if (hashSet.add(methodSwitchMethod)) {
                            LiquidGlassModule.hookAfter(methodSwitchMethod, new TabBarBridge$$ExternalSyntheticLambda0(z));
                            i2++;
                            LiquidGlassModule.log(4, "hooked " + str + "." + str2 + "(int)" + (z ? " via " + methodSwitchMethod.getDeclaringClass().getName() : ""));
                        }
                    } catch (Throwable th) {
                        LiquidGlassModule.log(MAX_TABS, "no " + str2 + "(int) on " + str + ": " + String.valueOf(th));
                    }
                }
                i = i2;
            } catch (Throwable unused) {
                LiquidGlassModule.log(4, "tab bar class absent in this build: " + str);
            }
        }
        sHooked = i > 0;
        if (sHooked) {
            return;
        }
        LiquidGlassModule.log(MAX_TABS, "tab bar bridge unavailable for " + String.valueOf(hostApp) + " (layout changed?); falling back to polling alone");
    }

    static /* synthetic */ void lambda$install$0(boolean z, XposedInterface.Chain chain) throws Throwable {
        Object thisObject = chain.getThisObject();
        Object arg = chain.getArg(0);
        if ((thisObject instanceof View) && (arg instanceof Integer)) {
            if (!z || isTabView((View) thisObject)) {
                LiquidGlassInstaller.onTabChanged((View) thisObject, ((Integer) arg).intValue());
            }
        }
    }

    private static Method switchMethod(Class<?> cls, String str) throws NoSuchMethodException {
        try {
            return cls.getDeclaredMethod(str, Integer.TYPE);
        } catch (NoSuchMethodException unused) {
            return cls.getMethod(str, Integer.TYPE);
        }
    }

    static boolean isTabView(View view) {
        HostApp hostAppApp = LiquidGlassModule.app();
        return (view == null || hostAppApp == null || !hostAppApp.isTabViewClass(view.getClass().getName())) ? false : true;
    }

    static ViewGroup locateTabView(View view) {
        ViewGroup viewGroupFindTabView = findTabView(view);
        if (viewGroupFindTabView != null) {
            return viewGroupFindTabView;
        }
        ViewGroup viewGroupFindTabRowByShape = findTabRowByShape(view);
        if (viewGroupFindTabRowByShape == null) {
            return null;
        }
        ViewGroup viewGroupTightestWrapper = tightestWrapper(viewGroupFindTabRowByShape);
        LiquidGlassModule.log(MAX_TABS, "tab bar class not found; matched by shape instead: " + viewGroupTightestWrapper.getClass().getName() + " tabs=" + viewGroupFindTabRowByShape.getChildCount());
        return viewGroupTightestWrapper;
    }

    private static boolean looksLikeTabRow(View view) {
        View rootView;
        if (!(view instanceof ViewGroup) || view.getVisibility() != View.VISIBLE || view.getWidth() <= 0 || view.getHeight() <= 0) {
            return false;
        }
        ViewGroup viewGroup = (ViewGroup) view;
        View view2 = null;
        int right = Integer.MIN_VALUE;
        int i = 0;
        int i2 = 0;
        boolean z = true;
        for (int i3 = 0; i3 < viewGroup.getChildCount(); i3++) {
            View childAt = viewGroup.getChildAt(i3);
            if (childAt.getVisibility() == View.VISIBLE) {
                if (view2 == null) {
                    view2 = childAt;
                } else if (Math.abs(childAt.getWidth() - view2.getWidth()) > 2) {
                    return false;
                }
                if (childAt.getLeft() < right) {
                    return false;
                }
                right = childAt.getRight();
                Object tag = childAt.getTag();
                if (!(tag instanceof Integer) || ((Integer) tag).intValue() != i3) {
                    z = false;
                }
                if (childAt.isSelected()) {
                    i2++;
                }
                i++;
            }
        }
        if (view2 == null || i < 3 || i > MAX_TABS || (rootView = view.getRootView()) == null || rootView.getWidth() <= 0 || rootView.getHeight() <= 0 || view.getWidth() < rootView.getWidth() * 0.6f) {
            return false;
        }
        if (view2.getHeight() < view.getResources().getDisplayMetrics().density * MIN_TAB_HEIGHT_DP) {
            return false;
        }
        int[] iArr = new int[2];
        int[] iArr2 = new int[2];
        view.getLocationOnScreen(iArr);
        rootView.getLocationOnScreen(iArr2);
        if ((iArr2[1] + rootView.getHeight()) - (iArr[1] + view.getHeight()) > rootView.getHeight() * 0.25f) {
            return false;
        }
        return z || i2 == 1;
    }

    private static ViewGroup findTabRowByShape(View view) {
        ViewGroup viewGroup = null;
        if (view != null && view.getVisibility() == View.VISIBLE) {
            if (view instanceof LiquidGlassHostLayout) {
                return null;
            }
            viewGroup = looksLikeTabRow(view) ? (ViewGroup) view : null;
            if (view instanceof ViewGroup) {
                ViewGroup viewGroup2 = (ViewGroup) view;
                for (int i = 0; i < viewGroup2.getChildCount(); i++) {
                    ViewGroup viewGroupFindTabRowByShape = findTabRowByShape(viewGroup2.getChildAt(i));
                    if (viewGroupFindTabRowByShape != null && (viewGroup == null || lowerOnScreen(viewGroupFindTabRowByShape, viewGroup))) {
                        viewGroup = viewGroupFindTabRowByShape;
                    }
                }
            }
        }
        return viewGroup;
    }

    private static boolean lowerOnScreen(View view, View view2) {
        int[] iArr = new int[2];
        int[] iArr2 = new int[2];
        view.getLocationOnScreen(iArr);
        view2.getLocationOnScreen(iArr2);
        return iArr[1] + view.getHeight() > iArr2[1] + view2.getHeight();
    }

    private static ViewGroup tightestWrapper(ViewGroup viewGroup) {
        ViewParent parent = viewGroup.getParent();
        ViewGroup viewGroup2 = viewGroup;
        while ((parent instanceof ViewGroup) && !(parent instanceof LiquidGlassHostLayout)) {
            ViewGroup viewGroup3 = (ViewGroup) parent;
            if (viewGroup3.getHeight() > viewGroup.getHeight() * 1.6f) {
                break;
            }
            viewGroup2 = viewGroup3;
            parent = viewGroup3.getParent();
        }
        return viewGroup2;
    }

    static ViewGroup findTabView(View view) {
        if (isTabView(view)) {
            if (view instanceof ViewGroup) {
                return (ViewGroup) view;
            }
            return null;
        }
        if (!(view instanceof ViewGroup)) {
            return null;
        }
        ViewGroup viewGroup = (ViewGroup) view;
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            ViewGroup viewGroupFindTabView = findTabView(viewGroup.getChildAt(i));
            if (viewGroupFindTabView != null) {
                return viewGroupFindTabView;
            }
        }
        return null;
    }

    static ViewGroup findTabRow(ViewGroup viewGroup) {
        ViewGroup viewGroup2 = null;
        if (viewGroup == null) {
            return null;
        }
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View childAt = viewGroup.getChildAt(i);
            if ((childAt instanceof LinearLayout) && ((LinearLayout) childAt).getOrientation() == LinearLayout.HORIZONTAL) {
                ViewGroup viewGroup3 = (ViewGroup) childAt;
                if (viewGroup3.getChildCount() < 2) {
                    continue;
                } else {
                    if (childAt.getVisibility() == View.VISIBLE) {
                        return viewGroup3;
                    }
                    if (viewGroup2 == null) {
                        viewGroup2 = viewGroup3;
                    }
                }
            }
        }
        return (((viewGroup instanceof LinearLayout) && ((LinearLayout) viewGroup).getOrientation() == LinearLayout.HORIZONTAL && viewGroup.getChildCount() >= 2) || looksLikeTabRow(viewGroup)) ? viewGroup : viewGroup2;
    }

    static int tabCount(ViewGroup viewGroup) {
        if (viewGroup == null) {
            return 0;
        }
        int i = 0;
        for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
            if (viewGroup.getChildAt(i2).getVisibility() != View.GONE) {
                i++;
            }
        }
        return i;
    }

    static View tabAt(ViewGroup viewGroup, int i) {
        if (viewGroup != null && i >= 0) {
            int i2 = 0;
            for (int i3 = 0; i3 < viewGroup.getChildCount(); i3++) {
                View childAt = viewGroup.getChildAt(i3);
                if (childAt.getVisibility() != View.GONE) {
                    if (i2 == i) {
                        return childAt;
                    }
                    i2++;
                }
            }
        }
        return null;
    }

    static int slotForIndex(ViewGroup viewGroup, int i) {
        int i2 = -1;
        if (viewGroup != null && i >= 0) {
            int i3 = 0;
            for (int i4 = 0; i4 < viewGroup.getChildCount(); i4++) {
                View childAt = viewGroup.getChildAt(i4);
                if (childAt.getVisibility() != View.GONE) {
                    Object tag = childAt.getTag();
                    if ((tag instanceof Integer) && ((Integer) tag).intValue() == i) {
                        return i3;
                    }
                    if (i4 == i) {
                        i2 = i3;
                    }
                    i3++;
                }
            }
        }
        return i2;
    }

    static String describeTree(View view) {
        StringBuilder sb = new StringBuilder();
        HostApp hostAppApp = LiquidGlassModule.app();
        collectNames(view, sb, 0, hostAppApp == null ? "com.tencent." : hostAppApp.uiPrefix);
        return sb.length() == 0 ? "(no host-app views)" : sb.toString();
    }

    private static void collectNames(View view, StringBuilder sb, int i, String str) {
        if (view == null || i > 30 || sb.length() > 2000) {
            return;
        }
        String name = view.getClass().getName();
        if (name.startsWith(str) || name.contains("TabView") || name.contains("TabWidget")) {
            sb.append(i);
            sb.append(':');
            sb.append(name);
            sb.append(' ');
        }
        if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
                collectNames(viewGroup.getChildAt(i2), sb, i + 1, str);
            }
        }
    }

    static int selectedIndex(ViewGroup viewGroup) {
        if (viewGroup == null) {
            return -1;
        }
        int i = 0;
        for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
            View childAt = viewGroup.getChildAt(i2);
            if (childAt.getVisibility() != View.GONE) {
                if (childAt.isSelected()) {
                    return i;
                }
                i++;
            }
        }
        return -1;
    }

    static int currentIndex(View view) {
        int iSlotForIndex;
        HostApp hostAppApp = LiquidGlassModule.app();
        if (hostAppApp == null) {
            return -1;
        }
        ViewGroup viewGroupFindTabRow = view instanceof ViewGroup ? findTabRow((ViewGroup) view) : null;
        int iSelectedIndex = selectedIndex(viewGroupFindTabRow);
        if (iSelectedIndex >= 0) {
            return iSelectedIndex;
        }
        try {
            Object objInvoke = view.getClass().getMethod(hostAppApp.currentIndexMethod).invoke(view);
            if (!(objInvoke instanceof Integer) || (iSlotForIndex = slotForIndex(viewGroupFindTabRow, ((Integer) objInvoke).intValue())) < 0) {
                return -1;
            }
            return iSlotForIndex;
        } catch (Throwable unused) {
            return -1;
        }
    }

    static int pageSlot(ViewGroup viewGroup, ViewGroup viewGroup2) {
        int iCurrentItem;
        if (viewGroup == null || viewGroup2 == null || tabCount(viewGroup2) != viewGroup2.getChildCount() || (iCurrentItem = currentItem(viewGroup)) < 0 || tabAt(viewGroup2, iCurrentItem) == null) {
            return -1;
        }
        return iCurrentItem;
    }

    static int currentItem(Object obj) {
        Method methodPageGetter;
        if (obj == null || (methodPageGetter = pageGetter(obj.getClass())) == null) {
            return -1;
        }
        try {
            Object objInvoke = methodPageGetter.invoke(obj);
            if (objInvoke instanceof Integer) {
                return ((Integer) objInvoke).intValue();
            }
        } catch (Throwable unused) {
        }
        return -1;
    }

    private static Method pageGetter(Class<?> cls) {
        Method method = sPageGetters.get(cls);
        if (method != null) {
            return method;
        }
        Method method2 = null;
        if (sNotAPager.contains(cls)) {
            return null;
        }
        try {
            method2 = cls.getMethod("getCurrentItem");
        } catch (Throwable unused) {
        }
        if (method2 == null) {
            sNotAPager.add(cls);
        } else {
            sPageGetters.put(cls, method2);
        }
        return method2;
    }

    static int weChatVisiblePage(ViewGroup viewGroup, ViewGroup viewGroup2) {
        int width;
        if (viewGroup == null || viewGroup2 == null || viewGroup.isLayoutRequested() || tabCount(viewGroup2) != viewGroup2.getChildCount() || !viewGroup.getClass().getName().equals("com.tencent.mm.ui.base.CustomViewPager") || (width = (viewGroup.getWidth() - viewGroup.getPaddingLeft()) - viewGroup.getPaddingRight()) <= 0) {
            return -1;
        }
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View childAt = viewGroup.getChildAt(i);
            float x = childAt.getX() - viewGroup.getPaddingLeft();
            if (childAt.getVisibility() == View.VISIBLE && childAt.getAlpha() > 0.0f && Math.abs(childAt.getWidth() - width) <= 1.0f && Math.abs(x - viewGroup.getScrollX()) <= 1.0f) {
                int iRound = Math.round(x / width);
                if (Math.abs(x - (iRound * width)) <= 1.0f && tabAt(viewGroup2, iRound) != null) {
                    return iRound;
                }
            }
        }
        return -1;
    }
}
