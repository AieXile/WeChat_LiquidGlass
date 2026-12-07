package io.github.liuran001.mmliquidglass;

import android.app.Activity;
import android.view.View;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class LiquidGlassInstaller$$ExternalSyntheticLambda9 implements Runnable {
    public final /* synthetic */ Activity f$0;
    public final /* synthetic */ View f$1;
    public final /* synthetic */ int f$2;

    public /* synthetic */ LiquidGlassInstaller$$ExternalSyntheticLambda9(Activity activity, View view, int i) {
        this.f$0 = activity;
        this.f$1 = view;
        this.f$2 = i;
    }

    @Override // java.lang.Runnable
    public final void run() {
        LiquidGlassInstaller.tryInstall(this.f$0, this.f$1, this.f$2 + 1);
    }
}
