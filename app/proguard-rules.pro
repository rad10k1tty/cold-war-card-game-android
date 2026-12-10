# kotlinx.serialization: keep generated serializers of persisted engine/game classes.
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.**
-keepclassmembers class com.arpk.cwacg.** {
    *** Companion;
}
-keepclasseswithmembers class com.arpk.cwacg.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.arpk.cwacg.**$$serializer { *; }
-keepclassmembers @kotlinx.serialization.Serializable class com.arpk.cwacg.** {
    <fields>;
}
