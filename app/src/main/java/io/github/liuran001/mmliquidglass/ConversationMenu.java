package io.github.liuran001.mmliquidglass;

import android.view.View;
import android.view.ViewGroup;
import android.view.ViewTreeObserver;
import android.widget.ListView;
import android.widget.PopupWindow;
import android.widget.TextView;

/** Resolve exactly one native command on the popup created by this row's long click. */
final class ConversationMenu implements ViewTreeObserver.OnPreDrawListener {
    private static final ThreadLocal<ConversationMenu> PENDING = new ThreadLocal<>();
    private final String command;
    private final View row;
    private PopupWindow popup;

    private ConversationMenu(View row, String command) {
        this.row = row;
        this.command = command;
    }

    static void select(View row, int index, String mark) {
        if (!row.isShown() || !row.isLongClickable() || PENDING.get() != null) return;
        String command = index == 0 ? mark : index == 1 ? "不显示该聊天" : "删除该聊天";
        PENDING.set(new ConversationMenu(row, command));
        try {
            if (row.getParent() instanceof ListView) {
                ListView list = (ListView) row.getParent();
                int position = list.getPositionForView(row);
                if (position >= 0 && list.getOnItemLongClickListener() != null) {
                    list.getOnItemLongClickListener().onItemLongClick(list, row, position,
                            list.getItemIdAtPosition(position));
                    return;
                }
            }
            row.performLongClick();
        } finally {
            PENDING.remove();
        }
    }

    static boolean capture(PopupWindow window) {
        ConversationMenu pending = PENDING.get();
        if (pending == null || !window.isShowing() || window.getContentView() == null) return false;
        pending.popup = window;
        window.getContentView().getViewTreeObserver().addOnPreDrawListener(pending);
        PENDING.remove();
        return true;
    }

    @Override public boolean onPreDraw() {
        View content = popup.getContentView();
        if (content == null) return true;
        content.getViewTreeObserver().removeOnPreDrawListener(this);
        if (!popup.isShowing() || !row.isShown() || !(content instanceof ViewGroup)) return true;
        ViewGroup card = (ViewGroup) content;
        if (card.getChildCount() != 1 || !(card.getChildAt(0) instanceof ListView)) return true;
        ListView list = (ListView) card.getChildAt(0);
        if (list.getChildCount() != list.getCount() || list.getOnItemClickListener() == null) return true;
        int match = -1;
        for (int i = 0; i < list.getChildCount(); i++) {
            View item = list.getChildAt(i);
            if (!(item instanceof TextView)) return true;
            if (command.contentEquals(((TextView) item).getText())) {
                if (match >= 0 || !item.isEnabled() || !list.getAdapter().isEnabled(i)) return true;
                match = i;
            }
        }
        // Leave unknown menus visible so WeChat can handle custom conversation types.
        if (match < 0) return true;
        // Let WeChat own the command, confirmation dialogs and dismissal.
        try {
            list.performItemClick(list.getChildAt(match), match, list.getItemIdAtPosition(match));
        } catch (RuntimeException e) {
            LiquidGlassModule.logErr("conversation menu unavailable", e);
        }
        return popup.isShowing();
    }
}
