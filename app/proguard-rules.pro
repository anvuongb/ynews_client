# Keep kotlinx.serialization generated serializers and Companion helpers for HN DTOs.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}

-keep,includedescriptorclasses class com.ynews.client.data.model.**$$serializer { *; }
-keepclassmembers class com.ynews.client.data.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.ynews.client.data.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
