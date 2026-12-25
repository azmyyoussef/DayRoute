package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ScheduledStopEntity::class,
        PrepChecklistItemEntity::class,
        SavedPlaceEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class DayRouteDatabase : RoomDatabase() {
    abstract fun scheduledStopDao(): ScheduledStopDao
    abstract fun prepChecklistDao(): PrepChecklistDao
    abstract fun savedPlaceDao(): SavedPlaceDao

    companion object {
        @Volatile
        private var INSTANCE: DayRouteDatabase? = null

        fun getInstance(context: Context): DayRouteDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    DayRouteDatabase::class.java,
                    "dayroute.db"
                )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
