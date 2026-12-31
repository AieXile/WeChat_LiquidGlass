package io.github.liuran001.mmliquidglass;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.os.Build;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.RelativeLayout;
import android.widget.TextView;
import java.util.IdentityHashMap;
import java.util.Map;

// The settings fragment owns this row. Never register it in the home installer's static state.
final class QQPreview implements View.OnAttachStateChangeListener, ViewTreeObserver.OnGlobalLayoutListener {
    private static final int TAG = 0x7f5a0005;
    private final ViewGroup list, section;
    private final LinearLayout column, row;
    private final ViewGroup.LayoutParams original;
    private final Drawable sectionBg, columnBg;
    private final Map<View, Integer> nativeWidths = new IdentityHashMap<>();
    private final LiquidGlassHostLayout host;
    private final float density;
    private DropletPanel indicator;

    static void update(ViewGroup list) {
        QQPreview preview = null;
        try {
            preview = (QQPreview) list.getTag(TAG);
            if (preview != null) {
                if (!GlassConfig.floatingTabs) preview.restore();
                else preview.host.invalidate();
                return;
            }
            if (!GlassConfig.floatingTabs || !list.isAttachedToWindow()) return;
            LinearLayout row = findRow(list);
            if (row == null) {
                HostDiagnostics.record(list, DiagnosticEvent.PREVIEW_ERROR);
                return;
            }
            preview = new QQPreview(list, row);
            preview.attach();
            HostDiagnostics.record(row, DiagnosticEvent.QQ_PREVIEW);
        } catch (RuntimeException | LinkageError e) {
            if (preview != null) preview.restore();
            HostDiagnostics.record(list, DiagnosticEvent.PREVIEW_ERROR);
            LiquidGlassModule.logErr("QQ preview unavailable", e);
        }
    }

    // NewBottomTabSettingFragment supplies the horizontal LinearLayout to bottomtab.b.
    // Match only the unique sibling section with the preview caption and icon/title pairs.
    private static LinearLayout findRow(ViewGroup list) {
        if (!(list.getParent() instanceof FrameLayout)) return null;
        FrameLayout root = (FrameLayout) list.getParent();
        LinearLayout found = null;
        for (int i = 0; i < root.getChildCount(); i++) {
            View child = root.getChildAt(i);
            if (!(child instanceof RelativeLayout)) continue;
            RelativeLayout parent = (RelativeLayout) child;
            if (parent.getChildCount() != 1 || !(parent.getChildAt(0) instanceof LinearLayout)) continue;
            LinearLayout column = (LinearLayout) parent.getChildAt(0);
            if (column.getOrientation() != LinearLayout.VERTICAL || column.getChildCount() != 3
                    || !(column.getChildAt(0) instanceof ImageView) || !(column.getChildAt(1) instanceof TextView)
                    || !"预览".contentEquals(((TextView) column.getChildAt(1)).getText())
                    || !(column.getChildAt(2) instanceof LinearLayout)) continue;
            LinearLayout row = (LinearLayout) column.getChildAt(2);
            if (row.getOrientation() != LinearLayout.HORIZONTAL || TabBarBridge.tabCount(row) < 3
                    || TabBarBridge.tabCount(row) > 5) continue;
            for (int j = 0; j < row.getChildCount(); j++) {
                View item = row.getChildAt(j);
                if (item.getVisibility() == View.GONE) continue;
                if (!(item instanceof LinearLayout)) return null;
                LinearLayout tab = (LinearLayout) item;
                if (tab.getChildCount() != 2 || !(tab.getChildAt(0) instanceof ImageView)
                        || !(tab.getChildAt(1) instanceof TextView)) return null;
            }
            if (found != null) return null;
            found = row;
        }
        return found;
    }

    private QQPreview(ViewGroup list, LinearLayout row) {
        this.list = list;
        this.row = row;
        column = (LinearLayout) row.getParent();
        section = (ViewGroup) column.getParent();
        original = row.getLayoutParams();
        sectionBg = section.getBackground();
        columnBg = column.getBackground();
        Context context = list.getContext();
        density = context.getResources().getDisplayMetrics().density;
        host = new LiquidGlassHostLayout(context, list, row);
        host.setupShadow(density);
        host.setSettingsPreview();
        host.setClipChildren(false);
        host.setClipToPadding(false);
    }

