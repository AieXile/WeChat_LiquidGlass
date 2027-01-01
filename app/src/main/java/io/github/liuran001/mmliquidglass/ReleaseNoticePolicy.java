package io.github.liuran001.mmliquidglass;

import java.util.Set;

/** Normalize numeric versions so a tag spelling change cannot produce a duplicate alert. */
final class ReleaseNoticePolicy {
    private ReleaseNoticePolicy() {}
    static String key(String tag) {
        if (!ReleaseVersion.valid(tag)) return null;
        String[] numbers = (tag.startsWith("v") ? tag.substring(1) : tag).split("\\.");
        return Integer.parseInt(numbers[0]) + "." + Integer.parseInt(numbers[1]) + "." + Integer.parseInt(numbers[2]);
    }

    static boolean containsVersion(Set<String> tags, String tag) {
        String version = key(tag);
        if (version == null || tags == null) return false;
        for (String item : tags) if (version.equals(key(item))) return true;
        return false;
    }

    static boolean eligible(String tag, String installed, Set<String> skipped) {
        return ReleaseVersion.newer(tag, installed) && !containsVersion(skipped, tag);
    }

    static boolean shouldPost(String tag, Set<String> notified, boolean freshSuccess, boolean allowed) {
        return freshSuccess && allowed && key(tag) != null && !containsVersion(notified, tag);
    }
}
