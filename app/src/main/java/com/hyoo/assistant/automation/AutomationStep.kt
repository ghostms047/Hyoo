package com.hyoo.assistant.automation

import com.hyoo.assistant.domain.model.Loc
import com.hyoo.assistant.domain.model.loc

/** One executable step of a routine. Kept free of Android types. */
data class AutomationStep(
    val id: Long = 0,
    val kind: StepKind = StepKind.COMMAND,
    val commandId: String = "",
    val utterance: String = "",
    val target: String = "",
    val matchMode: MatchMode = MatchMode.ANY,
    val input: String = "",
    val timeoutMs: Int = 6000,
    val retries: Int = 0,
    val onFailure: StepFailurePolicy = StepFailurePolicy.STOP,
    val condition: String = "",
    val enabled: Boolean = true,
)

enum class StepKind {
    COMMAND,
    OPEN_APP,
    WAIT,
    CLICK,
    TYPE,
    BACK,
    HOME,
    SCROLL_FORWARD,
    SCROLL_BACKWARD,
    WAIT_FOR,
    CONDITION,
    IF,
    ELSE,
    END_IF;

    val isBlockMarker: Boolean get() = this == IF || this == ELSE || this == END_IF

    fun title(lang: com.hyoo.assistant.domain.model.Lang): String = when (this) {
        COMMAND -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "دستور" else "Command"
        OPEN_APP -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "باز کردن برنامه" else "Open app"
        WAIT -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "انتظار" else "Wait"
        CLICK -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "لمس عنصر" else "Tap element"
        TYPE -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "نوشتن متن" else "Type text"
        BACK -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "بازگشت" else "Back"
        HOME -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "صفحه خانه" else "Home"
        SCROLL_FORWARD -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "اسکرول به پایین" else "Scroll down"
        SCROLL_BACKWARD -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "اسکرول به بالا" else "Scroll up"
        WAIT_FOR -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "انتظار برای عنصر" else "Wait for element"
        CONDITION -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "انتظار برای شرط" else "Wait for condition"
        IF -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "اگر" else "If"
        ELSE -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "وگرنه" else "Else"
        END_IF -> if (lang == com.hyoo.assistant.domain.model.Lang.FA) "پایان شرط" else "End if"
    }
}

enum class StepFailurePolicy { STOP, CONTINUE }

enum class StepStatus { PASS, FAIL, SKIPPED }

data class StepOutcome(
    val position: Int,
    val title: String,
    val status: StepStatus,
    val detail: String? = null,
)

data class RoutineReport(
    val routineName: String,
    val outcomes: List<StepOutcome>,
    val cancelled: Boolean = false,
) {
    val success: Boolean get() = outcomes.none { it.status == StepStatus.FAIL }
    val failedStep: StepOutcome? get() = outcomes.firstOrNull { it.status == StepStatus.FAIL }
    val passed: Int get() = outcomes.count { it.status == StepStatus.PASS }
    val skipped: Int get() = outcomes.count { it.status == StepStatus.SKIPPED }

    fun message(lang: com.hyoo.assistant.domain.model.Lang): Loc {
        val failed = failedStep
        return if (failed == null) {
            loc(
                "روتین «$routineName» اجرا شد؛ $passed مرحله انجام شد.",
                "Ran \"$routineName\"; $passed steps completed.",
            )
        } else {
            val reason = failed.detail ?: if (lang == com.hyoo.assistant.domain.model.Lang.FA) {
                "انجام نشد"
            } else {
                "could not be completed"
            }
            loc(
                "مرحله ${failed.position} («${failed.title}») انجام نشد: $reason",
                "Step ${failed.position} (\"${failed.title}\") failed: $reason",
            )
        }
    }

    fun detailLines(): List<String> = outcomes.map { outcome ->
        val marker = when (outcome.status) {
            StepStatus.PASS -> "✓"
            StepStatus.FAIL -> "✕"
            StepStatus.SKIPPED -> "–"
        }
        val detail = outcome.detail?.let { " — $it" }.orEmpty()
        "$marker ${outcome.position}. ${outcome.title}$detail"
    }
}
