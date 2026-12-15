package io.github.liuran001.mmliquidglass;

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
        if (!type.getName().equals(PREFIX + "QUIListItemAdapter")) return true;
        ClassLoader loader = type.getClassLoader();
        Class<?> item = loader.loadClass(PREFIX + "a");
        Class<?> row = loader.loadClass(PREFIX + "x");
        Class<?> label = loader.loadClass(PREFIX + "x$b$d");
        Class<?> toggle = loader.loadClass(PREFIX + "x$c$f");
        Class<?> group = loader.loadClass(PREFIX + "Group");
        Field source = type.getDeclaredField("q");
        if (source.getType() != List.class) return true;
        source.setAccessible(true);
        List<?> models = (List<?>) source.get(adapter);
        if (models == null || models.isEmpty()) return false;
        int channel = -1;
        for (int i = 0; i < models.size(); i++) {
            Object model = models.get(i);
            if (!row.isInstance(model)) return true;
            Object left = row.getMethod("I").invoke(model);
            if (!label.isInstance(left)) continue;
            String text = String.valueOf(label.getMethod("a").invoke(left));
            if (HostSettings.TABS.equals(text)) return true;
            if ("频道".equals(text) && toggle.isInstance(row.getMethod("M").invoke(model))) {
                if (channel >= 0) return true;
                channel = i;
            }
        }
        if (channel < 0) return true;

        Constructor<?> newLabel = label.getConstructor(CharSequence.class);
        Constructor<?> newSwitch = toggle.getConstructor(boolean.class,
                CompoundButton.OnCheckedChangeListener.class, boolean.class);
        Constructor<?> newRow = row.getConstructor(loader.loadClass(PREFIX + "x$b"),
                loader.loadClass(PREFIX + "x$c"));
        Method checked = toggle.getMethod("f", boolean.class);
        Method enabled = toggle.getMethod("g", boolean.class);
        Method change = MemberResolver.uniqueUpdate(type, item);
        Method submit = MemberResolver.uniqueUpdate(type, Array.newInstance(group, 0).getClass());
        Method listen = toggle.getMethod("h", CompoundButton.OnCheckedChangeListener.class);
        Object tabs = newSwitch.newInstance(GlassConfig.floatingTabs, null, true);
        Object black = newSwitch.newInstance(GlassConfig.blackTabs, null, GlassConfig.floatingTabs);
        Object tabsRow = newRow.newInstance(newLabel.newInstance(HostSettings.TABS), tabs);
        Object blackRow = newRow.newInstance(newLabel.newInstance(HostSettings.BLACK), black);
        listen.invoke(black, (CompoundButton.OnCheckedChangeListener) (button, value) -> {
            try {
                checked.invoke(black, value);
                HostSettings.change(GlassConfig.BLACK_TABS, value);
            } catch (ReflectiveOperationException | RuntimeException e) {
                LiquidGlassModule.logErr("QQ tab color failed", e);
            }
        });
        listen.invoke(tabs, (CompoundButton.OnCheckedChangeListener) (button, value) -> {
            try {
                checked.invoke(tabs, value);
                HostSettings.change(GlassConfig.FLOATING_TABS, value);
                enabled.invoke(black, value);
                change.invoke(adapter, blackRow);
            } catch (ReflectiveOperationException | RuntimeException e) {
                LiquidGlassModule.logErr("QQ tab update failed", e);
            }
        });

        Object items = Array.newInstance(item, models.size() + 2);
        int index = 0;
        for (int i = 0; i < models.size(); i++) {
            Array.set(items, index++, models.get(i));
            if (i == channel) {
                Array.set(items, index++, tabsRow);
                Array.set(items, index++, blackRow);
            }
        }
        Object groups = Array.newInstance(group, 1);
        Array.set(groups, 0, group.getConstructor(items.getClass()).newInstance(items));
        submit.invoke(adapter, groups);
        LiquidGlassModule.log(4, "QQ native rows added after channel: " + submit.getName() + "/" + change.getName());
        return true;
    }
}
