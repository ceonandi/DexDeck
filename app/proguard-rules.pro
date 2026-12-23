# Keep kotlinx.serialization
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt
-keepclassmembers class kotlinx.serialization.json.** { *** Companion; }
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.dexdeck.app.**$$serializer { *; }
-keepclassmembers class com.dexdeck.app.** {
    *** Companion;
}
-keepclasseswithmembers class com.dexdeck.app.** {
    kotlinx.serialization.KSerializer serializer(...);
}
