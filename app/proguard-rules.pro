-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.barbook.app.model.**$$serializer { *; }
-keepclassmembers class com.barbook.app.model.** {
    *** Companion;
}
-keepclasseswithmembers class com.barbook.app.model.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.barbook.app.data.**$$serializer { *; }
-keepclassmembers class com.barbook.app.data.** {
    *** Companion;
}
-keep,includedescriptorclasses class com.barbook.app.BarbookRoute** { *; }
-keepclassmembers class com.barbook.app.BarbookRoute** {
    *** Companion;
}
-dontwarn okhttp3.**
-dontwarn okio.**
