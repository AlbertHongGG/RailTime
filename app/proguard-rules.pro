# Keep kotlinx.serialization DTOs and generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.railtime.app.data.provider.**$$serializer { *; }
-keepclassmembers class com.railtime.app.data.provider.** {
    *** Companion;
}
-keepclasseswithmembers class com.railtime.app.data.provider.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Retrofit service interfaces
-keepattributes Signature, Exceptions
-keepclassmembers,allowshrinking,allowobfuscation interface * {
    @retrofit2.http.* <methods>;
}
