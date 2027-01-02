package io.github.liuran001.mmliquidglass;

import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.util.List;

final class QQSettings {
    private static final String PREFIX = "com.tencent.mobileqq.widget.listitem.";

    private QQSettings() {}

    // NewBottomTabSettingFragment.onViewCreated builds one Group, including hidden entries.
    // Keep those models and their listeners, and let QQ bind and recycle the extra rows.
    static boolean bind(ViewGroup list) throws ReflectiveOperationException {
        Object adapter = list.getClass().getMethod("getAdapter").invoke(list);
        if (adapter == null) return false;
        Class<?> type = adapter.getClass();
        if (!type.getName().equals(PREFIX + "QUIListItemAdapter")) return false;
        ClassLoader loader = type.getClassLoader();
        Class<?> item = loader.loadClass(PREFIX + "a");
        Class<?> row = loader.loadClass(PREFIX + "x");
        Class<?> label = loader.loadClass(PREFIX + "x$b$d");
        Class<?> toggle = loader.loadClass(PREFIX + "x$c$f");
        Class<?> group = loader.loadClass(PREFIX + "Group");
        List<?> models = MemberResolver.settingRows(adapter, row);
        if (models == null) return false;
        // The getters moved from I/M to J/N. Their exact return types are
        // the same two contracts as the model constructor's parameters.
        Class<?> leftType = loader.loadClass(PREFIX + "x$b");
        Class<?> rightType = loader.loadClass(PREFIX + "x$c");
        Method leftOf = MemberResolver.rowGetter(row, leftType);
        Method rightOf = MemberResolver.rowGetter(row, rightType);
        Method labelText = label.getMethod("a");
        int channel = -1;
        for (int i = 0; i < models.size(); i++) {
            Object model = models.get(i);
            if (!row.isInstance(model)) return false;
            Object left = leftOf.invoke(model);
            if (!label.isInstance(left)) continue;
            String text = String.valueOf(labelText.invoke(left));
            if (HostSettings.TABS.equals(text)) {
                QQPreview.update(list);
                return true;
            }
            if ("频道".equals(text) && toggle.isInstance(rightOf.invoke(model))) {
                if (channel >= 0) return false;
                channel = i;
            }
        }
        if (channel < 0) return false;

        Constructor<?> newLabel = label.getConstructor(CharSequence.class);
        Constructor<?> newSwitch = toggle.getConstructor(boolean.class,
                CompoundButton.OnCheckedChangeListener.class, boolean.class);
        Constructor<?> newRow = row.getConstructor(leftType, rightType);
        Method checked = toggle.getMethod("f", boolean.class);
        Method change = MemberResolver.uniqueUpdate(type, item);
        Method submit = MemberResolver.uniqueUpdate(type, Array.newInstance(group, 0).getClass());
        Method listen = toggle.getMethod("h", CompoundButton.OnCheckedChangeListener.class);
        Object tabs = newSwitch.newInstance(GlassConfig.floatingTabs, null, true);
        Object tabsRow = newRow.newInstance(newLabel.newInstance(HostSettings.TABS), tabs);
        Object chat = newSwitch.newInstance(GlassConfig.floatingChat, null, true);
        Object chatRow = newRow.newInstance(newLabel.newInstance(HostSettings.CHAT), chat);
        Object title = newSwitch.newInstance(GlassConfig.titleCapsule, null, true);
        Object titleRow = newRow.newInstance(newLabel.newInstance(HostSettings.TITLE_CAPSULE), title);
        Object colorRow = null;
        Method enabled = null;
        try {
            enabled = item.getMethod("r", boolean.class);
            colorRow = makeColorRow(list, loader, newRow, newLabel, item, adapter, change, enabled);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            HostDiagnostics.record(list, DiagnosticEvent.COLOR_ERROR);
            LiquidGlassModule.logErr("QQ color option unavailable", e);
        }
        Object optionalColor = colorRow;
        Method setEnabled = enabled;
        for (Object option : new Object[]{tabs, chat, title}) {
            String key = option == tabs ? GlassConfig.FLOATING_TABS
                    : option == chat ? GlassConfig.FLOATING_CHAT : GlassConfig.TITLE_CAPSULE;
            listen.invoke(option, (CompoundButton.OnCheckedChangeListener) (button, value) -> {
                try {
                    checked.invoke(option, value);
                    HostSettings.change(key, value);
                    if (option == tabs) QQPreview.update(list);
                    if (option != title && optionalColor != null) {
                        setEnabled.invoke(optionalColor, HostSettings.colorEnabled());
                        change.invoke(adapter, optionalColor);
                    }
                } catch (ReflectiveOperationException | RuntimeException e) {
                    LiquidGlassModule.logErr("QQ setting update failed", e);
                }
            });
        }

        Object report = null;
        try {
            Object value = loader.loadClass(PREFIX + "x$c$g")
                    .getConstructor(CharSequence.class, boolean.class, boolean.class).newInstance("查看", true, false);
            Object entry = newRow.newInstance(newLabel.newInstance(HostDiagnostics.OPTION), value);
            item.getMethod("x", View.OnClickListener.class).invoke(entry, (View.OnClickListener) HostDiagnostics::show);
            report = entry;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LiquidGlassModule.logErr("QQ diagnostics row", e);
        }
        Object items = Array.newInstance(item, models.size() + 3 + (colorRow == null ? 0 : 1) + (report == null ? 0 : 1));
        int index = 0;
        for (int i = 0; i < models.size(); i++) {
            Array.set(items, index++, models.get(i));
            if (i == channel) {
                Array.set(items, index++, tabsRow);
                if (colorRow != null) Array.set(items, index++, colorRow);
                Array.set(items, index++, chatRow);
                Array.set(items, index++, titleRow);
                if (report != null) Array.set(items, index++, report);
            }
        }
        Object groups = Array.newInstance(group, 1);
        Array.set(groups, 0, group.getConstructor(items.getClass()).newInstance(items));
        submit.invoke(adapter, groups);
        QQPreview.update(list);
        HostDiagnostics.record(list, DiagnosticEvent.SETTINGS, "行=" + leftOf.getName() + "/" + rightOf.getName()
                + " 更新=" + submit.getName() + "/" + change.getName()
                + " 颜色=" + (colorRow != null) + " 诊断=" + (report != null));
        LiquidGlassModule.log(4, "QQ native rows added after channel: " + submit.getName() + "/" + change.getName());
        return true;
    }

    private static Object makeColorRow(ViewGroup list, ClassLoader loader, Constructor<?> newRow, Constructor<?> newLabel,
            Class<?> item, Object adapter, Method change, Method enabled) throws ReflectiveOperationException {
        Class<?> detail = loader.loadClass(PREFIX + "x$c$g");
        Object colorValue = detail.getConstructor(CharSequence.class, boolean.class, boolean.class)
                .newInstance(TabTint.label(GlassConfig.tabColor), true, false);
        Method setText = detail.getMethod("h", CharSequence.class);
        Object colorRow = newRow.newInstance(newLabel.newInstance(HostSettings.colorLabel()), colorValue);
        enabled.invoke(colorRow, HostSettings.colorEnabled());
        item.getMethod("x", View.OnClickListener.class).invoke(colorRow, (View.OnClickListener) v ->
                TabColorPicker.open(v, () -> {
                    try {
                        QQPreview.update(list);
                        setText.invoke(colorValue, TabTint.label(GlassConfig.tabColor));
                        change.invoke(adapter, colorRow);
                    } catch (ReflectiveOperationException | RuntimeException e) {
                        LiquidGlassModule.logErr("QQ color label unavailable", e);
                    }
                }));
        return colorRow;
    }
}
