# Pulchi R8 / ProGuard rules
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Room
-keep class * extends androidx.room.RoomDatabase
-keep @androidx.room.Entity class *
-dontwarn androidx.room.paging.**

# Hilt / WorkManager assisted inject
-keepclassmembers class * {
    @javax.inject.Inject <init>(...);
}
-keep class uz.angrykitten.pulchi.worker.** { *; }
-keep class uz.angrykitten.pulchi.domain.model.** { *; }
