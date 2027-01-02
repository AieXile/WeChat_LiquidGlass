package io.github.liuran001.mmliquidglass;

import android.annotation.TargetApi;
import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Insets;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.widget.AbsListView;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TabWidget;
import android.widget.TextView;
import java.lang.ref.WeakReference;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;

/* JADX INFO: loaded from: classes.dex */
final class LiquidGlassInstaller {
    private static final int EDGE_TAG_KEY = 2136604674;
    private static final int EXTEND_TAG_KEY = 2136604673;
    private static final int ICON_ONLY_TRANSLATION_TAG_KEY = 2136604675;
    private static final float LAST_ROW_GAP_DP = 8.0f;
    private static final int MAX_ATTEMPTS = 40;
    private static final int MAX_TRACKED_SCROLLERS = 16;
    private static final long PAGE_BAR_SETTLE_MS = 250;
    private static final long RETRY_DELAY_MS = 250;
    private static final long REVEAL_TIMEOUT_MS = 8000;
    private static final long TAB_ROW_EMPTY_GIVE_UP_MS = 2000;
    private static int sBarHeight;
    private static int sBarNavigationReserve;
    private static boolean sBlurRelit;
    private static DropletDragController sDrag;
    private static float sDropletBaseY;
    private static int sDropletGeometryKey;
    private static boolean sDropletLogged;
    private static boolean sFrostLogged;
    private static boolean sKeepFailed;
    static int sNavigationInset;
    private static long sPageBarDisagreeSinceMs;
    private static boolean sPageWonLogged;
    private static boolean sRestoreWeChatSelection;
    private static int sScrollerPad;
    private static long sTabRowEmptySinceMs;
    private static boolean sTabStructureRefreshPosted;
    private static int sTabStructureSignature;
    private static final int[] sLoc = new int[2];
    private static final int[] sPos = new int[2];
    private static WeakReference<Activity> sActivityRef = new WeakReference<>(null);
    private static WeakReference<LiquidGlassHostLayout> sHostRef = new WeakReference<>(null);
    private static WeakReference<View> sDropletRef = new WeakReference<>(null);
    private static WeakReference<ViewGroup> sTabRowRef = new WeakReference<>(null);
    private static WeakReference<ViewGroup> sPagerRef = new WeakReference<>(null);
    private static int sLastIndex = -1;
    private static WeakReference<View> sTabViewRef = new WeakReference<>(null);
    private static WeakReference<View> sGlassRef = new WeakReference<>(null);
    private static WeakReference<View> sBlurLayerRef = new WeakReference<>(null);
    private static WeakReference<View> sHairlineRef = new WeakReference<>(null);
    private static final HashMap<Class<?>, Method[]> sFrostMethods = new HashMap<>();
    private static final HashSet<Class<?>> sNoFrostClasses = new HashSet<>();
    private static final ArrayList<WeakReference<ViewGroup>> sPaddedScrollers = new ArrayList<>();
    private static WeakReference<View> sNavBgRef = new WeakReference<>(null);
    private static int sNavBgId = -1;
    private static final Runnable sPageBarSettle = new LiquidGlassInstaller$$ExternalSyntheticLambda5();
    private static final ClockThrottle sPageExtent = new ClockThrottle(500, new LiquidGlassInstaller$$ExternalSyntheticLambda6());

    private LiquidGlassInstaller() {
    }

    /* JADX INFO: renamed from: io.github.liuran001.mmliquidglass.LiquidGlassInstaller$1, reason: invalid class name */
    private static final class AnonymousClass1 implements ViewTreeObserver.OnPreDrawListener {
        private View bar;
        private final long deadline = SystemClock.uptimeMillis() + LiquidGlassInstaller.REVEAL_TIMEOUT_MS;
        final /* synthetic */ View val$decor;

        AnonymousClass1(View view) {
            this.val$decor = view;
        }

        @Override // android.view.ViewTreeObserver.OnPreDrawListener
        public boolean onPreDraw() {
            View view = this.bar;
            if (view == null || view.getParent() == null) {
                this.bar = TabBarBridge.findTabView(this.val$decor);
            }
            View view2 = this.bar;
            boolean z = view2 != null && (view2.getParent() instanceof LiquidGlassHostLayout);
            boolean z2 = SystemClock.uptimeMillis() > this.deadline;
            if (z || z2 || !GlassConfig.floatingTabs) {
                View view3 = this.bar;
                if (view3 != null && !z) {
                    view3.setAlpha(1.0f);
                    if (this.bar.getParent() instanceof ViewGroup) {
                        LiquidGlassInstaller.showOwnBlurLayers((ViewGroup) this.bar.getParent());
                    }
                    LiquidGlassModule.log(5, "pill never took over, stock bar restored");
                }
                this.val$decor.getViewTreeObserver().removeOnPreDrawListener(this);
            } else {
                View view4 = this.bar;
                if (view4 != null && view4.getAlpha() != 0.0f) {
                    this.bar.setAlpha(0.0f);
                    if (this.bar.getParent() instanceof ViewGroup) {
                        LiquidGlassInstaller.hideOwnBlurLayers((ViewGroup) this.bar.getParent(), this.bar);
                    }
                }
            }
            return true;
        }
    }

    private static void hideStockBarUntilInstalled(View view) {
        view.getViewTreeObserver().addOnPreDrawListener(new AnonymousClass1(view));
    }

