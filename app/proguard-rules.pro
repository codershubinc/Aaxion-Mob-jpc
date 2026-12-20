# Code optimization and shrinking rules
-allowaccessmodification

# Keep data models used for network serialization
-keep class com.codershubinc.aaxion_mob.core.model.** { *; }
-keep class com.codershubinc.aaxion_mob.core.media.stats.** { *; }

# Keep fields annotated for serialization
-keepclassmembers class * {
    @com.google.gson.annotations.SerializedName <fields>;
    @com.google.gson.annotations.Expose <fields>;
}

# Keep reflection attributes for networking
-keepattributes Signature, InnerClasses, EnclosingMethod
-keepattributes RuntimeVisibleAnnotations, RuntimeVisibleParameterAnnotations

# Keep Gson TypeToken subclasses for R8 full mode
-keep class com.google.gson.reflect.TypeToken { *; }
-keep class * extends com.google.gson.reflect.TypeToken

# Retrofit API interface members
-keepclassmembers,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}

# Keep LibVLC classes, interfaces, methods, and fields accessed via JNI from libvlcjni.so
-keep class org.videolan.libvlc.** { *; }
-keep interface org.videolan.libvlc.** { *; }
-dontwarn org.videolan.libvlc.**

# Suppress known harmless warnings for third-party libraries
-dontwarn okhttp3.**
-dontwarn retrofit2.**
-dontwarn kotlinx.coroutines.**
-dontwarn coil.**
