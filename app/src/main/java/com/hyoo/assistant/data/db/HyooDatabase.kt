package com.hyoo.assistant.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        HistoryEntity::class,
        RoutineEntity::class,
        RoutineStepEntity::class,
        FavoriteEntity::class,
        CustomPhraseEntity::class,
    ],
    version = 2,
    exportSchema = true,
)
abstract class HyooDatabase : RoomDatabase() {
    abstract fun historyDao(): HistoryDao
    abstract fun routineDao(): RoutineDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun customPhraseDao(): CustomPhraseDao

    companion object {

        /** Adds routine automation fields while keeping existing routines. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE routine_steps ADD COLUMN kind TEXT NOT NULL DEFAULT 'COMMAND'")
                db.execSQL("ALTER TABLE routine_steps ADD COLUMN target TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE routine_steps ADD COLUMN matchMode TEXT NOT NULL DEFAULT 'ANY'")
                db.execSQL("ALTER TABLE routine_steps ADD COLUMN input TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE routine_steps ADD COLUMN timeoutMs INTEGER NOT NULL DEFAULT 6000")
                db.execSQL("ALTER TABLE routine_steps ADD COLUMN retries INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE routine_steps ADD COLUMN onFailure TEXT NOT NULL DEFAULT 'STOP'")
                db.execSQL("ALTER TABLE routine_steps ADD COLUMN condition TEXT NOT NULL DEFAULT ''")
            }
        }

        fun build(context: Context): HyooDatabase = Room.databaseBuilder(
            context.applicationContext,
            HyooDatabase::class.java,
            "hyoo.db",
        )
            .addMigrations(MIGRATION_1_2)
            .fallbackToDestructiveMigration()
            .build()
    }
}
