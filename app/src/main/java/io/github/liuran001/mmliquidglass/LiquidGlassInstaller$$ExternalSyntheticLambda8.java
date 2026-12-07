package io.github.liuran001.mmliquidglass;

import android.view.ViewTreeObserver;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class LiquidGlassInstaller$$ExternalSyntheticLambda8 implements ViewTreeObserver.OnPreDrawListener {
    public final /* synthetic */ LiquidGlassHostLayout f$0;

    public /* synthetic */ LiquidGlassInstaller$$ExternalSyntheticLambda8(LiquidGlassHostLayout liquidGlassHostLayout) {
        this.f$0 = liquidGlassHostLayout;
    }

    @Override // android.view.ViewTreeObserver.OnPreDrawListener
    public final boolean onPreDraw() {
        return LiquidGlassInstaller.lambda$installSelectionWatcher$6(this.f$0);
    }
}
