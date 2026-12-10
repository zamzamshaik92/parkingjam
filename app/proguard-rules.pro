# R8 / ProGuard configuration for Parking Jam: Traffic Escape

# Preserve annotations, generics, inner class metadata, and stack trace line numbers
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod,JavascriptInterface
-keepattributes SourceFile,LineNumberTable

# Preserve all WebView @JavascriptInterface methods and bridge classes for Three.js <-> Kotlin bridge
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class com.example.ThreeJsBridge {
    *;
}

# Preserve AndroidX ViewModel constructors instantiated via reflection (by viewModels())
-keep class * extends androidx.lifecycle.ViewModel {
    <init>(...);
}
-keep class * extends androidx.lifecycle.AndroidViewModel {
    <init>(...);
}

# Fix R8 Full Mode stripping no-arg constructors & overrides on RoomDatabase / WorkManager
# (androidx.work.WorkManagerInitializer is pulled in transitively by play-services-ads and
# instantiates androidx.work.impl.WorkDatabase_Impl via Class.forName().newInstance() at startup)
-keep class androidx.room.RoomDatabase {
    *;
}
-keep class * extends androidx.room.RoomDatabase {
    <init>(...);
    *;
}
-keep class androidx.work.impl.WorkDatabase {
    *;
}
-keep class androidx.work.impl.WorkDatabase_Impl {
    *;
}
-keep class * extends androidx.work.Worker {
    public <init>(...);
}
-keep class * extends androidx.work.InputMerger {
    public <init>(...);
}
-keep class androidx.work.impl.background.** {
    *;
}
-keep class androidx.startup.Initializer {
    *;
}
-keep class * implements androidx.startup.Initializer {
    public <init>();
    *;
}

# Preserve DataStore Preferences protobuf schema classes
-keep class androidx.datastore.preferences.PreferencesProto$** {
    *;
}
-keepclassmembers class * extends androidx.datastore.preferences.protobuf.GeneratedMessageLite {
    <fields>;
    <methods>;
}

# Preserve Google Mobile Ads (AdMob) & Google UMP Consent SDK entry points and internals
-keep class com.google.android.gms.ads.** { *; }
-keep class com.google.android.ump.** { *; }
-keep class com.google.android.gms.internal.consent_sdk.** { *; }
-dontwarn com.google.android.gms.ads.**
-dontwarn com.google.android.ump.**
-dontwarn com.google.android.gms.internal.consent_sdk.**
-dontwarn androidx.work.**
-dontwarn androidx.room.**
