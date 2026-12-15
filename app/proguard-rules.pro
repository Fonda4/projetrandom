-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod

# Keep our own @Serializable DTOs & Companion serializers while letting R8 tree-shake kotlinx.serialization
-keepclassmembers class com.riftbound.vault.data.** {
    *** Companion;
}
-keepclasseswithmembers class com.riftbound.vault.data.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep @kotlinx.serialization.Serializable class com.riftbound.vault.ui.** {
    *;
}
-keepclassmembers class com.riftbound.vault.ui.** {
    *** Companion;
}
-keepclasseswithmembers class com.riftbound.vault.ui.**$Companion {
    kotlinx.serialization.KSerializer serializer(...);
}
