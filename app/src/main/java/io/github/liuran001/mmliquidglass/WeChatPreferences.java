package io.github.liuran001.mmliquidglass;

/** Known switch rows in the simplified Chinese WeChat settings pages. */
final class WeChatPreferences {
    private WeChatPreferences() {}

    static int priority(boolean chat, CharSequence label) {
        if (label == null) return 0;
        if (!chat) return "支持横屏模式".contentEquals(label) ? 1 : 0;
        if ("展示「可按住 转文字」".contentEquals(label)
                || "提示「可按住 转文字」".contentEquals(label)) return 3;
        if ("使用独立的发送按钮".contentEquals(label)) return 2;
        if ("使用听筒播放语音消息".contentEquals(label)) return 1;
        return 0;
    }
}
