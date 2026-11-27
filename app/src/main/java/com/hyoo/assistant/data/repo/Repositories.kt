package com.hyoo.assistant.data.repo

import com.hyoo.assistant.data.db.CustomPhraseDao
import com.hyoo.assistant.data.db.CustomPhraseEntity
import com.hyoo.assistant.data.db.FavoriteDao
import com.hyoo.assistant.data.db.FavoriteEntity
import com.hyoo.assistant.data.db.HistoryDao
import com.hyoo.assistant.data.db.HistoryEntity
import com.hyoo.assistant.data.db.RoutineDao
import com.hyoo.assistant.data.db.RoutineEntity
import com.hyoo.assistant.data.db.RoutineStepEntity
import com.hyoo.assistant.domain.model.HistoryItem
import com.hyoo.assistant.domain.model.IntentSource
import com.hyoo.assistant.domain.model.Lang
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class HistoryRepository(private val dao: HistoryDao) {

    fun observe(limit: Int = 20): Flow<List<HistoryItem>> =
        dao.observe(limit).map { rows -> rows.map { it.toModel() } }

    suspend fun record(
        utterance: String,
        response: String,
        commandId: String?,
        success: Boolean,
        lang: Lang,
        source: IntentSource,
        enabled: Boolean,
    ) {
        if (!enabled) return
        dao.insert(
            HistoryEntity(
                utterance = utterance,
                response = response,
                commandId = commandId,
                success = success,
                timestamp = System.currentTimeMillis(),
                lang = lang.name,
                source = source.name,
            ),
        )
        dao.trim(300)
    }

    suspend fun clear() = dao.clear()

    private fun HistoryEntity.toModel() = HistoryItem(
        id = id,
        utterance = utterance,
        response = response,
        commandId = commandId,
        success = success,
        timestamp = timestamp,
        lang = runCatching { Lang.valueOf(lang) }.getOrDefault(Lang.EN),
        source = runCatching { IntentSource.valueOf(source) }.getOrDefault(IntentSource.LOCAL),
    )
}

data class Routine(
    val id: Long,
    val name: String,
    val phrase: String,
    val enabled: Boolean,
    val steps: List<RoutineStep>,
)

data class RoutineStep(
    val id: Long,
    val position: Int,
    val commandId: String,
    val utterance: String,
    val enabled: Boolean,
)

class RoutineRepository(private val dao: RoutineDao) {

    fun observe(): Flow<List<Routine>> {
        return kotlinx.coroutines.flow.combine(
            dao.observeRoutines(),
            dao.observeAllSteps(),
        ) { routines, steps ->
            routines.map { routine ->
                Routine(
                    id = routine.id,
                    name = routine.name,
                    phrase = routine.phrase,
                    enabled = routine.enabled,
                    steps = steps.filter { it.routineId == routine.id }
                        .sortedBy { it.position }
                        .map { RoutineStep(it.id, it.position, it.commandId, it.utterance, it.enabled) },
                )
            }
        }
    }

    suspend fun all(): List<Routine> {
        val routines = dao.allRoutines()
        val steps = dao.allSteps()
        return routines.map { routine ->
            Routine(
                id = routine.id,
                name = routine.name,
                phrase = routine.phrase,
                enabled = routine.enabled,
                steps = steps.filter { it.routineId == routine.id }
                    .sortedBy { it.position }
                    .map { RoutineStep(it.id, it.position, it.commandId, it.utterance, it.enabled) },
            )
        }
    }

    suspend fun create(name: String, phrase: String): Long =
        dao.insertRoutine(RoutineEntity(name = name, phrase = phrase))

    suspend fun addStep(routineId: Long, commandId: String, utterance: String) {
        val existing = dao.stepsFor(routineId)
        dao.insertStep(
            RoutineStepEntity(
                routineId = routineId,
                position = (existing.maxOfOrNull { it.position } ?: -1) + 1,
                commandId = commandId,
                utterance = utterance,
            ),
        )
    }

    suspend fun removeStep(stepId: Long) {
        val all = dao.allSteps().firstOrNull { it.id == stepId } ?: return
        dao.deleteStep(all)
    }

    suspend fun toggleStep(stepId: Long, enabled: Boolean) {
        val step = dao.allSteps().firstOrNull { it.id == stepId } ?: return
        dao.updateStep(step.copy(enabled = enabled))
    }

    suspend fun moveStep(stepId: Long, up: Boolean) {
        val step = dao.allSteps().firstOrNull { it.id == stepId } ?: return
        val siblings = dao.stepsFor(step.routineId)
        val index = siblings.indexOfFirst { it.id == stepId }
        if (index < 0) return
        val swapWith = if (up) index - 1 else index + 1
        if (swapWith !in siblings.indices) return
        val other = siblings[swapWith]
        dao.updateStep(step.copy(position = other.position))
        dao.updateStep(other.copy(position = step.position))
    }

    suspend fun setEnabled(routineId: Long, enabled: Boolean) {
        val routine = dao.allRoutines().firstOrNull { it.id == routineId } ?: return
        dao.updateRoutine(routine.copy(enabled = enabled))
    }

    suspend fun delete(routineId: Long) = dao.deleteRoutine(routineId)
}

class FavoriteRepository(private val dao: FavoriteDao) {
    val ids: Flow<Set<String>> = dao.observeIds().map { it.toSet() }

    suspend fun toggle(commandId: String) {
        if (dao.ids().contains(commandId)) {
            dao.remove(commandId)
        } else {
            dao.add(FavoriteEntity(commandId))
        }
    }

    suspend fun current(): Set<String> = dao.ids().toSet()

    suspend fun clear() = dao.clear()
}

class CustomPhraseRepository(private val dao: CustomPhraseDao) {
    val phrases: Flow<List<Pair<String, String>>> =
        dao.observeAll().map { rows -> rows.map { it.phrase to it.commandId } }

    suspend fun all(): List<Pair<String, String>> = dao.all().map { it.phrase to it.commandId }

    suspend fun add(phrase: String, commandId: String) {
        dao.upsert(CustomPhraseEntity(phrase = phrase.trim(), commandId = commandId))
    }

    suspend fun remove(phrase: String) {
        dao.all().firstOrNull { it.phrase == phrase }?.let { dao.delete(it) }
    }

    suspend fun clear() = dao.clear()
}
