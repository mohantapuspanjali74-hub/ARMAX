# ARMAX — ProGuard / R8 Keep Rules (v1.0.0)
# Preserves kotlinx.serialization, MediaPipe JNI, CameraX, ZXing, and GLES contracts.

-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# kotlinx.serialization
-keepclassmembers class kotlinx.serialization.json.** { *; }
-keep,includedescriptorclasses class com.promyth74.armax.**$$serializer { *; }
-keepclassmembers class com.promyth74.armax.** {
    *** Companion;
}
-keepclasseswithmembers class com.promyth74.armax.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# MediaPipe Tasks Vision JNI
-keep class com.google.mediapipe.** { *; }
-keep class com.google.protobuf.** { *; }
-dontwarn com.google.mediapipe.**

# Optional ARCore runtime
-keep class com.google.ar.core.** { *; }
-dontwarn com.google.ar.core.**

# ZXing QR
-keep class com.google.zxing.** { *; }

# Keep ARMAX data models
-keep class com.promyth74.armax.core.common.** { *; }
-keep class com.promyth74.armax.core.game.** { *; }
-keep class com.promyth74.armax.core.network.** { *; }
-keep class com.promyth74.armax.core.data.** { *; }
