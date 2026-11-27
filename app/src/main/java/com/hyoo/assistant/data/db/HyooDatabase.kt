package com.hyoo.assistant.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        HistoryEntity::class,
        RoutineEntity::class,
        RoutineStepEntity::class,
        FavoriteEntity::class,
        CustomPhraseEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class HyooDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun routineDao(): RoutineDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun customPhraseDao(): CustomPhraseDao

    companion object {
        fun build(context: Context): HyooDatabase = Room.databaseBuilder(
            context.applicationContext,
            HyooDatabase::class.java,
            "hyoo.db",
        ).fallbackToDestructiveMigration().build()
    }
}
