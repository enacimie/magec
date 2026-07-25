# Simploid generated proguard rules
# Keep Room entities
-keep class com.example.taskflow.generated.entity.** { *; }

# Keep kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** { kotlinx.serialization.KSerializer serializer(...); }
-keep,includedescriptorclasses class com.example.taskflow.generated.**$$serializer { *; }
-keepclassmembers class com.example.taskflow.generated.** { *** Companion; }
-keepclasseswithmembers class com.example.taskflow.generated.** { kotlinx.serialization.KSerializer serializer(...); }

# Keep Ktor
-keep class io.ktor.** { *; }
-dontwarn io.ktor.**

# Keep Koin
-keep class org.koin.** { *; }

# Keep runtime
-keep class com.simploid.runtime.** { *; }
