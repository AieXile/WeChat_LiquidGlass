package io.github.liuran001.mmliquidglass;

import android.view.View;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class LiquidGlassInstaller$$ExternalSyntheticLambda1 implements Runnable {
    public final /* synthetic */ View f$0;
    public final /* synthetic */ int f$1;

    public /* synthetic */ LiquidGlassInstaller$$ExternalSyntheticLambda1(View view, int i) {
        this.f$0 = view;
        this.f$1 = i;
    }

    @Override // java.lang.Runnable
    public final void run() {
        LiquidGlassInstaller.lambda$onTabChanged$14(this.f$0, this.f$1);
    }
}
