# Keep Room entities & DAOs safely processed by R8
-keep class * extends androidx.room.RoomDatabase
-dontwarn androidx.room.paging.**
