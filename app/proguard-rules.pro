# CutEdit release rules.

# Room generated implementations are referenced reflectively by the runtime.
-keep class * extends androidx.room.RoomDatabase { *; }
-keep class androidx.room.RoomDatabase { *; }
-dontwarn androidx.room.paging.**

# Media3 / ExoPlayer.
-dontwarn androidx.media3.**

# Kotlin metadata used by reflection in a few libraries.
-keepattributes *Annotation*, InnerClasses, Signature

# Keep app model classes that are used reflectively by Room.
-keep class com.cutedit.app.data.local.** { *; }
