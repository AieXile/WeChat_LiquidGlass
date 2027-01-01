package io.github.liuran001.mmliquidglass;

import java.util.Set;

public final class ReleaseNoticePolicyTest {
    public static void main(String[] args) {
        assert "0.3.2".equals(ReleaseNoticePolicy.key("v0.03.002"));
        assert "1.2.3".equals(ReleaseNoticePolicy.key("1.2.3"));
        assert ReleaseNoticePolicy.key("v1.2.0-rc1") == null;
        assert ReleaseNoticePolicy.key(null) == null;
        assert ReleaseNoticePolicy.key("v1000000000.2.3") == null;
        assert ReleaseNoticePolicy.eligible("v0.3.2", "0.3.1", Set.of());
        assert !ReleaseNoticePolicy.eligible("v0.3.2", "0.3.2", Set.of());
        assert !ReleaseNoticePolicy.eligible("v0.3.1", "0.3.2", Set.of());
        assert !ReleaseNoticePolicy.eligible("v0.3.2", "0.3.1", Set.of("0.03.002"));
        assert !ReleaseNoticePolicy.eligible("0.3.2-beta", "0.3.1", Set.of());
        assert ReleaseNoticePolicy.shouldPost("v0.3.2", Set.of(), true, true);
        assert !ReleaseNoticePolicy.shouldPost("v0.3.2", Set.of(), false, true);
        assert !ReleaseNoticePolicy.shouldPost("v0.3.2", Set.of(), true, false);
        assert !ReleaseNoticePolicy.shouldPost("v0.3.2", Set.of("0.3.2"), true, true);
        assert !ReleaseNoticePolicy.shouldPost("v0.3.2", Set.of("v0.03.02"), true, true);
        assert ReleaseNoticePolicy.shouldPost("v0.3.3", Set.of("0.3.2"), true, true);
        assert !ReleaseNoticePolicy.shouldPost(null, Set.of(), true, true);
        assert !ReleaseNoticePolicy.shouldPost("malformed", Set.of(), true, true);
        System.out.println("ReleaseNoticePolicy: 18 assertions passed");
    }
}
