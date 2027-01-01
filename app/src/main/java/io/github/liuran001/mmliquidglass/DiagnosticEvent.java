package io.github.liuran001.mmliquidglass;

enum DiagnosticEvent {
    RESUME("入口", "页面回调已触发"),
    EXCEPTION("最近异常", "模块异常", true),
    OPTIONS("开关", "设置已变更"),
    QQ_LAYOUT("QQ 布局", "会话定位"),
    QQ_DOCK("QQ 双排", "输入和快捷栏"),
    QQ_NOTICE("QQ 通知", "通知区背景"),
    QQ_MUTED("QQ 禁言", "已绑定原生禁言提示"),
    QQ_MUTED_DRAW("禁言栏绘制", "已绘制 QQ 禁言悬浮底栏"),
    QQ_TITLE_ONLY("聊天栏", "仅绑定 QQ 顶栏，保留原生底栏"),
    QQ_NOTICE_DRAW("QQ 通知绘制", "已绘制通知区消息背景"),
    QQ_PREVIEW("预览", "底栏预览已挂载"),
    WX_FOOTER("微信输入", "输入栏定位"),
    WX_STRUCTURE("输入栏映射", "输入栏候选"),
    WX_DRAW("微信输入绘制", "输入栏已绘制"),
    WX_BLOCKED("微信输入跳过", "暂时保留原生输入栏"),
    WX_TREE("微信输入结构", "ChatFooter"),
    QQ_TREE("QQ 会话结构", "会话控件"),
    SETTINGS_TREE("设置结构", "设置控件"),
    TABS_TREE("底栏结构", "底栏查找失败"),
    WX_CHAT_WATCH("聊天窗口", "已监听微信窗口布局"),
    WX_UNBOUND("微信输入触摸", "触摸时输入栏尚未绑定"),
    WX_STATE("微信聊天", "聊天页状态"),
    WX_PROFILE("我", "卡片已挂载"),
    WX_DISCOVER("发现", "卡片已挂载"),
    WX_SWIPE("会话左滑", "触摸监听已安装"),
    WX_SWIPE_HIT("会话左滑回调", "滑动已触发"),
    WX_POPUP("微信菜单", "菜单样式已应用"),
    WX_CHAT_OPTION("聊天设置", "已添加聊天选项"),
    HOME_DRAW("底栏绘制", "玻璃已绘制"),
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
    QQ_TITLE_SWIPE("顶栏消息左滑", "顶栏取样"),
    QQ_TOOLS_DRAW("工具栏绘制", "已绘制 QQ 快捷工具栏"),
    QQ_CHAT_LAYOUT("聊天栏", "QQ 聊天控件不匹配，保留原生界面", true),
    CHAT_ID("聊天栏", "缺少 qhl 资源，等待结构匹配"),
    CHAT_LAYOUT("聊天栏", "ChatFooter 子控件不匹配", true),
    SETTINGS("设置", "已添加底栏选项"),
    SETTINGS_ERROR("设置", "设置行适配失败", true),
    COLOR_ERROR("设置", "颜色选项适配失败", true),
    PREVIEW_ERROR("预览", "未能适配 QQ 底栏预览", true);

    final String area, label;
    final boolean failure;

    boolean tree() {
        return this == WX_TREE || this == QQ_TREE || this == SETTINGS_TREE || this == TABS_TREE;
    }

    static String append(String history, String line) {
        // Retain a bounded sequence of transitions, including failures followed by recovery.
        String[] rows = history.isEmpty() ? new String[0] : history.split("\n");
        StringBuilder result = new StringBuilder();
        for (int i = Math.max(0, rows.length - DiagnosticJournal.LIMIT + 1); i < rows.length; i++) result.append(rows[i]).append('\n');
        return result.append(line).toString();
    }

    static String error(Throwable failure) {
        String kind = failure.getClass().getSimpleName();
        for (StackTraceElement frame : failure.getStackTrace()) {
            String name = frame.getClassName();
            if (name.startsWith("io.github.liuran001.mmliquidglass.")) {
                return kind + " @ " + name.substring(name.lastIndexOf('.') + 1) + "."
                        + frame.getMethodName() + ":" + frame.getLineNumber();
            }
        }
        return kind;
    }

    DiagnosticEvent(String area, String label) { this(area, label, false); }

    DiagnosticEvent(String area, String label, boolean failure) {
        this.area = area;
        this.label = label;
        this.failure = failure;
    }
}
