package io.github.liuran001.mmliquidglass;

final class ChatViewportGeometry {
    private ChatViewportGeometry() {}

    static int lift(int travel, int extra, int height, int lastEnd, int footerTop) {
        // Short chats can have real space below their last message. A row
        // recycled beyond the viewport must not move the reading position.
        int end = Math.min(height - extra, lastEnd);
        return Math.max(0, Math.min(Math.min(travel, extra), end - footerTop));
    }
}
