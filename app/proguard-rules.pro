# Add project specific ProGuard rules here.
# You can control the set of applied configuration files using the
# proguardFiles setting in build.gradle.kts.

# Preserve line number information for debugging stack traces
-keepattributes SourceFile,LineNumberTable

# CloudStream Plugin API & Public ABI Keep Rules
-keep class com.lagradost.cloudstream3.** { *; }
-keep interface com.lagradost.cloudstream3.** { *; }
-keep class com.lagradost.cloudstream4.** { *; }
-keep interface com.lagradost.cloudstream4.** { *; }
-keep class com.lagradost.nicehttp.** { *; }
-keepattributes *Annotation*,Signature,InnerClasses,EnclosingMethod

# Kotlinx Serialization
-dontnote kotlinx.serialization.SerializationKt
-keepclassmembers class * {
    *** Companion;
}
-keepclasseswithmembers class * {
    kotlinx.serialization.KSerializer serializer(...);
}
-keepclassmembers class * {
    @kotlinx.serialization.Serializable <fields>;
}
-keep class *$$serializer {
    public static final *$$serializer INSTANCE;
}
-keepclassmembers class * implements kotlinx.serialization.KSerializer {
    <fields>;
    <methods>;
}

# Jackson / JSON annotations
-keepattributes *Annotation*
-keepclassmembers class * {
    @com.fasterxml.jackson.annotation.JsonProperty <fields>;
    @com.fasterxml.jackson.annotation.JsonProperty <methods>;
}

# CloudStream Plugin API models & reflection access
-keep class com.lagradost.api.** { *; }
-keep interface com.lagradost.api.** { *; }

# Rhino references desktop JDK classes unavailable on Android
-dontwarn java.beans.**
-dontwarn javax.script.**
