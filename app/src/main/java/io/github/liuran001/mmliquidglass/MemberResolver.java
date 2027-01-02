package io.github.liuran001.mmliquidglass;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.List;

final class MemberResolver {
    private MemberResolver() {}

    // QQ 9.2.0 lacks the field named q. Only accept a populated list of
    // actual row models, never an arbitrary list of groups or listeners.
    static List<?> settingRows(Object adapter, Class<?> row) throws ReflectiveOperationException {
        List<?> match = null, full = null, visible = null;
        boolean ambiguous = false, other = false;
        for (Field field : adapter.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()
                    || !List.class.isAssignableFrom(field.getType())) continue;
            field.setAccessible(true);
            List<?> values = (List<?>) field.get(adapter);
            if (values == null || values.isEmpty() || !values.stream().allMatch(row::isInstance)) continue;
            if ("q".equals(field.getName())) return values;
            if ("F".equals(field.getName())) full = values;
            else if ("G".equals(field.getName())) visible = values;
            else other = true;
            if (match != null && match != values) ambiguous = true;
            match = values;
        }
        if (ambiguous) {
            // 10970: v0(Group[]) flattens all models into F. q0() filters F
            // into G without cloning rows. Never resubmit just the visible rows.
            if (!other && full != null && visible != null && containsRowsInOrder(full, visible)) return full;
            throw new NoSuchFieldException("ambiguous settings rows");
        }
        return match;
    }

    private static boolean containsRowsInOrder(List<?> full, List<?> visible) {
        int next = 0;
        for (Object model : full) {
            if (model == visible.get(next) && ++next == visible.size()) return true;
        }
        return false;
    }

    // QQ 9.2.0 has no boolean getter. The synthetic Kotlin default bridge
    // E(delegate, boolean, mask, marker) forwards the theme flag to D(boolean).
    static Method simpleInputTarget(Class<?> type) throws NoSuchMethodException {
        Method getter = findGetter(type, boolean.class, false);
        if (getter != null) return getter;
        Method bridge = type.getDeclaredMethod("E", type, boolean.class, int.class, Object.class);
        Method setter = type.getDeclaredMethod("D", boolean.class);
        if (!bridge.isSynthetic() || !Modifier.isStatic(bridge.getModifiers())
                || bridge.getReturnType() != void.class || setter.getReturnType() != void.class
                || !Modifier.isPrivate(setter.getModifiers()) || Modifier.isStatic(setter.getModifiers()))
            throw new NoSuchMethodException("unexpected simple input delegate");
        return setter;
    }

    static Method rowGetter(Class<?> type, Class<?> result) throws NoSuchMethodException {
        Method match = findGetter(type, result, true);
        if (match == null) throw new NoSuchMethodException("missing getter for " + result.getName());
        return match;
    }

    private static Method findGetter(Class<?> type, Class<?> result, boolean requirePublic)
            throws NoSuchMethodException {
        Method match = null;
        for (Method m : type.getDeclaredMethods()) {
            if (Modifier.isStatic(m.getModifiers()) || m.isSynthetic()
                    || (requirePublic && !Modifier.isPublic(m.getModifiers()))
                    || m.getReturnType() != result || m.getParameterCount() != 0) continue;
            if (match != null) throw new NoSuchMethodException("multiple getters for " + result.getName());
            match = m;
        }
        return match;
    }

    // Obfuscated adapter method names change between QQ builds. Reject overloads
    // with the same shape rather than selecting a reflection enumeration order.
    static Method uniqueUpdate(Class<?> type, Class<?> parameter) throws NoSuchMethodException {
        Method match = null;
        for (Method m : type.getDeclaredMethods()) {
            int flags = m.getModifiers();
            if (!Modifier.isPublic(flags) || Modifier.isStatic(flags) || m.isSynthetic()
                    || m.getReturnType() != void.class || m.getParameterCount() != 1
                    || m.getParameterTypes()[0] != parameter) continue;
            if (match != null) throw new NoSuchMethodException("ambiguous " + parameter.getName());
            match = m;
        }
        if (match == null) throw new NoSuchMethodException(parameter.getName());
        return match;
    }
}
