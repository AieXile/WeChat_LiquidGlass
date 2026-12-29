package io.github.liuran001.mmliquidglass;

// Run with a desktop JDK. No Android framework or host APK is required.
public final class CompatibilityTest {
    static class Item {}
    static class Group {}
    static class QQ70 {
        public void e0(Item row) {}
        public void k0(Group[] group) {}
        public void f0(Item row, boolean force) {}
    }
    static class QQ90 {
        public void c0(Item row) {}
        public void i0(Group[] group) {}
    }
    static class Unknown {
        public void a(Item row) {}
        public void b(Item row) {}
        public static void submit(Group[] group) {}
        public int update(Group[] group) { return 1; }
    }

    private static void rejects(Class<?> parameter) {
        try {
            MemberResolver.uniqueUpdate(Unknown.class, parameter);
            throw new AssertionError("should reject " + parameter);
        } catch (NoSuchMethodException expected) {
            // No unique public instance method.
        }
    }

    private static void checkMorph(int rate, boolean enteringVoice) {
        ComposerMorph motion = new ComposerMorph();
        motion.reset(!enteringVoice);
        motion.target(enteringVoice);
        int frames = 0, crossings = 0, toggleCrossings = 0;
        boolean toggleJoined = false;
        boolean detached = !enteringVoice;
        float lift = 0f, recoil = 0f;
        boolean active;
        do {
            active = motion.advance(1f / rate);
            assert ++frames <= rate;
            assert motion.iconOpacity() >= 0 && motion.iconOpacity() <= 1;
            assert motion.contraction() >= -.03f && motion.contraction() < 1.05f;
            lift = Math.max(lift, motion.liftDp());
            recoil = Math.min(recoil, motion.liftDp());
            // Match the 48dp controls and 5dp gutters used in the composer.
            float gap = 53f * motion.contraction() - motion.rightPullDp() - 24f * (1f + motion.emojiScale());
            boolean split = !ComposerMorph.connected(gap, motion.neckDp());
            float leftGap = 5f - motion.leftPullDp() - 24f * (motion.toggleScale() - 1f);
            boolean joined = ComposerMorph.connected(leftGap, motion.toggleNeckDp());
            if (joined != toggleJoined) toggleCrossings++;
            toggleJoined = joined;
            if (enteringVoice && frames <= .09f * rate) {
                assert motion.liftDp() > 0 && motion.leftPullDp() > 0;
                assert motion.rightPullDp() > 0 && motion.contraction() == 0;
            }
            if (split != detached) crossings++;
            detached = split;
        } while (active);
        assert detached == enteringVoice && crossings == 1;
        assert toggleCrossings == 2 && !toggleJoined;
        assert motion.rightPullDp() == 0f && motion.leftPullDp() == 0f;
        assert lift > 8f && recoil < -.7f;
        assert motion.iconOpacity() == 1f && motion.iconOffsetDp() == 0f;
        assert motion.liftDp() == 0f && motion.neckDp() == 0f;
        assert motion.contraction() == (enteringVoice ? 1f : 0f);
    }

    private static final class Node {
        final String type;
        final Node[] children;
        String id = "";
        boolean visible = true, end;
        Node(String type, Node... children) { this.type = type; this.children = children; }
    }