    static void scheduleInstall(Activity activity) {
        View decorView = activity.getWindow().getDecorView();
        LiquidGlassHostLayout liquidGlassHostLayout = sHostRef.get();
        if (!GlassConfig.floatingTabs) {
            // The installer changes window insets, pager dimensions and native tab parents.
            HostDiagnostics.record(decorView, DiagnosticEvent.OFF);
            FeatureProbe.watch(decorView,CapabilityStore.TABS,LiquidGlassInstaller::recognizesTabs);
            // Rebuild only the decorated home when returning from Settings.
            if (liquidGlassHostLayout != null && liquidGlassHostLayout.getRootView() == decorView) {
                decorView.post(() -> {
                    if (GlassConfig.floatingTabs || activity.isFinishing() || activity.isDestroyed()
                            || sHostRef.get() != liquidGlassHostLayout) return;
                    liquidGlassHostLayout.removeCallbacks(sPageBarSettle);
                    liquidGlassHostLayout.detach();
                    resetState();
                    sActivityRef.clear();
                    activity.recreate();
                });
            }
            return;
        }
        FeatureProbe.stop(decorView,CapabilityStore.TABS);
        sActivityRef = new WeakReference<>(activity);
        if (liquidGlassHostLayout == null) {
            hideStockBarUntilInstalled(decorView);
        } else if (LiquidGlassModule.app() == HostApp.WECHAT && liquidGlassHostLayout.getRootView() == decorView.getRootView()) {
            restoreWeChatSelection(liquidGlassHostLayout);
            liquidGlassHostLayout.invalidate();
        }
        decorView.post(new LiquidGlassInstaller$$ExternalSyntheticLambda0(activity, decorView));
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void tryInstall(Activity activity, View view, int i) {
        if (!GlassConfig.floatingTabs || sActivityRef.get() != activity) return;
        try {
            if (!activity.isFinishing() && !activity.isDestroyed()) {
                LiquidGlassHostLayout liquidGlassHostLayout = sHostRef.get();
                if (liquidGlassHostLayout != null && liquidGlassHostLayout.isAttachedToWindow() && liquidGlassHostLayout.getRootView() == view.getRootView()) {
                    View bar = sTabViewRef.get();
                    if (bar != null) {
                        HostDiagnostics.record(bar, DiagnosticEvent.ATTACHED);
                        if(sTabRowRef.get()!=null&&sPagerRef.get()!=null&&bar.isAttachedToWindow())
                            HostDiagnostics.observeCapability(bar,CapabilityStore.TABS);
                    }
                    reassertBottom(activity);
                    return;
                }
                if (liquidGlassHostLayout != null) {
                    resetState();
                }
                ViewGroup viewGroupLocateTabView = TabBarBridge.locateTabView(view);
                if (viewGroupLocateTabView != null) {
                    install(viewGroupLocateTabView);
                    return;
                }
                if (i < MAX_ATTEMPTS) {
                    view.postDelayed(new LiquidGlassInstaller$$ExternalSyntheticLambda9(activity, view, i), 250L);
                    return;
                }
                if (view.isAttachedToWindow() && view.hasWindowFocus()) {
                    HostDiagnostics.record(view, DiagnosticEvent.MISSING);
                    ViewTrace.capture(view, DiagnosticEvent.TABS_TREE);
                }
                LiquidGlassModule.log(5, "tab bar not found after 40 attempts, giving up");
            }
        } catch (Throwable th) {
            LiquidGlassModule.logErr("install failed", th);
            HostDiagnostics.record(view, DiagnosticEvent.INSTALL);
        }
    }

    private static void resetState() {
        sPageExtent.cancel();
        sHostRef = new WeakReference<>(null);
        sTabViewRef = new WeakReference<>(null);
        sGlassRef = new WeakReference<>(null);
        sDropletRef = new WeakReference<>(null);
        sTabRowRef = new WeakReference<>(null);
        sPagerRef = new WeakReference<>(null);
        sDrag = null;
        sTabStructureSignature = 0;
        sTabStructureRefreshPosted = false;
        sTabRowEmptySinceMs = 0L;
        sBarHeight = 0;
        sBarNavigationReserve = 0;
        sBlurLayerRef = new WeakReference<>(null);
        sHairlineRef = new WeakReference<>(null);
        sNavBgRef = new WeakReference<>(null);
        sBlurRelit = false;
        sLastIndex = -1;
        sRestoreWeChatSelection = false;
        sDropletBaseY = 0.0f;
        sDropletGeometryKey = 0;
        sDropletLogged = false;
        sPaddedScrollers.clear();
        sScrollerPad = 0;
        sPageBarDisagreeSinceMs = 0L;
        LiquidGlassModule.log(4, "stale host from a previous Activity dropped, reinstalling");
    }

    private static void install(ViewGroup viewGroup) {
        if (!GlassConfig.floatingTabs) return;
        ViewGroup viewGroup2 = viewGroup.getParent() instanceof ViewGroup ? (ViewGroup) viewGroup.getParent() : null;
        if (viewGroup2 == null || (viewGroup2 instanceof LiquidGlassHostLayout)) {
            return;
        }
        ViewGroup viewGroupFindBackdrop = findBackdrop(viewGroup2, viewGroup);
        if (viewGroupFindBackdrop == null) {
            LiquidGlassModule.log(5, "no backdrop sibling found, glass would refract nothing");
            HostDiagnostics.record(viewGroup, DiagnosticEvent.BACKDROP);
            return;
        }
        int iIndexOfChild = viewGroup2.indexOfChild(viewGroup);
        if (iIndexOfChild < 0) {
            return;
        }
        ViewGroup.LayoutParams layoutParams = viewGroup.getLayoutParams();
        Context context = viewGroup.getContext();
        float f = context.getResources().getDisplayMetrics().density;
        int iRememberNavigationInset = rememberNavigationInset(viewGroup2);
        LiquidGlassHostLayout liquidGlassHostLayout = new LiquidGlassHostLayout(context, viewGroupFindBackdrop, viewGroup);
        int paddingBottom = viewGroup.getPaddingBottom();
        ViewGroup viewGroupFindTabRow = TabBarBridge.findTabRow(viewGroup);
        if(viewGroupFindTabRow!=null&&viewGroupFindTabRow.getChildCount()>=2)
            HostDiagnostics.observeCapability(viewGroup,CapabilityStore.TABS);
        int iContentBarHeight = contentBarHeight(viewGroupFindTabRow, viewGroup.getHeight() - paddingBottom);
        liquidGlassHostLayout.setupShadow(f);
        int iShadowPad = liquidGlassHostLayout.shadowPad();
        TabGeometrySnapshot tabGeometrySnapshot = new TabGeometrySnapshot(viewGroup, viewGroupFindTabRow);
        FrameLayout.LayoutParams layoutParams2 = new FrameLayout.LayoutParams(-1, -2, 81);
        int i = TabGeometry.homeBottomMargin(GlassConfig.barOffsetDp,f,iShadowPad,0);
        layoutParams2.bottomMargin = i;
        FrameLayout.LayoutParams layoutParams3 = new FrameLayout.LayoutParams(-1, iContentBarHeight > 0 ? iContentBarHeight : -2, 55);
        layoutParams3.topMargin = Math.round(2.0f * f);
        layoutParams3.bottomMargin = layoutParams3.topMargin;
        try {
            viewGroup2.removeView(viewGroup);
            viewGroup2.addView(liquidGlassHostLayout, iIndexOfChild, layoutParams2);
            liquidGlassHostLayout.addView(viewGroup, layoutParams3);
            try {
                dropNavReserve(viewGroup);
                int iSizeTabRow = sizeTabRow(viewGroupFindTabRow, f);
                if (iSizeTabRow > 0) {
                    layoutParams2.width = iSizeTabRow + (iShadowPad * 2);
                    liquidGlassHostLayout.setLayoutParams(layoutParams2);
                }
                viewGroup.setAlpha(1.0f);
                sHostRef = new WeakReference<>(liquidGlassHostLayout);
                sTabViewRef = new WeakReference<>(viewGroup);
                sTabRowRef = new WeakReference<>(viewGroupFindTabRow);
                sTabStructureSignature = tabStructureSignature(viewGroupFindTabRow);
                sTabStructureRefreshPosted = false;
                sPagerRef = new WeakReference<>(viewGroupFindBackdrop);
                sBarHeight = iContentBarHeight;
                sBarNavigationReserve = 0;
                sLastIndex = -1;
                try {
                    hideOwnBlurLayers(viewGroup2, viewGroup);
                    hideBarHairline(viewGroup2, viewGroup);
                    stripSolidBackgrounds(viewGroup);
                    disableTabWidgetStrips(viewGroup);
                } catch (Throwable th) {
                    LiquidGlassModule.logErr("could not remove all stock tab chrome", th);
                }
                if (extendUnderNavBar(context) || LiquidGlassModule.app() == HostApp.QQ) {
                    sBarNavigationReserve = iRememberNavigationInset;
                    layoutParams2.bottomMargin = TabGeometry.homeBottomMargin(GlassConfig.barOffsetDp,f,iShadowPad,sBarNavigationReserve);
                    liquidGlassHostLayout.setLayoutParams(layoutParams2);
                    liquidGlassHostLayout.post(new LiquidGlassInstaller$$ExternalSyntheticLambda10(liquidGlassHostLayout));
                }
                unclipAncestors(viewGroup2);
                attachRenderer(context, liquidGlassHostLayout, viewGroupFindBackdrop, f);
                installSelectionWatcher(liquidGlassHostLayout);
                watchBottomInset(liquidGlassHostLayout, viewGroupFindBackdrop);
                liquidGlassHostLayout.getViewTreeObserver().addOnGlobalLayoutListener(new AnonymousClass2(liquidGlassHostLayout, viewGroup, viewGroupFindBackdrop));
            } catch (Throwable th2) {
                try {
                    tabGeometrySnapshot.restore(f);
                } catch (Throwable th3) {
                    LiquidGlassModule.logErr("could not restore stock tab geometry", th3);
                }
                restoreAfterFailedReparent(viewGroup2, viewGroup, liquidGlassHostLayout, iIndexOfChild, layoutParams);
                LiquidGlassModule.logErr("could not size the floating tab bar", th2);
                HostDiagnostics.record(viewGroup, DiagnosticEvent.INSTALL);
            }
        } catch (Throwable th4) {
            restoreAfterFailedReparent(viewGroup2, viewGroup, liquidGlassHostLayout, iIndexOfChild, layoutParams);
            LiquidGlassModule.logErr("could not reparent the stock tab bar", th4);
            HostDiagnostics.record(viewGroup, DiagnosticEvent.INSTALL);
        }
    }

    /* JADX INFO: renamed from: io.github.liuran001.mmliquidglass.LiquidGlassInstaller$2, reason: invalid class name */
    private static final class AnonymousClass2 implements ViewTreeObserver.OnGlobalLayoutListener {
        private boolean done;
        final /* synthetic */ ViewGroup val$backdrop;
        final /* synthetic */ LiquidGlassHostLayout val$host;
        final /* synthetic */ ViewGroup val$tabView;

        AnonymousClass2(LiquidGlassHostLayout liquidGlassHostLayout, ViewGroup viewGroup, ViewGroup viewGroup2) {
            this.val$host = liquidGlassHostLayout;
            this.val$tabView = viewGroup;
            this.val$backdrop = viewGroup2;
        }

        @Override // android.view.ViewTreeObserver.OnGlobalLayoutListener
        public void onGlobalLayout() {
            if (this.done) {
                return;
            }
            this.done = true;
            this.val$host.getViewTreeObserver().removeOnGlobalLayoutListener(this);
            if (this.val$host != sHostRef.get()) return;
            this.val$host.attach();
            HostDiagnostics.record(this.val$tabView, DiagnosticEvent.ATTACHED,
                    "导航预留px=" + sNavigationInset + " 间距dp=" + GlassConfig.barOffsetDp
                    + " 硬件加速=" + this.val$tabView.isHardwareAccelerated());
            if (LiquidGlassModule.app() == HostApp.WECHAT) WeChatHeader.home(this.val$host.getRootView());
            int initial = LiquidGlassModule.app() == HostApp.WECHAT
                    ? visibleTabSelection(sTabRowRef.get()) : TabBarBridge.currentIndex(this.val$tabView);
            syncDropletSize(initial);
            if (LiquidGlassModule.app() == HostApp.WECHAT && initial >= 0 && sDrag != null) {
                sDrag.animateToIndex(initial, true);
            }
            LiquidGlassInstaller.extendPagesToBottom(this.val$backdrop);
            this.val$host.postDelayed(new LiquidGlassInstaller$2$$ExternalSyntheticLambda0(this.val$backdrop), 500L);
            LiquidGlassModule.log(4, "liquid glass installed: hostW=" + this.val$host.getWidth() + " hostH=" + this.val$host.getHeight() + " barH=" + this.val$tabView.getHeight() + " children=" + this.val$host.getChildCount());
        }
    }

    private static void restoreAfterFailedReparent(ViewGroup viewGroup, View view, LiquidGlassHostLayout liquidGlassHostLayout, int i, ViewGroup.LayoutParams layoutParams) {
        try {
            if ((view.getParent() instanceof ViewGroup) && view.getParent() != viewGroup) {
                ((ViewGroup) view.getParent()).removeView(view);
            }
            if (liquidGlassHostLayout.getParent() instanceof ViewGroup) {
                ((ViewGroup) liquidGlassHostLayout.getParent()).removeView(liquidGlassHostLayout);
            }
            if (view.getParent() == null) {
                int iMax = Math.max(0, Math.min(i, viewGroup.getChildCount()));
                if (layoutParams != null) {
                    viewGroup.addView(view, iMax, layoutParams);
                } else {
                    viewGroup.addView(view, iMax);
                }
            }
            view.setAlpha(1.0f);
        } catch (Throwable th) {
            LiquidGlassModule.logErr("could not restore the stock tab bar", th);
        }
    }

    private static final class TabGeometrySnapshot {
        private final boolean[] mHadLayoutParams;
        private final ViewGroup mRow;
        private final int[] mRowPadding;
        private final int[] mTabPadding;
        private final View mTabView;
        private final View[] mTabs;
        private final float[] mWeights;
        private final int[] mWidths;

        TabGeometrySnapshot(View view, ViewGroup viewGroup) {
            this.mTabPadding = new int[]{view.getPaddingLeft(), view.getPaddingTop(), view.getPaddingRight(), view.getPaddingBottom()};
            int[] iArr = new int[4];
            this.mRowPadding = iArr;
            this.mTabView = view;
            this.mRow = viewGroup;
            int childCount = viewGroup == null ? 0 : viewGroup.getChildCount();
            this.mTabs = new View[childCount];
            this.mWidths = new int[childCount];
            this.mWeights = new float[childCount];
            this.mHadLayoutParams = new boolean[childCount];
            if (viewGroup == null) {
                return;
            }
            iArr[0] = viewGroup.getPaddingLeft();
            iArr[1] = viewGroup.getPaddingTop();
            iArr[2] = viewGroup.getPaddingRight();
            iArr[3] = viewGroup.getPaddingBottom();
            for (int i = 0; i < childCount; i++) {
                View childAt = viewGroup.getChildAt(i);
                this.mTabs[i] = childAt;
                ViewGroup.LayoutParams layoutParams = childAt.getLayoutParams();
                if (layoutParams != null) {
                    this.mHadLayoutParams[i] = true;
                    this.mWidths[i] = layoutParams.width;
                    this.mWeights[i] = layoutParams instanceof LinearLayout.LayoutParams ? ((LinearLayout.LayoutParams) layoutParams).weight : 0.0f;
                }
            }
        }

        void restore(float f) {
            View view;
            ViewGroup.LayoutParams layoutParams;
            View view2 = this.mTabView;
            int[] iArr = this.mTabPadding;
            int i = 0;
            view2.setPadding(iArr[0], iArr[1], iArr[2], iArr[3]);
            ViewGroup viewGroup = this.mRow;
            if (viewGroup == null) {
                return;
            }
            LiquidGlassInstaller.applyQqIconOnlyAlignment(viewGroup, false, f);
            ViewGroup viewGroup2 = this.mRow;
            int[] iArr2 = this.mRowPadding;
            viewGroup2.setPadding(iArr2[0], iArr2[1], iArr2[2], iArr2[3]);
            while (true) {
                View[] viewArr = this.mTabs;
                if (i >= viewArr.length) {
                    return;
                }
                if (this.mHadLayoutParams[i] && (layoutParams = (view = viewArr[i]).getLayoutParams()) != null) {
                    layoutParams.width = this.mWidths[i];
                    if (layoutParams instanceof LinearLayout.LayoutParams) {
                        ((LinearLayout.LayoutParams) layoutParams).weight = this.mWeights[i];
                    }
                    view.setLayoutParams(layoutParams);
                }
                i++;
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void extendPagesToBottom(ViewGroup viewGroup) {
        if (!GlassConfig.floatingTabs || viewGroup == null) {
            return;
        }
        ViewGroup viewGroup2 = viewGroup.getParent() instanceof ViewGroup ? (ViewGroup) viewGroup.getParent() : null;
        if (viewGroup2 != null) {
            stretchToBottom(viewGroup, viewGroup2.getHeight());
        }
        int height = viewGroup.getHeight();
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View childAt = viewGroup.getChildAt(i);
            if (childAt instanceof ViewGroup) {
                dropBottomFrost(childAt);
                stretchToBottom(childAt, height);
                extendOnePage((ViewGroup) childAt, height);
            }
        }
    }

    private static void dropBottomFrostAll() {
        ViewGroup viewGroup = sPagerRef.get();
        if (viewGroup == null) {
            return;
        }
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            dropBottomFrost(viewGroup.getChildAt(i));
        }
    }

    private static void dropBottomFrost(View view) {
        Class<?> cls = view.getClass();
        HashMap<Class<?>, Method[]> map = sFrostMethods;
        Method[] methodArr = map.get(cls);
        if (methodArr == null && !sNoFrostClasses.contains(cls)) {
            try {
                methodArr = new Method[] {
                    cls.getMethod("getBottomBlurAreaHeight"),
                    cls.getMethod("setBottomBlurAreaHeight", int.class)
                };
                map.put(cls, methodArr);
            } catch (NoSuchMethodException ignored) {
                sNoFrostClasses.add(cls);
            } catch (Throwable error) {
                sNoFrostClasses.add(cls);
                LiquidGlassModule.logErr("frosted band lookup", error);
            }
        }
        if (methodArr == null) {
            return;
        }
        try {
            Object objInvoke = methodArr[0].invoke(view);
            if ((objInvoke instanceof Integer) && ((Integer) objInvoke).intValue() != 0) {
                methodArr[1].invoke(view, 0);
                if (sFrostLogged) {
                    return;
                }
                sFrostLogged = true;
                LiquidGlassModule.log(4, "dropping the pages' " + String.valueOf(objInvoke) + "px frosted bottom band");
            }
        } catch (Throwable unused3) {
        }
    }

    private static void extendOnePage(ViewGroup viewGroup, int i) {
        int iMax = Math.max(viewGroup.getHeight(), i);
        if (iMax <= 0) {
            return;
        }
        if (viewGroup.getPaddingBottom() > 0) {
            viewGroup.setClipToPadding(false);
            viewGroup.setPadding(viewGroup.getPaddingLeft(), viewGroup.getPaddingTop(), viewGroup.getPaddingRight(), 0);
        }
        for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
            View childAt = viewGroup.getChildAt(i2);
            if (childAt.getVisibility() == View.VISIBLE && childAt.getHeight() >= iMax / 2) {
                stretchToBottom(childAt, iMax);
                keepStretchedToBottom(childAt);
            }
        }
        padScrollersBottom(viewGroup, bottomReserve(viewGroup), 0);
    }

    private static int bottomReserve(View view) {
        LiquidGlassHostLayout liquidGlassHostLayout = sHostRef.get();
        if (liquidGlassHostLayout == null || liquidGlassHostLayout.getHeight() <= 0) {
            return 0;
        }
        int[] iArr = sLoc;
        ViewGeom.unscaledScreenPos(liquidGlassHostLayout, iArr);
        float translationY = (iArr[1] - liquidGlassHostLayout.getTranslationY()) + liquidGlassHostLayout.getPaddingTop();
        View rootView = liquidGlassHostLayout.getRootView();
        if (rootView == null || rootView.getHeight() <= 0) {
            return 0;
        }
        rootView.getLocationOnScreen(iArr);
        float height = ((iArr[1] + rootView.getHeight()) - translationY) + (view.getResources().getDisplayMetrics().density * LAST_ROW_GAP_DP);
        if (height > 0.0f) {
            return Math.round(height);
        }
        return 0;
    }

    private static void stretchToBottom(View view, int i) {
        if (i > 0 && i - view.getBottom() > 8) {
            ViewGroup.LayoutParams layoutParams = view.getLayoutParams();
            if (layoutParams instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams marginLayoutParams = (ViewGroup.MarginLayoutParams) layoutParams;
                boolean z = true;
                boolean z2 = false;
                if (marginLayoutParams.bottomMargin != 0) {
                    marginLayoutParams.bottomMargin = 0;
                    z2 = true;
                }
                if (marginLayoutParams.height >= 0) {
                    marginLayoutParams.height = -1;
                } else {
                    z = z2;
                }
                if (z) {
                    view.setLayoutParams(marginLayoutParams);
                }
            }
        }
    }

    private static void keepStretchedToBottom(View view) {
        if (Boolean.TRUE.equals(view.getTag(EXTEND_TAG_KEY))) {
            return;
        }
        view.setTag(EXTEND_TAG_KEY, Boolean.TRUE);
        view.addOnLayoutChangeListener(new LiquidGlassInstaller$$ExternalSyntheticLambda13());
    }

    static /* synthetic */ void lambda$keepStretchedToBottom$3(View view, int i, int i2, int i3, int i4, int i5, int i6, int i7, int i8) {
        ViewGroup viewGroup = view.getParent() instanceof ViewGroup ? (ViewGroup) view.getParent() : null;
        if (viewGroup == null) {
            return;
        }
        dropParentBottomReserve(viewGroup, view);
        ViewGroup viewGroup2 = viewGroup.getParent() instanceof ViewGroup ? (ViewGroup) viewGroup.getParent() : null;
        if (viewGroup2 != null) {
            stretchToBottom(viewGroup, viewGroup2.getHeight());
        }
        stretchToBottom(view, Math.max(viewGroup.getHeight(), viewGroup2 == null ? 0 : viewGroup2.getHeight()));
    }

    private static void dropParentBottomReserve(ViewGroup viewGroup, View view) {
        int height = viewGroup.getHeight() - view.getBottom();
        int paddingBottom = viewGroup.getPaddingBottom();
        ViewGroup viewGroup2 = sPagerRef.get();
        int height2 = viewGroup2 == null ? viewGroup.getHeight() : viewGroup2.getHeight();
        if (view.getTop() > 8 || height <= 8 || paddingBottom <= 0 || Math.abs(viewGroup.getHeight() - height2) > 8) {
            return;
        }
        int i = sBarHeight;
        if (i <= 0 || Math.abs(height - i) <= 8) {
            int i2 = paddingBottom - height;
            if (Math.abs(i2) > 8) {
                return;
            }
            int iMax = Math.max(0, i2);
            viewGroup.setClipToPadding(false);
            viewGroup.setPadding(viewGroup.getPaddingLeft(), viewGroup.getPaddingTop(), viewGroup.getPaddingRight(), iMax);
        }
    }

    private static void maintainScrollerPadding() {
        int i = sScrollerPad;
        if (i <= 0) {
            return;
        }
        int i2 = 0;
        while (true) {
            ArrayList<WeakReference<ViewGroup>> arrayList = sPaddedScrollers;
            if (i2 >= arrayList.size()) {
                return;
            }
            ViewGroup viewGroup = arrayList.get(i2).get();
            if (viewGroup != null) {
                if (viewGroup.getClipToPadding()) {
                    viewGroup.setClipToPadding(false);
                }
                if (viewGroup.getPaddingBottom() != i) {
                    viewGroup.setPadding(viewGroup.getPaddingLeft(), viewGroup.getPaddingTop(), viewGroup.getPaddingRight(), i);
                }
            }
            i2++;
        }
    }

    private static void trackPaddedScroller(ViewGroup viewGroup) {
        int i = 0;
        while (true) {
            ArrayList<WeakReference<ViewGroup>> arrayList = sPaddedScrollers;
            if (i < arrayList.size()) {
                if (arrayList.get(i).get() == viewGroup) {
                    return;
                } else {
                    i++;
                }
            } else {
                if (arrayList.size() >= MAX_TRACKED_SCROLLERS) {
                    arrayList.remove(0);
                }
                arrayList.add(new WeakReference<>(viewGroup));
                return;
            }
        }
    }

    private static void padScrollersBottom(ViewGroup viewGroup, int i, int i2) {
        if (i2 > 12) {
            return;
        }
        for (int i3 = 0; i3 < viewGroup.getChildCount(); i3++) {
            View childAt = viewGroup.getChildAt(i3);
            if (isViewPagerRecycler(childAt)) {
                if (LiquidGlassModule.app() == HostApp.QQ) {
                    extendQqChannelPager(viewGroup, childAt);
                }
                padScrollersBottom((ViewGroup) childAt, i, i2 + 1);
            } else {
                boolean z = childAt instanceof ViewGroup;
                if (z && LiquidGlassModule.app() == HostApp.QQ && "com.tencent.mobileqq.guild.discoveryv2.widget.DiscoveryNestScrollView".equals(childAt.getClass().getName())) {
                    padScrollersBottom((ViewGroup) childAt, i, i2 + 1);
                } else if (isScroller(childAt)) {
                    ViewGroup viewGroup2 = (ViewGroup) childAt;
                    int height = viewGroup.getHeight();
                    if (childAt.getTop() <= 8 && height - childAt.getBottom() > 8) {
                        dropParentBottomReserve(viewGroup, childAt);
                        stretchToBottom(childAt, height);
                        keepStretchedToBottom(childAt);
                    }
                    if (viewGroup2.getClipToPadding()) {
                        viewGroup2.setClipToPadding(false);
                    }
                    if (viewGroup2.getPaddingBottom() != i) {
                        viewGroup2.setPadding(viewGroup2.getPaddingLeft(), viewGroup2.getPaddingTop(), viewGroup2.getPaddingRight(), i);
                    }
                    if (i > 0) {
                        sScrollerPad = i;
                        trackPaddedScroller(viewGroup2);
                        if (LiquidGlassModule.app() == HostApp.WECHAT) {
                            WeChatListEnd.attach(viewGroup2);
                            ConversationSwipe.attach(viewGroup2);
                            WeChatCards.attach(viewGroup2);
                        }
                    }
                } else if (z) {
                    padScrollersBottom((ViewGroup) childAt, i, i2 + 1);
                }
            }
        }
    }

    private static void extendQqChannelPager(ViewGroup viewGroup, View view) {
        if (!(viewGroup.getParent() instanceof ViewGroup) || sBarHeight <= 0) {
            return;
        }
        ViewGroup viewGroup2 = (ViewGroup) viewGroup.getParent();
        if ("com.tencent.mobileqq.guild.discoveryv2.widget.GuildViewPagerContainer".equals(viewGroup2.getClass().getName())) {
            hideQqChannelBottomScrim(viewGroup2);
            int height = viewGroup.getHeight() - view.getBottom();
            if (height <= 8 || Math.abs(height - sBarHeight) > 8 || view.getTop() > 8) {
                return;
            }
            int paddingBottom = viewGroup.getPaddingBottom();
            if (paddingBottom > 0 && paddingBottom <= height + 8) {
                viewGroup.setPadding(viewGroup.getPaddingLeft(), viewGroup.getPaddingTop(), viewGroup.getPaddingRight(), 0);
            }
            stretchToBottom(view, viewGroup.getHeight());
        }
    }

    private static void hideQqChannelBottomScrim(ViewGroup viewGroup) {
        ViewParent parent = viewGroup.getParent();
        while (parent instanceof ViewGroup) {
            ViewGroup viewGroup2 = (ViewGroup) parent;
            if ("com.tencent.mobileqq.guild.widget.ClippableConstraintLayout".equals(viewGroup2.getClass().getName())) {
                for (int i = 0; i < viewGroup2.getChildCount(); i++) {
                    View childAt = viewGroup2.getChildAt(i);
                    if (childAt.getClass() == View.class && !childAt.isClickable() && !childAt.isFocusable() && childAt.getAlpha() != 0.0f && childAt.getLeft() == 0 && childAt.getRight() == viewGroup2.getWidth() && childAt.getBottom() == viewGroup2.getHeight() && Math.abs(childAt.getHeight() - sBarHeight) <= 8) {
                        childAt.setAlpha(0.0f);
                    }
                }
                return;
            }
            parent = viewGroup2.getParent();
        }
    }

    private static boolean isViewPagerRecycler(View view) {
        if (!(view instanceof ViewGroup)) {
            return false;
        }
        for (Class<?> superclass = view.getClass(); superclass != null; superclass = superclass.getSuperclass()) {
            if ("androidx.viewpager2.widget.ViewPager2$RecyclerViewImpl".equals(superclass.getName())) {
                return true;
            }
        }
        return false;
    }

    private static boolean isScroller(View view) {
        if (!(view instanceof ViewGroup)) {
            return false;
        }
        if ((view instanceof ScrollView) || (view instanceof AbsListView)) {
            return true;
        }
        for (Class<?> superclass = view.getClass(); superclass != null; superclass = superclass.getSuperclass()) {
            String name = superclass.getName();
            if ("androidx.recyclerview.widget.RecyclerView".equals(name) || "androidx.core.widget.NestedScrollView".equals(name)) {
                return true;
            }
        }
        return false;
    }

    private static void unclipAncestors(ViewGroup viewGroup) {
        for (int i = 0; i < 12 && viewGroup != null; i++) {
            viewGroup.setClipChildren(false);
            viewGroup.setClipToPadding(false);
            if (viewGroup.getId() == android.R.id.content) {
                return;
            }
            ViewParent parent = viewGroup.getParent();
            viewGroup = parent instanceof ViewGroup ? (ViewGroup) parent : null;
        }
    }

    private static TextView findTabTitle(View view) {
        if (view instanceof TextView) {
            TextView textView = (TextView) view;
            CharSequence text = textView.getText();
            String name = view.getClass().getName();
            boolean z = true;
            boolean z2 = text != null && text.toString().trim().length() > 0;
            if (!name.contains("Badge") && !name.contains("RedTouch")) {
                z = false;
            }
            Object tag = view.getTag();
            if (z2 && !z && ((tag instanceof CharSequence) || name.contains("BlendTextView") || view.getBackground() == null)) {
                return textView;
            }
        }
        if (!(view instanceof ViewGroup)) {
            return null;
        }
        ViewGroup viewGroup = (ViewGroup) view;
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            TextView textViewFindTabTitle = findTabTitle(viewGroup.getChildAt(i));
            if (textViewFindTabTitle != null) {
                return textViewFindTabTitle;
            }
        }
        return null;
    }

