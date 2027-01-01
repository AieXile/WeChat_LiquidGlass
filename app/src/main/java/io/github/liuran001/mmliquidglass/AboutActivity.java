package io.github.liuran001.mmliquidglass;

import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public final class AboutActivity extends SettingsActivity {
    @Override void buildPage() {
        TextView back = action("‹  返回");
        back.setOnClickListener(v -> finish());
        LinearLayout nav = horizontal();
        nav.addView(back, new LinearLayout.LayoutParams(0, -2, 1));
        checkUpdate = action("检查更新");
        checkUpdate.setOnClickListener(v -> ReleaseCheck.check(this, true));
        nav.addView(checkUpdate);
        add(body, nav, 0);
        add(body, text("关于项目", 26, INK, true), 12);
        LinearLayout project = card();
        add(project, text(PROJECT, 20, INK, true), 0);
        try {
            add(project, text(getPackageManager().getPackageInfo(getPackageName(), 0).versionName, 14, MUTED, false), 5);
        } catch (android.content.pm.PackageManager.NameNotFoundException ignored) {}
        divider(project);
        info(project, "项目维护", "AieXile");
        info(project, "原作", "liuran001");
        divider(project);
        projectLink(project, "项目地址", URL);
        projectLink(project, "Telegram 发布频道", "https://t.me/wechat_liquidglass");
        projectLink(project, "Telegram 交流群", "https://t.me/WeChat_Liquidglassgroup");
        LinearLayout device = card();
        add(device, text("运行环境", 17, BLUE, true), 0);
        String model = Build.MODEL;
        if (!model.toLowerCase(java.util.Locale.ROOT).startsWith(Build.MANUFACTURER.toLowerCase(java.util.Locale.ROOT))) {
            model = Build.MANUFACTURER + " " + model;
        }
        info(device, "当前机型", model);
        info(device, "系统版本", "Android " + Build.VERSION.RELEASE + " · API " + Build.VERSION.SDK_INT);
        info(device, "系统构建", Build.DISPLAY);
        version = info(device, "框架版本", "");
    }

    private void projectLink(LinearLayout parent, String label, String url) {
        add(parent, text(label, 14, MUTED, false), 14);
        TextView link = action(url.replaceFirst("^https://", ""));
        link.setTextSize(14);
        link.setTextIsSelectable(true);
        link.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
            } catch (android.content.ActivityNotFoundException e) {
                Toast.makeText(this, "没有可用的应用，请长按复制地址", Toast.LENGTH_SHORT).show();
            }
        });
        add(parent, link, 0);
    }

    private TextView info(LinearLayout parent, String name, String value) {
        LinearLayout line = horizontal();
        line.addView(text(name, 14, MUTED, false));
        TextView label = text(value, 15, INK, false);
        label.setGravity(Gravity.END);
        label.setPadding(dp(14), 0, 0, 0);
        line.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        add(parent, line, 16);
        return label;
    }
}
