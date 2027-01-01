package io.github.liuran001.mmliquidglass;

import java.net.URI;
final class AssetRules {
    static final long MAX_SIZE = 128L * 1024 * 1024;
    static boolean valid(String tag, String name, String url, long size, long id, String digest) {
        return ReleaseVersion.valid(tag) && name != null &&
            name.matches("[A-Za-z0-9_-][A-Za-z0-9._-]{0,119}\\.apk") &&
            size > 0 && size <= MAX_SIZE && id > 0 &&
            ("https://github.com/AieXile/WeChat_LiquidGlass/releases/download/"+tag+"/"+name).equals(url) &&
            (digest == null || digest.isEmpty() || digest.matches("sha256:[A-Fa-f0-9]{64}"));
    }
    static boolean redirectAllowed(String url) {
        try {
            URI u = URI.create(url);
            return "https".equals(u.getScheme()) && u.getUserInfo()==null && u.getFragment()==null
                && (u.getPort()==-1 || u.getPort()==443)
                && ("release-assets.githubusercontent.com".equals(u.getHost()) ||
                    "objects.githubusercontent.com".equals(u.getHost()));
        } catch (RuntimeException e) { return false; }
    }
    static boolean matchingSigners(java.util.Set<String> candidate, java.util.Set<String> installed) {
        return candidate != null && installed != null && !candidate.isEmpty() && candidate.equals(installed);
    }
    static boolean validRange(String range, long offset, long size, String previous, String received) {
        return offset>0 && offset<size && ("bytes "+offset+"-"+(size-1)+"/"+size).equals(range)
            && previous!=null && !previous.isEmpty() && previous.equals(received) && !previous.startsWith("W/");
    }
}
