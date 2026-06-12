-dontwarn org.slf4j.**

# Keep WebView JavascriptInterface methods from being obfuscated or stripped
-keepclassmembers class * {
    @android.webkit.JavascriptInterface <methods>;
}
-keep class potok.media.andoid.plugins.** { *; }

# Keep network models to prevent serialization key renaming / stripping
-keep class potok.media.andoid.network.** { *; }

# Keep attributes required for reflection and serialization
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod
