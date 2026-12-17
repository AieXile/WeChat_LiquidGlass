package io.github.liuran001.mmliquidglass;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ReleaseVersion {
    private static final Pattern VERSION = Pattern.compile("v?([0-9]{1,9})\\.([0-9]{1,9})\\.([0-9]{1,9})");

    private ReleaseVersion() {}

    static boolean valid(String tag) {
        return tag != null && VERSION.matcher(tag).matches();
    }

    static boolean newer(String tag, String current) {
        if (tag == null || current == null) return false;
        Matcher latest = VERSION.matcher(tag), installed = VERSION.matcher(current);
        if (!latest.matches() || !installed.matches()) return false;
        for (int i = 1; i <= 3; i++) {
            int delta = Integer.parseInt(latest.group(i)) - Integer.parseInt(installed.group(i));
            if (delta != 0) return delta > 0;
        }
        return false;
    }
}
