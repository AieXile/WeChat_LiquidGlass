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

    public static void main(String[] args) throws Exception {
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
        System.out.println("Compatibility tests passed");
    }
}
