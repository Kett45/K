# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.
#
# For more details, see
#   http://developer.android.com/guide/developing/tools/proguard.html

# If your project uses WebView with JS, uncomment the following
# and specify the fully qualified class name to the JavaScript interface
# class:
#-keepclassmembers class fqcn.of.javascript.interface.for.webview {
#   public *;
#}

# Preserve line number info for readable crash traces while hiding full source paths
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room & Data models (narrow keeps so R8 can optimize/inline AdatyRepository, SettingsStore, ClockRepository)
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class com.example.data.AdatyDatabase_Impl { *; }
-keep @androidx.room.Entity class com.example.data.** { *; }
-keep @androidx.room.Dao interface com.example.data.** { *; }
-keep @androidx.room.Dao class com.example.data.** { *; }
-keepclassmembers enum com.example.data.** { *; }
-dontwarn androidx.room.**

# Widgets & Alarm / Voice Services (invoked by Android framework / PendingIntent / Manifest)
-keep class com.example.AdatyApplication { *; }
-keep class com.example.widget.** { *; }
-keep class com.example.alarm.** { *; }
-keep class com.example.voice.** { *; }
-keep class com.example.export.ExportBackupManager { *; }
-keepclassmembers enum com.example.export.** { *; }

# Cloud Sync, Auth, Credential Manager & Firebase Release hardening
-keep class com.example.cloud.** { *; }
-keep class androidx.credentials.** { *; }
-keep class com.google.android.libraries.identity.googleid.** { *; }
-keepclassmembers class * {
    @com.google.firebase.firestore.PropertyName <fields>;
    @com.google.firebase.firestore.PropertyName <methods>;
}
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.checkerframework.**
-dontwarn io.grpc.**
-dontwarn io.perfmark.**

# Keep Compose testTags & resources clean
-dontwarn org.slf4j.**
-dontwarn java.lang.invoke.**
