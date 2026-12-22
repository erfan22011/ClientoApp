# Cliento ProGuard / R8 Rules
# Keep kotlinx.serialization generated serializers
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

-keepclassmembers class kotlinx.serialization.json.** {
    *** Companion;
}
-keepclasseswithmembers class kotlinx.serialization.json.** {
    kotlinx.serialization.KSerializer serializer(...);
}
-keep,includedescriptorclasses class com.cliento.crm.**$$serializer { *; }
-keepclassmembers class com.cliento.crm.** {
    *** Companion;
}
-keepclasseswithmembers class com.cliento.crm.** {
    kotlinx.serialization.KSerializer serializer(...);
}

# Keep Room database classes
-keep class * extends androidx.room.RoomDatabase {
    <init>();
}
-keep @androidx.room.Entity class com.cliento.crm.** { *; }
-keep @androidx.room.Dao interface com.cliento.crm.** { *; }
-keep enum com.cliento.crm.data.local.** { *; }
-keep enum com.cliento.crm.data.preferences.** { *; }
