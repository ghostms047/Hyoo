package com.hyoo.assistant.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "history", indices = [Index("timestamp")])
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val utterance: String,
    val response: String,
    val commandId: String?,
    val success: Boolean,
    val timestamp: Long,
    val lang: String,
    val source: String,
)

@Entity(tableName = "routines")
data class RoutineEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val phrase: String,
    val enabled: Boolean = true,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(
    tableName = "routine_steps",
    foreignKeys = [
        ForeignKey(
            entity = RoutineEntity::class,
            parentColumns = ["id"],
            childColumns = ["routineId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("routineId")],
)
data class RoutineStepEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val routineId: Long,
    val position: Int,
    val commandId: String,
    val utterance: String,
    val enabled: Boolean = true,
    /* Interface-automation fields. Defaults keep v1 routines valid. */
    val kind: String = "COMMAND",
    val target: String = "",
    val matchMode: String = "ANY",
    val input: String = "",
    val timeoutMs: Int = 6000,
    val retries: Int = 0,
    val onFailure: String = "STOP",
    val condition: String = "",
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val commandId: String,
    val createdAt: Long = System.currentTimeMillis(),
)

@Entity(tableName = "custom_phrases", indices = [Index(value = ["phrase"], unique = true)])
data class CustomPhraseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val phrase: String,
    val commandId: String,
    val createdAt: Long = System.currentTimeMillis(),
)
