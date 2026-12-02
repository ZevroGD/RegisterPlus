# Rules for the release build (R8 shrinks the code and resources).

# Shrink, but do not scramble names: the crash reports in the Developer menu show real
# class and method names, and line numbers.
-dontobfuscate
-keepattributes SourceFile,LineNumberTable

# The encrypted settings (androidx.security) use Tink, which reads the fields of its generated
# protobuf classes by reflection.
-keepclassmembers class * extends com.google.crypto.tink.shaded.protobuf.GeneratedMessageLite {
    <fields>;
}
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**

# OkHttp's optional TLS providers are not on Android.
-dontwarn okhttp3.internal.platform.**
-dontwarn org.conscrypt.**
-dontwarn org.bouncycastle.**
-dontwarn org.openjsse.**
