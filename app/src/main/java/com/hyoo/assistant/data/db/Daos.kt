package com.hyoo.assistant.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HistoryDao {
    @Insert
    suspend fun insert(entity: HistoryEntity): Long

    @Query("SELECT * FROM history ORDER BY timestamp DESC LIMIT :limit")
    fun observe(limit: Int): Flow<List<HistoryEntity>>

    @Query("DELETE FROM history")
    suspend fun clear()

    @Query("DELETE FROM history WHERE id NOT IN (SELECT id FROM history ORDER BY timestamp DESC LIMIT :keep)")
    suspend fun trim(keep: Int)
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routines ORDER BY createdAt DESC")
    fun observeRoutines(): Flow<List<RoutineEntity>>

    @Query("SELECT * FROM routines")
    suspend fun allRoutines(): List<RoutineEntity>

    @Query("SELECT * FROM routine_steps WHERE routineId = :routineId ORDER BY position ASC")
    fun observeSteps(routineId: Long): Flow<List<RoutineStepEntity>>

    @Query("SELECT * FROM routine_steps WHERE routineId = :routineId ORDER BY position ASC")
    suspend fun stepsFor(routineId: Long): List<RoutineStepEntity>

    @Query("SELECT * FROM routine_steps ORDER BY routineId, position ASC")
    suspend fun allSteps(): List<RoutineStepEntity>

    @Query("SELECT * FROM routine_steps ORDER BY routineId, position ASC")
    fun observeAllSteps(): Flow<List<RoutineStepEntity>>

    @Insert
    suspend fun insertRoutine(entity: RoutineEntity): Long

    @Update
    suspend fun updateRoutine(entity: RoutineEntity)

    @Query("DELETE FROM routines WHERE id = :id")
    suspend fun deleteRoutine(id: Long)

    @Insert
    suspend fun insertStep(entity: RoutineStepEntity): Long

    @Insert
    suspend fun insertSteps(entities: List<RoutineStepEntity>)

    @Update
    suspend fun updateStep(entity: RoutineStepEntity)

    @Delete
    suspend fun deleteStep(entity: RoutineStepEntity)

    @Query("DELETE FROM routine_steps WHERE routineId = :routineId")
    suspend fun clearSteps(routineId: Long)
}

@Dao
interface FavoriteDao {
    @Query("SELECT commandId FROM favorites")
    fun observeIds(): Flow<List<String>>

    @Query("SELECT commandId FROM favorites")
    suspend fun ids(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun add(entity: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE commandId = :commandId")
    suspend fun remove(commandId: String)

    @Query("DELETE FROM favorites")
    suspend fun clear()
}

@Dao
interface CustomPhraseDao {
    @Query("SELECT * FROM custom_phrases ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<CustomPhraseEntity>>

    @Query("SELECT * FROM custom_phrases")
    suspend fun all(): List<CustomPhraseEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CustomPhraseEntity)

    @Delete
    suspend fun delete(entity: CustomPhraseEntity)

    @Query("DELETE FROM custom_phrases")
    suspend fun clear()
}