    private static boolean hasUsableTabTitle(View view) {
        TextView textViewFindTabTitle = findTabTitle(view);
        if (textViewFindTabTitle == null || textViewFindTabTitle.getVisibility() != View.VISIBLE) {
            return false;
        }
        ViewGroup.LayoutParams layoutParams = textViewFindTabTitle.getLayoutParams();
        return layoutParams == null || !(layoutParams.width == 0 || layoutParams.height == 0);
    }

    private static View findTabIcon(View view) {
        HostApp hostAppApp = LiquidGlassModule.app();
        if (hostAppApp != null && hostAppApp.isTabIconClass(view.getClass().getName())) {
            return view;
        }
        if (!(view instanceof ViewGroup)) {
            return null;
        }
        ViewGroup viewGroup = (ViewGroup) view;
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View viewFindTabIcon = findTabIcon(viewGroup.getChildAt(i));
            if (viewFindTabIcon != null) {
                return viewFindTabIcon;
            }
        }
        return null;
    }

    private static boolean isQqIconOnlyRow(ViewGroup viewGroup) {
        if (LiquidGlassModule.app() != HostApp.QQ || viewGroup == null) {
            return false;
        }
        int i = 0;
        int i2 = 0;
        for (int i3 = 0; i3 < viewGroup.getChildCount(); i3++) {
            View childAt = viewGroup.getChildAt(i3);
            if (childAt.getVisibility() != View.GONE && findTabIcon(childAt) != null) {
                i++;
                if (hasUsableTabTitle(childAt)) {
                    i2++;
                }
            }
        }
        return i > 0 && i2 == 0;
    }

    private static void setIconOnlyTranslation(View view, boolean z, float f) {
        float translationY;
        Object tag = view.getTag(ICON_ONLY_TRANSLATION_TAG_KEY);
        if (z) {
            if (tag instanceof Float) {
                translationY = ((Float) tag).floatValue();
            } else {
                translationY = view.getTranslationY();
                view.setTag(ICON_ONLY_TRANSLATION_TAG_KEY, Float.valueOf(translationY));
            }
            float f2 = translationY + f;
            if (Math.abs(view.getTranslationY() - f2) > 0.5f) {
                view.setTranslationY(f2);
                return;
            }
            return;
        }
        if (tag instanceof Float) {
            view.setTranslationY(((Float) tag).floatValue());
            view.setTag(ICON_ONLY_TRANSLATION_TAG_KEY, null);
        }
    }

    private static void alignQqIconOnlyContent(View view, boolean z, float f) {
        String name = view.getClass().getName();
        HostApp hostAppApp = LiquidGlassModule.app();
        if ((hostAppApp != null && hostAppApp.isTabIconClass(name)) || name.contains("Badge")) {
            setIconOnlyTranslation(view, z, f);
        }
        if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                alignQqIconOnlyContent(viewGroup.getChildAt(i), z, f);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void applyQqIconOnlyAlignment(ViewGroup viewGroup, boolean z, float f) {
        float f2 = f * 7.5f;
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View childAt = viewGroup.getChildAt(i);
            if (childAt.getVisibility() != View.GONE) {
                alignQqIconOnlyContent(childAt, z, f2);
            }
        }
    }

    private static int sizeTabRow(ViewGroup viewGroup, float f) {
        ViewGroup.LayoutParams layoutParams;
        if (viewGroup == null || viewGroup.getChildCount() == 0) {
            return 0;
        }
        applyQqIconOnlyAlignment(viewGroup, isQqIconOnlyRow(viewGroup), f);
        int childCount = viewGroup.getChildCount();
        int iTabCount = TabBarBridge.tabCount(viewGroup);
        if (iTabCount == 0) {
            return 0;
        }
        int iRound = Math.round(f * 4.0f);
        int width = viewGroup.getRootView().getWidth();
        if (width <= 0) {
            width = viewGroup.getResources().getDisplayMetrics().widthPixels;
        }
        int i = iRound * 2;
        int iMax = Math.max(1, (Math.round(width * 0.74f) - i) / iTabCount);
        for (int i2 = 0; i2 < childCount; i2++) {
            View childAt = viewGroup.getChildAt(i2);
            if (childAt.getVisibility() != View.GONE && (layoutParams = childAt.getLayoutParams()) != null) {
                layoutParams.width = iMax;
                if (layoutParams instanceof LinearLayout.LayoutParams) {
                    ((LinearLayout.LayoutParams) layoutParams).weight = 0.0f;
                }
                childAt.setLayoutParams(layoutParams);
            }
        }
        viewGroup.setPadding(iRound, 0, iRound, 0);
        int i3 = (iMax * iTabCount) + i;
        LiquidGlassModule.log(4, "tab bar width=" + i3);
        return i3;
    }

    private static float hideShortfall(LiquidGlassHostLayout liquidGlassHostLayout, View view) {
        float height = view.getHeight();
        if (height <= 0.0f) {
            return 0.0f;
        }
        int[] iArr = sLoc;
        liquidGlassHostLayout.getLocationOnScreen(iArr);
        float translationY = (iArr[1] - liquidGlassHostLayout.getTranslationY()) + liquidGlassHostLayout.getPaddingTop();
        View rootView = liquidGlassHostLayout.getRootView();
        rootView.getLocationOnScreen(iArr);
        return Math.max(0.0f, (((iArr[1] + rootView.getHeight()) - translationY) / height) - 1.0f);
    }

    private static void followBarOffset(LiquidGlassHostLayout liquidGlassHostLayout) {
        View view = sTabViewRef.get();
        if (view == null) {
            return;
        }
        if (view.getBackground() != null) {
            stripSolidBackgrounds(view);
        }
        float translationY = view.getTranslationY();
        float alpha = view.getAlpha();
        boolean z = view.getVisibility() != View.VISIBLE;
        liquidGlassHostLayout.setTranslationY(translationY == 0.0f ? 0.0f : hideShortfall(liquidGlassHostLayout, view) * translationY);
        View view2 = sGlassRef.get();
        if (view2 != null && view2.getTranslationY() != translationY) {
            view2.setTranslationY(translationY);
        }
        View view3 = sDropletRef.get();
        if (view3 != null) {
            view3.setTranslationY(sDropletBaseY + translationY);
            view3.setAlpha(z ? 0.0f : alpha);
        }
        if (view2 != null) {
            view2.setAlpha(z ? 0.0f : alpha);
        }
        if (z) {
            translationY = Float.MAX_VALUE;
        }
        liquidGlassHostLayout.setShadowOffsetY(translationY, alpha);
    }

    private static void holdHidden(View view, boolean z) {
        if (view == null || view.getVisibility() == View.GONE) {
            return;
        }
        view.setVisibility(View.GONE);
        if (!z || sBlurRelit) {
            return;
        }
        sBlurRelit = true;
        LiquidGlassModule.log(4, "the app re-lit its own blur layer; holding it hidden");
    }

    private static void holdOwnBarChromeHidden(LiquidGlassHostLayout liquidGlassHostLayout) {
        ViewParent parent = liquidGlassHostLayout.getParent();
        HostApp hostAppApp = LiquidGlassModule.app();
        if ((parent instanceof ViewGroup) && hostAppApp != null && hostAppApp.hiddenSiblings.length > 0) {
            ViewGroup viewGroup = (ViewGroup) parent;
            View view = sTabViewRef.get();
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                View childAt = viewGroup.getChildAt(i);
                if (childAt != view && hostAppApp.isHiddenSibling(childAt.getClass().getName())) {
                    sBlurLayerRef = new WeakReference<>(childAt);
                    holdHidden(childAt, true);
                }
            }
        } else {
            holdHidden(sBlurLayerRef.get(), true);
        }
        holdHidden(sHairlineRef.get(), false);
    }

    private static View navBarBackground(View view) {
        View view2 = sNavBgRef.get();
        if (view2 != null && view2.getParent() != null && view2.getRootView() == view.getRootView()) {
            return view2;
        }
        if (sNavBgId == -1) {
            sNavBgId = view.getResources().getIdentifier("navigationBarBackground", "id", "android");
        }
        int i = sNavBgId;
        if (i == 0) {
            return null;
        }
        View viewFindViewById = view.findViewById(i);
        sNavBgRef = new WeakReference<>(viewFindViewById);
        return viewFindViewById;
    }

    private static void keepNavBarClear() {
        Activity activity = sActivityRef.get();
        if (activity == null) {
            return;
        }
        View decorView = activity.getWindow().getDecorView();
        View viewNavBarBackground = navBarBackground(decorView);
        if (viewNavBarBackground != null && viewNavBarBackground.getVisibility() != View.GONE) {
            viewNavBarBackground.setVisibility(View.GONE);
        }
        int systemUiVisibility = decorView.getSystemUiVisibility();
        if ((systemUiVisibility & 512) == 0) {
            decorView.setSystemUiVisibility(systemUiVisibility | 512);
        }
    }

    private static int tabStructureSignature(ViewGroup viewGroup) {
        if (viewGroup == null) {
            return 0;
        }
        int iIdentityHashCode = (((((System.identityHashCode(viewGroup) * 31) + viewGroup.getVisibility()) * 31) + viewGroup.getChildCount()) * 31) + (isQqIconOnlyRow(viewGroup) ? 1 : 0);
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View childAt = viewGroup.getChildAt(i);
            int iIdentityHashCode2 = (((iIdentityHashCode * 31) + System.identityHashCode(childAt)) * 31) + childAt.getVisibility();
            ViewGroup.LayoutParams layoutParams = childAt.getLayoutParams();
            int iIdentityHashCode3 = (iIdentityHashCode2 * 31) + System.identityHashCode(layoutParams);
            int i2 = layoutParams == null ? 0 : layoutParams.width * 31;
            if (layoutParams instanceof LinearLayout.LayoutParams) {
                i2 |= ((LinearLayout.LayoutParams) layoutParams).weight == 0.0f ? 0 : 1;
            }
            iIdentityHashCode = (iIdentityHashCode3 * 31) + i2;
            if (childAt instanceof ViewGroup) {
                ViewGroup viewGroup2 = (ViewGroup) childAt;
                iIdentityHashCode = (iIdentityHashCode * 31) + viewGroup2.getChildCount();
                for (int i3 = 0; i3 < viewGroup2.getChildCount(); i3++) {
                    View childAt2 = viewGroup2.getChildAt(i3);
                    iIdentityHashCode = (((iIdentityHashCode * 31) + System.identityHashCode(childAt2)) * 31) + childAt2.getVisibility();
                }
            }
        }
        return iIdentityHashCode;
    }

    private static boolean scheduleTabStructureRefreshIfNeeded(LiquidGlassHostLayout liquidGlassHostLayout) {
        View view = sTabViewRef.get();
        if (!(view instanceof ViewGroup)) {
            return false;
        }
        ViewGroup viewGroupFindTabRow = TabBarBridge.findTabRow((ViewGroup) view);
        if (viewGroupFindTabRow == null || viewGroupFindTabRow.getVisibility() != View.VISIBLE || TabBarBridge.tabCount(viewGroupFindTabRow) == 0) {
            ViewGroup viewGroup = sTabRowRef.get();
            if (viewGroup != null && viewGroup.isAttachedToWindow() && viewGroup.getVisibility() == View.VISIBLE && TabBarBridge.tabCount(viewGroup) > 0) {
                sTabRowEmptySinceMs = 0L;
                return true;
            }
            long jUptimeMillis = SystemClock.uptimeMillis();
            if (sTabRowEmptySinceMs == 0) {
                sTabRowEmptySinceMs = jUptimeMillis;
            }
            return jUptimeMillis - sTabRowEmptySinceMs < TAB_ROW_EMPTY_GIVE_UP_MS;
        }
        sTabRowEmptySinceMs = 0L;
        if (sTabStructureRefreshPosted) {
            return true;
        }
        int iTabStructureSignature = tabStructureSignature(viewGroupFindTabRow);
        if (viewGroupFindTabRow == sTabRowRef.get() && iTabStructureSignature == sTabStructureSignature) {
            return false;
        }
        sTabStructureRefreshPosted = true;
        liquidGlassHostLayout.post(new LiquidGlassInstaller$$ExternalSyntheticLambda3(liquidGlassHostLayout));
        return true;
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void refreshTabStructure(LiquidGlassHostLayout liquidGlassHostLayout) {
        try {
            if (liquidGlassHostLayout == sHostRef.get() && liquidGlassHostLayout.getParent() != null) {
                View view = sTabViewRef.get();
                if (!(view instanceof ViewGroup)) {
                    sTabStructureRefreshPosted = false;
                    return;
                }
                ViewGroup viewGroupFindTabRow = TabBarBridge.findTabRow((ViewGroup) view);
                if (viewGroupFindTabRow != null && viewGroupFindTabRow.getVisibility() == View.VISIBLE && TabBarBridge.tabCount(viewGroupFindTabRow) != 0) {
                    stripSolidBackgrounds(view);
                    disableTabWidgetStrips(view);
                    dropNavReserve(view);
                    ViewGroup.LayoutParams layoutParams = view.getLayoutParams();
                    if (layoutParams != null && sBarHeight > 0) {
                        int i = layoutParams.height;
                        int i2 = sBarHeight;
                        if (i != i2) {
                            layoutParams.height = i2;
                            view.setLayoutParams(layoutParams);
                        }
                    }
                    int iSizeTabRow = sizeTabRow(viewGroupFindTabRow, liquidGlassHostLayout.getResources().getDisplayMetrics().density);
                    if (iSizeTabRow <= 0) {
                        sTabStructureRefreshPosted = false;
                        return;
                    }
                    ViewGroup.LayoutParams layoutParams2 = liquidGlassHostLayout.getLayoutParams();
                    int iShadowPad = iSizeTabRow + (liquidGlassHostLayout.shadowPad() * 2);
                    if (layoutParams2 != null && layoutParams2.width != iShadowPad) {
                        layoutParams2.width = iShadowPad;
                        liquidGlassHostLayout.setLayoutParams(layoutParams2);
                    }
                    sTabRowRef = new WeakReference<>(viewGroupFindTabRow);
                    sTabStructureSignature = tabStructureSignature(viewGroupFindTabRow);
                    View view2 = sDropletRef.get();
                    if (view2 instanceof DropletPanel) {
                        ((DropletPanel) view2).setTabRow(viewGroupFindTabRow);
                    }
                    DropletDragController dropletDragController = sDrag;
                    if (dropletDragController != null) {
                        dropletDragController.setTabRow(viewGroupFindTabRow);
                    }
                    sLastIndex = -1;
                    viewGroupFindTabRow.requestLayout();
                    view.requestLayout();
                    liquidGlassHostLayout.requestLayout();
                    String name = viewGroupFindTabRow.getClass().getName();
                    int childCount = viewGroupFindTabRow.getChildCount();
                    int i3 = layoutParams2 == null ? 0 : layoutParams2.width;
                    LiquidGlassModule.log(4, "tab structure rebound: row=" + name + " children=" + childCount + " hostWidth=" + i3 + " barHeight=" + sBarHeight);
                }
                sTabStructureRefreshPosted = false;
                return;
            }
            sTabStructureRefreshPosted = false;
        } catch (Throwable th) {
            try {
                LiquidGlassModule.logErr("tab structure refresh failed", th);
            } finally {
                sTabStructureRefreshPosted = false;
            }
        }
    }

    private static boolean restoreBarContentHeight(LiquidGlassHostLayout liquidGlassHostLayout) {
        View view = sTabViewRef.get();
        if (view == null) {
            return false;
        }
        boolean z = true;
        boolean z2 = dropNavReserve(view) > 0;
        ViewGroup.LayoutParams layoutParams = view.getLayoutParams();
        if (layoutParams == null || sBarHeight <= 0) {
            z = z2;
        } else {
            int i = layoutParams.height;
            int i2 = sBarHeight;
            if (i != i2) {
                layoutParams.height = i2;
                view.setLayoutParams(layoutParams);
            } else {
                z = z2;
            }
        }
        if (z) {
            view.requestLayout();
            liquidGlassHostLayout.requestLayout();
            LiquidGlassModule.log(4, "bar content height restored after host relayout: " + sBarHeight);
        }
        return z;
    }

    private static void installSelectionWatcher(LiquidGlassHostLayout liquidGlassHostLayout) {
        liquidGlassHostLayout.getViewTreeObserver().addOnPreDrawListener(new LiquidGlassInstaller$$ExternalSyntheticLambda8(liquidGlassHostLayout));
    }

    static /* synthetic */ boolean lambda$installSelectionWatcher$6(LiquidGlassHostLayout liquidGlassHostLayout) {
        int i;
        View view;
        if (liquidGlassHostLayout == sHostRef.get() && liquidGlassHostLayout.isAttachedToWindow()) {
            try {
                keepNavBarClear();
                dropBottomFrostAll();
                holdOwnBarChromeHidden(liquidGlassHostLayout);
            } catch (Throwable th) {
                if (!sKeepFailed) {
                    sKeepFailed = true;
                    LiquidGlassModule.logErr("keepNavBarClear failed", th);
                }
            }
            try {
                if (restoreBarContentHeight(liquidGlassHostLayout)) {
                    return true;
                }
                followBarOffset(liquidGlassHostLayout);
                if (scheduleTabStructureRefreshIfNeeded(liquidGlassHostLayout)) {
                    return true;
                }
                if (LiquidGlassModule.app() == HostApp.QQ) {
                    alignQqTitles(sTabRowRef.get(), sTabViewRef.get());
                }
                maintainScrollerPadding();
                sPageExtent.request();
                maintainDropletGeometry();
                ViewGroup viewGroup = sTabRowRef.get();
                if (LiquidGlassModule.app() == HostApp.WECHAT && ((view = sTabViewRef.get()) == null || !view.isShown() || view.getAlpha() <= 0.0f || liquidGlassHostLayout.getWindowVisibility() != View.VISIBLE)) {
                    if (!sRestoreWeChatSelection) {
                        restoreWeChatSelection(liquidGlassHostLayout);
                    }
                    return true;
                }
                int iVisibleTabSelection = visibleTabSelection(viewGroup);
                if (iVisibleTabSelection >= 0 && (iVisibleTabSelection != (i = sLastIndex) || sRestoreWeChatSelection)) {
                    boolean z = i < 0 || sRestoreWeChatSelection;
                    sRestoreWeChatSelection = false;
                    sLastIndex = iVisibleTabSelection;
                    syncDropletSize(iVisibleTabSelection);
                    DropletDragController dropletDragController = sDrag;
                    if (dropletDragController != null) {
                        dropletDragController.animateToIndex(iVisibleTabSelection, z);
                    }
                    ViewGroup viewGroup2 = sPagerRef.get();
                    if (viewGroup2 != null) {
                        viewGroup2.post(new LiquidGlassInstaller$$ExternalSyntheticLambda7(viewGroup2));
                    }
                }
            } catch (Throwable unused) {
            }
        }
        return true;
    }

    // ColorOS can restore a taller inner TabLayout after ACTION_SEND while
    // QQTabLayout keeps the actual icon height. Correct only overflowing labels.
    private static void alignQqTitles(ViewGroup row, View bar) {
        if (row == null || bar == null || row == bar || bar.getHeight() <= 0) return;
        for (int i = 0; i < row.getChildCount(); i++) {
            View slot = row.getChildAt(i);
            if (slot.getVisibility() != View.VISIBLE) continue;
            TextView label = findTabTitle(slot);
            if (label == null || label.getVisibility() != View.VISIBLE || label.getHeight() <= 0) continue;
            int y = 0;
            View current = label;
            while (current != bar && current.getParent() instanceof View) {
                y += current.getTop();
                current = (View) current.getParent();
                y -= current.getScrollY();
            }
            if (current != bar) continue;
            final int key = 0x7f5a0005;
            Float original = (Float) label.getTag(key);
            float base = original == null ? label.getTranslationY() : original;
            int delta = TabGeometry.labelOffset(bar.getHeight(), y + Math.round(base), label.getHeight());
            if (delta == 0 && original == null) continue;
            if (delta == 0) label.setTag(key, null);
            else if (original == null) {
                label.setTag(key, base);
                if (i == 0) LiquidGlassModule.log(4, "QQ title corrected: bar=" + bar.getHeight()
                        + " row=" + row.getHeight() + " top=" + y + " dy=" + delta);
            }
            if (Math.abs(label.getTranslationY() - base - delta) > .5f) label.setTranslationY(base + delta);
        }
    }

    private static void restoreWeChatSelection(LiquidGlassHostLayout liquidGlassHostLayout) {
        sRestoreWeChatSelection = true;
        DropletDragController dropletDragController = sDrag;
        if (dropletDragController != null) {
            dropletDragController.resetGesture();
        }
        liquidGlassHostLayout.removeCallbacks(sPageBarSettle);
        sPageBarDisagreeSinceMs = 0L;
    }

    static /* synthetic */ void lambda$static$7() {
        LiquidGlassHostLayout liquidGlassHostLayout = sHostRef.get();
        if (liquidGlassHostLayout == null || sPageBarDisagreeSinceMs == 0) {
            return;
        }
        liquidGlassHostLayout.invalidate();
    }

    static int selectedWeChatPage() {
        return sLastIndex;
    }

    private static int visibleTabSelection(ViewGroup viewGroup) {
        ViewGroup viewGroup2 = sPagerRef.get();
        if (LiquidGlassModule.app() == HostApp.WECHAT) {
            int nativeSlot = TabBarBridge.weChatSlot(sTabViewRef.get(), viewGroup);
            if (nativeSlot >= 0) return nativeSlot;
        }
        int iPageSlot = TabBarBridge.pageSlot(viewGroup2, viewGroup);
        if (LiquidGlassModule.app() == HostApp.WECHAT) {
            int iWeChatVisiblePage = TabBarBridge.weChatVisiblePage(viewGroup2, viewGroup);
            if (iWeChatVisiblePage >= 0) {
                return iWeChatVisiblePage;
            }
            if (sRestoreWeChatSelection && viewGroup2 != null && viewGroup2.isLayoutRequested()) {
                return -1;
            }
            if (iPageSlot >= 0) {
                return iPageSlot;
            }
        }
        int iSelectedIndex = TabBarBridge.selectedIndex(viewGroup);
        LiquidGlassHostLayout liquidGlassHostLayout = sHostRef.get();
        if (iPageSlot < 0 || iPageSlot == iSelectedIndex) {
            if (sPageBarDisagreeSinceMs != 0 && liquidGlassHostLayout != null) {
                liquidGlassHostLayout.removeCallbacks(sPageBarSettle);
            }
            sPageBarDisagreeSinceMs = 0L;
            return iSelectedIndex;
        }
        long jUptimeMillis = SystemClock.uptimeMillis();
        long j = sPageBarDisagreeSinceMs;
        if (j == 0) {
            sPageBarDisagreeSinceMs = jUptimeMillis;
            if (liquidGlassHostLayout != null) {
                liquidGlassHostLayout.postDelayed(sPageBarSettle, 266L);
            }
            return iSelectedIndex;
        }
        if (jUptimeMillis - j < 250) {
            return iSelectedIndex;
        }
        if (!sPageWonLogged) {
            sPageWonLogged = true;
            LiquidGlassModule.log(4, "bar still reports tab " + iSelectedIndex + " while page " + iPageSlot + " is on screen; following the page");
        }
        return iPageSlot;
    }

    static /* synthetic */ void lambda$static$8() {
        ViewGroup viewGroup = sPagerRef.get();
        if (viewGroup == null || !viewGroup.isAttachedToWindow()) {
            return;
        }
        extendPagesToBottom(viewGroup);
    }

    private static boolean recognizesTabs(View decor){
        ViewGroup bar=TabBarBridge.locateTabView(decor);
        if(bar==null||!bar.isAttachedToWindow()||!bar.isShown()||bar.getWidth()<=0
                ||!(bar.getParent() instanceof ViewGroup))return false;
        ViewGroup parent=(ViewGroup)bar.getParent();
        ViewGroup row=TabBarBridge.findTabRow(bar);
        return row!=null&&row.getChildCount()>=2&&row.isShown()&&findBackdrop(parent,bar)!=null;
    }

    private static ViewGroup findBackdrop(ViewGroup viewGroup, View view) {
        int width;
        HostApp hostAppApp = LiquidGlassModule.app();
        ViewGroup viewGroup2 = null;
        int i = 0;
        for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
            View childAt = viewGroup.getChildAt(i2);
            if (childAt != view && (childAt instanceof ViewGroup) && childAt.getVisibility() == View.VISIBLE && ((hostAppApp == null || !hostAppApp.isHiddenSibling(childAt.getClass().getName())) && (width = childAt.getWidth() * childAt.getHeight()) > i)) {
                viewGroup2 = (ViewGroup) childAt;
                i = width;
            }
        }
        return viewGroup2;
    }

    private static void stripSolidBackgrounds(View view) {
        if (view.getBackground() != null) {
            view.setBackground(null);
        }
        if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i = 0; i < viewGroup.getChildCount(); i++) {
                View childAt = viewGroup.getChildAt(i);
                if (childAt.getBackground() != null) {
                    childAt.setBackground(null);
                }
                if (childAt instanceof ViewGroup) {
                    ViewGroup viewGroup2 = (ViewGroup) childAt;
                    for (int i2 = 0; i2 < viewGroup2.getChildCount(); i2++) {
                        View childAt2 = viewGroup2.getChildAt(i2);
                        if (childAt2.getBackground() != null) {
                            childAt2.setBackground(null);
                        }
                    }
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void hideOwnBlurLayers(ViewGroup viewGroup, View view) {
        HostApp hostAppApp = LiquidGlassModule.app();
        if (hostAppApp == null || hostAppApp.hiddenSiblings.length == 0) {
            return;
        }
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View childAt = viewGroup.getChildAt(i);
            if (childAt != view && hostAppApp.isHiddenSibling(childAt.getClass().getName())) {
                sBlurLayerRef = new WeakReference<>(childAt);
                if (childAt.getVisibility() != View.GONE) {
                    childAt.setVisibility(View.GONE);
                    LiquidGlassModule.log(4, "hid the app's own blur layer: " + childAt.getClass().getName());
                }
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void showOwnBlurLayers(ViewGroup viewGroup) {
        HostApp hostAppApp = LiquidGlassModule.app();
        if (hostAppApp == null || hostAppApp.hiddenSiblings.length == 0) {
            return;
        }
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View childAt = viewGroup.getChildAt(i);
            if (childAt.getVisibility() == View.GONE && hostAppApp.isHiddenSibling(childAt.getClass().getName())) {
                childAt.setVisibility(View.VISIBLE);
            }
        }
    }

    private static void hideBarHairline(ViewGroup viewGroup, View view) {
        int iMax = Math.max(2, Math.round(viewGroup.getResources().getDisplayMetrics().density * 1.5f));
        for (int i = 0; i < viewGroup.getChildCount(); i++) {
            View childAt = viewGroup.getChildAt(i);
            if (childAt != view && childAt.getVisibility() == View.VISIBLE && !(childAt instanceof ViewGroup) && childAt.getHeight() > 0 && childAt.getHeight() <= iMax && childAt.getWidth() >= viewGroup.getWidth() * 0.9f && childAt.getBackground() != null) {
                childAt.setVisibility(View.GONE);
                sHairlineRef = new WeakReference<>(childAt);
                LiquidGlassModule.log(4, "hid the bar's " + childAt.getHeight() + "px hairline");
            }
        }
    }

    private static void disableTabWidgetStrips(View view) {
        if (view instanceof TabWidget) {
            TabWidget tabWidget = (TabWidget) view;
            tabWidget.setStripEnabled(false);
            tabWidget.setDividerDrawable((Drawable) null);
        }
    }

    private static int contentBarHeight(ViewGroup viewGroup, int i) {
        if (viewGroup == null || i <= 0) {
            return i;
        }
        int iMin = Integer.MAX_VALUE;
        int iMax = 0;
        for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
            View childAt = viewGroup.getChildAt(i2);
            if (childAt.getVisibility() == View.VISIBLE) {
                int[] iArr = {Integer.MAX_VALUE, 0};
                leafBounds(childAt, 0, iArr);
                if (iArr[0] < iArr[1]) {
                    int top = viewGroup.getTop() + childAt.getTop();
                    iMin = Math.min(iMin, iArr[0] + top);
                    iMax = Math.max(iMax, top + iArr[1]);
                }
            }
        }
        if (iMin == Integer.MAX_VALUE || iMax <= iMin) {
            return i;
        }
        int i3 = iMax + iMin;
        LiquidGlassModule.log(4, "bar height: content " + iMin + ".." + iMax + " -> " + i3 + " (bar reports " + i + ")");
        return (i3 <= 0 || i3 >= i) ? i : i3;
    }

    private static void leafBounds(View view, int i, int[] iArr) {
        if (view.getVisibility() != View.VISIBLE) {
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup viewGroup = (ViewGroup) view;
            for (int i2 = 0; i2 < viewGroup.getChildCount(); i2++) {
                View childAt = viewGroup.getChildAt(i2);
                leafBounds(childAt, childAt.getTop() + i, iArr);
            }
            return;
        }
        if (view.getWidth() <= 0 || view.getHeight() <= 0) {
            return;
        }
        iArr[0] = Math.min(iArr[0], i);
        iArr[1] = Math.max(iArr[1], i + view.getHeight());
    }

    private static int dropNavReserve(View view) {
        int paddingBottom = view.getPaddingBottom();
        if (paddingBottom <= 0) {
            return 0;
        }
        view.setPadding(view.getPaddingLeft(), view.getPaddingTop(), view.getPaddingRight(), 0);
        LiquidGlassModule.log(4, "dropped the bar's " + paddingBottom + "px navigation reserve");
        return paddingBottom;
    }

    private static boolean extendUnderNavBar(Context context) {
        if (Build.VERSION.SDK_INT < 30 || LiquidGlassModule.app() == HostApp.QQ) {
            return false;
        }
        try {
            Activity activityActivityOf = activityOf(context);
            if (activityActivityOf == null) {
                activityActivityOf = sActivityRef.get();
            }
            if (activityActivityOf == null) {
                LiquidGlassModule.log(5, "no Activity for the window, bottom strip stays blank");
                return false;
            }
            Window window = activityActivityOf.getWindow();
            View decorView = window.getDecorView();
            boolean z = !Boolean.TRUE.equals(decorView.getTag(EDGE_TAG_KEY));
            window.setNavigationBarColor(0);
            window.setNavigationBarContrastEnforced(false);
            WindowInsetsController insetsController = window.getInsetsController();
            if (insetsController != null) {
                insetsController.setSystemBarsAppearance(isNight(context) ? 0 : WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS,
                        WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS);
            }
            decorView.setSystemUiVisibility(decorView.getSystemUiVisibility() | 512);
            if (z) {
                decorView.setTag(EDGE_TAG_KEY, Boolean.TRUE);
                decorView.setOnApplyWindowInsetsListener(new LiquidGlassInstaller$$ExternalSyntheticLambda4());
                LiquidGlassModule.log(4, "window extended under the navigation bar, inset=" + navInset(decorView));
            }
            decorView.requestApplyInsets();
            return true;
        } catch (Throwable th) {
            LiquidGlassModule.logErr("could not extend under the nav bar", th);
            return false;
        }
    }

    // This listener is registered only after extendUnderNavBar checks the SDK.
    @TargetApi(30)
    static /* synthetic */ WindowInsets lambda$extendUnderNavBar$9(View view, WindowInsets windowInsets) {
        int iRememberNavigationInset = rememberNavigationInset(windowInsets);
        LiquidGlassHostLayout liquidGlassHostLayout = sHostRef.get();
        if (liquidGlassHostLayout != null && liquidGlassHostLayout.getRootView() == view.getRootView()) {
            syncHostBottomInset(liquidGlassHostLayout, iRememberNavigationInset);
        }
        return view.onApplyWindowInsets(new WindowInsets.Builder(windowInsets).setInsets(WindowInsets.Type.navigationBars(), Insets.NONE).build());
    }

    private static void watchBottomInset(LiquidGlassHostLayout liquidGlassHostLayout, ViewGroup viewGroup) {
        viewGroup.addOnLayoutChangeListener(new LiquidGlassInstaller$$ExternalSyntheticLambda11(viewGroup));
        liquidGlassHostLayout.getViewTreeObserver().addOnWindowFocusChangeListener(new LiquidGlassInstaller$$ExternalSyntheticLambda12());
    }

    static /* synthetic */ void lambda$watchBottomInset$10(ViewGroup viewGroup, View view, int i, int i2, int i3, int i4, int i5, int i6, int i7, int i8) {
        extendPagesToBottom(viewGroup);
        keepNavBarClear();
    }

    static /* synthetic */ void lambda$watchBottomInset$11(boolean z) {
        Activity activity;
        if (z && (activity = sActivityRef.get()) != null) {
            reassertBottom(activity);
        }
    }

    private static void reassertBottom(Activity activity) {
        ViewGroup viewGroup;
        if (extendUnderNavBar(activity) && (viewGroup = sPagerRef.get()) != null) {
            viewGroup.post(new LiquidGlassInstaller$$ExternalSyntheticLambda14(viewGroup));
            viewGroup.postDelayed(new LiquidGlassInstaller$$ExternalSyntheticLambda15(viewGroup), 400L);
        }
    }

    private static Activity activityOf(Context context) {
        while (context instanceof ContextWrapper) {
            if (context instanceof Activity) {
                return (Activity) context;
            }
            context = ((ContextWrapper) context).getBaseContext();
        }
        return null;
    }

    private static int navInset(View view) {
        try {
            WindowInsets rootWindowInsets = view.getRootWindowInsets();
            if (rootWindowInsets == null) {
                return 0;
            }
            return navigationInset(rootWindowInsets);
        } catch (Throwable unused) {
            return 0;
        }
    }

    private static int rememberNavigationInset(View view) {
        int iNavInset = navInset(view);
        if (iNavInset > 0) {
            sNavigationInset = iNavInset;
        }
        return iNavInset > 0 ? iNavInset : sNavigationInset;
    }

    private static int rememberNavigationInset(WindowInsets windowInsets) {
        int iNavigationInset = navigationInset(windowInsets);
        if (iNavigationInset > 0 || sNavigationInset == 0) {
            sNavigationInset = iNavigationInset;
        }
        return iNavigationInset > 0 ? iNavigationInset : sNavigationInset;
    }

    private static int navigationInset(WindowInsets windowInsets) {
        if (Build.VERSION.SDK_INT >= 30) {
            return windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom;
        }
        return windowInsets.getSystemWindowInsetBottom();
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void syncHostBottomInset(LiquidGlassHostLayout liquidGlassHostLayout, int i) {
        ViewGroup.LayoutParams layoutParams = liquidGlassHostLayout.getLayoutParams();
        if (layoutParams instanceof FrameLayout.LayoutParams) {
            FrameLayout.LayoutParams layoutParams2 = (FrameLayout.LayoutParams) layoutParams;
            if(liquidGlassHostLayout==sHostRef.get())sBarNavigationReserve=Math.max(0,i);
            int iRound=TabGeometry.homeBottomMargin(GlassConfig.barOffsetDp,
                    liquidGlassHostLayout.getResources().getDisplayMetrics().density,liquidGlassHostLayout.shadowPad(),i);
            if (layoutParams2.bottomMargin == iRound) {
                return;
            }
            layoutParams2.bottomMargin = iRound;
            liquidGlassHostLayout.setLayoutParams(layoutParams2);
            LiquidGlassModule.log(4, "pill bottom anchor refreshed: inset=" + i + " margin=" + iRound);
        }
    }

    static void refreshBarOffset(){
        LiquidGlassHostLayout host=sHostRef.get();
        if(host==null||!host.isAttachedToWindow())return;
        int inset=LiquidGlassModule.app()==HostApp.QQ?rememberNavigationInset(host):sBarNavigationReserve;
        syncHostBottomInset(host,inset);
        host.postInvalidateOnAnimation();
        // Recompute scroll/pager clearance after the host uses its new margin.
        // Other native animation and indicator coordinates are untouched.
        sPageExtent.request();
    }

    static void invalidateAppearance() {
        LiquidGlassHostLayout liquidGlassHostLayout = sHostRef.get();
        if (liquidGlassHostLayout != null) {
            liquidGlassHostLayout.postInvalidate();
        }
        View view = sDropletRef.get();
        if (view != null) {
            view.postInvalidate();
        }
    }

    private static boolean isNight(Context context) {
        return (context.getResources().getConfiguration().uiMode & 48) == 32;
    }

    private static void attachRenderer(Context context, LiquidGlassHostLayout liquidGlassHostLayout, ViewGroup viewGroup, float f) {
        if (Build.VERSION.SDK_INT < 31) {
            LiquidGlassModule.log(4, "SDK < 31, staying on the legacy frost path");
            return;
        }
        try {
            boolean zIsNight = isNight(context);
            LiquidGlassPanel liquidGlassPanel = new LiquidGlassPanel(context, viewGroup, f, zIsNight);
            liquidGlassHostLayout.addView(liquidGlassPanel, 0, new FrameLayout.LayoutParams(-1, -1));
            DropletPanel dropletPanel = new DropletPanel(context, viewGroup, sTabRowRef.get(), f, zIsNight);
            dropletPanel.setVisibility(View.INVISIBLE);
            liquidGlassHostLayout.addView(dropletPanel, new FrameLayout.LayoutParams(0, 0, 51));
            liquidGlassHostLayout.setIndicator(dropletPanel);
            sDropletRef = new WeakReference<>(dropletPanel);
            liquidGlassHostLayout.setClipChildren(false);
            liquidGlassHostLayout.setClipToPadding(false);
            sGlassRef = new WeakReference<>(liquidGlassPanel);
            liquidGlassHostLayout.setGlassTuner(new AnonymousClass3(liquidGlassPanel, dropletPanel));
            ViewGroup viewGroup2 = sTabRowRef.get();
            if (viewGroup2 != null) {
                DropletDragController dropletDragController = new DropletDragController(dropletPanel, viewGroup2);
                sDrag = dropletDragController;
                dropletDragController.setPill(liquidGlassPanel);
                sDrag.setHost(liquidGlassHostLayout);
                liquidGlassHostLayout.setDragHandler(sDrag);
            }
            LiquidGlassModule.log(4, "renderer=KernelSU-style glass (saturation+blur" + (liquidGlassPanel.hasLens() ? "+SDF refraction)" : ", no lens)") + " drag=" + (viewGroup2 != null));
        } catch (Throwable th) {
            LiquidGlassModule.logErr("glass renderer unavailable", th);
            HostDiagnostics.record(liquidGlassHostLayout, DiagnosticEvent.RENDER);
        }
    }

    /* JADX INFO: renamed from: io.github.liuran001.mmliquidglass.LiquidGlassInstaller$3, reason: invalid class name */
    private static final class AnonymousClass3 implements LiquidGlassHostLayout.GlassTuner {
        final /* synthetic */ DropletPanel val$droplet;
        final /* synthetic */ LiquidGlassPanel val$glass;

        AnonymousClass3(LiquidGlassPanel liquidGlassPanel, DropletPanel dropletPanel) {
            this.val$glass = liquidGlassPanel;
            this.val$droplet = dropletPanel;
        }

        @Override // io.github.liuran001.mmliquidglass.LiquidGlassHostLayout.GlassTuner
        public void onSize(int i, int i2, float f) {
            this.val$glass.invalidate();
        }

        @Override // io.github.liuran001.mmliquidglass.LiquidGlassHostLayout.GlassTuner
        public void onTheme(boolean z) {
            this.val$glass.setTheme(z);
            this.val$droplet.setTheme(z);
        }
    }

    private static int resolveTabSlot(int i) {
        ViewGroup viewGroup = sTabRowRef.get();
        int iSelectedIndex = TabBarBridge.selectedIndex(viewGroup);
        return iSelectedIndex >= 0 ? iSelectedIndex : TabBarBridge.slotForIndex(viewGroup, i);
    }

    static void onTabChanged(View view, int i) {
        GlassConfig.load(view.getContext());
        if (!GlassConfig.floatingTabs) return;
        LiquidGlassHostLayout liquidGlassHostLayout = sHostRef.get();
        if (liquidGlassHostLayout != null && !liquidGlassHostLayout.isAttachedToWindow()) {
            resetState();
            liquidGlassHostLayout = null;
        }
        if (liquidGlassHostLayout == null || liquidGlassHostLayout.getParent() == null || view.getParent() != liquidGlassHostLayout) {
            if (!(view instanceof ViewGroup) || view.getParent() == null) {
                return;
            }
            view.post(new LiquidGlassInstaller$$ExternalSyntheticLambda1(view, i));
            return;
        }
        if (LiquidGlassModule.app() == HostApp.WECHAT) {
            liquidGlassHostLayout.postInvalidateOnAnimation();
        } else {
            liquidGlassHostLayout.post(new LiquidGlassInstaller$$ExternalSyntheticLambda2(liquidGlassHostLayout, i));
        }
    }

    static /* synthetic */ void lambda$onTabChanged$14(View view, int i) {
        if (!GlassConfig.floatingTabs || !view.isAttachedToWindow()) return;
        Activity activity = sActivityRef.get();
        if (activity != null && view.getRootView() != activity.getWindow().getDecorView()) return;
        try {
            install((ViewGroup) view);
            syncDropletSize(resolveTabSlot(i));
        } catch (Throwable th) {
            LiquidGlassModule.logErr("install from setTo failed", th);
            HostDiagnostics.record(view, DiagnosticEvent.INSTALL);
        }
    }

    static /* synthetic */ void lambda$onTabChanged$15(LiquidGlassHostLayout liquidGlassHostLayout, int i) {
        int iResolveTabSlot;
        if (!scheduleTabStructureRefreshIfNeeded(liquidGlassHostLayout) && (iResolveTabSlot = resolveTabSlot(i)) >= 0) {
            syncDropletSize(iResolveTabSlot);
            DropletDragController dropletDragController = sDrag;
            if (dropletDragController != null) {
                dropletDragController.animateToIndex(iResolveTabSlot, false);
            }
        }
    }

    /* JADX INFO: Access modifiers changed from: private */
    public static void syncDropletSize(int i) {
        View viewTabAt;
        int paddingTop;
        int height;
        try {
            View view = sDropletRef.get();
            ViewGroup viewGroup = sTabRowRef.get();
            LiquidGlassHostLayout liquidGlassHostLayout = sHostRef.get();
            if (view == null || viewGroup == null || liquidGlassHostLayout == null || i < 0 || (viewTabAt = TabBarBridge.tabAt(viewGroup, i)) == null || viewTabAt.getWidth() == 0 || (height = liquidGlassHostLayout.getHeight() - liquidGlassHostLayout.getPaddingBottom()) <= (paddingTop = liquidGlassHostLayout.getPaddingTop())) {
                return;
            }
            int[] iArr = sPos;
            if (ViewGeom.positionIn(viewTabAt, liquidGlassHostLayout, iArr)) {
                int width = (liquidGlassHostLayout.getWidth() - liquidGlassHostLayout.getPaddingLeft()) - liquidGlassHostLayout.getPaddingRight();
                int iIndicatorInset = liquidGlassHostLayout.indicatorInset();
                int i2 = iIndicatorInset * 2;
                int iMin = Math.min(viewTabAt.getWidth(), width - i2);
                int i3 = (height - paddingTop) - i2;
                if (iMin > 0 && i3 > 0) {
                    int i4 = iIndicatorInset + paddingTop;
                    ViewGroup.LayoutParams layoutParams = view.getLayoutParams();
                    if (layoutParams.width != iMin || layoutParams.height != i3) {
                        layoutParams.width = iMin;
                        layoutParams.height = i3;
                        view.setLayoutParams(layoutParams);
                    }
                    float f = i4 - paddingTop;
                    sDropletBaseY = f;
                    view.setTranslationY(f);
                    view.setVisibility(View.VISIBLE);
                    DropletDragController dropletDragController = sDrag;
                    if (dropletDragController != null) {
                        dropletDragController.refreshLayout();
                    }
                    sDropletGeometryKey = dropletGeometryKey(liquidGlassHostLayout, viewTabAt);
                    if (sDropletLogged) {
                        return;
                    }
                    sDropletLogged = true;
                    LiquidGlassModule.log(4, "droplet placed: tab=" + iArr[0] + "," + iArr[1] + " size=" + iMin + "x" + i3 + " pill=" + paddingTop + ".." + height + " hostPad=" + liquidGlassHostLayout.getPaddingLeft() + "," + liquidGlassHostLayout.getPaddingTop() + " tabH=" + viewTabAt.getHeight());
                }
            }
        } catch (Throwable th) {
            LiquidGlassModule.logErr("droplet sizing failed", th);
        }
    }

    private static int dropletGeometryKey(LiquidGlassHostLayout liquidGlassHostLayout, View view) {
        return (((((((view.getWidth() * 131) + view.getHeight()) * 131) + sPos[1]) * 131) + liquidGlassHostLayout.getWidth()) * 131) + liquidGlassHostLayout.getHeight();
    }

    private static void maintainDropletGeometry() {
        View viewTabAt;
        if (sLastIndex < 0 || sDropletRef.get() == null) {
            return;
        }
        ViewGroup viewGroup = sTabRowRef.get();
        LiquidGlassHostLayout liquidGlassHostLayout = sHostRef.get();
        if (viewGroup == null || liquidGlassHostLayout == null || (viewTabAt = TabBarBridge.tabAt(viewGroup, sLastIndex)) == null || !ViewGeom.positionIn(viewTabAt, liquidGlassHostLayout, sPos) || dropletGeometryKey(liquidGlassHostLayout, viewTabAt) == sDropletGeometryKey) {
            return;
        }
        syncDropletSize(sLastIndex);
    }
}
