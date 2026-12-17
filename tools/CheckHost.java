import com.android.tools.smali.dexlib2.dexbacked.DexBackedDexFile;
import com.android.tools.smali.dexlib2.iface.instruction.ReferenceInstruction;
import java.io.File;
import java.util.*;
import java.util.zip.ZipFile;
import java.security.MessageDigest;

/** Desktop-only static checks against local APKs. No host classes are executed. */
public final class CheckHost {
    private static final String QQ = "Lcom/tencent/mobileqq/widget/listitem/";
    private static final String ADAPTER = QQ + "QUIListItemAdapter;";
    private static final String QQ_FRAGMENT = "Lcom/tencent/mobileqq/fragment/BottomTabSetting/NewBottomTabSettingFragment;";
    private static final String WX_SWITCH = "Lcom/tencent/mm/ui/widget/MMSwitchBtn;";
    private static final Set<String> targets = Set.of(ADAPTER, QQ_FRAGMENT, QQ + "x$c$f;", QQ + "x$c$g;", QQ + "a;",
            "Lcom/tencent/mobileqq/widget/QQTabLayout;", WX_SWITCH,
            "Lcom/tencent/mm/ui/LauncherUIBottomTabView;", "Lcom/tencent/mm/pluginsdk/ui/chat/ChatFooter;",
            "Lcom/tencent/mm/plugin/setting/ui/setting_new/CommonSettingsUI;");

    public static void main(String[] args) throws Exception {
        if (args.length == 0) throw new IllegalArgumentException("Expected APK paths");
        for (String path : args) {
            Set<String> methods = new HashSet<>();
            Set<String> calls = new HashSet<>();
            List<String> entries = new ArrayList<>();
            try (ZipFile zip = new ZipFile(path)) {
                for (var entry : zip.stream().toList()) {
                    String name = entry.getName();
                    boolean dex = name.matches("classes[0-9]*\\.dex");
                    if (dex || name.equals("AndroidManifest.xml") || name.equals("resources.arsc")) {
                        entries.add(name + ":" + entry.getSize() + ":" + entry.getCrc() + "\n");
                    }
                    if (!dex) continue;
                    byte[] bytes;
                    try (var input = zip.getInputStream(entry)) { bytes = input.readAllBytes(); }
                    for (var cls : new DexBackedDexFile(null, bytes).getClasses()) {
                        if (!targets.contains(cls.getType())) continue;
                        for (var method : cls.getMethods()) {
                            methods.add(method.toString());
                            if (!cls.getType().equals(QQ_FRAGMENT) || !method.getName().equals("onViewCreated")
                                    || method.getImplementation() == null) continue;
                            for (var op : method.getImplementation().getInstructions()) {
                                if (op instanceof ReferenceInstruction ref) calls.add(ref.getReference().toString());
                            }
                        }
                    }
                }
            }
            Collections.sort(entries);
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(String.join("", entries)
                    .getBytes(java.nio.charset.StandardCharsets.UTF_8));
            System.out.println(new File(path).getName() + " metadata SHA256 " + HexFormat.of().formatHex(digest));
            if (methods.contains("Lcom/tencent/mm/ui/LauncherUIBottomTabView;->getCurIdx()I")) {
                require(methods, WX_SWITCH + "->setCheck(Z)V");
                require(methods, "Lcom/tencent/mm/pluginsdk/ui/chat/ChatFooter;->onAttachedToWindow()V");
                require(methods, "Lcom/tencent/mm/ui/LauncherUIBottomTabView;->setTo(I)V");
                require(methods, "Lcom/tencent/mm/ui/LauncherUIBottomTabView;->getCurIdx()I");
                require(methods, "Lcom/tencent/mm/plugin/setting/ui/setting_new/CommonSettingsUI;-><init>()V");
                unique(methods, WX_SWITCH + "->setSwitchListener(", ")V");
            } else {
                require(methods, "Lcom/tencent/mobileqq/widget/QQTabLayout;->setCurrentTab(I)V");
                String submit = unique(methods, ADAPTER + "->", "([" + QQ + "Group;)V");
                require(calls, submit);
                require(calls, QQ_FRAGMENT + "->E:Landroid/widget/LinearLayout;");
                require(calls, "Lcom/tencent/mobileqq/fragment/bottomtab/b;-><init>(Landroid/widget/LinearLayout;Lcom/tencent/mobileqq/app/QQAppInterface;)V");
                unique(methods, ADAPTER + "->", "(" + QQ + "a;)V");
                require(methods, QQ + "x$c$f;->h(Landroid/widget/CompoundButton$OnCheckedChangeListener;)V");
                require(methods, QQ + "a;->x(Landroid/view/View$OnClickListener;)" + QQ + "a;");
                require(methods, QQ + "a;->r(Z)V");
                require(methods, QQ + "x$c$g;-><init>(Ljava/lang/CharSequence;ZZ)V");
                require(methods, QQ + "x$c$g;->h(Ljava/lang/CharSequence;)V");
            }
        }
    }

    private static String unique(Set<String> methods, String prefix, String suffix) {
        var matches = methods.stream().filter(m -> m.startsWith(prefix) && m.endsWith(suffix)).toList();
        if (matches.size() != 1) throw new AssertionError(prefix + "..." + suffix + " " + matches);
        System.out.println("  " + matches.get(0));
        return matches.get(0);
    }

    private static void require(Set<String> set, String value) {
        if (!set.contains(value)) throw new AssertionError("Missing " + value);
    }
}
