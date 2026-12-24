package io.github.liuran001.mmliquidglass;

enum DiagnosticEvent {
    RESUME("入口", "页面回调已触发"),
    SWITCH("切换", "底栏切换回调已触发"),
    OFF("底栏", "已关闭"),
    ATTACHED("底栏", "已挂载并完成布局"),
    MISSING("底栏", "重试 40 次后仍无唯一底栏", true),
    BACKDROP("底栏", "未找到背景容器", true),
    INSTALL("底栏", "挂载失败", true),
    RENDER("渲染", "玻璃渲染器不可用", true),
    COLOR("设置", "已更改颜色"),
    CHAT_BOUND("聊天栏", "已绑定输入行"),
    QQ_CHAT_BOUND("聊天栏", "已绑定 QQ 聊天顶栏和输入行"),
    QQ_CHAT_WATCH("聊天窗口", "已监听 QQ 窗口布局"),
    QQ_CHAT_FOUND("聊天页面", "已找到 QQ 会话根布局"),
    QQ_CHAT_DRAW("输入栏绘制", "已绘制 QQ 输入胶囊"),
    QQ_TITLE_DRAW("标题栏绘制", "已绘制 QQ 顶栏圆钮"),
    QQ_TOOLS_DRAW("工具栏绘制", "已绘制 QQ 快捷工具栏"),
    QQ_CHAT_LAYOUT("聊天栏", "QQ 聊天控件不匹配，保留原生界面", true),
    CHAT_ID("聊天栏", "缺少 qhl 资源", true),
    CHAT_LAYOUT("聊天栏", "ChatFooter 子控件不匹配", true),
    SETTINGS("设置", "已添加底栏选项"),
    SETTINGS_ERROR("设置", "设置行适配失败", true),
    COLOR_ERROR("设置", "颜色选项适配失败", true),
    PREVIEW_ERROR("预览", "未能适配 QQ 底栏预览", true);

    final String area, label;
    final boolean failure;

    DiagnosticEvent(String area, String label) { this(area, label, false); }

    DiagnosticEvent(String area, String label, boolean failure) {
        this.area = area;
        this.label = label;
        this.failure = failure;
    }
}
