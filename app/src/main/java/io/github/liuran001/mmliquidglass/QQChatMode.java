package io.github.liuran001.mmliquidglass;

import io.github.libxposed.api.XposedInterface;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.ArrayList;

// Ask QQ's AIO to build its normal editor and shortcut row together. Leave
// QQTheme, preferences, the IME and all native button handlers alone.
final class QQChatMode {
    private static final String API = "com.tencent.qqnt.aio.adapter.api.";
    private static volatile boolean ready;
    private static volatile String selector = "未安装";
    private static volatile int calls, changed;

    private QQChatMode() {}

    static boolean simpleTheme(ClassLoader loader) {
        if (!ready || !GlassConfig.chatEnabled()) return false;
        try {
            Method theme = loader.loadClass("com.tencent.mobileqq.utils.QQTheme")
                    .getDeclaredMethod("isNowSimpleUI");
            return Modifier.isStatic(theme.getModifiers()) && theme.getReturnType() == boolean.class
                    && Boolean.TRUE.equals(theme.invoke(null));
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LiquidGlassModule.logErr("QQ simple theme unavailable", e);
            return false;
        }
    }

    static String status() {
        return "双排Hook=" + selector + " 进程累计命中=" + calls + " 切换=" + changed;
    }

    static void install(LiquidGlassModule module, ClassLoader loader) {
        try {
            Class<?> api = loader.loadClass(API + "ISimpleUIApi");
            Class<?> delegate = loader.loadClass("com.tencent.mobileqq.aio.input.simpleui.c");
            delegate.getDeclaredConstructor(loader.loadClass("com.tencent.mobileqq.aio.input.adorn.c"));
            if (delegate.getDeclaredMethod("onDestroy").getReturnType() != void.class)
                throw new NoSuchMethodException("onDestroy");
            loader.loadClass("com.tencent.mobileqq.aio.input.simpleui.InputSimpleUIState$UpdateSimpleUIState")
                    .getDeclaredConstructor(boolean.class);
            Method input = MemberResolver.simpleInputTarget(delegate);
            ArrayList<Method> targets = new ArrayList<>();
            targets.add(input);
            for (String suffix : new String[]{"SimpleUIApiImpl", "SimpleUIApiNtImpl"}) {
                Class<?> impl = loader.loadClass(API + "impl." + suffix);
                if (!api.isAssignableFrom(impl)) throw new NoSuchMethodException("simple UI contract");
                for (String name : new String[]{"shouldSwitchInputBar", "shouldHideShortcutBar"}) {
                    Method method = impl.getDeclaredMethod(name, int.class);
                    if (method.getReturnType() != boolean.class || Modifier.isStatic(method.getModifiers()))
                        throw new NoSuchMethodException(name);
                    targets.add(method);
                }
            }
            for (int i = 0; i < targets.size(); i++) {
                final int bit = 1 << i;
                boolean setter = targets.get(i).getReturnType() == void.class;
                module.hook(targets.get(i)).setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                        .intercept(chain -> {
                            if (setter) {
                                if (!ready || !GlassConfig.chatEnabled()) return chain.proceed();
                                note(bit, Boolean.TRUE.equals(chain.getArg(0)));
                                return chain.proceed(new Object[]{false});
                            }
                            Object original = chain.proceed();
                            if (!ready || !GlassConfig.chatEnabled()) return original;
                            note(bit, Boolean.TRUE.equals(original));
                            return false;
                        });
            }
            selector = "simpleui.c." + input.getName()
                    + (input.getReturnType() == void.class ? "(Z)V+" : "()Z+") + (targets.size() - 1);
            ready = true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            // Even if installation failed midway, every installed hook is still a pass-through.
            selector = "签名不匹配或安装失败";
            LiquidGlassModule.logErr("QQ double row", e);
        }
    }

    private static synchronized void note(int bit, boolean wasSimple) {
        calls |= bit;
        if (wasSimple) changed |= bit;
    }
}
