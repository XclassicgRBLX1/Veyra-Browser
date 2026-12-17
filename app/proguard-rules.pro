# Keep Kotlin Serialization & Room & WebView JS Bridges
-keepattributes *Annotation*,InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}

-keep class com.veyra.browser.data.model.** { *; }
-keep class com.veyra.browser.engine.** { *; }
-keep class com.veyra.browser.rust.** { *; }

# Tink / security-crypto compile-only annotation references
-dontwarn com.google.errorprone.annotations.**
-dontwarn javax.annotation.**
-dontwarn org.conscrypt.**
