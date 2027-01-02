package io.github.liuran001.mmliquidglass;

import static io.github.liuran001.mmliquidglass.ViewGeom.replaceBackground;

import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Outline;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.PorterDuff;
import android.graphics.RecordingCanvas;
import android.graphics.RectF;
import android.graphics.RenderNode;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.Build;
import android.os.SystemClock;
import android.view.Choreographer;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.TouchDelegate;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.util.ArrayList;
import java.lang.ref.WeakReference;
import java.util.List;
import java.util.IdentityHashMap;
import java.util.WeakHashMap;

/* JADX INFO: loaded from: classes.dex */
final class WeChatComposer extends Drawable {
    private static final String FOOTER_CLASS = "com.tencent.mm.pluginsdk.ui.chat.ChatFooter";
    private static final String CHATTING_SCROLL_CLASS = "com.tencent.mm.pluginsdk.ui.chat.ChattingScrollLayout";
    private static final WeakHashMap<View, WeakReference<ComposerWatcher>> WATCHED = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean> WINDOWS = new WeakHashMap<>();
    private static final WeakHashMap<ViewGroup, WeChatComposer> ACTIVE_BY_FOOTER = new WeakHashMap<>();
    private static boolean touchHookInstalled;

    private static final float OUTER_MARGIN_DP = 20.0f;
    private static final float CIRCLE_DIAMETER_DP = 48.0f;
    private static final float GAP_DP = 5.0f;
    private static final float ROW_TOP_PAD_DP = 8.0f;
    private static final float ROW_BOTTOM_PAD_DP = 10.0f;
    private static final float BACKDROP_PAD_DP = 58.0f;
    private static final float PANEL_CORNER_DP = 24.0f;
    private static final int LUMINANCE_GRID = 5;

    private final ImageView add;
    private final View backing;
    private final ViewGroup footer;
    private final View footerContent;
    private final View rowSup;
    private final ViewGroup chatScrollLayout;
    private final View chatWallpaperHolder;
    private final View chatBackgroundRoot;
    private WeChatHeader header;
    private boolean checkHeader;
    private int diagnosticState = -1;
    private boolean reportedDraw;
    private final ViewGroup chatContent;
    private final ViewGroup messageList;
    private final ChatViewport viewport;
    private int wallpaperHeight, wallpaperTop;
    private int extendedHeight;
    private boolean wallpaperResized;
    private final Paint voiceInk = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int recordStartPadding;
    private int waveSpace;
    private float micAlpha, speechAlpha;
    private int rowStart, rowEnd;
    private final IdentityHashMap<View, Drawable> clearedSurfaces = new IdentityHashMap<>();
    private final IdentityHashMap<View, float[]> transforms = new IdentityHashMap<>();
    private final List<ViewGroup> clippedChildren = new ArrayList<>();
    private final List<ViewGroup> clippedPadding = new ArrayList<>();

    private final RectF pillRect = new RectF();
    private final RectF toggleRect = new RectF();
    private final RectF emojiRect = new RectF();
    private final RectF addRect = new RectF();
    private final RectF sendRect = new RectF();
    private final RectF expandRect = new RectF();
    private final RectF centerBounds = new RectF();

    private final RectF txPillRect = new RectF();
    private final RectF txToggleRect = new RectF();
    private final RectF txEmojiRect = new RectF();
    private final RectF txAddRect = new RectF();
    private final float[] litSend = new float[2];
    private final RectF txSendRect = new RectF();
    private final RectF txExpandRect = new RectF();
    private final RectF panelCardRectInBacking = new RectF();
    private final RectF panelCardRectInRow = new RectF();
    private final RectF panelCardRectInPanel = new RectF();

    private final float[] txVec = new float[4];
    private final float[] litPill = new float[2];
    private final float[] litToggle = new float[2];
    private final float[] litEmoji = new float[2];
    private final float[] litAdd = new float[2];
    private final float[] litExpand = new float[2];

    private final float density;
    private final ImageView toggle;
    private final ImageView emoji;
    private final View expandBtn;
    private final View field;
    private final View fieldSurface;
    private final View micOverlay;
    private final View micFade;
    private final View speechFade;
    private final View speechInput;
    private final View speechGroup;
    private final CallBanner callBanner = new CallBanner();
    private final EditText editor;
    private final Button sendButton;
    private final float[] origin = new float[2];
    private final int[] rowScreenLoc = new int[2];
    private final int[] probeLoc = new int[2];
    private final int[] lastRowScreenLoc = new int[]{-1, -1};

    private Drawable originalAddDrawable;
    private ImageView.ScaleType originalToggleScaleType;
    private ImageView.ScaleType originalEmojiScaleType;
    private ImageView.ScaleType originalAddScaleType;
    private Drawable originalBacking;
    private Drawable originalFooterContent;
    private Drawable originalFooter;
    private Drawable originalField;
    private Drawable originalFieldSurface;
    private Drawable originalMicOverlayBg;
    private Drawable originalMicFadeBg;
    private Drawable originalFrame;
    private Drawable originalRecord;
    private Drawable originalRow;
    private Drawable originalPanelBg;
    private Drawable originalSendBg;
    private int originalSendHeight;
    private int originalSendTopMargin;
    private int originalSendBottomMargin;
    private boolean sendStyled;
    private int originalEditorGravity;
    private int originalEditorPadStart;
    private int originalEditorPadTop;
    private int originalEditorPadEnd;
    private int originalEditorPadBottom;
    private boolean editorStateCaptured;

    private final List<View> clearedPanelChildren = new ArrayList<>();
    private final List<Drawable> clearedPanelChildBgs = new ArrayList<>();
    private final List<View> clearedPanelFgViews = new ArrayList<>();
    private final List<Drawable> clearedPanelChildFgs = new ArrayList<>();
    private final List<TextView> adaptedPanelLabels = new ArrayList<>();
    private final List<ColorStateList> originalPanelLabelColors = new ArrayList<>();
    private View fadedDcyView;
    private float originalDcyAlpha = 1.0f;
    private View suppressedDcvView;
    private boolean originalDcvWillNotDraw;
    private boolean panelClipped;
    private ViewOutlineProvider originalPanelOutline;
    private boolean originalPanelClip;
    private final Path panelClipPath = new Path();
    private final float[] panelCornerRadii = new float[8];
    private final Bitmap panelLumBitmap = Bitmap.createBitmap(LUMINANCE_GRID, LUMINANCE_GRID, Bitmap.Config.ARGB_8888);
    private final Canvas panelLumCanvas = new Canvas(panelLumBitmap);
    private final int[] panelLumPixels = new int[LUMINANCE_GRID * LUMINANCE_GRID];
    private float panelAverageLuminance = 0.5f;
    private ColorStateList originalToggleTint;
    private ColorStateList originalEmojiTint;
    private ColorFilter originalToggleColorFilter;
    private ColorFilter originalEmojiColorFilter;
    private ColorStateList originalRecordTextColors;
    private ColorStateList originalEditorTextColors;
    private ColorStateList originalEditorHintColors;
    private final List<ImageView> fieldIcons = new ArrayList<>();
    private final List<ColorStateList> originalFieldIconTints = new ArrayList<>();
    private final List<ColorFilter> originalFieldIconFilters = new ArrayList<>();
    private boolean rowForegroundCaptured;
    private boolean lightInkApplied;

    private final int originalFrameStart;
    private final int originalFrameTop;
    private final int originalFrameEnd;
    private final int originalFrameBottom;
    private final int originalRowPadTop;
    private final int originalRowPadBottom;
    private final int originalRowMinHeight;
    private int originalFieldLeftMargin;
    private int originalFieldRightMargin;
    private int originalRecordLeftMargin;
    private int originalRecordRightMargin;
    private boolean marginsCaptured;

    private final ViewGroup panel;
    private final Button record;
    private final RippleDrawable recordRipple;
    private final ViewGroup row;
    private final View rowFrame;
    private final PlusIconDrawable plusDrawable;
    private final PanelCardDrawable panelCardDrawable;

    private final KyantGlassRenderer glassRenderer;
    private final GlassButtonInteraction toggleFx = new GlassButtonInteraction();
    private final GlassButtonInteraction emojiFx = new GlassButtonInteraction();
    private final GlassButtonInteraction addFx = new GlassButtonInteraction();
    private final GlassButtonInteraction sendFx = new GlassButtonInteraction();
    private final GlassButtonInteraction recordFx = new GlassButtonInteraction();
    private final GlassButtonInteraction expandFx = new GlassButtonInteraction();
    private GlassButtonInteraction.MultiTouchDelegate touchDelegate;
    private TouchDelegate originalTouchDelegate;
    private GlassButtonInteraction activeTouchFx;
    private RectF activeTouchRect;
    private final int[] touchRowLoc = new int[2];

    private final ComposerMorph morph = new ComposerMorph();
    private int emojiImageAlpha;
    private boolean togglePreview;
    private long confirmDeadlineMs;
    private boolean voiceMode;
    private boolean styled;

    private boolean animScheduled;
    private long lastAnimNs;
    private final Choreographer.FrameCallback animCallback = new Choreographer.FrameCallback() {
        @Override
        public void doFrame(long frameTimeNanos) {
            animScheduled = false;
            onAnimationTick(frameTimeNanos);
        }
    };

    private final RenderNode backdropNode;
    private boolean backdropSupported;
    private boolean backdropRecorded;
    private boolean lastPanelOpen;
    private int lastBackdropW;
    private int lastBackdropH;
    private int backdropPad;

    @Override
    public int getOpacity() {
        return PixelFormat.TRANSLUCENT;
    }

    @Override
    public void setAlpha(int i) {
    }

    @Override
    public void setColorFilter(ColorFilter colorFilter) {
    }

    // Unlike the row resource, this class is also the upstream chat_footer
    // anchor. Its lifecycle lets split builds report even when qhl is absent.
    static void installFooterProbe(ClassLoader loader) {
        try {
            Class<?> type = loader.loadClass(FOOTER_CLASS);
            java.lang.reflect.Method attach = type.getDeclaredMethod("onAttachedToWindow");
            if (!ViewGroup.class.isAssignableFrom(type) || attach.getReturnType() != void.class) return;
            LiquidGlassModule.hookAfter(attach, chain -> {
                ViewGroup footer = (ViewGroup) chain.getThisObject();
                footer.post(() -> probe(footer));
            });
            HostDiagnostics.attachHook = true;
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            LiquidGlassModule.logErr("ChatFooter.onAttachedToWindow", e);
        }
    }

    private static void probe(ViewGroup footer) {
        if(!footer.isAttachedToWindow())return;
        if(!GlassConfig.floatingChat){watch(footer.getRootView());return;}
        try {
            View root = footer.getRootView();
            watch(root);
            WeakReference<ComposerWatcher> ref = WATCHED.get(root);
            ComposerWatcher watcher = ref == null ? null : ref.get();
            LayoutTrace<View> trace = ViewTrace.read(footer, DiagnosticEvent.WX_TREE);
            LayoutTrace.Roles roles = trace.roles();
            ViewTrace.publish(footer, DiagnosticEvent.WX_TREE, trace);
            HostDiagnostics.record(footer, DiagnosticEvent.WX_STRUCTURE,
                    "qhl=" + (find(footer, "qhl") == null ? "缺失" : "存在") + " " + trace.mapping(roles));
            if (watcher == null || watcher.composer != null) return;
            if (roles == null) {
                if (find(footer, "qhl") == null)
                    HostDiagnostics.record(footer, DiagnosticEvent.CHAT_LAYOUT, "qhl 缺失，结构未唯一匹配");
                return;
            }
            watcher.candidate = new WeakReference<>(footer);
            watcher.candidateRow = new WeakReference<>(trace.view(roles.row));
            watcher.failed = null;
            root.requestLayout();
        } catch (RuntimeException | LinkageError e) {
            HostDiagnostics.error("微信输入栏结构", e);
        }
    }