    private static void checkQQChat() {
        for (boolean hidden : new boolean[]{true, false}) {
            assert !QQChatLayout.holdAnimation("com.tencent.mobileqq.anim.aio.e", hidden);
            assert !QQChatLayout.holdAnimation("com.tencent.mobileqq.anim.aio.i", hidden);
            assert QQChatLayout.holdAnimation("com.tencent.mobileqq.anim.aio.k", hidden);
            assert QQChatLayout.holdAnimation("com.tencent.mobileqq.anim.aio.m", hidden);
            assert QQChatLayout.holdAnimation("unknown", hidden) == hidden;
        }
        assert QQChatLayout.matchesHeight(227, 259, 227, 5);
        assert QQChatLayout.matchesHeight(259, 259, 227, 5);
        assert !QQChatLayout.matchesHeight(227, 259, 0, 5);
        assert !QQChatLayout.matchesHeight(186, 259, 227, 5);
        QQChatLayout<Node> layout = new QQChatLayout<>(new QQChatLayout.Tree<Node>() {
            public String type(Node n) { return n.type; }
            public String id(Node n) { return n.id; }
            public boolean visible(Node n) { return n.visible; }
            public boolean alignedEnd(Node n) { return n.end; }
            public boolean wallpaper(Node n) { return n.type.equals("wallpaper"); }
            public int count(Node n) { return n.children.length; }
            public Node child(Node n, int i) { return n.children[i]; }
        });
        Node back = new Node("android.widget.TextView"), menu = new Node(QQChatLayout.MENU);
        Node call = new Node(QQChatLayout.MENU), extra = new Node("extra");
        back.id = "ivTitleBtnLeft";
        menu.end = true;
        Node title = new Node(QQChatLayout.TITLE, back, call, menu, extra);
        Node field = new Node(QQChatLayout.EDIT), send = new Node(QQChatLayout.SEND);
        field.id = "input";
        send.id = "send_btn";
        send.visible = false;
        Node normal = new Node("androidx.constraintlayout.widget.ConstraintLayout", field, send);
        Node compact = new Node("android.widget.LinearLayout", extra, field, extra, extra,
                new Node("android.widget.FrameLayout", send));
        Node list = new Node(QQChatLayout.LIST, normal, new Node(QQChatLayout.BLUR));
        Node tools = new Node(QQChatLayout.TOOLS);
        Node wallpaper = new Node("wallpaper", compact);
        Node upper = new Node(QQChatLayout.BLUR), lower = new Node(QQChatLayout.BLUR);
        Node root = new Node(QQChatLayout.ROOT, wallpaper, upper, title, list, lower, normal, tools);
        assert layout.locate(root) && layout.row == normal && layout.editor == field && layout.send == send;
        assert layout.menu == menu && layout.back == back && layout.title == title;
        assert layout.tools == tools && layout.wallpaper == wallpaper;
        assert layout.blurLayers.size() == 2 && layout.blurLayers.contains(upper) && layout.blurLayers.contains(lower);
        Node icon = new Node("android.widget.ImageView");
        Node badge = new Node("com.tencent.mobileqq.tianshu.ui.RedTouch", icon, extra);
        Node tile = new Node("android.widget.RelativeLayout", new Node("android.widget.LinearLayout", badge), extra);
        Node grid = new Node("androidx.recyclerview.widget.RecyclerView", tile, extra, new Node(tile.type));
        Node page = new Node("android.widget.FrameLayout", grid);
        Node panel = new Node(QQChatLayout.PLUS, new Node("com.tencent.mobileqq.widget.QQViewPager", page), compact);
        Node expanded = new Node(QQChatLayout.ROOT, normal, list, panel);
        assert layout.locate(expanded) && layout.panelIcons.size() == 1 && layout.panelIcons.get(0) == icon;
        panel.visible = false;
        assert layout.locate(expanded) && layout.panelIcons.isEmpty();
        panel.visible = true;
        assert layout.locate(new Node(QQChatLayout.ROOT, normal, list, panel, panel)) && layout.panelIcons.isEmpty();
        assert layout.locate(new Node(QQChatLayout.ROOT, normal, new Node(QQChatLayout.LIST, panel)));
        assert layout.panelIcons.isEmpty();
        call.end = true;
        assert layout.locate(root) && layout.title == null;
        call.end = false;
        send.visible = true;
        assert !layout.locate(new Node(QQChatLayout.ROOT, list, normal, compact));
        assert !layout.locate(new Node(QQChatLayout.ROOT, list, normal, new Node(QQChatLayout.LIST)));
        assert !layout.locate(new Node("other", list, normal));
        normal.visible = false;
        assert layout.locate(new Node(QQChatLayout.ROOT, list, normal, compact));
        assert layout.row == compact && layout.send == send && layout.tools == null && layout.title == null;
        assert layout.blurLayers.isEmpty();
        normal.visible = true;
        send.id = "unknown";
        assert !layout.locate(root);
        assert layout.send == null;
        send.id = "send_btn";
        assert layout.locate(root) && layout.title == title;
        Node inline = new Node("android.widget.LinearLayout", new Node("android.widget.ImageButton"));
        inline.children[0].id = "kc";
        Node more = new Node("android.widget.RelativeLayout", new Node("android.widget.ImageView"));
        more.children[0].id = "mx_";
        Node actions = new Node("android.widget.LinearLayout", extra, extra, extra);
        actions.id = "ttd";
        actions.visible = false;
        Node edited = new Node(normal.type, field, send, inline, more, actions);
        Node editing = new Node(QQChatLayout.ROOT, list, title, edited, tools);
        for (boolean visible : new boolean[]{true, false, true, false}) {
            inline.visible = visible;
            more.visible = !visible;
            assert layout.locate(editing) && layout.title == title && layout.send == send;
            assert layout.row == edited && layout.editor == field && layout.tools == tools;
            assert layout.effect == (visible ? inline : null) && layout.expand == (visible ? null : more);
            assert !layout.fullscreen;
        }
        actions.visible = true;
        assert layout.locate(editing) && layout.fullscreen;
        actions.visible = false;
        assert layout.locate(editing) && !layout.fullscreen && layout.expand == more;
        assert layout.locate(new Node(QQChatLayout.ROOT, list, new Node(normal.type, field, send, more, more)));
        assert layout.expand == null;
        more.children[0].id = "unknown";
        assert layout.locate(editing) && layout.expand == null;
        assert layout.locate(new Node(QQChatLayout.ROOT, list, new Node(normal.type, inline, field, send)));
        assert !layout.locate(new Node(QQChatLayout.ROOT, list, new Node(normal.type, field, send, send)));
        assert !layout.locate(new Node(QQChatLayout.ROOT, list, new Node(normal.type, field, inline)));
    }

