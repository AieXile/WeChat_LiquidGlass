package io.github.liuran001.mmliquidglass;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class LiquidGlassInstaller$$ExternalSyntheticLambda3 implements Runnable {
    public final /* synthetic */ LiquidGlassHostLayout f$0;

    public /* synthetic */ LiquidGlassInstaller$$ExternalSyntheticLambda3(LiquidGlassHostLayout liquidGlassHostLayout) {
        this.f$0 = liquidGlassHostLayout;
    }

    @Override // java.lang.Runnable
    public final void run() {
        LiquidGlassInstaller.refreshTabStructure(this.f$0);
    }
}
