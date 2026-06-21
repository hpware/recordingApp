# Proguard rules for Recording App

# Keep Hilt generated classes
-keepclasseswithmembers class * {
    @dagger.hilt.* <fields>;
}

# Keep ML Kit
-keep class com.google.mlkit.** { *; }

# Keep FFmpeg
-keep class com.arthenica.** { *; }

# Keep NanoHTTPD
-keep class org.nanohttpd.** { *; }

# Keep OkHttp
-dontwarn okhttp3.**
-keep class okhttp3.** { *; }

# Keep Compose
-keep class androidx.compose.** { *; }
