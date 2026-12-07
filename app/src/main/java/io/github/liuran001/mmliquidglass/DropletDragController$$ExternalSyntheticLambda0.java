package io.github.liuran001.mmliquidglass;

import android.view.Choreographer;

/* JADX INFO: compiled from: D8$$SyntheticClass */
/* JADX INFO: loaded from: classes.dex */
public final /* synthetic */ class DropletDragController$$ExternalSyntheticLambda0 implements Choreographer.FrameCallback {
    public final /* synthetic */ DropletDragController f$0;

    public /* synthetic */ DropletDragController$$ExternalSyntheticLambda0(DropletDragController dropletDragController) {
        this.f$0 = dropletDragController;
    }

    @Override // android.view.Choreographer.FrameCallback
    public final void doFrame(long j) {
        this.f$0.onFrame(j);
    }
}
