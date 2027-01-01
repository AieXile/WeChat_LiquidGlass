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
        List<?> match = null;
        boolean ambiguous = false;
        for (Field field : adapter.getClass().getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) || field.isSynthetic()
                    || !List.class.isAssignableFrom(field.getType())) continue;
            field.setAccessible(true);
            List<?> values = (List<?>) field.get(adapter);
            if (values == null || values.isEmpty() || !values.stream().allMatch(row::isInstance)) continue;
            if ("q".equals(field.getName())) return values;
            if (match != null && match != values) ambiguous = true;
            match = values;
        }
        if (ambiguous) throw new NoSuchFieldException("ambiguous settings rows");
        return match;
    }

    static Method simpleInputGetter(Class<?> type) throws NoSuchMethodException {
        return uniqueGetter(type, boolean.class, false);
    }

    static Method rowGetter(Class<?> type, Class<?> result) throws NoSuchMethodException {
        return uniqueGetter(type, result, true);
    }

    private static Method uniqueGetter(Class<?> type, Class<?> result, boolean requirePublic)
            throws NoSuchMethodException {
        Method match = null;
        for (Method m : type.getDeclaredMethods()) {
            if (Modifier.isStatic(m.getModifiers()) || m.isSynthetic()
                    || (requirePublic && !Modifier.isPublic(m.getModifiers()))
                    || m.getReturnType() != result || m.getParameterCount() != 0) continue;
            if (match != null) throw new NoSuchMethodException("multiple getters for " + result.getName());
            match = m;
        }
        if (match == null) throw new NoSuchMethodException("missing getter for " + result.getName());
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
