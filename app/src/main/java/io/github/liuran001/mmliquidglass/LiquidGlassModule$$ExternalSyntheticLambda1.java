package io.github.liuran001.mmliquidglass;

import io.github.libxposed.api.XposedInterface;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class LiquidGlassModule$$ExternalSyntheticLambda1 implements XposedInterface.Hooker {
    public final /* synthetic */ LiquidGlassModule.AfterCallback f$0;

    public /* synthetic */ LiquidGlassModule$$ExternalSyntheticLambda1(LiquidGlassModule.AfterCallback afterCallback) {
        this.f$0 = afterCallback;
    }

    public final Object intercept(XposedInterface.Chain chain) throws Throwable {
        return LiquidGlassModule.lambda$hookAfter$1(this.f$0, chain);
    }
}