    private static void checkQQHeader() {
        // Meizu 21, 17090. The badge extends to x=153 and the additional
        // right action starts at x=875. Respect the bounds of both groups.
        float dp = 2.7f, radius = ChatHeaderGeometry.BUTTON_DP * dp / 2;
        for (float drag : new float[]{-100, -10, 0, 10, 100}) {
            for (float[] edge : new float[][]{
                    {932, 1056, 24, 1056}, {10, 135, 6, 139}, // send
                    {24, 96, 0, 1080}, {967, 1042, 0, 1080}, // header
                    {-9, 189, 0, 1080}, {891, 1089, 0, 1080}, {0, 96, 0, 96}}) {
                float offset = QQChatLayout.limitDrag(drag, edge[0], edge[1], edge[2], edge[3]);
                assert edge[0] + offset >= edge[2] && edge[1] + offset <= edge[3];
            }
        }
        float start = ChatHeaderGeometry.capStart(59.5f, 27, radius, dp);
        float end = ChatHeaderGeometry.capEnd(120.5f, 153, radius, dp);
        float single = ChatHeaderGeometry.capEnd(59.5f, 92, radius, dp) - start;
        assert Math.abs(single - 46 * dp) < .01f;
        assert Math.abs((ChatHeaderGeometry.ROW_DP * dp - single) / 2 - 8 * dp) < .01f;
        assert end - start > single && end > 153;
        end += ChatHeaderGeometry.SIDE_DP * dp - start;
        float right = ChatHeaderGeometry.capStart(907.5f, 875, radius, dp);
        float menuEnd = ChatHeaderGeometry.capEnd(1004.5f, 1037, radius, dp);
        assert right < 875 && menuEnd > 1037;
        right += 1080 - ChatHeaderGeometry.SIDE_DP * dp - menuEnd;
        // Single chat with three decorations, status line, group with count
        // and badge, and a bare name all share the same screen center.
        for (int[] row : new int[][]{{175,427},{175,381},{103,583},{103,418},{103,529}}) {
            float delta = ChatHeaderGeometry.titleShift(1080, row[0], row[1], end + 10, right - 10);
            assert (row[0] + row[1]) * .5f + delta == 540;
        }
        assert ChatHeaderGeometry.titleShift(1080, 180, 800, 180, 840) == 40;
        assert ChatHeaderGeometry.nameWidth(1080, 180, 840, 165) == 435;
        assert ChatHeaderGeometry.nameWidth(1080, 200, 950, 48) == 632;
    }

