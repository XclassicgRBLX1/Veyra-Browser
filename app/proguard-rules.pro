# Keep Kotlin Serialization & Room & WebView JS Bridges
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

-keep class com.veyra.browser.data.model.** { *; }
-keep class com.veyra.browser.engine.** { *; }
