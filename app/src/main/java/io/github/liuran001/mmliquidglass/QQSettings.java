package io.github.liuran001.mmliquidglass;

import android.view.View;
import android.view.ViewGroup;
import android.widget.CompoundButton;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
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
        Field source = type.getDeclaredField("q");
        if (source.getType() != List.class) return false;
        source.setAccessible(true);
        List<?> models = (List<?>) source.get(adapter);
        if (models == null || models.isEmpty()) return false;
        int channel = -1;
        for (int i = 0; i < models.size(); i++) {
            Object model = models.get(i);
            if (!row.isInstance(model)) return false;
            Object left = row.getMethod("I").invoke(model);
            if (!label.isInstance(left)) continue;
            String text = String.valueOf(label.getMethod("a").invoke(left));
            if (HostSettings.TABS.equals(text)) {
                QQPreview.update(list);
                return true;
            }
            if ("频道".equals(text) && toggle.isInstance(row.getMethod("M").invoke(model))) {
                if (channel >= 0) return false;
                channel = i;
            }
        }
        if (channel < 0) return false;

        Constructor<?> newLabel = label.getConstructor(CharSequence.class);
        Constructor<?> newSwitch = toggle.getConstructor(boolean.class,
                CompoundButton.OnCheckedChangeListener.class, boolean.class);
        Constructor<?> newRow = row.getConstructor(loader.loadClass(PREFIX + "x$b"),
                loader.loadClass(PREFIX + "x$c"));
        Method checked = toggle.getMethod("f", boolean.class);
        Method change = MemberResolver.uniqueUpdate(type, item);
        Method submit = MemberResolver.uniqueUpdate(type, Array.newInstance(group, 0).getClass());
        Method listen = toggle.getMethod("h", CompoundButton.OnCheckedChangeListener.class);
        Object tabs = newSwitch.newInstance(GlassConfig.floatingTabs, null, true);
        Object tabsRow = newRow.newInstance(newLabel.newInstance(HostSettings.TABS), tabs);
        Object chat = newSwitch.newInstance(GlassConfig.floatingChat, null, true);
        Object chatRow = newRow.newInstance(newLabel.newInstance(HostSettings.CHAT), chat);
        listen.invoke(chat, (CompoundButton.OnCheckedChangeListener) (button, value) -> {
            try {
                checked.invoke(chat, value);
                HostSettings.change(GlassConfig.FLOATING_CHAT, value);
            } catch (ReflectiveOperationException | RuntimeException e) {
                LiquidGlassModule.logErr("QQ chat update failed", e);
            }
        });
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
        listen.invoke(tabs, (CompoundButton.OnCheckedChangeListener) (button, value) -> {
            try {
                checked.invoke(tabs, value);
                HostSettings.change(GlassConfig.FLOATING_TABS, value);
                QQPreview.update(list);
                if (optionalColor != null) {
                    setEnabled.invoke(optionalColor, value);
                    change.invoke(adapter, optionalColor);
                }
            } catch (ReflectiveOperationException | RuntimeException e) {
                LiquidGlassModule.logErr("QQ tab update failed", e);
            }
        });

        Object items = Array.newInstance(item, models.size() + (colorRow == null ? 2 : 3));
        int index = 0;
        for (int i = 0; i < models.size(); i++) {
            Array.set(items, index++, models.get(i));
            if (i == channel) {
                Array.set(items, index++, tabsRow);
                if (colorRow != null) Array.set(items, index++, colorRow);
                Array.set(items, index++, chatRow);
            }
        }
        Object groups = Array.newInstance(group, 1);
        Array.set(groups, 0, group.getConstructor(items.getClass()).newInstance(items));
        submit.invoke(adapter, groups);
        QQPreview.update(list);
        if (colorRow != null) HostDiagnostics.record(list, DiagnosticEvent.SETTINGS);
        LiquidGlassModule.log(4, "QQ native rows added after channel: " + submit.getName() + "/" + change.getName());
        return true;
    }

    private static Object makeColorRow(ViewGroup list, ClassLoader loader, Constructor<?> newRow, Constructor<?> newLabel,
            Class<?> item, Object adapter, Method change, Method enabled) throws ReflectiveOperationException {
        Class<?> detail = loader.loadClass(PREFIX + "x$c$g");
        Object colorValue = detail.getConstructor(CharSequence.class, boolean.class, boolean.class)
                .newInstance(TabTint.label(GlassConfig.tabColor), true, false);
        Method setText = detail.getMethod("h", CharSequence.class);
        Object colorRow = newRow.newInstance(newLabel.newInstance(HostSettings.COLOR), colorValue);
        enabled.invoke(colorRow, GlassConfig.floatingTabs);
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