    private static void checkQQDock() {
        float side = QQChatLayout.SIDE_DP * 2.7f;
        float sendX = 1080 - QQChatLayout.columnInset(side, 145, 2.7f, 26 * 2.7f);
        float wideSendX = 1080 - QQChatLayout.columnInset(side, 145, 2.7f, 34 * 2.7f);
        assert wideSendX < sendX;
        float hit = QQChatLayout.sendHitWidth(194, 2.7f);
        float effect = QQChatLayout.effectCenter(sendX, hit, 81, 2.7f, false);
        assert effect - 40.5f > 811 && effect + 40.5f < sendX - hit / 2;
        assert QQChatLayout.effectCenter(wideSendX, hit, 81, 2.7f, false) - 40.5f > 811;
        assert Math.abs(QQChatLayout.effectCenter(1080 - sendX, hit, 81, 2.7f, true) + effect - 1080) < .01f;
        assert QQChatLayout.sendHitWidth(100, 2.7f) == 100;
        // Use QQ's measured strip, including its own padding, even with a reply.
        assert QQChatLayout.dockHeight(227, 227, 153, 29, 3.5f) == 351;
        assert QQChatLayout.dockHeight(227, 227, 124, 0, 3.5f) == 351;
        assert QQChatLayout.dockRadius(238, 2.7f, 97, -1) == 26 * 2.7f;
        assert QQChatLayout.dockRadius(238, 2.7f, 97, 22) == 75;
        assert QQChatLayout.dockRadius(238, 2.7f, 157, 54) == 26 * 2.7f;
        assert QQChatLayout.dockRadius(238, 2.7f, 0, 0) == 26 * 2.7f;
        assert QQChatLayout.dockRadius(238, 2.7f, 157, 859) == 26 * 2.7f;
        assert QQChatLayout.dockRadius(100, 1, 42, 12) == 30;
        assert QQChatLayout.dockRadius(100, 1, 54, 12) == 42;

        // PLZ110, QQ 16410. The root ends 1 px below the 133 px tool strip.
        // The short single-line dock is half a pixel shy of the full radius.
        float density = 3.04f;
        for (int row : new int[]{163, 226}) {
            int height = QQChatLayout.dockHeight(row, row, 133, 24, density);
            int gap = 2640 - (2506 - row) - height;
            float edge = QQChatLayout.dockSide(density, 160, gap);
            float radius = QQChatLayout.dockRadius(height - density, density, 160, gap);
            assert edge == 25 && gap == 25;
            assert Math.abs(radius - (row == 163 ? 134.48f : 135)) < .01f;
            assert Math.abs(1216 - edge - radius - 1056) < 1 && Math.abs(2640 - gap - radius - 2480) < 1;
            float column = QQChatLayout.columnInset(edge, row, density, radius);
            assert Math.round(column) == 141;
            // QQ bottom-aligns the 34dp arrow. Even the shorter row
            // should leave room inside the top-right corner.
            float arrowY = row - 25 * density;
            assert radius - Math.hypot(column - edge - radius,
                    Math.max(0, radius + density - arrowY)) > 17 * density;
            // The 44dp hit target should fall to the right of the reply's
            // measured 859px width, leaving its close affordance accessible.
            assert 1216 - column - QQChatLayout.sendHitWidth(219, density) * .5f > column + 859;
        }
        assert QQChatLayout.dockSide(density, 0, 25) == 12 * density;
        assert QQChatLayout.dockSide(density, 160, 1064) == 12 * density;
        checkDockMotion();
        for (int h : new int[]{308, 369, 430}) {
            float expand = QQChatLayout.expandCenterY(h, 62, 2.7f);
            assert expand - 31 > 19 && expand + 31 < h - 129;
            assert 1080 - QQChatLayout.columnInset(side, h, 2.7f, 26 * 2.7f) == sendX;
            assert 1080 - QQChatLayout.columnInset(side, h, 2.7f, 34 * 2.7f) == wideSendX;
        }
        // QQ 17090, Meizu 21. 22px of the 118px tool row belong to navigation.
        assert QQChatLayout.dockHeight(145, 145, 118, 22, 2.7f) == 241;
        assert QQChatLayout.dockHeight(145, 982, 118, 22, 2.7f) == 145;
        assert QQChatLayout.dockHeight(145, 145, 0, 0, 2.7f) == 145;
        assert QQChatLayout.dockHeight(145, 145, 118, 118, 2.7f) == 145;
        for (float dp : new float[]{1, 1.5f, 2, 2.7f, 2.75f, 3, 4}) {
            // A short dock is bounded by half its height. A taller one can
            // follow the full physical arc even when it exceeds 34dp.
            assert QQChatLayout.dockRadius(88 * dp, dp, 58 * dp, 8 * dp) == 44 * dp;
            assert Math.abs(QQChatLayout.dockRadius(155 * dp, dp, 58 * dp, 8 * dp) - 50 * dp) < .01f;
            for (int widthDp : new int[]{280, 320, 360, 400, 600}) {
                int width = Math.round(widthDp * dp);
                for (int count : new int[]{0, 1, 3, 6, 8}) {
                    float pad = QQChatLayout.toolInset(width, count, dp);
                    assert pad >= 0 && pad <= 18 * dp;
                    if (width >= count * 44 * dp) assert width - 2 * pad >= count * 44 * dp;
                    else assert pad == 0;
                }
                for (int h : new int[]{48, 54, 77, 155}) {
                    int row = Math.round(dp * h);
                    float column = QQChatLayout.columnInset(QQChatLayout.SIDE_DP * dp, row, dp, 34 * dp);
                    assert column >= (17 + 6 + QQChatLayout.SIDE_DP) * dp && 2 * column < width;
                    for (float corner : new float[]{0, 18, 36, 50, 64}) {
                        assert QQChatLayout.dockRadius(row, dp, 0, 0) <= row * .5f;
                        assert QQChatLayout.dockRadius(row, dp, corner * dp, 8 * dp) <= row * .5f;
                    }
                    int tools = Math.round(dp * 42);
                    for (int offset = -20; offset <= 20; offset++) {
                        int total = QQChatLayout.dockHeight(row, row + offset, tools, 0, dp);
                        assert total == (Math.abs(offset) <= 4 * dp ? row + offset + tools : row);
                    }
                }
            }
        }
    }

