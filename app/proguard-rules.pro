# Keep model and reflection-safe attributes
-keepattributes *Annotation*
-keepattributes Signature
-keepattributes InnerClasses

# Keep AndroidX Media3 classes referenced reflectively
-keep class androidx.media3.** { *; }
-dontwarn androidx.media3.**

# Keep app classes
-keep class com.bathlite.tv.model.** { *; }
-keep class com.bathlite.tv.data.** { *; }
