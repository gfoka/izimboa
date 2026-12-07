# kotlinx.serialization : garder les sérialiseurs générés des classes @Serializable.
-keepattributes *Annotation*, InnerClasses
-keepclassmembers class com.izimboa.app.** {
    *** Companion;
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.izimboa.app.**$$serializer { *; }