    private static void checkDockMotion() {
        QQChatLayout.DockMotion motion = new QQChatLayout.DockMotion();
        assert !motion.update(0, 25, 135, false);
        assert motion.update(1_000_000_000L, 37, 79, true);
        assert motion.side == 25 && motion.radius == 135;
        for (int ms = 8; ms <= 120; ms += 8) {
            float side = motion.side, radius = motion.radius;
            assert motion.update(1_000_000_000L + ms * 1_000_000L, 37, 79, true);
            assert motion.side > side && motion.radius < radius;
            assert Math.abs((motion.side - 25) / 12 - (135 - motion.radius) / 56) < .0001f;
        }
        assert motion.side == 31 && motion.radius == 107;
        // Closing the keyboard halfway through must not restart at an endpoint.
        assert motion.update(1_125_000_000L, 25, 135, true);
        assert motion.side == 31 && motion.radius == 107;
        assert motion.update(1_245_000_000L, 25, 135, true);
        assert motion.side == 28 && motion.radius == 121;
        assert !motion.update(1_365_000_000L, 25, 135, true);
        assert motion.side == 25 && motion.radius == 135;
        assert !motion.update(2_000_000_000L, 25, 135, true);
        assert motion.update(2_010_000_000L, 37, 79, true);
        assert !motion.update(2_020_000_000L, 37, 79, false);
        assert motion.side == 37 && motion.radius == 79;
    }

