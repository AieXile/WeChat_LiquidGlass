package io.github.liuran001.mmliquidglass;

import android.view.ViewGroup;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class LiquidGlassInstaller$2$$ExternalSyntheticLambda0 implements Runnable {
    public final /* synthetic */ ViewGroup f$0;

    public /* synthetic */ LiquidGlassInstaller$2$$ExternalSyntheticLambda0(ViewGroup viewGroup) {
        this.f$0 = viewGroup;
    }

    @Override // java.lang.Runnable
    public final void run() {
        LiquidGlassInstaller.extendPagesToBottom(this.f$0);
    }
}
