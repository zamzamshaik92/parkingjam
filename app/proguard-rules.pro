# R8 / ProGuard configuration for Parking Jam: Traffic Escape

# Preserve annotations, generics, inner class metadata, and stack trace line numbers
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,JavascriptInterface
-keepattributes SourceFile,LineNumberTable

# Preserve all WebView @JavascriptInterface methods and bridge classes for Three.js <-> Kotlin bridge
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.example.ThreeJsBridge {
    @android.webkit.JavascriptInterface <methods>;
}

# Preserve AndroidX ViewModel constructors instantiated via reflection (by viewModels())
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    <init>(...);
}

# Preserve Google Mobile Ads (AdMob) & Google UMP Consent SDK public entry points
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }
-dontwarn com.google.android.gms.ads.**
-dontwarn com.google.android.ump.**