    static void watch(View view) {
        WINDOWS.put(view, Boolean.TRUE);
        if(!GlassConfig.floatingChat){
            FeatureProbe.watch(view,CapabilityStore.CHAT,WeChatComposer::recognizesComposer);
            return;
        }
        FeatureProbe.stop(view,CapabilityStore.CHAT);
        if (!WATCHED.containsKey(view)) {
            int identifier = view.getResources().getIdentifier("qhl", "id", HostApp.WECHAT.pkg);
            if (identifier == 0) {
                HostDiagnostics.record(view, DiagnosticEvent.CHAT_ID);
            }
            ViewTreeObserver viewTreeObserver = view.getViewTreeObserver();
            ComposerWatcher composerWatcher = new ComposerWatcher(view, identifier);
            WATCHED.put(view, new WeakReference<>(composerWatcher));
            view.addOnAttachStateChangeListener(composerWatcher);
            viewTreeObserver.addOnGlobalLayoutListener(composerWatcher);
            viewTreeObserver.addOnPreDrawListener(composerWatcher);
            HostDiagnostics.record(view, DiagnosticEvent.WX_CHAT_WATCH);
        }
    }

    static void refreshWindows(boolean enabled) {
        // Returning to an embedded chat need not resume its activity.
        if (enabled) {
            for (View decor : new ArrayList<>(WINDOWS.keySet())) {
                if (decor == null || !decor.isAttachedToWindow()) continue;
                watch(decor);
                decor.requestLayout();
            }
            return;
        }
        for (WeakReference<ComposerWatcher> ref : new ArrayList<>(WATCHED.values())) {
            ComposerWatcher watcher = ref.get();
            if (watcher != null) watcher.dispose();
        }
        for(View decor:new ArrayList<>(WINDOWS.keySet()))
            if(decor!=null&&decor.isAttachedToWindow())FeatureProbe.watch(decor,CapabilityStore.CHAT,WeChatComposer::recognizesComposer);
    }

    private static final class ComposerWatcher implements ViewTreeObserver.OnGlobalLayoutListener,
            ViewTreeObserver.OnPreDrawListener, View.OnAttachStateChangeListener {
        private WeChatComposer composer;
        private final View decor;
        private final int rowId;
        private final WeChatServiceChat service;
        private WeakReference<ViewGroup> candidate;
        private WeakReference<View> candidateRow;
        private WeakReference<ViewGroup> failed;

        ComposerWatcher(View view, int i) {
            this.decor = view;
            this.rowId = i;
            this.service = new WeChatServiceChat(view);
        }

        @Override public void onViewAttachedToWindow(View view) {}
        @Override public void onViewDetachedFromWindow(View view) {
            WINDOWS.remove(view);
            dispose();
        }

        void dispose() {
            WATCHED.remove(decor);
            service.restore();
            decor.removeOnAttachStateChangeListener(this);
            ViewTreeObserver observer = decor.getViewTreeObserver();
            if (observer.isAlive()) {
                observer.removeOnGlobalLayoutListener(this);
                observer.removeOnPreDrawListener(this);
            }
            if (composer != null) {
                composer.restore();
                composer = null;
            }
        }

        @Override
        public void onGlobalLayout() {
            if (!GlassConfig.floatingChat) { service.restore(); return; }
            try {
                bindRegular();
            } finally {
                try { service.refresh(composer == null); }
                catch (RuntimeException | LinkageError failure) {
                    service.restore();
                    HostDiagnostics.error("微信服务号会话", failure);
                }
            }
        }

        private void bindRegular() {
            WeChatComposer weChatComposer = this.composer;
            if (weChatComposer != null) {
                if (weChatComposer.row.isAttachedToWindow() && this.composer.row.isShown()) {
                    this.composer.refresh();
                    return;
                } else {
                    this.composer.restore();
                    this.composer = null;
                }
            }
            // A retained hidden conversation can contain the same resource id.
            // Bind the current visible footer only.
            ViewGroup visibleFooter = findShownFooter(decor, 0, new int[]{0});
            View viewFindViewById = visibleFooter == null || rowId == 0 ? null : visibleFooter.findViewById(rowId);
            if ((viewFindViewById instanceof ViewGroup) && viewFindViewById.isShown()) {
                for (ViewParent parent = viewFindViewById.getParent(); parent instanceof View; parent = parent.getParent()) {
                    if (parent.getClass().getName().equals(WeChatComposer.FOOTER_CLASS)) {
                        if (matchesResource((ViewGroup)viewFindViewById, (ViewGroup)parent)) service.restore();
                        WeChatComposer weChatComposerBind = WeChatComposer.bind((ViewGroup) viewFindViewById, (ViewGroup) parent);
                        if (weChatComposerBind != null) {
                            this.composer = weChatComposerBind;
                            HostDiagnostics.observeCapability(viewFindViewById,CapabilityStore.CHAT);
                            candidate = null;
                            HostDiagnostics.record(viewFindViewById, DiagnosticEvent.CHAT_BOUND, "资源名");
                            if (!HostDiagnostics.attachHook) ViewTrace.capture((View) parent, DiagnosticEvent.WX_TREE);
                            weChatComposerBind.refresh();
                            return;
                        }
                        ViewTrace.capture((View) parent, DiagnosticEvent.WX_TREE);
                        if (failed != null && failed.get() == parent) return;
                        candidate = new WeakReference<>((ViewGroup) parent);
                        candidateRow = null;
                        break;
                    }
                }
            }
            ViewGroup footer = candidate == null ? null : candidate.get();
            if (footer == null || !footer.isShown() || footer.getRootView() != decor) return;
            View pending = candidateRow == null ? null : candidateRow.get();
            if (pending != null && pending.isAttachedToWindow() && !pending.isShown()) return;
            try {
                failed = candidate;
                candidate = null;
                LayoutTrace<View> trace = ViewTrace.read(footer, DiagnosticEvent.WX_TREE);
                LayoutTrace.Roles roles = trace.roles();
                if (roles == null) {
                    HostDiagnostics.record(footer, DiagnosticEvent.CHAT_LAYOUT, trace.mapping(null));
                    return;
                }
                if (!trace.view(roles.row).isShown()) {
                    candidate = failed;
                    candidateRow = new WeakReference<>(trace.view(roles.row));
                    failed = null;
                    return;
                }
                if (matchesStructure(trace, roles)) service.restore();
                composer = bindStructure(footer, trace, roles);
                if (composer != null) {
                    failed = null;
                    HostDiagnostics.observeCapability(footer,CapabilityStore.CHAT);
                }
                HostDiagnostics.record(footer, composer == null ? DiagnosticEvent.CHAT_LAYOUT
                        : DiagnosticEvent.CHAT_BOUND, trace.mapping(roles));
                if (composer != null) composer.refresh();
            } catch (RuntimeException | LinkageError e) {
                candidate = null;
                HostDiagnostics.error("微信输入栏结构绑定", e);
            }
        }

        @Override
        public boolean onPreDraw() {
            WeChatComposer weChatComposer = this.composer;
            if (weChatComposer == null || !weChatComposer.styled || !this.composer.row.isShown()) {
                if (weChatComposer == null) service.beforeDraw();
                return true;
            }
            weChatComposer.onPreDrawFrame();
            return true;
        }
    }

    private static boolean matchesStructure(LayoutTrace<View> t,LayoutTrace.Roles r){
        return r!=null&&t.view(r.row) instanceof ViewGroup&&t.view(r.row).isShown()
                &&t.view(r.row).getLayoutParams() instanceof LinearLayout.LayoutParams
                &&t.view(r.toggle) instanceof ImageView&&t.view(r.emoji) instanceof ImageView
                &&t.view(r.plus) instanceof ImageView&&t.view(r.panel) instanceof ViewGroup
                &&t.view(r.voice) instanceof Button&&(t.view(r.send)==null||t.view(r.send) instanceof Button);
    }

    private static WeChatComposer bindStructure(ViewGroup footer, LayoutTrace<View> t, LayoutTrace.Roles r) {
        if (!(t.view(r.row).getLayoutParams() instanceof LinearLayout.LayoutParams)
                || !(t.view(r.toggle) instanceof ImageView) || !(t.view(r.emoji) instanceof ImageView)
                || !(t.view(r.plus) instanceof ImageView) || !(t.view(r.panel) instanceof ViewGroup)) return null;
        return new WeChatComposer((ViewGroup) t.view(r.row), t.view(r.field), t.view(r.surface),
                (Button) t.view(r.voice), (ImageView) t.view(r.toggle), (ImageView) t.view(r.emoji),
                (ImageView) t.view(r.plus), t.view(r.frame), t.view(r.backing), footer,
                (ViewGroup) t.view(r.panel), (Button) t.view(r.send));
    }

    private static WeChatComposer bind(ViewGroup viewGroup, ViewGroup viewGroup2) {
        View view;
        View viewFind = find(viewGroup, "o44");
        View viewFind2 = viewFind == null ? null : find(viewFind, "d9e");
        View viewFind3 = find(viewGroup, "p6x");
        View viewFind4 = find(viewGroup, "bpe");
        View viewFind5 = find(viewGroup, "bqr");
        View viewFind6 = find(viewGroup, "bjz");
        View frame = find(viewGroup2, "bl9");
        View viewFind7 = find(viewGroup2, "bl8");
        View viewFind8 = find(viewGroup2, "bkc");
        String mismatch = HostDiagnostics.type("o44", ViewGroup.class, viewFind)
                + HostDiagnostics.type("d9e", ViewGroup.class, viewFind2)
                + HostDiagnostics.type("p6x", Button.class, viewFind3)
                + HostDiagnostics.type("bpe", ImageView.class, viewFind4)
                + HostDiagnostics.type("bqr", ImageView.class, viewFind5)
                + HostDiagnostics.type("bjz", ImageView.class, viewFind6)
                + HostDiagnostics.type("bl9", LinearLayout.class, frame)
                + HostDiagnostics.type("bl8", ViewGroup.class, viewFind7)
                + HostDiagnostics.type("bkc", ViewGroup.class, viewFind8)
                + HostDiagnostics.type("qhl 参数", LinearLayout.LayoutParams.class, viewGroup.getLayoutParams())
                + (frame != viewGroup.getParent() ? " qhl 父层非 bl9" : "")
                + (viewFind != null && viewFind3 != null && viewFind.getParent() != viewFind3.getParent()
                        ? " o44 和 p6x 父层不同" : "");
        HostDiagnostics.record(viewGroup, DiagnosticEvent.WX_FOOTER, mismatch.isEmpty() ? "控件匹配" : mismatch);
        if (!(viewFind instanceof ViewGroup) || !(viewFind2 instanceof ViewGroup) || !(viewFind3 instanceof Button)
                || viewFind.getParent() != viewFind3.getParent() || !(viewFind4 instanceof ImageView)
                || !(viewFind5 instanceof ImageView) || !(viewFind6 instanceof ImageView)
                || !(viewGroup.getLayoutParams() instanceof LinearLayout.LayoutParams)
                || !(viewGroup.getParent() instanceof LinearLayout)
                || frame != (view = (View) viewGroup.getParent())) {
            return null;
        }
        if ((viewFind7 instanceof ViewGroup) && (viewFind8 instanceof ViewGroup)) {
            return new WeChatComposer(viewGroup, viewFind, viewFind2, (Button) viewFind3,
                    (ImageView) viewFind4, (ImageView) viewFind5, (ImageView) viewFind6,
                    view, viewFind7, viewGroup2, (ViewGroup) viewFind8, null);
        }
        return null;
    }

    /** Read-only equivalent of the resource and structural selectors; never construct/bind. */
    private static boolean recognizesComposer(View root){
        ViewGroup footer=findShownFooter(root,0,new int[]{0});
        if(footer==null)return WeChatServiceChat.recognizes(root);
        View row=find(footer,"qhl");
        if(row instanceof ViewGroup && row.isShown()&&matchesResource((ViewGroup)row,footer))return true;
        LayoutTrace<View> trace=ViewTrace.read(footer,DiagnosticEvent.WX_TREE);
        return matchesStructure(trace,trace.roles()) || WeChatServiceChat.recognizes(root);
    }
    private static ViewGroup findShownFooter(View v,int depth,int[] visited){
        if(v==null||!v.isShown()||depth>32||++visited[0]>2000)return null;
        if(v instanceof ViewGroup&&FOOTER_CLASS.equals(v.getClass().getName()))
            return v.getWidth()>0&&v.getHeight()>0 ? (ViewGroup)v : null;
        if(v instanceof ViewGroup){
            ViewGroup g=(ViewGroup)v;
            for(int i=0;i<g.getChildCount();i++){
                ViewGroup found=findShownFooter(g.getChildAt(i),depth+1,visited);
                if(found!=null)return found;
            }
        }
        return null;
    }
    private static boolean matchesResource(ViewGroup row,ViewGroup footer){
        View wrap=find(row,"o44"),field=wrap==null?null:find(wrap,"d9e"),voice=find(row,"p6x"),
                toggle=find(row,"bpe"),emoji=find(row,"bqr"),plus=find(row,"bjz"),
                frame=find(footer,"bl9"),backing=find(footer,"bl8"),panel=find(footer,"bkc");
        return wrap instanceof ViewGroup&&field instanceof ViewGroup&&voice instanceof Button
                &&wrap.getParent()==voice.getParent()&&toggle instanceof ImageView&&emoji instanceof ImageView
                &&plus instanceof ImageView&&row.getLayoutParams() instanceof LinearLayout.LayoutParams
                &&row.getParent() instanceof LinearLayout&&frame==row.getParent()
                &&backing instanceof ViewGroup&&panel instanceof ViewGroup;
    }

