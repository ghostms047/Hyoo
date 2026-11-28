package com.hyoo.assistant.automation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Records what the user actually taps so a routine can be built from a real
 * interaction. Only accessible labels and resource ids are stored: password
 * fields are skipped, editable text is never recorded, and recording stops
 * itself after a bounded number of steps.
 */
object RoutineRecorder {

    data class RecordedStep(
        val kind: StepKind,
        val target: String,
        val matchedBy: MatchMode,
        val packageName: String,
    )

    private const val MAX_STEPS = 40
    private const val MAX_DURATION_MS = 5 * 60 * 1000L

    private val _active = MutableStateFlow(false)
    val active: StateFlow<Boolean> = _active.asStateFlow()

    private val _steps = MutableStateFlow<List<RecordedStep>>(emptyList())
    val steps: StateFlow<List<RecordedStep>> = _steps.asStateFlow()

    private var startedAt = 0L
    private var lastPackage: String? = null

    fun start() {
        _steps.value = emptyList()
        lastPackage = null
        startedAt = System.currentTimeMillis()
        _active.value = true
    }

    fun stop(): List<RecordedStep> {
        _active.value = false
        return _steps.value
    }

    fun cancel() {
        _active.value = false
        _steps.value = emptyList()
    }

    fun isRecording(): Boolean = _active.value

    fun recordWindow(packageName: String, label: String?) {
        if (!isActive()) return
        if (packageName == lastPackage) return
        if (packageName == "com.hyoo.assistant") {
            lastPackage = packageName
            return
        }
        lastPackage = packageName
        val name = label?.takeIf { it.isNotBlank() } ?: packageName
        append(RecordedStep(StepKind.OPEN_APP, name, MatchMode.ANY, packageName))
    }

    fun recordClick(
        packageName: String,
        text: String?,
        description: String?,
        resourceId: String?,
        isPassword: Boolean,
        editable: Boolean,
    ) {
        if (!isActive()) return
        if (packageName == "com.hyoo.assistant") return
        // Never record private text or password fields.
        if (isPassword || editable) return
        val label = text?.takeIf { it.isNotBlank() }
            ?: description?.takeIf { it.isNotBlank() }
            ?: if (!resourceId.isNullOrBlank()) resourceId.substringAfterLast('/') else null
            ?: return
        if (label.length > 80) return
        val mode = if (!text.isNullOrBlank()) {
            MatchMode.TEXT
        } else if (!description.isNullOrBlank()) {
            MatchMode.DESCRIPTION
        } else {
            MatchMode.RESOURCE_ID
        }
        append(RecordedStep(StepKind.CLICK, label, mode, packageName))
    }

    private fun append(step: RecordedStep) {
        if (!isActive()) return
        if (System.currentTimeMillis() - startedAt > MAX_DURATION_MS) {
            _active.value = false
            return
        }
        val current = _steps.value
        if (current.size >= MAX_STEPS) return
        if (current.lastOrNull() == step) return
        _steps.value = current + step
    }

    private fun isActive(): Boolean = _active.value
}
