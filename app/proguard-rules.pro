# Preserve JNI Rust bridge exact signatures for libm1ca_core.so
-keep class com.m1ca.browser.nativecore.M1caRustCore { *; }
-keepclasseswithmembernames class * {
    native <methods>;
}
-keep class com.m1ca.browser.privacy.SessionCleanupService { *; }
-dontwarn android.webkit.**
-dontwarn org.xmlpull.**
