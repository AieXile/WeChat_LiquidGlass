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

    public static void main(String[] args) throws Exception {
        // Meizu 21, WeChat 3220. The native list starts moving only after
        // the footer has travelled through the 202px recycling extension.
        for (int frame = 0; frame <= 1674; frame++) {
            int travel = Math.min(frame, 1674 - frame);
            int nativeLift = Math.max(0, travel - 202);
            int top = 2138 - travel + nativeLift;
            int lift = ChatViewportGeometry.lift(travel, 202, 2340, 2138, top);
            assert nativeLift + lift == travel;
            assert ChatViewportGeometry.lift(travel, 202, 2340, 2600, top) == lift;
            assert ChatViewportGeometry.lift(travel, 202, 2340, 2138, 2138) == 0;
        }
        assert ChatViewportGeometry.lift(837, 202, 2340, 1050, 1301) == 0;
        assert ChatViewportGeometry.lift(837, 202, 2340, 1350, 1301) == 49;
        assert ChatViewportGeometry.lift(837, 0, 2138, 2138, 1301) == 0;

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
