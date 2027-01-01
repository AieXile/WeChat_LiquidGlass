package io.github.liuran001.mmliquidglass;

import android.os.SystemClock;
import android.view.View;
import android.view.ViewTreeObserver;
import java.util.WeakHashMap;
import java.lang.ref.WeakReference;

/** One read-only, throttled layout observer per root & feature while the feature is disabled.
 * It is removed on first actual recognition or detach, and never performs UI mutations. */
final class FeatureProbe implements ViewTreeObserver.OnGlobalLayoutListener,View.OnAttachStateChangeListener {
    interface Check { boolean recognized(View root); }
    @SuppressWarnings("unchecked")
    private static final WeakHashMap<View,WeakReference<FeatureProbe>>[] ACTIVE=
            new WeakHashMap[]{new WeakHashMap<>(),new WeakHashMap<>()};
    private final View root;
    private final int feature;
    private final Check check;
    private long next;
    private boolean closed,posted;
    private final Runnable trailing=()->{posted=false;onGlobalLayout();};
    private FeatureProbe(View v,int f,Check c){root=v;feature=f;check=c;}
    static void watch(View root,int feature,Check check){
        if(root==null||feature<0||feature>=ACTIVE.length)return;
        WeakReference<FeatureProbe> ref=ACTIVE[feature].get(root);
        if(ref!=null&&ref.get()!=null)return;
        FeatureProbe p=new FeatureProbe(root,feature,check);
        ACTIVE[feature].put(root,new WeakReference<>(p));
        try{
            root.addOnAttachStateChangeListener(p);
            if (root.isAttachedToWindow()) p.start();
        }catch(RuntimeException|LinkageError ignored){p.close();}
    }
    // First onResume can run before the decor is attached. Wait for its live observer.
    private void start(){
        try{
            ViewTreeObserver observer=root.getViewTreeObserver();
            if(!observer.isAlive()){close();return;}
            observer.addOnGlobalLayoutListener(this);
            root.post(this::onGlobalLayout);
        }catch(RuntimeException|LinkageError ignored){close();}
    }
    static void stop(View root,int f){
        WeakReference<FeatureProbe> ref=ACTIVE[f].get(root);
        if(ref!=null&&ref.get()!=null)ref.get().close();
    }
    @Override public void onGlobalLayout(){
        if(closed)return;
        if(!root.isAttachedToWindow()){close();return;}
        if(feature==CapabilityStore.TABS?GlassConfig.floatingTabs:GlassConfig.floatingChat){close();return;}
        long now=SystemClock.elapsedRealtime();
        if(now<next){
            if(!posted){posted=true;root.postDelayed(trailing,Math.max(1,next-now));}
            return;
        }
        if(root.getWidth()<=0||root.getHeight()<=0||!root.isShown())return;
        next=now+1200;
        try{
            if(check.recognized(root)){
                HostDiagnostics.observeCapability(root,feature);
                close();
            }
        }catch(RuntimeException|LinkageError ignored){}
    }
    private void close(){
        if(closed)return;
        closed=true;ACTIVE[feature].remove(root);
        try{
            root.removeCallbacks(trailing);
            root.removeOnAttachStateChangeListener(this);
            ViewTreeObserver v=root.getViewTreeObserver();
            if(v.isAlive())v.removeOnGlobalLayoutListener(this);
        }catch(RuntimeException|LinkageError ignored){}
    }
    @Override public void onViewAttachedToWindow(View v){if(!closed)start();}
    @Override public void onViewDetachedFromWindow(View v){close();}
}