    private static View find(View view, String str) {
        int identifier = view.getResources().getIdentifier(str, "id", HostApp.WECHAT.pkg);
        if (identifier == 0) {
            return null;
        }
        return view.findViewById(identifier);
    }

    private WeChatComposer(ViewGroup row, View field, View fieldSurface, Button record,
                           ImageView toggle, ImageView emoji, ImageView add,
                           View rowFrame, View backing, ViewGroup footer, ViewGroup panel, Button structuralSend) {
        this.row = row;
        this.field = field;
        this.fieldSurface = fieldSurface;
        this.record = record;
        this.toggle = toggle;
        this.emoji = emoji;
        this.add = add;
        this.rowFrame = rowFrame;
        this.backing = backing;
        this.footer = footer;
        this.panel = panel;

        View sup = rowFrame.getParent() instanceof View ? (View) rowFrame.getParent() : null;
        this.rowSup = sup;
        View bfp = structuralSend == null ? find(footer, "bfp") : null;
        this.footerContent = bfp != null ? bfp : (backing.getParent() instanceof View && backing.getParent() != footer ? (View) backing.getParent() : null);

        View sendView = structuralSend == null ? find(row, "bql") : structuralSend;
        this.sendButton = sendView instanceof Button ? (Button) sendView : null;
        this.expandBtn = structuralSend == null ? find(row, "b0i") : null;
        this.micOverlay = structuralSend == null ? find(fieldSurface, "mep") : null;
        this.micFade = structuralSend == null ? find(fieldSurface, "l5t") : null;
        this.speechInput = WeChatLayout.unique(field, "com.tencent.mm.pluginsdk.ui.SpeechInputLayout");
        this.speechFade = WeChatLayout.speechFade(field, speechInput);
        this.speechGroup = speechFade != null ? (View) speechFade.getParent() : null;
        this.editor = findEditText(fieldSurface);

        ViewGroup scrollLayout = null;
        ViewGroup content = null;
        View bgRoot = null;
        if (footer.getParent() instanceof ViewGroup) {
            ViewGroup parent = (ViewGroup) footer.getParent();
            if (parent.getClass().getName().equals(CHATTING_SCROLL_CLASS) || "bqg".equals(entryName(parent))) {
                scrollLayout = parent;
                View bki = WeChatLayout.unique(parent, "com.tencent.mm.pluginsdk.ui.chat.ChattingContent");
                if (bki instanceof ViewGroup) {
                    content = (ViewGroup) bki;
                }
            }
            if (parent.getParent() instanceof ViewGroup) {
                ViewGroup bqh = (ViewGroup) parent.getParent();
                if (bqh.getParent() instanceof View) {
                    bgRoot = (View) bqh.getParent();
                }
            }
        }
        this.chatScrollLayout = scrollLayout;
        this.chatContent = content;
        View list = content == null ? null : WeChatLayout.unique(content,
                "com.tencent.mm.pluginsdk.ui.tools.ScrollControlRecyclerView");
        // The list is created at runtime. Require the native wrapper when
        // the host has renamed the list id inside this ChattingContent.
        this.messageList = list instanceof ViewGroup && ("bp0".equals(entryName(list))
                || (list.getParent() != null && "com.tencent.mm.ui.chatting.view.MMChattingListView"
                        .equals(list.getParent().getClass().getName()))) ? (ViewGroup) list : null;
        this.viewport = ChatViewport.bind(messageList);
        this.chatWallpaperHolder = content != null ? find(content, "bk_") : null;
        this.chatBackgroundRoot = bgRoot;

        this.originalFrameStart = rowFrame.getPaddingStart();
        this.originalFrameTop = rowFrame.getPaddingTop();
        this.originalFrameEnd = rowFrame.getPaddingEnd();
        this.originalFrameBottom = rowFrame.getPaddingBottom();
        this.originalRowPadTop = row.getPaddingTop();
        this.originalRowPadBottom = row.getPaddingBottom();
        this.originalRowMinHeight = row.getMinimumHeight();

        float f = row.getResources().getDisplayMetrics().density;
        this.density = f;
        voiceInk.setStyle(Paint.Style.STROKE);
        voiceInk.setStrokeCap(Paint.Cap.ROUND);
        voiceInk.setStrokeWidth(1.55f * f);
        this.plusDrawable = new PlusIconDrawable(f);
        this.panelCardDrawable = new PanelCardDrawable();
        this.glassRenderer = new KyantGlassRenderer(f);

        GradientDrawable rippleMask = new GradientDrawable();
        rippleMask.setColor(Color.WHITE);
        rippleMask.setCornerRadius(24.0f * f);
        this.recordRipple = new RippleDrawable(ColorStateList.valueOf(0x16000000), null, rippleMask);

        this.backdropPad = Math.round(BACKDROP_PAD_DP * f);
        if (Build.VERSION.SDK_INT >= 31) {
            this.backdropSupported = true;
            this.backdropNode = new RenderNode("wxComposerBackdrop");
        } else {
            this.backdropSupported = false;
            this.backdropNode = null;
        }
    }

    private static String entryName(View v) {
        if (v.getId() == View.NO_ID) return "";
        try {
            return v.getResources().getResourceEntryName(v.getId());
        } catch (Throwable ignored) {
            return "";
        }
    }

