package io.github.liuran001.mmliquidglass;

final class ChatViewportGeometry {
    private ChatViewportGeometry() {}

    static int bottomSpace(int reported, int extra) {
        // Only the positive gap includes the recycling extension. WeChat
        // returns zero away from the last message and can report overscroll.
        return reported <= 0 ? reported : Math.max(0, reported - extra);
    }

    static void reserveEdges(int[] nativeSpace, int above, int below) {
        if (nativeSpace == null || nativeSpace.length < 2) return;
        nativeSpace[0] = Math.max(nativeSpace[0], above);
        nativeSpace[1] = Math.max(nativeSpace[1], below);
    }
}
