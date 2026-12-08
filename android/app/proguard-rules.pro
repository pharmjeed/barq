# kotlinx.serialization: keep the generated serializers of every @Serializable model (content + saved state)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keep,includedescriptorclasses class com.pharmjeed.barq.**$$serializer { *; }
-keepclassmembers class com.pharmjeed.barq.** {
    *** Companion;
}
-keepclasseswithmembers class com.pharmjeed.barq.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.pharmjeed.barq.** { *; }
