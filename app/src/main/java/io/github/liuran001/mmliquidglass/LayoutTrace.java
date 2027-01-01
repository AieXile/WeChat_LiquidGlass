package io.github.liuran001.mmliquidglass;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

// Only class/resource identifiers and geometry cross the reporting boundary.
// The live objects are held just for the duration of one UI-thread traversal.
final class LayoutTrace<V> {
    static final int MAX_NODES = 128, MAX_DETAIL = 7600;
    private static final Pattern NAME = Pattern.compile("[a-zA-Z_0-9.$]+");
    static final String PANEL = "com.tencent.mm.pluginsdk.ui.chat.ChatFooterBottom";
    static final String EDIT = "com.tencent.mm.ui.widget.cedit.api.MMFlexEditText";
    static final String IMAGE = "com.tencent.mm.ui.widget.imageview.WeImageButton";
    private static final String LINE = "android.widget.LinearLayout";
    private static final String REL = "android.widget.RelativeLayout";
    private static final String BUTTON = "android.widget.Button";

    static final class Node<V> {
        final V view;
        final int parent;
        final String type, id;
        Node(V view, int parent, String type, String id) {
            this.view = view;
            this.parent = parent;
            this.type = type;
            this.id = id;
        }
    }

    final List<Node<V>> nodes = new ArrayList<>();
    private final StringBuilder data = new StringBuilder();
    boolean limited;
    private boolean clipped;

    static String name(String s) {
        return s != null && s.length() <= 128 && NAME.matcher(s).matches() ? s : "-";
    }

    void add(V view, int parent, String type, String id, int x, int y, int w, int h, int visibility) {
        if (nodes.size() >= MAX_NODES) { limited = true; return; }
        int n = nodes.size();
        Node<V> node = new Node<>(view, parent, name(type), name(id));
        nodes.add(node);
        if (clipped) return;
        String shortType = node.type.startsWith("android.widget.") ? node.type.substring(15) : node.type;
        String line = "|" + n + "/" + parent + " " + shortType + "#" + node.id
                + " " + x + "," + y + " " + w + "x" + h + (visibility == 0 ? "" : " v" + visibility);
        if (data.length() + line.length() > MAX_DETAIL - 160) clipped = true;
        else data.append(line);
    }

    String report(int dpi) {
        return "LG1 dpi=" + dpi + " nodes=" + nodes.size() + (limited || clipped ? " 截断" : "")
                + " 序号/父 类#资源 x,y 宽x高 v4隐藏 v8移除" + data;
    }

    private boolean is(int i, String type) {
        return i >= 0 && i < nodes.size() && type.equals(nodes.get(i).type);
    }

    private int up(int i) { return i < 0 ? -1 : nodes.get(i).parent; }

    private int unique(int root, String type) {
        if (root < 0) return -1;
        int match = -1;
        for (int i = root + 1; i < nodes.size(); i++) {
            if (!is(i, type)) continue;
            int p = up(i);
            while (p > root) p = up(p);
            if (p != root) continue;
            if (match >= 0) return -1;
            match = i;
        }
        return match;
    }

    private List<Integer> children(int root) {
        List<Integer> result = new ArrayList<>();
        for (int i = root + 1; i < nodes.size(); i++) if (up(i) == root) result.add(i);
        return result;
    }

    // Match the complete sibling pattern, including the secondary editor above
    // the row being outside it. Do not use the first editor/button in the footer.
    static final class Roles {
        int row, frame, backing, panel, field, surface, voice, toggle, emoji, plus, send;
    }

    Roles roles() {
        if (limited) return null;
        int panel = unique(0, PANEL);
        if (panel < 0 || !is(up(panel), LINE)) return null;
        Roles match = null;
        for (int i = 1; i < nodes.size(); i++) {
            if (!is(i, LINE) || !is(up(i), LINE) || up(up(up(i))) != up(panel)) continue;
            List<Integer> parts = children(i);
            if (parts.size() != 4 || !is(parts.get(0), REL)
                    || !(is(parts.get(1), REL) || is(parts.get(1), LINE))
                    || !is(parts.get(2), REL) || !is(parts.get(3), LINE)) continue;
            List<Integer> center = children(parts.get(1));
            if (center.size() != 2 || !is(center.get(0), REL) || !is(center.get(1), BUTTON)) continue;
            Roles r = new Roles();
            r.row = i; r.frame = up(i); r.backing = up(panel); r.panel = panel;
            r.field = center.get(0); r.voice = center.get(1);
            r.surface = up(unique(r.field, EDIT));
            r.toggle = unique(parts.get(0), IMAGE);
            r.emoji = unique(parts.get(2), IMAGE);
            r.plus = unique(parts.get(3), IMAGE);
            r.send = unique(parts.get(3), BUTTON);
            if (!is(r.surface, LINE) || r.toggle < 0 || r.emoji < 0 || r.plus < 0 || r.send < 0
                    || up(r.plus) != up(r.send)) continue;
            if (match != null) return null;
            match = r;
        }
        return match;
    }

    V view(int i) { return nodes.get(i).view; }

    String mapping(Roles r) {
        if (r == null) {
            int editors = 0, panels = 0, images = 0, buttons = 0;
            for (Node<V> n : nodes) {
                if (EDIT.equals(n.type)) editors++;
                if (PANEL.equals(n.type)) panels++;
                if (IMAGE.equals(n.type)) images++;
                if (BUTTON.equals(n.type)) buttons++;
            }
            return (limited ? "超出扫描范围" : "结构未唯一匹配") + " MMFlexEditText=" + editors
                    + " ChatFooterBottom=" + panels + " WeImageButton=" + images + " Button=" + buttons;
        }
        String[] keys = {"qhl","bl9","bl8","bkc","o44","d9e","p6x","bpe","bqr","bjz","bql"};
        int[] indices = {r.row,r.frame,r.backing,r.panel,r.field,r.surface,r.voice,r.toggle,r.emoji,r.plus,r.send};
        StringBuilder result = new StringBuilder("结构唯一");
        for (int i = 0; i < indices.length; i++) {
            int index = indices[i];
            result.append(" ").append(keys[i]).append("→").append(nodes.get(index).id).append("@").append(index);
        }
        return result.toString();
    }
}
