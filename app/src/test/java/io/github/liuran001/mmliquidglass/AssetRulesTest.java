package io.github.liuran001.mmliquidglass;
public final class AssetRulesTest {
  public static void main(String[] args) {
    String u="https://github.com/AieXile/WeChat_LiquidGlass/releases/download/v1.2.3/app.apk";
    assert AssetRules.valid("v1.2.3","app.apk",u,1024,1,"");
    assert !AssetRules.valid("v1.2.3","../app.apk",u,1024,1,"");
    assert !AssetRules.valid("v1.2.3","app.apk",u+"?q=foo",1024,1,"");
    assert !AssetRules.valid("v1.2.3","app.apk",u,AssetRules.MAX_SIZE+1,1,"");
    assert !AssetRules.valid("v1.2.3","app.apk",u,1024,1,"sha256:bad");
    assert AssetRules.redirectAllowed("https://release-assets.githubusercontent.com/a?token=x");
    assert !AssetRules.redirectAllowed("https://release-assets.githubusercontent.com.evil.org/a");
    assert !AssetRules.redirectAllowed("http://objects.githubusercontent.com/a");
    assert !AssetRules.redirectAllowed("https://user@objects.githubusercontent.com/a");
    assert AssetRules.validRange("bytes 50-99/100",50,100,"a","a");
    assert !AssetRules.validRange("bytes 50-99/100",50,100,"a","b");
    assert !AssetRules.validRange("bytes 0-99/100",50,100,"a","a");
    assert !AssetRules.validRange("bytes 50-99/100",50,100,"W/a","W/a");
    assert AssetRules.matchingSigners(java.util.Set.of("release"),java.util.Set.of("release"));
    assert !AssetRules.matchingSigners(java.util.Set.of("debug"),java.util.Set.of("release"));
    assert !AssetRules.matchingSigners(java.util.Set.of("release","other"),java.util.Set.of("release"));
    assert !AssetRules.matchingSigners(java.util.Set.of(),java.util.Set.of());
    System.out.println("AssetRules: 17 assertions passed");
  }
}
