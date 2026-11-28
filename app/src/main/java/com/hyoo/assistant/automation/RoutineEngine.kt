package com.hyoo.assistant.automation

import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.Loc
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.system.AppController
import kotlinx.coroutines.delay

/**
 * Executes a routine step by step against the live screen.
 *
 * Every step is semantic: it finds elements by text/description/resource id,
 * waits for real UI state and reports exactly which step failed and why. A
 * coordinate is never used to identify a target.
 */
class RoutineEngine(
    private val apps: AppController,
    private val bridgeProvider: () -> AutomationBridge,
    private val factsProvider: () -> DeviceFacts,
    private val runCommand: suspend (AutomationStep, Lang) -> ActionResult,
) {

    suspend fun run(name: String, steps: List<AutomationStep>, lang: Lang): RoutineReport {
        val outcomes = mutableListOf<StepOutcome>()
        val bridge = bridgeProvider()
        var index = 0
        while (index < steps.size) {
            val step = steps[index]
            val position = index + 1
            index++
            if (!step.enabled) {
                outcomes += StepOutcome(position, title(step, lang), StepStatus.SKIPPED, reason(lang, "غیرفعال", "disabled"))
                continue
            }
            when (step.kind) {
                StepKind.ELSE -> {
                    // Reached after a true branch finished: jump past its else block.
                    index = findEndIf(steps, index)
                    outcomes += StepOutcome(position, title(step, lang), StepStatus.SKIPPED, reason(lang, "شاخه دیگر", "other branch"))
                    continue
                }
                StepKind.END_IF -> {
                    outcomes += StepOutcome(position, title(step, lang), StepStatus.SKIPPED, null)
                    continue
                }
                StepKind.IF -> {
                    val conditionMet = evaluate(step.condition, bridge)
                    if (conditionMet == null) {
                        outcomes += StepOutcome(
                            position,
                            title(step, lang),
                            StepStatus.FAIL,
                            reason(lang, "شرط «${step.condition}» خوانده نشد", "condition \"${step.condition}\" could not be read"),
                        )
                        if (step.onFailure == StepFailurePolicy.STOP) break
                        continue
                    }
                    outcomes += StepOutcome(
                        position,
                        title(step, lang),
                        if (conditionMet) StepStatus.PASS else StepStatus.SKIPPED,
                        step.condition.ifBlank { null },
                    )
                    if (!conditionMet) index = findElseOrEndIf(steps, index)
                    continue
                }
                else -> Unit
            }

            if (step.condition.isNotBlank()) {
                val met = evaluate(step.condition, bridge)
                if (met != true) {
                    outcomes += StepOutcome(
                        position,
                        title(step, lang),
                        StepStatus.SKIPPED,
                        reason(lang, "شرط برقرار نبود: ${step.condition}", "condition not met: ${step.condition}"),
                    )
                    continue
                }
            }

            var attempts = 0
            var result: StepAttempt
            do {
                attempts++
                result = executeStep(step, bridge, lang)
                if (!result.ok && attempts <= step.retries) delay(700)
            } while (!result.ok && attempts <= step.retries)

            outcomes += StepOutcome(
                position,
                title(step, lang),
                if (result.ok) StepStatus.PASS else StepStatus.FAIL,
                result.detail?.get(lang),
            )
            lastSuccess = result.ok
            if (!result.ok && step.onFailure == StepFailurePolicy.STOP) {
                break
            }
        }
        return RoutineReport(name, outcomes)
    }

    private suspend fun executeStep(
        step: AutomationStep,
        bridge: AutomationBridge,
        lang: Lang,
    ): StepAttempt {
        // Opening an app and waiting are not screen automation, so they work
        // without accessibility; everything else needs the live UI.
        if (step.kind !in setOf(StepKind.COMMAND, StepKind.WAIT, StepKind.OPEN_APP) && !bridge.isReady()) {
            return StepAttempt(
                false,
                loc(
                    "سرویس دسترس‌پذیری روشن نیست؛ برای کنترل رابط برنامه‌ها لازم است.",
                    "Accessibility is off; it is required to control app interfaces.",
                ),
            )
        }
        return when (step.kind) {
            StepKind.COMMAND -> {
                val result = runCommand(step, lang)
                when (result) {
                    is ActionResult.Success -> StepAttempt(true, result.message)
                    is ActionResult.Failure -> StepAttempt(false, result.message)
                    is ActionResult.Unsupported -> StepAttempt(false, result.message)
                    is ActionResult.NeedsPermission -> StepAttempt(false, result.message)
                    is ActionResult.NeedsChoice -> StepAttempt(
                        false,
                        loc(
                            "این مرحله به انتخاب بین چند گزینه نیاز دارد و در روتین قابل اجرا نیست.",
                            "This step needs a choice between several results, which a routine cannot make.",
                        ),
                    )
                    is ActionResult.PendingSystemConfirm -> StepAttempt(false, result.message)
                }
            }
            StepKind.OPEN_APP -> {
                val query = step.target.ifBlank { step.utterance }
                if (query.isBlank()) return StepAttempt(false, loc("نام برنامه خالی است.", "The app name is empty."))
                val candidates = apps.search(query, 3)
                val app = candidates.firstOrNull()
                    ?: return StepAttempt(false, loc("برنامه «$query» پیدا نشد.", "No app matched \"$query\"."))
                val result = apps.openApp(app)
                if (result is ActionResult.Success) {
                    if (bridge.isReady()) bridge.waitForPackage(app.packageName, 6_000)
                    StepAttempt(true, loc("${app.label} باز شد.", "${app.label} opened."))
                } else {
                    StepAttempt(false, loc("${app.label} باز نشد.", "${app.label} did not open."))
                }
            }
            StepKind.WAIT -> {
                val millis = if (step.timeoutMs > 0) step.timeoutMs.toLong() else 2_000L
                delay(millis.coerceIn(100L, 120_000L))
                StepAttempt(true, loc("${millis} میلی‌ثانیه صبر شد.", "Waited ${millis} ms."))
            }
            StepKind.CLICK -> {
                if (step.target.isBlank()) return StepAttempt(false, loc("عنصر هدف مشخص نیست.", "No target element is set."))
                val query = ElementQuery(step.target, step.matchMode, requireClickable = step.matchMode != MatchMode.ROLE)
                val element = bridge.waitForElement(query, step.timeoutMs.toLong())
                    ?: return StepAttempt(
                        false,
                        loc("عنصری با «${step.target}» در صفحه پیدا نشد.", "No element matching \"${step.target}\" appeared."),
                    )
                val clicked = bridge.click(element.key)
                StepAttempt(
                    clicked,
                    if (clicked) {
                        loc("«${element.label.ifBlank { step.target }}» لمس شد.", "Tapped \"${element.label.ifBlank { step.target }}\".")
                    } else {
                        loc(
                            "«${element.label.ifBlank { step.target }}» پیدا شد اما قابل لمس نبود.",
                            "\"${element.label.ifBlank { step.target }}\" was found but could not be tapped.",
                        )
                    },
                )
            }
            StepKind.TYPE -> {
                val text = step.input.ifBlank { step.target }
                if (text.isBlank()) return StepAttempt(false, loc("متنی برای نوشتن مشخص نیست.", "No text to type."))
                val field = if (step.target.isBlank()) {
                    UiMatcher.findTextInput(bridge.snapshot().elements)
                } else {
                    bridge.waitForElement(
                        ElementQuery(step.target, step.matchMode, requireEditable = true),
                        step.timeoutMs.toLong(),
                    )
                } ?: return StepAttempt(
                    false,
                    loc("کادر متنی مناسب پیدا نشد.", "No suitable text field was found."),
                )
                if (field.password) {
                    return StepAttempt(false, loc("آن کادر فیلد رمز است و پر نمی‌شود.", "That field is a password field and will not be filled."))
                }
                val ok = bridge.setText(field.key, text)
                StepAttempt(
                    ok,
                    if (ok) loc("متن در کادر نوشته شد.", "Typed into the field.") else loc("نوشتن متن در کادر انجام نشد.", "Could not type into the field."),
                )
            }
            StepKind.BACK -> StepAttempt(bridge.back(), loc("بازگشت انجام شد.", "Went back."))
            StepKind.HOME -> StepAttempt(bridge.home(), loc("به صفحه خانه رفت.", "Went home."))
            StepKind.SCROLL_FORWARD, StepKind.SCROLL_BACKWARD -> {
                val forward = step.kind == StepKind.SCROLL_FORWARD
                StepAttempt(bridge.scroll(forward), loc("اسکرول انجام شد.", "Scrolled."))
            }
            StepKind.WAIT_FOR -> {
                val target = step.target.ifBlank { step.input }
                if (target.isBlank()) return StepAttempt(false, loc("عنصر هدف مشخص نیست.", "No target element is set."))
                val element = bridge.waitForElement(ElementQuery(target, step.matchMode), step.timeoutMs.toLong())
                if (element != null) {
                    StepAttempt(true, loc("«${element.label.ifBlank { target }}» پیدا شد.", "Found \"${element.label.ifBlank { target }}\"."))
                } else {
                    StepAttempt(false, loc("«$target» در مهلت تعیین‌شده پیدا نشد.", "\"$target\" did not appear in time."))
                }
            }
            StepKind.CONDITION -> {
                val deadline = System.currentTimeMillis() + step.timeoutMs.coerceIn(500, 120_000)
                var met: Boolean? = evaluate(step.condition, bridge)
                while (met != true && System.currentTimeMillis() < deadline) {
                    delay(400)
                    met = evaluate(step.condition, bridge)
                }
                when (met) {
                    true -> StepAttempt(true, loc("شرط برقرار شد.", "Condition met."))
                    false -> StepAttempt(false, loc("شرط «${step.condition}» برقرار نشد.", "Condition \"${step.condition}\" was not met."))
                    null -> StepAttempt(false, loc("شرط «${step.condition}» خوانده نشد.", "Condition \"${step.condition}\" could not be read."))
                }
            }
            StepKind.IF, StepKind.ELSE, StepKind.END_IF -> StepAttempt(true, null)
        }
    }

    private suspend fun evaluate(expression: String, bridge: AutomationBridge): Boolean? {
        if (expression.isBlank()) return true
        val facts = factsProvider().copy(lastStepSucceeded = lastSuccess)
        val snapshot = latestSnapshot(bridge)
        return ConditionEvaluator.evaluate(expression, facts) { snapshot }
    }

    private var lastSuccess: Boolean? = null

    private suspend fun latestSnapshot(bridge: AutomationBridge): ScreenSnapshot =
        if (bridge.isReady()) bridge.snapshot() else ScreenSnapshot()

    private fun title(step: AutomationStep, lang: Lang): String = when (step.kind) {
        StepKind.COMMAND -> step.utterance.ifBlank { step.commandId }
        StepKind.OPEN_APP -> "${step.kind.title(lang)}: ${step.target}"
        StepKind.CLICK -> "${step.kind.title(lang)}: ${step.target}"
        StepKind.TYPE -> "${step.kind.title(lang)}: ${step.input.ifBlank { step.target }}"
        StepKind.WAIT -> "${step.kind.title(lang)}: ${step.timeoutMs} ms"
        StepKind.WAIT_FOR -> "${step.kind.title(lang)}: ${step.target}"
        StepKind.IF -> "${step.kind.title(lang)} ${step.condition}"
        else -> step.kind.title(lang)
    }

    private fun reason(lang: Lang, fa: String, en: String): String = if (lang == Lang.FA) fa else en

    private fun findElseOrEndIf(steps: List<AutomationStep>, from: Int): Int {
        var depth = 0
        for (i in from until steps.size) {
            when (steps[i].kind) {
                StepKind.IF -> depth++
                StepKind.END_IF -> if (depth == 0) return i else depth--
                StepKind.ELSE -> if (depth == 0) return i
                else -> Unit
            }
        }
        return steps.size
    }

    private fun findEndIf(steps: List<AutomationStep>, from: Int): Int {
        var depth = 0
        for (i in from until steps.size) {
            when (steps[i].kind) {
                StepKind.IF -> depth++
                StepKind.END_IF -> if (depth == 0) return i else depth--
                else -> Unit
            }
        }
        return steps.size
    }

    private data class StepAttempt(val ok: Boolean, val detail: Loc?)
}