    public static void main(String[] args) throws Exception {
        checkQQChat();
        checkQQDock();
        checkQQHeader();
        int[] qqSpace = {0, 0};
        ChatViewportGeometry.reserveEdges(qqSpace, 227, 264);
        ChatViewportGeometry.reserveEdges(qqSpace, 227, 264);
        assert qqSpace[0] == 227 && qqSpace[1] == 264;
        qqSpace[0] = 1849;
        ChatViewportGeometry.reserveEdges(qqSpace, 227, 355);
        assert qqSpace[0] == 1849 && qqSpace[1] == 355;

        assert !SwipeGeometry.horizontal(-8, 1, 8);
        assert !SwipeGeometry.horizontal(-40, 38, 8);
        assert SwipeGeometry.horizontal(-50, 12, 8);
        assert SwipeGeometry.horizontal(50, 12, 8);
        assert SwipeGeometry.reveal(-10, 200) == 0;
        assert SwipeGeometry.reveal(101, 200) == 101;
        assert SwipeGeometry.reveal(600, 200) > 200 && SwipeGeometry.reveal(600, 200) < 236;
        assert !SwipeGeometry.open(55, 200, 0, false);
        assert SwipeGeometry.open(55, 200, -750, false);
        assert SwipeGeometry.open(100, 200, 0, false);
        assert !SwipeGeometry.open(100, 200, 0, true);
        assert !SwipeGeometry.open(173, 200, 700, true);
        assert SwipeGeometry.action(-1, 200) == -1;
        assert SwipeGeometry.action(55, 200) == 2;
        assert SwipeGeometry.action(56, 200) == 1;
        assert SwipeGeometry.action(121, 200) == 0;
        assert SwipeGeometry.action(200, 200) == -1;

        // WeChat 3220 consumes the positive bottom gap before lifting the list.
        // Layout and computeScroll must agree even if the footer changes size.
        for (int frame = 0; frame <= 1674; frame++) {
            int travel = Math.min(frame, 1674 - frame);
            for (int extra : new int[]{202, 0, 316, 202}) {
                for (int gap : new int[]{0, 788, 1088}) {
                    int space = ChatViewportGeometry.bottomSpace(gap + extra, extra);
                    assert Math.max(0, travel - space) == Math.max(0, travel - gap);
                }
            }
        }
        assert ChatViewportGeometry.bottomSpace(0, 202) == 0;
        assert ChatViewportGeometry.bottomSpace(-30, 202) == -30;
        assert ChatViewportGeometry.bottomSpace(90, 202) == 0;
        assert ChatViewportGeometry.bottomSpace(990, 0) == 990;

        // The 43dp circle is anchored at x=29. Changing the unread count
        // should move only the right edge, leaving 15dp after the badge.
        for (int density : new int[]{1, 2, 3, 4}) {
            float radius = 21.5f * density;
            for (int badgeWidth : new int[]{0, 20, 26, 38, 20, 0}) {
                int end = badgeWidth == 0 ? 0 : (45 + badgeWidth) * density;
                float extra = ChatHeaderGeometry.extension(radius, 45*density, 13*density, end, density);
                float center = 29*density + extra/2;
                assert center - (radius + extra/2) == 7.5f*density;
                if (badgeWidth == 0) assert extra == 0;
                else assert center + radius + extra/2 == end + 15*density;
            }
        }
        assert WeChatPreferences.priority(true, "展示「可按住 转文字」") == 3;
        assert WeChatPreferences.priority(true, new StringBuilder("提示「可按住 转文字」")) == 3;
        assert WeChatPreferences.priority(true, "使用独立的发送按钮") == 2;
        assert WeChatPreferences.priority(true, "使用听筒播放语音消息") == 1;
        assert WeChatPreferences.priority(false, "支持横屏模式") == 1;
        assert WeChatPreferences.priority(false, "使用独立的发送按钮") == 0;
        assert WeChatPreferences.priority(true, "支持横屏模式") == 0;
        assert WeChatPreferences.priority(true, "可按住 转文字") == 0;
        assert WeChatPreferences.priority(true, null) == 0;

        for (int rate : new int[]{60, 90, 120, 144}) {
            checkMorph(rate, true);
            checkMorph(rate, false);
        }
        for (float dp : new float[]{1f, 2f, 3.04f, 4f}) {
            assert ComposerMorph.dragReach(0, 0, dp) == 0;
            assert !ComposerMorph.connected(5f * dp, ComposerMorph.dragReach(2f * dp, 0, dp));
            assert ComposerMorph.connected(5f * dp, ComposerMorph.dragReach(-36f * dp, 0, dp));
            assert ComposerMorph.connected(5f * dp, ComposerMorph.dragReach(28f * dp, 28f * dp, dp));
            assert !ComposerMorph.connected(9f * dp, ComposerMorph.dragReach(100f * dp, 0, dp));
        }
        ComposerMorph reversed = new ComposerMorph();
        reversed.reset(false);
        reversed.target(true);
        reversed.advance(.18f);
        float width = reversed.contraction();
        reversed.target(false);
        assert reversed.contraction() == width;
        assert !reversed.advance(.22f) && reversed.contraction() == 0f;
        assert MemberResolver.uniqueUpdate(QQ70.class, Item.class).getName().equals("e0");
        assert MemberResolver.uniqueUpdate(QQ70.class, Group[].class).getName().equals("k0");
        assert MemberResolver.uniqueUpdate(QQ90.class, Item.class).getName().equals("c0");
        assert MemberResolver.uniqueUpdate(QQ90.class, Group[].class).getName().equals("i0");
        rejects(Item.class);
        rejects(Group[].class);
        assert TabGeometry.labelOffset(164, 156, 46) == -56;
        assert TabGeometry.labelOffset(164, 100, 46) == 0;
        assert TabGeometry.labelOffset(146, 89, 41) == 0;
        assert TabGeometry.labelOffset(0, 0, 0) == 0;
        assert TabTint.parse("  #16a3ff ") == 0xff16a3ff;
        assert TabTint.parse("000000") == TabTint.BLACK;
        assert TabTint.parse("ffffff") == 0xffffffff;
        assert TabTint.label(0xff00000a).equals("#00000A");
        for (String bad : new String[]{"", "#123", "##123456", "ab-123", "0x000000", "12345678", "zzz123"}) {
            assert TabTint.parse(bad) == TabTint.ORIGINAL;
        }
        assert TabTint.resolve(TabTint.ORIGINAL, true) == TabTint.ORIGINAL;
        assert TabTint.resolve(1, true) == TabTint.BLACK;
        assert TabTint.resolve(0xff1677ff, true) == 0xff1677ff;
        assert TabTint.nightInk(TabTint.BLACK) == 0xffffffff;
        assert TabTint.nightInk(TabTint.ORIGINAL) == 0xffffffff;
        assert TabTint.nightInk(0xffffeeaa) == 0xffffeeaa;
        assert TabTint.sendTint(TabTint.ORIGINAL, true) == TabTint.ORIGINAL;
        assert TabTint.sendTint(0xff7653cf, false) == 0xff7653cf;
        assert TabTint.sendTint(0xff7653cf, true) == TabTint.nightInk(0xff7653cf);
        assert TabTint.focusTint(TabTint.ORIGINAL, false) == 0xff2888ea;
        assert TabTint.focusTint(TabTint.ORIGINAL, true) == 0xff72caff;
        for (int color : new int[] {0xff7653cf, 0xffffeeaa, TabTint.BLACK}) {
            assert TabTint.focusTint(color, false) == color;
            assert TabTint.focusTint(color, true) == TabTint.sendTint(color, true);
        }
        assert TabTint.blend(0xff66758c, 0xff121212, 0) == 0xff66758c;
        assert TabTint.blend(0xff66758c, 0xff121212, 1) == 0xff121212;
        assert TabTint.blend(TabTint.BLACK, 0xffffffff, .5f) == 0xff808080;
        assert (TabTint.nightInk(0xff000077) & 255) > 0x77;
        assert !DiagnosticEvent.OFF.failure && !DiagnosticEvent.ATTACHED.failure;
        assert DiagnosticEvent.MISSING.failure && DiagnosticEvent.COLOR_ERROR.failure;
        assert DiagnosticEvent.CHAT_LAYOUT.failure && DiagnosticEvent.INSTALL.failure;
        float[] lightDetails = TabTint.qqSelectedMatrix(0xff000000);
        float[] darkDetails = TabTint.qqSelectedMatrix(0xffffffff);
        assert lightDetails[4] == 0 && lightDetails[0] * 255 + lightDetails[4] == 255;
        assert darkDetails[4] == 255 && darkDetails[0] * 255 + darkDetails[4] == 18;
        assert darkDetails[18] == 1;
        assert ReleaseVersion.newer("v0.2.10", "0.2.9");
        assert ReleaseVersion.newer("v1.0.0", "0.99.999");
        assert !ReleaseVersion.newer("v0.2.4", "0.2.4");
        assert !ReleaseVersion.newer("v0.2.4", "0.3.0");
        assert !ReleaseVersion.newer("v2.0.0-beta", "1.0.0");
        assert !ReleaseVersion.newer(null, "1.0.0");
        System.out.println("Compatibility tests passed");
    }
}
