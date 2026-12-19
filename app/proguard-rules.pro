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

# Uncomment this to preserve the line number information for
# debugging stack traces.
#-keepattributes SourceFile,LineNumberTable

# If you keep the line number information, uncomment this to
# hide the original source file name.
#-renamesourcefileattribute SourceFile

# Room & Data models (narrow keeps so R8 can optimize/inline AdatyRepository, SettingsStore, ClockRepository)
-keep class * extends androidx.room.RoomDatabase
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep class com.example.data.AdatyDatabase_Impl { *; }
-keep @androidx.room.Entity class com.example.data.** { *; }
-keep @androidx.room.Dao interface com.example.data.** { *; }
-keep @androidx.room.Dao class com.example.data.** { *; }
-keepclassmembers enum com.example.data.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}
-dontwarn androidx.room.**

# Widgets & Alarm / Voice Services (invoked by Android framework / PendingIntent / Manifest)
-keep class com.example.AdatyApplication { *; }
-keep class com.example.widget.** { *; }
-keep class com.example.alarm.** { *; }
-keep class com.example.voice.** { *; }
-keep class com.example.export.ExportBackupManager { *; }
-keepclassmembers enum com.example.export.** {
    public static **[] values();
    public static ** valueOf(java.lang.String);
}

# Keep Compose testTags & resources clean
-dontwarn org.slf4j.**
-dontwarn java.lang.invoke.**
