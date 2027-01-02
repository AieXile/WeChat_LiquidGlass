package io.github.liuran001.mmliquidglass;

import android.view.View;
import android.view.ViewGroup;

final class WeChatLayout {
    private WeChatLayout() {}

    static int id(View v, String name) {
        return v.getResources().getIdentifier(name, "id", HostApp.WECHAT.pkg);
    }

    static boolean night(View v) {
        return (v.getResources().getConfiguration().uiMode & 48) == 32;
    }

    // LauncherUI keeps the chat visible underneath its full-screen media viewer.
    // Check only siblings drawn above the chat, including ones added after attach.
    static boolean coveredByPreview(View chat) {
        if (!(chat.getParent() instanceof ViewGroup)) return false;
        ViewGroup host = (ViewGroup) chat.getParent();
        for (int i = host.getChildCount() - 1; i >= 0; i--) {
            View layer = host.getChildAt(i);
            if (layer == chat) break;
            // A visible viewer can start at alpha zero and fade on the render thread.
            if (layer.getVisibility() == View.VISIBLE
                    && layer.getClass().getName().equals("com.tencent.mm.ui.vas.launcher.VASRootLayout")) {
                return true;
            }
        }
        return false;
    }

    // The same child is sve / sw9 / sxq on CN 3200 / 3220 / 3240. Match the
    // sibling of the speech controls, not an id that also exists on other pages.
    static View speechFade(View field, View input) {
        if (input == null) return null;
        for (View v = input; v != field && v.getParent() instanceof ViewGroup;) {
            ViewGroup parent = (ViewGroup) v.getParent();
            if (parent.getChildCount() == 2 && parent.getChildAt(1) == v) {
                View first = parent.getChildAt(0);
                if ("com.tencent.mm.ui.widget.RoundedCornerFrameLayout".equals(first.getClass().getName())) {
                    return first;
                }
            }
            v = parent;
        }
        return null;
    }

    static int chatTopInset(View root, View scroll, boolean hasHeader) {
        if (!hasHeader || android.os.Build.VERSION.SDK_INT < 31) return 0;
        int above = scroll != null && scroll.getParent() instanceof View parent ? Math.max(0, parent.getTop()) : 0;
        if (root != null && root.getTop() > 0) {
            int[] pos = new int[2]; root.getLocationInWindow(pos);
            above += Math.max(0, pos[1]);
        }
        return above;
    }

    static View unique(View root, String className) {
        View[] match = new View[1];
        return collect(root, className, match) ? match[0] : null;
    }

    private static boolean collect(View view, String name, View[] found) {
        if (view.getClass().getName().equals(name)) {
            if (found[0] != null) return false;
            found[0] = view;
        }
        if (view instanceof ViewGroup) {
            ViewGroup group = (ViewGroup) view;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (!collect(group.getChildAt(i), name, found)) return false;
            }
        }
        return true;
    }
}
