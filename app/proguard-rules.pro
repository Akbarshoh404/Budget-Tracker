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
# Workers: WorkManager persists the worker CLASS NAME and HiltWorkerFactory looks it up by that
# name, so names must survive (members are reached through Hilt's generated factories, and
# WorkManager's own consumer rules only cover (Context, WorkerParameters) constructors).
-keepnames class * extends androidx.work.ListenableWorker

# Domain models need no blanket keep: Room accesses entities / projections through generated
# code, backups are written field-by-field with org.json, and enum names are stable.
