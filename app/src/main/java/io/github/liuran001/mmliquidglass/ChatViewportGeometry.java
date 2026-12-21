package io.github.liuran001.mmliquidglass;

final class ChatViewportGeometry {
    private ChatViewportGeometry() {}

    static int bottomSpace(int reported, int extra) {
        // Only the positive gap includes the recycling extension. WeChat
        // returns zero away from the last message and can report overscroll.
        return reported <= 0 ? reported : Math.max(0, reported - extra);
    }
}