    private static EditText findEditText(View root) {
        if (root instanceof EditText) return (EditText) root;
        if (root instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) root;
            for (int i = 0; i < g.getChildCount(); i++) {
                EditText found = findEditText(g.getChildAt(i));
                if (found != null) return found;
            }
        }
        return null;
    }

    static void installTouchHook() {
        if (touchHookInstalled) return;
        try {
            LiquidGlassModule.hookBefore(
                    ViewGroup.class.getMethod("dispatchTouchEvent", MotionEvent.class),
                    chain -> {
                        Object self = chain.getThisObject();
                        if (!(self instanceof ViewGroup)) return;
                        if (self instanceof android.widget.RelativeLayout) {
                            WeChatHeader.touch((View) self, (MotionEvent) chain.getArg(0));
                        }
                        if (!GlassConfig.floatingChat) return;
                        WeChatServiceChat.touch((ViewGroup)self, (MotionEvent)chain.getArg(0));
                        WeChatComposer composer = ACTIVE_BY_FOOTER.get(self);
                        if (composer != null) {
                            Object arg0 = chain.getArg(0);
                            if (arg0 instanceof MotionEvent) composer.onFooterDispatchTouch((MotionEvent) arg0);
                        } else if (FOOTER_CLASS.equals(self.getClass().getName())
                                && ((MotionEvent) chain.getArg(0)).getActionMasked() == MotionEvent.ACTION_DOWN) {
                            ViewGroup footer = (ViewGroup) self;
                            footer.post(() -> probe(footer));
                            View row = find(footer, "qhl");
                            HostDiagnostics.record(footer, DiagnosticEvent.WX_UNBOUND,
                                    "qhl=" + (row == null ? "缺失" : row.isShown() ? "可见" : "隐藏")
                                            + " 窗口监听=" + WATCHED.containsKey(footer.getRootView()));
                        }
                    });
            touchHookInstalled = HostDiagnostics.footerHook = true;
        } catch (Throwable th) {
            LiquidGlassModule.logErr("install footer touch hook failed", th);
        }
    }

    private void onFooterDispatchTouch(MotionEvent event) {
        if (!this.styled || !this.row.isShown()) return;
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN) {
            this.row.getLocationOnScreen(this.touchRowLoc);
            float x = event.getRawX() - this.touchRowLoc[0];
            float y = event.getRawY() - this.touchRowLoc[1];
            float slop = GAP_DP * 0.5f * this.density;

            GlassButtonInteraction targetFx = null;
            RectF targetRect = null;
            if (!this.expandRect.isEmpty() && this.expandBtn != null && this.expandBtn.isShown()
                    && hitSlop(this.expandRect, x, y, slop)) {
                targetFx = this.expandFx;
                targetRect = this.expandRect;
            } else if (hitSlop(this.toggleRect, x, y, slop)) {
                targetFx = this.toggleFx;
                targetRect = this.toggleRect;
            } else if (this.add.isShown() && hitSlop(this.addRect, x, y, slop)) {
                targetFx = this.addFx;
                targetRect = this.addRect;
            } else if (!this.sendRect.isEmpty() && this.sendButton != null && this.sendButton.isShown()
                    && hitSlop(this.sendRect, x, y, slop)) {
                targetFx = this.sendFx;
                targetRect = this.sendRect;
            } else if (hitSlop(this.emojiRect, x, y, slop)) {
                targetFx = this.emojiFx;
                targetRect = this.emojiRect;
            } else if (this.voiceMode && hitSlop(this.pillRect, x, y, slop)) {
                targetFx = this.recordFx;
                targetRect = this.pillRect;
            }

            this.activeTouchFx = targetFx;
            this.activeTouchRect = targetRect;
            if (targetFx != null) {
                targetFx.onMotionEvent(event, targetRect, this.row);
                if (targetFx == toggleFx && toggle.isEnabled()) {
                    // Start the full glass transition on DOWN. Leave click, focus,
                    // input mode and the recording button to WeChat.
                    togglePreview = true;
                    confirmDeadlineMs = 0L;
                    morph.target(!morph.targetsVoice());
                }
                applyGeometry(false);
                row.invalidate();
                scheduleAnimFrame();
            }
            return;
        }
        if (this.activeTouchFx != null) {
            this.activeTouchFx.onMotionEvent(event, this.activeTouchRect, this.row);
            scheduleAnimFrame();
            if (activeTouchFx == toggleFx && togglePreview) {
                boolean outside = !hitSlop(toggleRect, event.getRawX() - touchRowLoc[0],
                        event.getRawY() - touchRowLoc[1], 8f * density);
                if (action == MotionEvent.ACTION_CANCEL || outside) {
                    setVoiceMode(voiceMode);
                } else if (action == MotionEvent.ACTION_UP) {
                    // WeChat crossfades the two native views for hundreds of ms.
                    // Only use a timeout to undo an unaccepted click, never to start it.
                    confirmDeadlineMs = SystemClock.uptimeMillis() + 520L;
                }
            }
            if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                this.activeTouchFx = null;
                this.activeTouchRect = null;
            }
        }
    }

    private static boolean hitSlop(RectF rect, float x, float y, float slop) {
        return !rect.isEmpty()
                && x >= rect.left - slop && x <= rect.right + slop
                && y >= rect.top - slop && y <= rect.bottom + slop;
    }

    private void attachInteractions() {
        ACTIVE_BY_FOOTER.put(this.footer, this);
        emojiImageAlpha = emoji.getImageAlpha();
        for (View view : new View[]{toggle, emoji, add, record, field, sendButton, expandBtn, speechGroup, micOverlay}) {
            if (view != null) transforms.put(view, new float[]{
                    view.getTranslationX(), view.getTranslationY(), view.getScaleX(), view.getScaleY()});
        }
        if (micFade != null) micAlpha = micFade.getAlpha();
        if (speechFade != null) speechAlpha = speechFade.getAlpha();
        rowStart = row.getPaddingStart();
        rowEnd = row.getPaddingEnd();
        if (this.touchDelegate == null) {
            this.originalTouchDelegate = this.row.getTouchDelegate();
            this.touchDelegate = new GlassButtonInteraction.MultiTouchDelegate(this.row, this.originalTouchDelegate);
            this.row.setTouchDelegate(this.touchDelegate);
        }
    }

    private void detachInteractions() {
        togglePreview = false;
        confirmDeadlineMs = 0L;
        emoji.setImageAlpha(emojiImageAlpha);
        ACTIVE_BY_FOOTER.remove(this.footer);
        this.activeTouchFx = null;
        this.activeTouchRect = null;
        if (this.touchDelegate != null) {
            if (this.row.getTouchDelegate() == this.touchDelegate) {
                this.row.setTouchDelegate(this.originalTouchDelegate);
            }
            this.touchDelegate = null;
            this.originalTouchDelegate = null;
        }
        this.toggleFx.reset();
        this.emojiFx.reset();
        this.addFx.reset();
        this.sendFx.reset();
        this.recordFx.reset();
        this.expandFx.reset();
        transforms.forEach((view, original) -> {
            view.setTranslationX(original[0]);
            view.setTranslationY(original[1]);
            view.setScaleX(original[2]);
            view.setScaleY(original[3]);
        });
        transforms.clear();
        clearedSurfaces.forEach((view, background) -> {
            if (view.getBackground() == null) replaceBackground(view, background);
        });
        clearedSurfaces.clear();
    }

    private void clearSurface(View view) {
        if (view.getBackground() == null) return;
        clearedSurfaces.putIfAbsent(view, view.getBackground());
        replaceBackground(view, null);
    }

    private void scheduleAnimFrame() {
        if (this.animScheduled || !this.styled) return;
        this.animScheduled = true;
        if (this.lastAnimNs == 0L) {
            this.lastAnimNs = SystemClock.uptimeMillis() * 1_000_000L;
        }
        Choreographer.getInstance().postFrameCallback(this.animCallback);
    }

    private void cancelAnimFrame() {
        if (this.animScheduled) {
            Choreographer.getInstance().removeFrameCallback(this.animCallback);
            this.animScheduled = false;
        }
        this.lastAnimNs = 0L;
    }

    private void onAnimationTick(long frameTimeNanos) {
        if (!this.styled || !this.row.isAttachedToWindow()) {
            this.lastAnimNs = 0L;
            return;
        }
        long now = frameTimeNanos > 0L ? frameTimeNanos : SystemClock.uptimeMillis() * 1_000_000L;
        float dt = this.lastAnimNs > 0L ? Math.min(0.05f, Math.max(0.001f, (now - this.lastAnimNs) / 1_000_000_000.0f)) : 0.016f;
        this.lastAnimNs = now;

        boolean running = false;
        if (confirmDeadlineMs != 0L) {
            boolean recording = record.getVisibility() == View.VISIBLE;
            boolean resolved = recording != (field.getVisibility() == View.VISIBLE);
            if (resolved && recording == morph.targetsVoice()) {
                setVoiceMode(recording);
            } else if (SystemClock.uptimeMillis() >= confirmDeadlineMs) {
                setVoiceMode(resolved ? recording : voiceMode);
            } else {
                running = true;
            }
        }
        running |= morph.advance(dt);

        running |= this.toggleFx.step(dt);
        running |= this.emojiFx.step(dt);
        running |= this.addFx.step(dt);
        running |= this.sendFx.step(dt);
        running |= this.recordFx.step(dt);
        running |= this.expandFx.step(dt);

        applyGeometry(false);
        this.row.invalidate();

        if (running) {
            scheduleAnimFrame();
        } else {
            this.lastAnimNs = 0L;
        }
    }

    private void refresh() {
        boolean recordVisible = this.record.getVisibility() == View.VISIBLE;
        boolean fieldVisible = this.field.getVisibility() == View.VISIBLE;
        if (this.row.isShown()) {
            if (!this.toggle.isShown() || !this.emoji.isShown()) {
                HostDiagnostics.record(row, DiagnosticEvent.WX_BLOCKED,
                        "切换可见=" + toggle.isShown() + " 表情可见=" + emoji.isShown());
                restore();
                return;
            }
            if (!this.styled && recordVisible == fieldVisible) {
                HostDiagnostics.record(row, DiagnosticEvent.WX_BLOCKED, "录音和文字可见性相同=" + fieldVisible);
                return;
            }
            if (!this.styled) {
                this.originalRow = this.row.getBackground();
                this.originalFrame = this.rowFrame.getBackground();
                this.originalBacking = this.backing.getBackground();
                this.originalFooterContent = this.footerContent != null ? this.footerContent.getBackground() : null;
                this.originalFooter = this.footer.getBackground();
                this.originalField = this.field.getBackground();
                this.originalFieldSurface = this.fieldSurface.getBackground();
                this.originalMicOverlayBg = this.micOverlay != null ? this.micOverlay.getBackground() : null;
                this.originalMicFadeBg = this.micFade != null ? this.micFade.getBackground() : null;
                this.originalRecord = this.record.getBackground();
                recordStartPadding = record.getPaddingStart();
                this.originalPanelBg = this.panel.getBackground();
                if (this.sendButton != null) {
                    this.originalSendBg = this.sendButton.getBackground();
                    this.originalSendHeight = this.sendButton.getLayoutParams() != null
                            ? this.sendButton.getLayoutParams().height
                            : ViewGroup.LayoutParams.WRAP_CONTENT;
                    if (this.sendButton.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) this.sendButton.getLayoutParams();
                        this.originalSendTopMargin = lp.topMargin;
                        this.originalSendBottomMargin = lp.bottomMargin;
                    }
                }
                if (this.editor != null && !this.editorStateCaptured) {
                    this.originalEditorGravity = this.editor.getGravity();
                    this.originalEditorPadStart = this.editor.getPaddingStart();
                    this.originalEditorPadTop = this.editor.getPaddingTop();
                    this.originalEditorPadEnd = this.editor.getPaddingEnd();
                    this.originalEditorPadBottom = this.editor.getPaddingBottom();
                    this.editorStateCaptured = true;
                }

                this.originalToggleScaleType = this.toggle.getScaleType();
                this.originalEmojiScaleType = this.emoji.getScaleType();
                this.originalAddScaleType = this.add.getScaleType();
                this.originalAddDrawable = this.add.getDrawable();
                if (!this.rowForegroundCaptured) {
                    this.originalToggleTint = this.toggle.getImageTintList();
                    this.originalEmojiTint = this.emoji.getImageTintList();
                    this.originalToggleColorFilter = this.toggle.getColorFilter();
                    this.originalEmojiColorFilter = this.emoji.getColorFilter();
                    this.originalRecordTextColors = this.record.getTextColors();
                    if (this.editor != null) {
                        this.originalEditorTextColors = this.editor.getTextColors();
                        this.originalEditorHintColors = this.editor.getHintTextColors();
                    }
                    this.fieldIcons.clear();
                    this.originalFieldIconTints.clear();
                    this.originalFieldIconFilters.clear();
                    collectImageViews(this.fieldSurface, this.fieldIcons, this.originalFieldIconTints, this.originalFieldIconFilters);
                    this.rowForegroundCaptured = true;
                }

                if (!this.marginsCaptured) {
                    if (this.field.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) this.field.getLayoutParams();
                        this.originalFieldLeftMargin = lp.leftMargin;
                        this.originalFieldRightMargin = lp.rightMargin;
                    }
                    if (this.record.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                        ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) this.record.getLayoutParams();
                        this.originalRecordLeftMargin = lp.leftMargin;
                        this.originalRecordRightMargin = lp.rightMargin;
                    }
                    this.marginsCaptured = true;
                }
                this.voiceMode = recordVisible;
                morph.reset(recordVisible);
                this.styled = true;
                attachInteractions();
            } else if (recordVisible != fieldVisible && this.voiceMode != recordVisible) {
                setVoiceMode(recordVisible);
            }

            checkHeader = true;
            callBanner.update(chatScrollLayout);
            setFrameInsets(0, 0);
            updateSurfaces();
            applyGeometry(true);
            this.row.invalidate();
            if (hasVisiblePanelContent()) {
                this.backing.invalidate();
            }
        }
    }

    private void setVoiceMode(boolean recording) {
        togglePreview = false;
        confirmDeadlineMs = 0L;
        voiceMode = recording;
        morph.target(recording);
        scheduleAnimFrame();
    }

    private void onPreDrawFrame() {
        callBanner.beforeDraw();
        if (header != null && !header.attached()) {
            header.restore();
            header = null;
            checkHeader = true;
        }
        if (header == null && checkHeader) {
            header = WeChatHeader.chat(chatBackgroundRoot, chatWallpaperHolder, messageList);
            checkHeader = false;
        }
        updateSurfaces();
        extendBackdrop();
        boolean recording = record.getVisibility() == View.VISIBLE;
        android.view.WindowInsets insets = Build.VERSION.SDK_INT >= 30 ? row.getRootWindowInsets() : null;
        boolean keyboard = Build.VERSION.SDK_INT >= 30 && insets != null
                && insets.isVisible(android.view.WindowInsets.Type.ime());
        int state = (recording ? 1 : 0) | (hasVisiblePanelContent() ? 2 : 0)
                | (header != null ? 4 : 0) | (isNight() ? 8 : 0)
                | (sendButton != null && sendButton.isShown() ? 16 : 0)
                | (keyboard ? 32 : 0) | (editor != null && editor.hasFocus() ? 64 : 0);
        if (state != diagnosticState) {
            diagnosticState = state;
            int[] location = new int[2];
            row.getLocationInWindow(location);
            HostDiagnostics.record(row, DiagnosticEvent.WX_STATE, "顶栏=" + (header != null)
                    + " 消息列表=" + (messageList != null) + " 扩展=" + (viewport != null)
                    + " 壁纸=" + (chatWallpaperHolder != null) + " 语音模式=" + recording
                    + " 面板=" + ((state & 2) != 0) + " 发送可见=" + ((state & 16) != 0)
                    + " 焦点=" + ((state & 64) != 0) + " 输入行Y=" + location[1]
                    + " 窗口高=" + row.getRootView().getHeight()
                    + " 键盘=" + (insets == null ? "未知" : keyboard ? "可见" : "隐藏"));
        }
        if (recording != (field.getVisibility() == View.VISIBLE) && recording != voiceMode) {
            setVoiceMode(recording);
        }
        applyGeometry(false);
        if (backdropStale()) {
            recordBackdrop();
            this.row.invalidate();
            if (hasVisiblePanelContent()) {
                this.backing.invalidate();
            }
        }
    }

    private void setFrameInsets(int start, int end) {
        if (this.rowFrame.getPaddingStart() == start && this.rowFrame.getPaddingEnd() == end) {
            return;
        }
        this.rowFrame.setPaddingRelative(start, this.originalFrameTop, end, this.originalFrameBottom);
    }

    private void applyGeometry(boolean allowLayoutMutations) {
        int w = this.row.getWidth();
        if (w <= 0) return;

        float circleD = Math.round(CIRCLE_DIAMETER_DP * this.density);
        int topPad = Math.round(ROW_TOP_PAD_DP * this.density);
        int botPad = Math.round(ROW_BOTTOM_PAD_DP * this.density);
        int minH = Math.round(circleD + topPad + botPad);
        if (allowLayoutMutations) {
            if (this.row.getPaddingTop() != topPad || this.row.getPaddingBottom() != botPad) {
                this.row.setPaddingRelative(0, topPad, 0, botPad);
            }
            if (this.row.getMinimumHeight() != minH) {
                this.row.setMinimumHeight(minH);
            }
        }

        unclip(this.row);
        unclip(this.rowFrame);
        unclip(this.rowSup);
        unclip(this.backing);
        unclip(this.footerContent);
        unclip(this.footer);
        // The footer itself starts at the cut line. Its parent owns that clip.
        if (chatScrollLayout != null && chatScrollLayout.getClipChildren()) {
            if (!clippedChildren.contains(chatScrollLayout)) clippedChildren.add(chatScrollLayout);
            chatScrollLayout.setClipChildren(false);
        }
        unclipUpTo(this.toggle, this.row);
        unclipUpTo(this.emoji, this.row);
        unclipUpTo(this.add, this.row);
        if (this.sendButton != null) unclipUpTo(this.sendButton, this.row);
        if (this.expandBtn != null) unclipUpTo(this.expandBtn, this.row);
        unclipUpTo(this.record, this.row);

        if (this.toggle.getScaleType() != ImageView.ScaleType.CENTER) {
            this.toggle.setScaleType(ImageView.ScaleType.CENTER);
        }
        if (this.emoji.getScaleType() != ImageView.ScaleType.CENTER) {
            this.emoji.setScaleType(ImageView.ScaleType.CENTER);
        }
        if (this.add.isShown()) {
            if (this.add.getScaleType() != ImageView.ScaleType.CENTER) {
                this.add.setScaleType(ImageView.ScaleType.CENTER);
            }
            if (this.add.getDrawable() != this.plusDrawable) {
                this.originalAddDrawable = this.add.getDrawable();
                this.add.setImageDrawable(this.plusDrawable);
            }
        }

        // WeChat can restore its own icon colors after binding. Match the native
        // theme and let the glass compensate for local wallpaper contrast.
        boolean dark = isNight();
        this.plusDrawable.setDark(dark);
        if (rowForegroundCaptured && lightInkApplied != dark) {
            adaptRowForegroundContrast(dark);
            lightInkApplied = dark;
        }

        float outer = Math.min(OUTER_MARGIN_DP * density, w * .052f);
        float gap = GAP_DP * this.density;
        float radius = circleD * 0.5f;

        float leftCenter = outer + radius;
        float rightEdge = w - outer;
        float rightCenter = rightEdge - radius;

        boolean addVisible = this.add.isShown();
        boolean sendVisible = !addVisible && this.sendButton != null && this.sendButton.isShown();

        float pillLeft = outer + circleD + gap;
        float rightBoundary;
        if (addVisible) {
            rightBoundary = rightEdge - circleD - gap;
        } else if (sendVisible) {
            rightBoundary = rightEdge - this.sendButton.getWidth() - gap;
        } else {
            rightBoundary = rightEdge;
        }

        float rowH = Math.max(minH, this.row.getHeight());
        float circleBottom = rowH - botPad;
        float circleTop = circleBottom - circleD;
        float circleCenterY = circleTop + radius;

        // Compute resting rects for all elements in row coordinates.
        this.toggleRect.set(leftCenter - radius, circleTop, leftCenter + radius, circleBottom);
        if (addVisible) {
            this.addRect.set(rightCenter - radius, circleTop, rightCenter + radius, circleBottom);
        } else {
            this.addRect.setEmpty();
        }
        if (sendVisible) {
            this.sendRect.set(rightEdge - this.sendButton.getWidth(), circleTop, rightEdge, circleBottom);
        } else {
            this.sendRect.setEmpty();
        }

        float emojiTargetCenter = rightBoundary - radius;
        this.emojiRect.set(emojiTargetCenter - radius, circleTop, emojiTargetCenter + radius, circleBottom);

        // Animate the glass without relaying out the native controls or moving hit boxes.
        float pillRight = rightBoundary + morph.rightPullDp() * density - (circleD + gap) * morph.contraction();
        float lift = morph.liftDp() * density;
        float pillTop = circleTop - lift * .5f;
        float pillBottom = circleBottom + lift * .5f;
        View activeCenter = this.voiceMode ? this.record : this.field;
        boolean multiline = !this.voiceMode && isMultilineEditor();
        if (multiline && activeCenter.getWidth() > 0 && activeCenter.getHeight() > 0
                && ViewGeom.drawingPositionIn(activeCenter, this.row, this.origin)) {
            float natTop = this.origin[1] - activeCenter.getTranslationY();
            float natBot = natTop + activeCenter.getHeight();
            pillTop = Math.min(pillTop, natTop - 2.0f * this.density);
            pillBottom = Math.max(circleBottom, natBot + 2.0f * this.density);
        }
        this.pillRect.set(pillLeft - morph.leftPullDp() * density, pillTop,
                Math.max(pillLeft + circleD, pillRight), pillBottom);

        // Apply interactive gel-flex lean/scale to each view + register full visual hit rects.
        this.toggleFx.computeTransform(this.toggleRect, this.density, this.txToggleRect, this.txVec, this.litToggle);
        float swell = Math.max(1f, morph.toggleScale() / Math.max(1f, txVec[2]));
        txToggleRect.inset((1f - swell) * txToggleRect.width() * .5f,
                (1f - swell) * txToggleRect.height() * .5f);
        txVec[2] *= swell;
        txVec[3] *= swell;
        applyViewTransform(this.toggle, leftCenter, circleCenterY, this.txVec);

        if (addVisible) {
            this.addFx.computeTransform(this.addRect, this.density, this.txAddRect, this.txVec, this.litAdd);
            applyViewTransform(this.add, rightCenter, circleCenterY, this.txVec);
        } else if (sendVisible) {
            if (allowLayoutMutations) {
                ViewGroup.LayoutParams rawLp = this.sendButton.getLayoutParams();
                boolean changed = false;
                if (rawLp != null && rawLp.height != Math.round(circleD)) {
                    rawLp.height = Math.round(circleD);
                    changed = true;
                }
                if (rawLp instanceof ViewGroup.MarginLayoutParams) {
                    ViewGroup.MarginLayoutParams mlp = (ViewGroup.MarginLayoutParams) rawLp;
                    if (mlp.topMargin != 0 || mlp.bottomMargin != 0) {
                        mlp.topMargin = 0;
                        mlp.bottomMargin = 0;
                        changed = true;
                    }
                }
                if (changed) {
                    this.sendButton.setLayoutParams(rawLp);
                }
            }
            if (!this.sendStyled) {
                GradientDrawable sendBg = new GradientDrawable();
                sendBg.setColor(0xFF07C160);
                sendBg.setCornerRadius(radius);
                this.sendButton.setBackground(sendBg);
                this.sendStyled = true;
            }
            this.sendFx.computeTransform(this.sendRect, this.density, this.txSendRect, this.txVec, this.litSend);
            applyViewTransformRightAligned(this.sendButton, rightEdge, circleCenterY, this.txVec);
        }

        if (this.expandBtn != null && this.expandBtn.isShown()) {
            clearSurface(this.expandBtn);
            if (ViewGeom.drawingPositionIn(this.expandBtn, this.row, this.origin)) {
                float ey = (this.origin[1] - this.expandBtn.getTranslationY()) + this.expandBtn.getHeight() * 0.5f;
                float er = Math.max(16.0f * this.density,
                        Math.min(this.expandBtn.getWidth(), this.expandBtn.getHeight()) * 0.5f + 2.0f * this.density);
                this.expandRect.set(leftCenter - er, ey - er, leftCenter + er, ey + er);
                this.expandFx.computeTransform(this.expandRect, this.density, this.txExpandRect, this.txVec, this.litExpand);
                applyViewTransform(this.expandBtn, leftCenter, ey, this.txVec);
            }
        } else {
            this.expandRect.setEmpty();
        }

        this.emojiFx.computeTransform(this.emojiRect, this.density, this.txEmojiRect, this.txVec, this.litEmoji);
        float bubble = morph.emojiScale();
        if (emojiFx.dragReach(density) > 0f) bubble = 1f;
        txEmojiRect.inset(txEmojiRect.width() * .5f * (1f - bubble),
                txEmojiRect.height() * .5f * (1f - bubble));
        int imageAlpha = Math.round(emojiImageAlpha * morph.iconOpacity());
        if (emoji.getImageAlpha() != imageAlpha) emoji.setImageAlpha(imageAlpha);
        float iconScale = 1.10f * morph.iconScale();
        txVec[2] *= iconScale;
        txVec[3] *= iconScale;
        float slide = morph.iconOffsetDp() * density;
        applyViewTransform(emoji, emojiTargetCenter + slide, circleCenterY, txVec);
        if (record.getVisibility() == View.VISIBLE) {
            this.recordFx.computeTransform(this.pillRect, this.density, this.txPillRect, this.txVec, this.litPill);
            applyRecordTransform(circleCenterY, this.txVec);
        } else {
            this.txPillRect.set(this.pillRect);
            this.litPill[0] = this.pillRect.centerX();
            this.litPill[1] = this.pillRect.centerY();
            if (this.record.getScaleX() != 1.0f) this.record.setScaleX(1.0f);
            if (this.record.getScaleY() != 1.0f) this.record.setScaleY(1.0f);
        }

        // Vertically center single-line editor field & record button cleanly inside pillRect.
        if (!this.voiceMode && this.field.getHeight() > 0 && ViewGeom.drawingPositionIn(this.field, this.row, this.origin)) {
            if (multiline) {
                if (this.field.getTranslationY() != 0.0f) {
                    this.field.setTranslationY(0.0f);
                }
            } else {
                float nativeFieldCenterY = (this.origin[1] - this.field.getTranslationY()) + this.field.getHeight() * 0.5f;
                float dy = circleCenterY - nativeFieldCenterY;
                if (Math.abs(this.field.getTranslationY() - dy) > 0.4f) {
                    this.field.setTranslationY(dy);
                }
            }
        }

        if (!voiceMode) {
            if (speechGroup != null && speechGroup.isShown()) {
                alignMicrophone(speechGroup, speechInput, emojiTargetCenter, circleCenterY);
            } else if (micOverlay != null && micOverlay.isShown()) {
                alignMicrophone(micOverlay, micOverlay, emojiTargetCenter, circleCenterY);
            }
        }

        if (allowLayoutMutations) {
            ViewParent uusParent = this.field.getParent();
            if (uusParent instanceof View && ViewGeom.drawingPositionIn((View) uusParent, this.row, this.origin)) {
                View uus = (View) uusParent;
                float uusLeft = this.origin[0];
                float uusRight = uusLeft + uus.getWidth();
                int desiredFieldLeft = Math.max(0, Math.round((pillLeft + 8.0f * this.density) - uusLeft));
                // Keep field clear of emoji hit-rect so taps on emoji never fall into field.
                int desiredFieldRight = Math.max(0, Math.round(uusRight - (emojiTargetCenter - radius - 2.0f * this.density)));
                if (this.field.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                    ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) this.field.getLayoutParams();
                    if (lp.leftMargin != desiredFieldLeft || lp.rightMargin != desiredFieldRight) {
                        lp.leftMargin = desiredFieldLeft;
                        lp.rightMargin = desiredFieldRight;
                        this.field.setLayoutParams(lp);
                    }
                }
                float voicePillRight = rightBoundary - circleD - gap;
                int desiredRecLeft = Math.max(0, Math.round(pillLeft - uusLeft));
                int desiredRecRight = Math.max(0, Math.round(uusRight - voicePillRight));
                if (record.getVisibility() == View.VISIBLE) {
                    int space = Math.round(18f * density);
                    float labelWidth = android.text.Layout.getDesiredWidth(record.getText(), record.getPaint());
                    boolean fits = labelWidth + space + recordStartPadding + record.getPaddingEnd()
                            + 16f * density <= voicePillRight - pillLeft;
                    setWaveSpace(fits && record.getLayoutDirection() == View.LAYOUT_DIRECTION_LTR ? space : 0);
                }
                if (this.record.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                    ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) this.record.getLayoutParams();
                    if (lp.leftMargin != desiredRecLeft || lp.rightMargin != desiredRecRight) {
                        lp.leftMargin = desiredRecLeft;
                        lp.rightMargin = desiredRecRight;
                        this.record.setLayoutParams(lp);
                    }
                }
            }

            if (this.editor != null) {
                int pStart = Math.round(8.0f * this.density);
                int pVert = Math.round((multiline ? 8.0f : 5.0f) * this.density);
                int desiredGravity = (this.editor.getGravity() & Gravity.HORIZONTAL_GRAVITY_MASK)
                        | (multiline ? Gravity.TOP : Gravity.CENTER_VERTICAL);
                if (this.editor.getGravity() != desiredGravity) {
                    this.editor.setGravity(desiredGravity);
                }
                if (this.editor.getPaddingStart() != pStart || this.editor.getPaddingEnd() != pStart
                        || this.editor.getPaddingTop() != pVert || this.editor.getPaddingBottom() != pVert) {
                    this.editor.setPaddingRelative(pStart, pVert, pStart, pVert);
                }
            }
        }

        // Update multi-target TouchDelegate so the full 44dp visual circles respond everywhere.
        if (this.touchDelegate != null) {
            float hitPad = gap * 0.5f;
            this.touchDelegate.setTarget(this.toggle, this.toggleRect, hitPad);
            this.touchDelegate.setTarget(this.emoji, this.emojiRect, hitPad);
            if (addVisible) {
                this.touchDelegate.setTarget(this.add, this.addRect, hitPad);
            } else {
                this.touchDelegate.clearTarget(this.add);
            }
            if (!this.expandRect.isEmpty()) {
                this.touchDelegate.setTarget(this.expandBtn, this.expandRect, hitPad);
            } else if (this.expandBtn != null) {
                this.touchDelegate.clearTarget(this.expandBtn);
            }
        }
    }

    private void alignMicrophone(View group, View icon, float emojiX, float centerY) {
        if (icon.getWidth() <= 0 || icon.getWidth() > 52f * density || icon.getHeight() <= 0
                || !icon.isShown() || !ViewGeom.drawingPositionIn(icon, row, origin)) return;
        // Move the native touch parent too. Keep expanded speech controls in WeChat's layout.
        float dx = emojiX - 40f * density - (origin[0] + icon.getWidth() * .5f);
        float dy = centerY - (origin[1] + icon.getHeight() * .5f);
        if (Math.abs(dx) > 16f * density || Math.abs(dy) > 12f * density) return;
        if (Math.abs(dx) > .25f) group.setTranslationX(group.getTranslationX() + dx);
        if (Math.abs(dy) > .25f) group.setTranslationY(group.getTranslationY() + dy);
    }

    private boolean isMultilineEditor() {
        if (this.editor != null && this.editor.getLineCount() > 1) {
            return true;
        }
        float circleD = CIRCLE_DIAMETER_DP * this.density;
        return this.field.getHeight() > circleD + 4.0f * this.density;
    }

    private void applyViewTransform(View v, float targetCenterX, float targetCenterY, float[] tx) {
        if (ViewGeom.drawingPositionIn(v, this.row, this.origin)) {
            float nativeCenterX = (this.origin[0] - v.getTranslationX()) + v.getWidth() * 0.5f;
            float nativeCenterY = (this.origin[1] - v.getTranslationY()) + v.getHeight() * 0.5f;
            float dx = (targetCenterX + tx[0]) - nativeCenterX;
            float dy = (targetCenterY + tx[1]) - nativeCenterY;
            if (Math.abs(v.getTranslationX() - dx) > 0.2f) v.setTranslationX(dx);
            if (Math.abs(v.getTranslationY() - dy) > 0.2f) v.setTranslationY(dy);
            if (Math.abs(v.getScaleX() - tx[2]) > 0.002f) v.setScaleX(tx[2]);
            if (Math.abs(v.getScaleY() - tx[3]) > 0.002f) v.setScaleY(tx[3]);
        }
    }

    private void applyViewTransformRightAligned(View v, float targetRight, float targetCenterY, float[] tx) {
        if (ViewGeom.drawingPositionIn(v, this.row, this.origin)) {
            float nativeRight = (this.origin[0] - v.getTranslationX()) + v.getWidth();
            float nativeCenterY = (this.origin[1] - v.getTranslationY()) + v.getHeight() * 0.5f;
            float dx = (targetRight + tx[0]) - nativeRight;
            float dy = (targetCenterY + tx[1]) - nativeCenterY;
            if (Math.abs(v.getTranslationX() - dx) > 0.2f) v.setTranslationX(dx);
            if (Math.abs(v.getTranslationY() - dy) > 0.2f) v.setTranslationY(dy);
            if (Math.abs(v.getScaleX() - tx[2]) > 0.002f) v.setScaleX(tx[2]);
            if (Math.abs(v.getScaleY() - tx[3]) > 0.002f) v.setScaleY(tx[3]);
        }
    }

    private void setWaveSpace(int space) {
        if (waveSpace == space) return;
        waveSpace = space;
        record.setPaddingRelative(recordStartPadding + space, record.getPaddingTop(),
                record.getPaddingEnd(), record.getPaddingBottom());
    }

    // Draw beside the native label, leaving the long-press target and text intact.
    private void drawVoiceWaves(Canvas canvas) {
        android.text.Layout layout = record.getLayout();
        if (record.getVisibility() != View.VISIBLE || waveSpace == 0 || layout == null || layout.getLineCount() != 1
                || !ViewGeom.drawingPositionIn(record, row, origin)) return;
        float cx = origin[0] + record.getCompoundPaddingLeft() + layout.getLineLeft(0) - waveSpace;
        float cy = origin[1] + record.getHeight() * .5f;
        if (cx < txPillRect.left + 5f * density) return;
        voiceInk.setColor(record.getCurrentTextColor());
        voiceInk.setAlpha(Math.round(voiceInk.getAlpha() * record.getAlpha()));
        for (int i = 0; i < 3; i++) {
            float r = (3f + 3.6f * i) * density;
            canvas.drawArc(cx - r, cy - r, cx + r, cy + r, -42f, 84f, false, voiceInk);
        }
    }

    private void applyRecordTransform(float targetCenterY, float[] tx) {
        if (ViewGeom.drawingPositionIn(this.record, this.row, this.origin)) {
            float nativeCenterY = (this.origin[1] - this.record.getTranslationY()) + this.record.getHeight() * 0.5f;
            float dy = (targetCenterY + tx[1]) - nativeCenterY;
            float nativeCenterX = origin[0] - record.getTranslationX() + record.getWidth() * .5f;
            float dx = txPillRect.centerX() - nativeCenterX;
            if (Math.abs(record.getTranslationX() - dx) > .2f) record.setTranslationX(dx);
            if (Math.abs(this.record.getTranslationY() - dy) > 0.2f) this.record.setTranslationY(dy);
            // Keep label readable with gentle scale during press/drag.
            float labelScale = 1.0f + (tx[2] - 1.0f) * 0.35f;
            if (Math.abs(this.record.getScaleX() - labelScale) > 0.002f) this.record.setScaleX(labelScale);
            if (Math.abs(this.record.getScaleY() - labelScale) > 0.002f) this.record.setScaleY(labelScale);
        }
    }

    private void unclip(View view) {
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            if (vg.getClipChildren()) {
                if (!clippedChildren.contains(vg)) clippedChildren.add(vg);
                vg.setClipChildren(false);
            }
            if (vg.getClipToPadding()) {
                if (!clippedPadding.contains(vg)) clippedPadding.add(vg);
                vg.setClipToPadding(false);
            }
        }
    }

    private void unclipUpTo(View view, View stopAt) {
        ViewParent p = view.getParent();
        while (p instanceof ViewGroup) {
            unclip((ViewGroup) p);
            if (p == stopAt) break;
            p = p.getParent();
        }
    }

    // The wallpaper and live message rows both need to reach the screen edges.
    private void extendBackdrop() {
        if (chatContent == null || chatScrollLayout == null) return;
        if (messageList != null) {
            unclipUpTo(messageList, chatContent);
            unclip(messageList);
        } else {
            unclip(chatContent);
        }
        int bottom = Math.min(footer.getBottom(), chatScrollLayout.getHeight() + chatScrollLayout.getScrollY());
        int top = -WeChatLayout.chatTopInset(chatBackgroundRoot, chatScrollLayout, header != null);
        if (viewport != null) {
            int below = hasVisiblePanelContent() ? Math.min(footer.getTop() + row.getHeight(), bottom) : bottom;
            viewport.update(-top, Math.max(0, below - chatContent.getBottom()));
        }
        View holder = chatWallpaperHolder;
        if (holder == null || holder.getParent() != chatContent || holder.getHeight() <= 0
                || holder.getWidth() <= 0 || holder.getVisibility() != View.VISIBLE) return;
        int target = bottom - chatContent.getTop() - top;
        if (!wallpaperResized || holder.getHeight() != extendedHeight) {
            wallpaperHeight = holder.getHeight();
            wallpaperTop = holder.getTop();
        }
        target = Math.max(target, wallpaperHeight);
        if (holder.getHeight() != target || holder.getTop() != top) {
            sizeWallpaper(holder, top, target);
            extendedHeight = target;
            wallpaperResized = true;
        }
    }

    private static void sizeWallpaper(View holder, int top, int height) {
        int width = holder.getWidth();
        holder.measure(View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY),
                View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY));
        holder.layout(holder.getLeft(), top, holder.getLeft() + width, top + height);
    }

    private void drawFooterBackdrop(Canvas canvas, int[] originInWindow) {
        // The fallback color is used only inside the offscreen optical sample.
        canvas.drawColor(isNight() ? 0xFF111111 : 0xFFEDEDED);
        if (chatBackgroundRoot != null && chatBackgroundRoot.getBackground() != null) {
            chatBackgroundRoot.getLocationInWindow(probeLoc);
            int save = canvas.save();
            canvas.translate(probeLoc[0] - originInWindow[0], probeLoc[1] - originInWindow[1]);
            chatBackgroundRoot.getBackground().draw(canvas);
            canvas.restoreToCount(save);
        }
        View source = canvas.isHardwareAccelerated() ? chatContent : chatWallpaperHolder;
        if (source == null || !source.isShown()) return;
        source.getLocationInWindow(probeLoc);
        int save = canvas.save();
        canvas.translate(probeLoc[0] - originInWindow[0], probeLoc[1] - originInWindow[1]);
        source.draw(canvas);
        canvas.restoreToCount(save);
    }

    private void updateSurfaces() {
        if (this.row.getBackground() != this) {
            this.originalRow = this.row.getBackground();
            replaceBackground(this.row, this);
        }
        if (this.rowFrame.getBackground() != null) {
            this.originalFrame = this.rowFrame.getBackground();
            replaceBackground(this.rowFrame, null);
        }
        boolean panelOpen = hasVisiblePanelContent();

        Drawable backingBg = this.backing.getBackground();
        if (panelOpen) {
            if (backingBg != this.panelCardDrawable) {
                if (backingBg != null) {
                    this.originalBacking = backingBg;
                }
                replaceBackground(this.backing, this.panelCardDrawable);
            }
        } else {
            if (backingBg != null && backingBg != this.panelCardDrawable) {
                this.originalBacking = backingBg;
            }
            if (backingBg != null) {
                replaceBackground(this.backing, null);
            }
        }

        if (this.footerContent != null) {
            Drawable fcBg = this.footerContent.getBackground();
            if (fcBg != null) {
                this.originalFooterContent = fcBg;
                replaceBackground(this.footerContent, null);
            }
        }

        if (this.footer.getBackground() != null) {
            this.originalFooter = this.footer.getBackground();
            replaceBackground(this.footer, null);
        }

        updatePanelCardClipping(panelOpen);

        if (this.field.getBackground() != null) {
            this.originalField = this.field.getBackground();
            replaceBackground(this.field, null);
        }
        if (this.fieldSurface.getBackground() != null) {
            this.originalFieldSurface = this.fieldSurface.getBackground();
            replaceBackground(this.fieldSurface, null);
        }
        if (this.micOverlay != null && this.micOverlay.getBackground() != null) {
            this.originalMicOverlayBg = this.micOverlay.getBackground();
            replaceBackground(this.micOverlay, null);
        }
        if (this.micFade != null) {
            if (this.micFade.getBackground() != null) {
                this.originalMicFadeBg = this.micFade.getBackground();
                replaceBackground(this.micFade, null);
            }
            if (this.micFade.getAlpha() != 0.0f) {
                this.micFade.setAlpha(0.0f);
            }
        }
        if (this.speechFade != null && this.speechFade.getAlpha() != 0.0f) {
            this.speechFade.setAlpha(0.0f);
        }
        if (this.fieldSurface instanceof ViewGroup) {
            ViewGroup fs = (ViewGroup) this.fieldSurface;
            for (int i = 0; i < fs.getChildCount(); i++) {
                View c = fs.getChildAt(i);
                if (c != this.editor) clearSurface(c);
            }
        }
        if (this.record.getBackground() != this.recordRipple) {
            this.originalRecord = this.record.getBackground();
            replaceBackground(this.record, this.recordRipple);
        }
    }

    private void updatePanelCardClipping(boolean panelOpen) {
        if (!panelOpen) {
            if (this.panelClipped) {
                this.panel.setClipToOutline(this.originalPanelClip);
                this.panel.setOutlineProvider(this.originalPanelOutline);
                this.panelClipped = false;
            }
            if (this.panel.getBackground() == null && this.originalPanelBg != null) {
                replaceBackground(this.panel, this.originalPanelBg);
            }
            restoreClearedPanelChildren();
            restoreAdaptedPanelLabels();
            return;
        }

        int pw = this.panel.getWidth();
        int ph = this.panel.getHeight();
        if (pw <= 0 || ph <= 0) return;

        Drawable panelBg = this.panel.getBackground();
        if (panelBg != null) {
            this.originalPanelBg = panelBg;
            replaceBackground(this.panel, null);
        }
        stripOpaquePanelChildBgs(this.panel, pw, 0);
        adaptPanelLabelColors(this.panel, 0);

        float visiblePanelH = ph;
        if (this.chatScrollLayout != null) {
            int[] scrollLoc = new int[2];
            int[] panelLoc = new int[2];
            this.chatScrollLayout.getLocationInWindow(scrollLoc);
            this.panel.getLocationInWindow(panelLoc);
            float onScreenH = (scrollLoc[1] + this.chatScrollLayout.getHeight()) - panelLoc[1];
            if (onScreenH > 120.0f * this.density) {
                visiblePanelH = Math.min(ph, onScreenH);
            }
        }
        // Flush on left, right, and bottom edges; keep only the top gap below the chat bar.
        boolean outlineChanged = panelCardRectInPanel.width() != pw
                || panelCardRectInPanel.height() != visiblePanelH;
        this.panelCardRectInPanel.set(0.0f, 0.0f, pw, visiblePanelH);

        if (ViewGeom.drawingPositionIn(this.panel, this.backing, this.origin)) {
            this.panelCardRectInBacking.set(
                    this.origin[0] + this.panelCardRectInPanel.left,
                    this.origin[1] + this.panelCardRectInPanel.top,
                    this.origin[0] + this.panelCardRectInPanel.right,
                    this.origin[1] + this.panelCardRectInPanel.bottom);
        }

        if (!this.panelClipped) {
            this.originalPanelClip = this.panel.getClipToOutline();
            this.originalPanelOutline = this.panel.getOutlineProvider();
            this.panel.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    if (!panelCardRectInPanel.isEmpty()) {
                        float r = Math.min(PANEL_CORNER_DP * density,
                                Math.min(panelCardRectInPanel.width() * 0.5f, panelCardRectInPanel.height()));
                        panelCornerRadii[0] = r;
                        panelCornerRadii[1] = r;
                        panelCornerRadii[2] = r;
                        panelCornerRadii[3] = r;
                        panelCornerRadii[4] = 0.0f;
                        panelCornerRadii[5] = 0.0f;
                        panelCornerRadii[6] = 0.0f;
                        panelCornerRadii[7] = 0.0f;
                        panelClipPath.rewind();
                        panelClipPath.addRoundRect(panelCardRectInPanel, panelCornerRadii, Path.Direction.CW);
                        if (Build.VERSION.SDK_INT >= 30) {
                            outline.setPath(panelClipPath);
                        } else {
                            outline.setConvexPath(panelClipPath);
                        }
                    }
                }
            });
            this.panel.setClipToOutline(true);
            this.panelClipped = true;
        } else if (outlineChanged) {
            this.panel.invalidateOutline();
        }
    }

    private void stripOpaquePanelChildBgs(View view, int pw, int depth) {
        if (depth > 8 || !(view instanceof ViewGroup)) return;
        ViewGroup vg = (ViewGroup) view;
        for (int i = 0; i < vg.getChildCount(); i++) {
            View c = vg.getChildAt(i);
            if (c.getVisibility() != View.VISIBLE) continue;
            Drawable bg = c.getBackground();
            Drawable fg = c.getForeground();
            // Clear all full-width sheet/header strips (e.g. AppPanel, SmileyPanel dcy/dcb).
            boolean isFullWidthStrip = c.getWidth() >= pw * 0.85f;
            if (bg != null && isFullWidthStrip) {
                if (!this.clearedPanelChildren.contains(c)) {
                    this.clearedPanelChildren.add(c);
                    this.clearedPanelChildBgs.add(bg);
                }
                c.setBackground(null);
            }
            if (fg != null && isFullWidthStrip) {
                if (!this.clearedPanelFgViews.contains(c)) {
                    this.clearedPanelFgViews.add(c);
                    this.clearedPanelChildFgs.add(fg);
                }
                c.setForeground(null);
            }
            String childName = entryName(c);
            if ("dcy".equals(childName)) {
                if (this.fadedDcyView != c) {
                    this.fadedDcyView = c;
                    this.originalDcyAlpha = c.getAlpha();
                }
                if (c.getAlpha() != 0.0f) {
                    c.setAlpha(0.0f);
                }
            } else if ("dcv".equals(childName)) {
                if (this.suppressedDcvView != c) {
                    this.suppressedDcvView = c;
                    this.originalDcvWillNotDraw = c.willNotDraw();
                }
                if (!c.willNotDraw()) {
                    c.setWillNotDraw(true);
                }
            }
            stripOpaquePanelChildBgs(c, pw, depth + 1);
        }
    }

    private void adaptPanelLabelColors(View view, int depth) {
        if (depth > 12) return;
        if (view instanceof TextView) {
            String name = entryName(view);
            if ("a12".equals(name) || "dd3".equals(name)) {
                TextView tv = (TextView) view;
                int idx = this.adaptedPanelLabels.indexOf(tv);
                if (idx < 0) {
                    this.adaptedPanelLabels.add(tv);
                    this.originalPanelLabelColors.add(tv.getTextColors());
                    idx = this.adaptedPanelLabels.size() - 1;
                }
                if (this.panelAverageLuminance <= 0.5f) {
                    if (tv.getCurrentTextColor() != 0xEBFFFFFF) tv.setTextColor(0xEBFFFFFF);
                } else {
                    ColorStateList orig = this.originalPanelLabelColors.get(idx);
                    if (orig != null && tv.getTextColors() != orig) tv.setTextColor(orig);
                }
            }
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                View c = vg.getChildAt(i);
                if (c.getVisibility() == View.VISIBLE) {
                    adaptPanelLabelColors(c, depth + 1);
                }
            }
        }
    }

    private void restoreClearedPanelChildren() {
        for (int i = 0; i < this.clearedPanelChildren.size(); i++) {
            View c = this.clearedPanelChildren.get(i);
            Drawable bg = this.clearedPanelChildBgs.get(i);
            if (c.getBackground() == null && bg != null) {
                c.setBackground(bg);
            }
        }
        this.clearedPanelChildren.clear();
        this.clearedPanelChildBgs.clear();
        for (int i = 0; i < this.clearedPanelFgViews.size(); i++) {
            View c = this.clearedPanelFgViews.get(i);
            Drawable fg = this.clearedPanelChildFgs.get(i);
            if (c.getForeground() == null && fg != null) {
                c.setForeground(fg);
            }
        }
        this.clearedPanelFgViews.clear();
        this.clearedPanelChildFgs.clear();
        if (this.fadedDcyView != null) {
            this.fadedDcyView.setAlpha(this.originalDcyAlpha);
            this.fadedDcyView = null;
        }
        if (this.suppressedDcvView != null) {
            this.suppressedDcvView.setWillNotDraw(this.originalDcvWillNotDraw);
            this.suppressedDcvView = null;
        }
    }

    private void restoreAdaptedPanelLabels() {
        for (int i = 0; i < this.adaptedPanelLabels.size(); i++) {
            TextView tv = this.adaptedPanelLabels.get(i);
            ColorStateList orig = this.originalPanelLabelColors.get(i);
            if (orig != null) {
                tv.setTextColor(orig);
            }
        }
        this.adaptedPanelLabels.clear();
        this.originalPanelLabelColors.clear();
    }

    private boolean hasVisiblePanelContent() {
        if (!this.panel.isShown()) {
            return false;
        }
        for (int i = 0; i < this.panel.getChildCount(); i++) {
            View childAt = this.panel.getChildAt(i);
            if (childAt.getVisibility() == View.VISIBLE && childAt.getAlpha() > 0.0f
                    && childAt.getWidth() > 0 && childAt.getHeight() > 0) {
                return true;
            }
        }
        return false;
    }

    private void restore() {
        if (!this.styled) return;
        cancelAnimFrame();
        if (header != null) {
            header.restore();
            header = null;
        }
        callBanner.restore();
        if (viewport != null) viewport.update(0, 0);
        detachInteractions();
        setWaveSpace(0);

        if (this.row.getBackground() == this) {
            replaceBackground(this.row, this.originalRow);
        }
        this.row.setPaddingRelative(rowStart, this.originalRowPadTop, rowEnd, this.originalRowPadBottom);
        this.row.setMinimumHeight(this.originalRowMinHeight);
        this.rowFrame.setPaddingRelative(this.originalFrameStart, this.originalFrameTop, this.originalFrameEnd, this.originalFrameBottom);

        if (this.rowFrame.getBackground() == null && this.originalFrame != null) {
            replaceBackground(this.rowFrame, this.originalFrame);
        }
        if (this.backing.getBackground() == null || this.backing.getBackground() == this.panelCardDrawable) {
            replaceBackground(this.backing, this.originalBacking);
        }
        if (this.footerContent != null && this.footerContent.getBackground() == null && this.originalFooterContent != null) {
            replaceBackground(this.footerContent, this.originalFooterContent);
        }
        if (this.footer.getBackground() == null && this.originalFooter != null) {
            replaceBackground(this.footer, this.originalFooter);
        }
        if (this.panelClipped) {
            this.panel.setClipToOutline(this.originalPanelClip);
            this.panel.setOutlineProvider(this.originalPanelOutline);
            this.panelClipped = false;
        }
        if (this.panel.getBackground() == null && this.originalPanelBg != null) {
            replaceBackground(this.panel, this.originalPanelBg);
        }
        restoreClearedPanelChildren();
        restoreAdaptedPanelLabels();
        restoreRowForegroundContrast();

        if (this.field.getBackground() == null) {
            replaceBackground(this.field, this.originalField);
        }
        if (this.fieldSurface.getBackground() == null) {
            replaceBackground(this.fieldSurface, this.originalFieldSurface);
        }
        if (this.micOverlay != null && this.micOverlay.getBackground() == null && this.originalMicOverlayBg != null) {
            replaceBackground(this.micOverlay, this.originalMicOverlayBg);
        }
        if (this.micFade != null) {
            if (this.micFade.getBackground() == null && this.originalMicFadeBg != null) {
                replaceBackground(this.micFade, this.originalMicFadeBg);
            }
            this.micFade.setAlpha(micAlpha);
        }
        if (this.speechFade != null) {
            this.speechFade.setAlpha(speechAlpha);
        }
        if (this.sendButton != null && this.sendStyled) {
            replaceBackground(this.sendButton, this.originalSendBg);
            ViewGroup.LayoutParams lp = this.sendButton.getLayoutParams();
            if (lp != null) {
                lp.height = this.originalSendHeight;
                if (lp instanceof ViewGroup.MarginLayoutParams) {
                    ((ViewGroup.MarginLayoutParams) lp).topMargin = this.originalSendTopMargin;
                    ((ViewGroup.MarginLayoutParams) lp).bottomMargin = this.originalSendBottomMargin;
                }
                this.sendButton.setLayoutParams(lp);
            }
            this.sendStyled = false;
        }
        if (this.editor != null && this.editorStateCaptured) {
            this.editor.setGravity(this.originalEditorGravity);
            this.editor.setPaddingRelative(this.originalEditorPadStart, this.originalEditorPadTop,
                    this.originalEditorPadEnd, this.originalEditorPadBottom);
            this.editorStateCaptured = false;
        }
        if (this.record.getBackground() == this.recordRipple) {
            replaceBackground(this.record, this.originalRecord);
        }

        if (this.originalToggleScaleType != null) this.toggle.setScaleType(this.originalToggleScaleType);
        if (this.originalEmojiScaleType != null) this.emoji.setScaleType(this.originalEmojiScaleType);
        if (this.originalAddScaleType != null) this.add.setScaleType(this.originalAddScaleType);
        if (this.add.getDrawable() == this.plusDrawable) {
            this.add.setImageDrawable(this.originalAddDrawable);
        }
        if (this.marginsCaptured) {
            if (this.field.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) this.field.getLayoutParams();
                lp.leftMargin = this.originalFieldLeftMargin;
                lp.rightMargin = this.originalFieldRightMargin;
                this.field.setLayoutParams(lp);
            }
            if (this.record.getLayoutParams() instanceof ViewGroup.MarginLayoutParams) {
                ViewGroup.MarginLayoutParams lp = (ViewGroup.MarginLayoutParams) this.record.getLayoutParams();
                lp.leftMargin = this.originalRecordLeftMargin;
                lp.rightMargin = this.originalRecordRightMargin;
                this.record.setLayoutParams(lp);
            }
        }
        marginsCaptured = false;
        if (wallpaperResized && chatWallpaperHolder.getHeight() == extendedHeight) {
            sizeWallpaper(chatWallpaperHolder, wallpaperTop, wallpaperHeight);
        }
        wallpaperResized = false;
        for (ViewGroup group : clippedChildren) group.setClipChildren(true);
        for (ViewGroup group : clippedPadding) group.setClipToPadding(true);
        clippedChildren.clear();
        clippedPadding.clear();
        this.backdropRecorded = false;
        if (Build.VERSION.SDK_INT >= 31 && backdropNode != null) backdropNode.discardDisplayList();
        this.styled = false;
    }

    private boolean isNight() {
        return (this.row.getResources().getConfiguration().uiMode & 48) == 32;
    }

    private boolean backdropStale() {
        if (!this.backdropSupported || this.row.getWidth() <= 0 || this.row.getHeight() <= 0) {
            return false;
        }
        if (!this.backdropRecorded) return true;
        boolean panelOpen = hasVisiblePanelContent();
        if (panelOpen != this.lastPanelOpen) return true;
        int targetH = panelOpen && this.backing.getHeight() > this.row.getHeight()
                ? this.backing.getHeight()
                : this.row.getHeight();
        if (this.row.getWidth() != this.lastBackdropW || targetH != this.lastBackdropH) {
            return true;
        }
        this.row.getLocationInWindow(this.probeLoc);
        if (this.probeLoc[0] != this.lastRowScreenLoc[0] || this.probeLoc[1] != this.lastRowScreenLoc[1]) {
            return true;
        }
        return (chatContent != null && chatContent.isDirty())
                || (messageList != null && messageList.isDirty())
                || (chatWallpaperHolder != null && chatWallpaperHolder.isDirty());
    }

    private void recordBackdrop() {
        if (!this.backdropSupported || this.backdropNode == null || Build.VERSION.SDK_INT < 31) return;
        int w = this.row.getWidth();
        boolean panelOpen = hasVisiblePanelContent();
        int h = panelOpen && this.backing.getHeight() > this.row.getHeight()
                ? this.backing.getHeight()
                : this.row.getHeight();
        if (w <= 0 || h <= 0) return;

        int pad = this.backdropPad;
        int totalW = w + pad * 2;
        int totalH = h + pad * 2;
        this.row.getLocationInWindow(this.rowScreenLoc);
        this.lastRowScreenLoc[0] = this.rowScreenLoc[0];
        this.lastRowScreenLoc[1] = this.rowScreenLoc[1];
        this.lastBackdropW = w;
        this.lastBackdropH = h;
        this.lastPanelOpen = panelOpen;

        this.backdropNode.setPosition(0, 0, totalW, totalH);
        RecordingCanvas rc = this.backdropNode.beginRecording(totalW, totalH);
        try {
            rc.translate(pad, pad);
            drawFooterBackdrop(rc, rowScreenLoc);
            this.backdropRecorded = true;
        } catch (Throwable th) {
            this.backdropSupported = false;
            LiquidGlassModule.logErr("composer backdrop record failed", th);
        } finally {
            this.backdropNode.endRecording();
        }


        if (panelOpen && this.panel.getWidth() > 0 && this.panel.getHeight() > 0) {
            this.panelAverageLuminance = sampleRegionLuminance(this.panel);
            adaptPanelLabelColors(this.panel, 0);
        }
    }

    private float sampleRegionLuminance(View regionView) {
        int rw = regionView.getWidth();
        int rh = regionView.getHeight();
        if (rw <= 0 || rh <= 0) return 0.5f;

        int[] regionLoc = new int[2];
        regionView.getLocationInWindow(regionLoc);
        int save = this.panelLumCanvas.save();
        this.panelLumCanvas.scale((float) LUMINANCE_GRID / rw, (float) LUMINANCE_GRID / rh);
        drawFooterBackdrop(panelLumCanvas, regionLoc);
        this.panelLumCanvas.restoreToCount(save);

        this.panelLumBitmap.getPixels(this.panelLumPixels, 0, LUMINANCE_GRID, 0, 0, LUMINANCE_GRID, LUMINANCE_GRID);
        double sum = 0.0;
        for (int px : this.panelLumPixels) {
            float r = ((px >>> 16) & 0xFF) / 255.0f;
            float g = ((px >>> 8) & 0xFF) / 255.0f;
            float b = (px & 0xFF) / 255.0f;
            sum += 0.2126 * r + 0.7152 * g + 0.0722 * b;
        }
        return (float) (sum / this.panelLumPixels.length);
    }

    private void adaptRowForegroundContrast(boolean lightOnDark) {
        ColorStateList lightTint = ColorStateList.valueOf(0xF2FFFFFF);

        this.toggle.setImageTintList(lightOnDark ? lightTint : this.originalToggleTint);
        this.emoji.setImageTintList(lightOnDark ? lightTint : this.originalEmojiTint);
        if (lightOnDark) {
            this.toggle.setColorFilter(0xF2FFFFFF, PorterDuff.Mode.SRC_IN);
            this.emoji.setColorFilter(0xF2FFFFFF, PorterDuff.Mode.SRC_IN);
            this.record.setTextColor(0xF2FFFFFF);
        } else {
            this.toggle.setColorFilter(this.originalToggleColorFilter);
            this.emoji.setColorFilter(this.originalEmojiColorFilter);
            if (this.originalRecordTextColors != null) {
                this.record.setTextColor(this.originalRecordTextColors);
            }
        }
        if (this.editor != null) {
            if (lightOnDark) {
                this.editor.setTextColor(0xF2FFFFFF);
                this.editor.setHintTextColor(0xD9FFFFFF);
            } else {
                if (this.originalEditorTextColors != null) this.editor.setTextColor(this.originalEditorTextColors);
                if (this.originalEditorHintColors != null) this.editor.setHintTextColor(this.originalEditorHintColors);
            }
        }
        for (int i = 0; i < this.fieldIcons.size(); i++) {
            ImageView iv = this.fieldIcons.get(i);
            if (lightOnDark) {
                iv.setImageTintList(lightTint);
                iv.setColorFilter(0xF2FFFFFF, PorterDuff.Mode.SRC_IN);
            } else {
                iv.setImageTintList(this.originalFieldIconTints.get(i));
                iv.setColorFilter(this.originalFieldIconFilters.get(i));
            }
        }
    }

    private void restoreRowForegroundContrast() {
        if (!this.rowForegroundCaptured) return;
        this.toggle.setImageTintList(this.originalToggleTint);
        this.emoji.setImageTintList(this.originalEmojiTint);
        this.toggle.setColorFilter(this.originalToggleColorFilter);
        this.emoji.setColorFilter(this.originalEmojiColorFilter);
        if (this.originalRecordTextColors != null) {
            this.record.setTextColor(this.originalRecordTextColors);
        }
        if (this.editor != null) {
            if (this.originalEditorTextColors != null) this.editor.setTextColor(this.originalEditorTextColors);
            if (this.originalEditorHintColors != null) this.editor.setHintTextColor(this.originalEditorHintColors);
        }
        for (int i = 0; i < this.fieldIcons.size(); i++) {
            ImageView iv = this.fieldIcons.get(i);
            iv.setImageTintList(this.originalFieldIconTints.get(i));
            iv.setColorFilter(this.originalFieldIconFilters.get(i));
        }
        this.fieldIcons.clear();
        this.originalFieldIconTints.clear();
        this.originalFieldIconFilters.clear();
        this.rowForegroundCaptured = false;
        lightInkApplied = false;
    }

    private static void collectImageViews(View view, List<ImageView> outViews,
                                          List<ColorStateList> outTints, List<ColorFilter> outFilters) {
        if (view instanceof ImageView) {
            ImageView iv = (ImageView) view;
            outViews.add(iv);
            outTints.add(iv.getImageTintList());
            outFilters.add(iv.getColorFilter());
            return;
        }
        if (view instanceof ViewGroup) {
            ViewGroup vg = (ViewGroup) view;
            for (int i = 0; i < vg.getChildCount(); i++) {
                collectImageViews(vg.getChildAt(i), outViews, outTints, outFilters);
            }
        }
    }

    @Override
    public void draw(Canvas canvas) {
        int w = this.row.getWidth();
        int h = this.row.getHeight();
        if (w <= 0 || h <= 0) return;

        if (this.backdropSupported && !this.backdropRecorded && canvas.isHardwareAccelerated()) {
            recordBackdrop();
        }

        RenderNode rawBackdrop = (this.backdropSupported && this.backdropRecorded) ? this.backdropNode : null;

        boolean night = isNight();
        float radius = !voiceMode && isMultilineEditor() ? 24f * density : txPillRect.height() * .5f;
        glassRenderer.addControl(0, txPillRect, radius, litPill, recordFx);
        if (txEmojiRect.width() >= 1f && (!txPillRect.contains(txEmojiRect) || emojiFx.isActive())) {
            glassRenderer.addControl(1, txEmojiRect, txEmojiRect.height() * .5f, litEmoji, emojiFx);
        }
        glassRenderer.addControl(2, txToggleRect, txToggleRect.height() * .5f, litToggle, toggleFx);
        if (!addRect.isEmpty() && add.isShown()) {
            glassRenderer.addControl(3, txAddRect, txAddRect.height() * .5f, litAdd, addFx);
        } else if (!sendRect.isEmpty() && sendButton != null && sendButton.isShown()) {
            glassRenderer.addControl(4, txSendRect, txSendRect.height() * .5f, litSend, sendFx);
        }
        if (!expandRect.isEmpty() && expandBtn != null && expandBtn.isShown()) {
            glassRenderer.addControl(5, txExpandRect, txExpandRect.height() * .5f, litExpand, expandFx);
        }
        glassRenderer.drawComposer(canvas, rawBackdrop, backdropPad, morph, night);
        if (!reportedDraw) {
            reportedDraw = true;
            HostDiagnostics.record(row, DiagnosticEvent.WX_DRAW, "硬件加速=" + canvas.isHardwareAccelerated()
                    + " 背景采样=" + (rawBackdrop != null));
        }
        drawVoiceWaves(canvas);
    }

    private final class PanelCardDrawable extends Drawable {
        private final float[] rowInBacking = new float[2];

        @Override
        public void draw(Canvas canvas) {
            if (!styled || !hasVisiblePanelContent() || panelCardRectInBacking.isEmpty()) return;
            if (backdropSupported && !backdropRecorded && canvas.isHardwareAccelerated()) {
                recordBackdrop();
            }
            if (!ViewGeom.drawingPositionIn(row, backing, this.rowInBacking)) return;

            panelCardRectInRow.set(
                    panelCardRectInBacking.left - this.rowInBacking[0],
                    panelCardRectInBacking.top - this.rowInBacking[1],
                    panelCardRectInBacking.right - this.rowInBacking[0],
                    panelCardRectInBacking.bottom - this.rowInBacking[1]);

            RenderNode rawBackdrop = (backdropSupported && backdropRecorded) ? backdropNode : null;
            int save = canvas.save();
            canvas.translate(this.rowInBacking[0], this.rowInBacking[1]);
            glassRenderer.draw(canvas, 6, KyantGlassRenderer.PANEL, rawBackdrop, backdropPad,
                    panelCardRectInRow, PANEL_CORNER_DP * density, isNight(), panelAverageLuminance, null, 0f);
            canvas.restoreToCount(save);
        }

        @Override
        public void setAlpha(int alpha) {
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }

    private static final class PlusIconDrawable extends Drawable {
        private final float sizePx;
        private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private boolean dark;

        PlusIconDrawable(float density) {
            this.sizePx = Math.round(25.0f * density);
            this.strokePaint.setStyle(Paint.Style.STROKE);
            this.strokePaint.setStrokeCap(Paint.Cap.ROUND);
            this.strokePaint.setStrokeWidth(Math.max(1.5f, 1.8f * density));
            this.strokePaint.setColor(0xFF191919);
        }

        void setDark(boolean dark) {
            if (this.dark != dark) {
                this.dark = dark;
                this.strokePaint.setColor(dark ? 0xFFEAEAEA : 0xFF191919);
                invalidateSelf();
            }
        }

        @Override
        public int getIntrinsicWidth() {
            return Math.round(this.sizePx);
        }

        @Override
        public int getIntrinsicHeight() {
            return Math.round(this.sizePx);
        }

        @Override
        public void draw(Canvas canvas) {
            android.graphics.Rect b = getBounds();
            float cx = b.exactCenterX();
            float cy = b.exactCenterY();
            float arm = Math.min(b.width(), b.height()) * 0.38f;
            canvas.drawLine(cx - arm, cy, cx + arm, cy, this.strokePaint);
            canvas.drawLine(cx, cy - arm, cx, cy + arm, this.strokePaint);
        }

        @Override
        public void setAlpha(int alpha) {
            this.strokePaint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter colorFilter) {
            this.strokePaint.setColorFilter(colorFilter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
