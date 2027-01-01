package io.github.liuran001.mmliquidglass;

import java.io.BufferedReader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

// Run the app's actual structural matcher on a copied report, without an APK.
public final class ReplayLayout {
    private static final Pattern HEADER = Pattern.compile("LG1 dpi=[0-9]+ nodes=([0-9]{1,3}) ");
    private static final Pattern NODE = Pattern.compile(
            "([0-9]{1,3})/(-?[0-9]{1,3}) ([a-zA-Z_0-9.$-]{1,128})#([a-zA-Z_0-9.$-]{1,128}) "
            + "-?[0-9]+,-?[0-9]+ [0-9]+x[0-9]+( v[48])?");

    public static void main(String[] args) throws Exception {
        if (args.length != 1) throw new IllegalArgumentException("需要一份 UTF-8 适配诊断文本");
        boolean found = false;
        try (BufferedReader reader = Files.newBufferedReader(Path.of(args[0]))) {
            String line;
            while ((line = reader.readLine()) != null) {
                if (!line.contains("WX_TREE ") || !line.contains("LG1 ")) continue;
                Matcher header = HEADER.matcher(line);
                if (!header.find() || line.contains("截断")) throw new IllegalArgumentException("输入栏结构不完整");
                int count = Integer.parseInt(header.group(1));
                if (count < 1 || count > LayoutTrace.MAX_NODES) throw new IllegalArgumentException("节点数异常");
                LayoutTrace<Integer> trace = new LayoutTrace<>();
                for (int i = 0; i < count; i++) {
                    String row = reader.readLine();
                    Matcher node = NODE.matcher(row == null ? "" : row.trim());
                    if (!node.matches() || Integer.parseInt(node.group(1)) != i)
                        throw new IllegalArgumentException("缺失或损坏的节点 " + i);
                    int parent = Integer.parseInt(node.group(2));
                    if (i == 0 ? parent != -1 : parent < 0 || parent >= i)
                        throw new IllegalArgumentException("父节点异常 " + i);
                    String type = node.group(3);
                    if (type.equals("LinearLayout") || type.equals("RelativeLayout") || type.equals("Button"))
                        type = "android.widget." + type;
                    trace.add(i, parent, type, node.group(4), 0, 0, 0, 0, 0);
                }
                System.out.println(trace.mapping(trace.roles()));
                found = true;
            }
        }
        if (!found) throw new IllegalArgumentException("缺少 WX_TREE，请在微信聊天页点按输入框后重新收集");
    }
}
