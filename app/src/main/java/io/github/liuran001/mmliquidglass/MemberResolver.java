package io.github.liuran001.mmliquidglass;

import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

final class MemberResolver {
    private MemberResolver() {}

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
