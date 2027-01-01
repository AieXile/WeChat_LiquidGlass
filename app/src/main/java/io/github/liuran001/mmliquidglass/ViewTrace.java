package io.github.liuran001.mmliquidglass;

import android.content.res.Resources;
import android.view.View;
import android.view.ViewGroup;
import android.widget.AbsListView;
import java.util.WeakHashMap;

// Snapshot only a known control surface, once per attachment. Never read
// labels, descriptions, tags, editable values, image data or accessibility text.
final class ViewTrace {
    private static final WeakHashMap<View, DiagnosticEvent> seen = new WeakHashMap<>();
    private ViewTrace() {}

    static void capture(View root, DiagnosticEvent event) {
        if (root == null || seen.get(root) == event) return;
        try {
            LayoutTrace<View> trace = read(root, event);
            publish(root, event, trace);
        } catch (RuntimeException | LinkageError ignored) { }
    }

    static void publish(View root, DiagnosticEvent event, LayoutTrace<View> trace) {
        seen.put(root, event);
        HostDiagnostics.record(root, event, trace.report(root.getResources().getDisplayMetrics().densityDpi));
    }

    static LayoutTrace<View> read(View root, DiagnosticEvent event) {
        LayoutTrace<View> trace = new LayoutTrace<>();
        visit(trace, root, -1, 0, event);
        return trace;
    }

    private static void visit(LayoutTrace<View> trace, View v, int parent, int depth, DiagnosticEvent event) {
        int max = event == DiagnosticEvent.TABS_TREE || event == DiagnosticEvent.SETTINGS_TREE ? 48 : LayoutTrace.MAX_NODES;
        if (trace.nodes.size() >= max || depth > 20) { trace.limited = true; return; }
        String type = v.getClass().getName();
        String id = null;
        if (v.getId() != View.NO_ID) {
            try { id = v.getResources().getResourceEntryName(v.getId()); }
            catch (Resources.NotFoundException ignored) { }
        }
        int index = trace.nodes.size();
        trace.add(v, parent, type, id, v.getLeft(), v.getTop(), v.getWidth(), v.getHeight(), v.getVisibility());
        if (!(v instanceof ViewGroup) || LayoutTrace.PANEL.equals(type) || type.equals(QQChatLayout.LIST)
                || type.contains("AIOBackground") || type.contains("WebView")) return;
        if (!(depth == 0 && event == DiagnosticEvent.SETTINGS_TREE)) {
            if (v instanceof AbsListView) return;
            for (Class<?> c = v.getClass(); c != null; c = c.getSuperclass()) {
                String name = c.getName();
                if (name.endsWith("RecyclerView") || name.endsWith("RecycleView")) return;
            }
        }
        ViewGroup group = (ViewGroup) v;
        // Search from the end on the home page so bottom navigation precedes page content.
        int size = group.getChildCount();
        for (int i = 0; i < size; i++) {
            if (trace.nodes.size() >= max) { trace.limited = true; break; }
            int child = event == DiagnosticEvent.TABS_TREE ? size - 1 - i : i;
            visit(trace, group.getChildAt(child), index, depth + 1, event);
        }
    }
}
