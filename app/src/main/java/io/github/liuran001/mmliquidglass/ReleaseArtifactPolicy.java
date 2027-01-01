package io.github.liuran001.mmliquidglass;

import java.io.File;
import java.io.IOException;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Pure updater ownership and retry policy, shared by real cleanup/transfer and host-side tests. */
final class ReleaseArtifactPolicy {
    private static final Pattern OWNED = Pattern.compile(
            "update-(v?[0-9]{1,9}\\.[0-9]{1,9}\\.[0-9]{1,9})-([1-9][0-9]{0,18})-([1-9][0-9]{0,18})\\.(part|etag|apk)");
    private ReleaseArtifactPolicy() {}

    static final class Integrity extends IOException {
        Integrity(String message) { super(message); }
    }
    static final class Identity extends IOException {
        Identity(String message) { super(message); }
    }
    static boolean corruption(Throwable error) {
        return error instanceof Integrity || error instanceof AssetTransfer.Oversize ||
                error instanceof AssetTransfer.Incomplete;
    }

    static final class RetryBudget {
        private int remaining;
        RetryBudget(int count) { remaining = Math.min(1, Math.max(0, count)); }
        boolean take(Throwable error, boolean active) {
            if (!active || remaining == 0 || !corruption(error)) return false;
            remaining--; return true;
        }
    }

    static boolean strongValidator(String value) {
        if (value == null || value.length() < 2 || value.length() > 1024 ||
                value.charAt(0) != '"' || value.charAt(value.length()-1) != '"') return false;
        for (int i = 1; i < value.length()-1; i++) {
            char c = value.charAt(i);
            if (c < 0x21 || c == 0x22 || c == 0x7f) return false;
        }
        return true;
    }

    static boolean installedFile(String name, String installed, boolean verifiedNamespace) {
        if (name == null || !ReleaseVersion.valid(installed)) return false;
        Matcher m = OWNED.matcher(name);
        if (!m.matches()) return false;
        try {
            long id = Long.parseLong(m.group(2)), size = Long.parseLong(m.group(3));
            if (id <= 0 || size <= 0 || size > AssetRules.MAX_SIZE) return false;
            if (verifiedNamespace != "apk".equals(m.group(4))) return false;
            return !ReleaseVersion.newer(m.group(1), installed);
        } catch (NumberFormatException ignored) { return false; }
    }

    static int cleanupInstalled(File partialDirectory, File verifiedDirectory, String installed) {
        return cleanup(partialDirectory, installed, false) + cleanup(verifiedDirectory, installed, true);
    }
    private static int cleanup(File directory, String installed, boolean verifiedNamespace) {
        if (directory == null) return 0;
        File[] files = directory.listFiles();
        if (files == null) return 0;
        int deleted = 0;
        for (File file : files) {
            if (file.isFile() && installedFile(file.getName(), installed, verifiedNamespace) && file.delete()) deleted++;
        }
        return deleted;
    }
}
