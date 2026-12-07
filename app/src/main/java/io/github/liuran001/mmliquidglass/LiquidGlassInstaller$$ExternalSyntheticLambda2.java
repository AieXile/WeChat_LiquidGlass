package io.github.liuran001.mmliquidglass;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class LiquidGlassInstaller$$ExternalSyntheticLambda2 implements Runnable {
    public final /* synthetic */ LiquidGlassHostLayout f$0;
    public final /* synthetic */ int f$1;

    public /* synthetic */ LiquidGlassInstaller$$ExternalSyntheticLambda2(LiquidGlassHostLayout liquidGlassHostLayout, int i) {
        this.f$0 = liquidGlassHostLayout;
        this.f$1 = i;
    }

    @Override // java.lang.Runnable
    public final void run() {
        LiquidGlassInstaller.lambda$onTabChanged$15(this.f$0, this.f$1);
    }
}
