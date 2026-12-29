# TalkDak release R8 rules. Keep JNI/reflection surfaces; obfuscate the rest.
# Linphone SDK: native JNI + CoreListener callbacks resolved by name.
-keep class org.linphone.** { *; }
-keep interface org.linphone.** { *; }
-dontwarn org.linphone.**
# Telecom InCallService + activities named in the manifest.
-keep class app.talkdak.dialer.telecom.** { *; }
-keep class app.talkdak.dialer.MainActivity { *; }
# CameraX / ZXing ship consumer rules; keep analysis entry points safe.
-dontwarn androidx.camera.**
-keep class com.google.zxing.** { *; }
# No logging of credentials, ever: strip Log calls in release.
-assumenosideeffects class android.util.Log {
    public static int d(...);
    public static int v(...);
    public static int i(...);
}
