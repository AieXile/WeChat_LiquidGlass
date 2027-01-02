package io.github.liuran001.mmliquidglass;

/** Value/revision rules shared by the standalone controller and the two hosts. No Android I/O. */
final class AppearanceProtocol {
    static final int TITLE = 3;
    static final String TITLE_KEY = "title_capsule";
    static final int OFFSET = 4, OFFSET_MIN_DP = 0, OFFSET_MAX_DP = 48, OFFSET_DEFAULT_DP = 18;
    static final String OFFSET_KEY = "home_bar_offset_dp";
    static final String[] KEYS = {"floating_tabs", "floating_chat", "tab_color", TITLE_KEY, OFFSET_KEY};
    static final int COUNT = KEYS.length;
    private AppearanceProtocol() {}

    static int index(String key) {
        for (int i = 0; i < COUNT; i++) if (KEYS[i].equals(key)) return i;
        return -1;
    }
    static boolean host(String pkg) {
        return "com.tencent.mm".equals(pkg) || "com.tencent.mobileqq".equals(pkg);
    }
    static String namespace(String pkg,int key) {
        if(!host(pkg)||key<0||key>=COUNT)throw new IllegalArgumentException("Unknown host/key");
        return pkg+"."+KEYS[key];
    }
    static Object defaultValue(int key) {
        if (key < 0 || key >= COUNT) throw new IllegalArgumentException("Unknown appearance key");
        if(key==OFFSET)return Integer.valueOf(OFFSET_DEFAULT_DP);
        return key == 2 ? Integer.valueOf(0) : Boolean.valueOf(key != TITLE);
    }
    static boolean valid(int key, Object value) {
        if (key < 0 || key >= COUNT) return false;
        if (key == OFFSET) return value instanceof Integer && validOffset((Integer)value);
        if (key != 2) return value instanceof Boolean;
        if (!(value instanceof Integer)) return false;
        int color = (Integer) value;
        return color == 0 || (color >>> 24) == 255;
    }
    static boolean validOffset(int dp){return dp >= OFFSET_MIN_DP && dp <= OFFSET_MAX_DP;}
    static boolean validSyncSize(int size){return size == 9 || size == 12 || size == COUNT * 3;}
    static boolean validLegacySyncSize(int size){return size == 9 || size == 12;}
    static long next(long revision) {
        if (revision < 0 || revision == Long.MAX_VALUE) throw new IllegalStateException("Revision overflow");
        return revision + 1L;
    }
    static final class Merge {
        final Object value;
        final long revision;
        final boolean acceptedNativeEdit;
        Merge(Object value, long revision, boolean accepted) {
            this.value = value; this.revision = revision; this.acceptedNativeEdit = accepted;
        }
    }
    /** Absence is the only migration case. Later edits are compare-and-set, independently per key. */
    static Merge merge(int key, Object canonical, long revision, Object local, long observed, boolean dirty) {
        if (!valid(key, local) || observed < 0) throw new IllegalArgumentException("Invalid local value");
        if (canonical == null) return new Merge(local, next(0), dirty);
        if (!valid(key, canonical) || revision <= 0) throw new IllegalArgumentException("Invalid stored state");
        if (dirty && observed == revision) {
            return new Merge(local, canonical.equals(local) ? revision : next(revision), true);
        }
        return new Merge(canonical, revision, false);
    }
    static boolean acknowledge(int key, Object desired, long currentRevision, Object actual, long observed) {
        return currentRevision > 0 && currentRevision == observed
                && valid(key, desired) && valid(key, actual) && desired.equals(actual);
    }
}