    private void attach() {
        if (Build.VERSION.SDK_INT >= 31) addGlass();
        int inset = host.indicatorInset();
        FrameLayout.LayoutParams tabs = new FrameLayout.LayoutParams(-1, -1, Gravity.CENTER);
        tabs.setMargins(inset, 0, inset, 0);
        LinearLayout.LayoutParams size = new LinearLayout.LayoutParams(width(), Math.round(54 * density) + 2 * host.shadowPad());
        size.gravity = Gravity.CENTER_HORIZONTAL;
        // The 14 dp shadow already provides the gap below the native caption.
        size.topMargin = -Math.round(10 * density);
        fitItems(size.width - 2 * (host.shadowPad() + inset));
        column.removeView(row);
        host.addView(row, tabs);
        column.addView(host, 2, size);
        section.setBackground(null);
        column.setBackground(null);
        list.setTag(TAG, this);
        list.addOnAttachStateChangeListener(this);
        list.getViewTreeObserver().addOnGlobalLayoutListener(this);
        host.attach();
    }

    @android.annotation.TargetApi(31)
    private void addGlass() {
        Context context = list.getContext();
        boolean dark = GlassDialog.night(context);
        LiquidGlassPanel glass = new LiquidGlassPanel(context, list, density, dark);
        indicator = new DropletPanel(context, list, row, density, dark);
        host.addView(glass, new FrameLayout.LayoutParams(-1, -1));
        host.addView(indicator, new FrameLayout.LayoutParams(0, 0, Gravity.TOP | Gravity.START));
        host.setIndicator(indicator);
        host.setGlassTuner(new LiquidGlassHostLayout.GlassTuner() {
            @Override public void onSize(int w, int h, float radius) { glass.invalidate(); }
            @Override public void onTheme(boolean night) {
                glass.setTheme(night);
                indicator.setTheme(night);
            }
        });
    }

    private int width() {
        return Math.round(list.getWidth() * GlassConfig.BAR_WIDTH_FRACTION) + 2 * host.shadowPad();
    }

    private void fitItems(int available) {
        int count = TabBarBridge.tabCount(row);
        if (count < 1 || available < count) return;
        int cell = available / count;
        for (int i = 0; i < row.getChildCount(); i++) {
            View item = row.getChildAt(i);
            if (item.getVisibility() == View.GONE) continue;
            ViewGroup.LayoutParams params = item.getLayoutParams();
            if (params.width != cell) {
                nativeWidths.putIfAbsent(item, params.width);
                params.width = cell;
                item.setLayoutParams(params);
            }
        }
    }

    @Override public void onGlobalLayout() {
        if (host.getParent() != column) return;
        if (host.getLayoutParams().width != width()) {
            host.getLayoutParams().width = width();
            host.requestLayout();
        }
        fitItems(row.getWidth());
        View tab = TabBarBridge.tabAt(row, 0);
        if (indicator == null || tab == null || tab.getWidth() == 0) return;
        int inset = host.indicatorInset();
        ViewGroup.LayoutParams params = indicator.getLayoutParams();
        int h = row.getHeight() - 2 * inset;
        if (h > 0 && (params.width != tab.getWidth() || params.height != h)) {
            params.width = tab.getWidth();
            params.height = h;
            indicator.setLayoutParams(params);
        }
        indicator.setTranslationX(inset);
        indicator.setTranslationY(inset);
    }

    @Override public void onViewAttachedToWindow(View v) {}
    @Override public void onViewDetachedFromWindow(View v) { restore(); }

    private void restore() {
        list.setTag(TAG, null);
        list.removeOnAttachStateChangeListener(this);
        ViewTreeObserver observer = list.getViewTreeObserver();
        if (observer.isAlive()) observer.removeOnGlobalLayoutListener(this);
        host.animate().cancel();
        host.detach();
        int count = TabBarBridge.tabCount(row);
        for (Map.Entry<View, Integer> entry : nativeWidths.entrySet()) {
            View item = entry.getKey();
            if (item.getParent() != row) continue;
            ViewGroup.LayoutParams params = item.getLayoutParams();
            int saved = entry.getValue();
            params.width = saved > 0 && count > 0 && list.getWidth() > 0 ? list.getWidth() / count : saved;
            item.setLayoutParams(params);
        }
        nativeWidths.clear();
        if (row.getParent() == host) host.removeView(row);
        if (host.getParent() == column) column.removeView(host);
        if (row.getParent() == null) column.addView(row, Math.min(2, column.getChildCount()), original);
        section.setBackground(sectionBg);
        column.setBackground(columnBg);
    }
}
