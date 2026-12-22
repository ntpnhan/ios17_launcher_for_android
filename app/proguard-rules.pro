# Keep model classes and launcher activity entry points
-keep class com.personal.ioslauncher.data.model.** { *; }
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-dontwarn org.xmlpull.v1.**
