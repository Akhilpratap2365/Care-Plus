# Keep Gson models & Offline ML assets
-keep class com.careplus.wellness.ml.** { *; }
-keep class com.careplus.wellness.data.** { *; }

# Keep Room entities & DAOs
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *

# Keep ML Kit Text Recognition
-keep class com.google.mlkit.** { *; }
-dontwarn com.google.mlkit.**

# Keep Google Health Connect
-keep class androidx.health.connect.** { *; }
-dontwarn androidx.health.connect.**
