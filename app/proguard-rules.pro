# libxposed API 102 official module developer rules:
# https://github.com/libxposed/api/#for-module-developers
-dontwarn io.github.libxposed.annotation.**
# The release workflow verifies java_init.list byte-for-byte against the source.
-keep,allowoptimization public class * extends io.github.libxposed.api.XposedModule { public <init>(); }

# DiagnosticEvent.error finds the module's first stack frame by this exact package
# prefix; preserve package names while allowing individual classes/methods to shrink,
# optimize and obfuscate. Keep line information so mapping.txt can retrace reports.
-keeppackagenames io.github.liuran001.mmliquidglass
-keepattributes SourceFile,LineNumberTable
