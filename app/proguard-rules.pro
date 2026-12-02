# DeskWell Proguard rules
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# Keep kotlinx.serialization serializers & companion objects
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.example.domain.**$$serializer { *; }
-keepclassmembers class com.example.domain.** {
    *** Companion;
}
-keepclasseswithmembers class com.example.domain.** {
    kotlinx.serialization.KSerializer serializer(...);
}
