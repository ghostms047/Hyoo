package com.hyoo.assistant.automation

import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.system.AppController
import kotlinx.coroutines.delay

/**
 * Generic messaging through any installed app whose interface is accessible.
 *
 * Nothing here is specific to one messenger: the app is found with Hyoo's fuzzy
 * app search, the conversation is found by text, the editable field is chosen
 * from accessibility metadata and the send control is looked up by its
 * accessible name. Every failure says exactly which of those steps failed and
 * the success message never claims more than the tap that actually happened.
 */
class MessagingAutomator(
    private val apps: AppController,
    private val bridgeProvider: () -> AutomationBridge,
) {

    suspend fun send(appName: String, contact: String?, message: String, lang: Lang): ActionResult {
        if (message.isBlank()) {
            return ActionResult.Failure(loc("متن پیام خالی است.", "The message is empty."))
        }
        val candidates = apps.search(appName, 3)
        val app = candidates.firstOrNull()
            ?: return ActionResult.Failure(
                loc("برنامه‌ای با نام «$appName» پیدا نکردم.", "I couldn't find an app named \"$appName\"."),
            )
        val bridge = bridgeProvider()
        if (!bridge.isReady()) {
            return ActionResult.NeedsPermission(
                com.hyoo.assistant.domain.model.Capability.ACCESSIBILITY,
                loc(
                    "برای پیدا کردن گفتگو و کادر پیام در ${app.label} به سرویس دسترس‌پذیری نیاز دارم.",
                    "I need the accessibility service to find the conversation and message box in ${app.label}.",
                ),
            )
        }

        val open = apps.openApp(app)
        if (open is ActionResult.Failure) {
            return ActionResult.Failure(
                loc("${app.label} باز نشد.", "${app.label} did not open."),
            )
        }
        if (!bridge.waitForPackage(app.packageName, 8_000)) {
            return ActionResult.Failure(
                loc(
                    "${app.label} باز شد اما صفحه‌اش آماده نشد؛ دوباره تلاش کن.",
                    "${app.label} opened but its screen never became ready; try again.",
                ),
            )
        }
        delay(900)

        if (!contact.isNullOrBlank()) {
            val opened = openConversation(bridge, contact.trim())
            if (!opened) {
                return ActionResult.Failure(
                    loc(
                        "گفتگوی «$contact» در ${app.label} پیدا نشد.",
                        "I couldn't find the conversation with \"$contact\" in ${app.label}.",
                    ),
                )
            }
            delay(700)
        }

        val field = findMessageField(bridge)
            ?: return ActionResult.Failure(
                loc(
                    "کادر پیام در ${app.label} پیدا نشد. مطمئن شو گفتگو باز است.",
                    "I couldn't find the message box in ${app.label}. Make sure the conversation is open.",
                ),
            )
        if (!bridge.setText(field.key, message)) {
            return ActionResult.Failure(
                loc("کادر پیام پیدا شد اما نوشتن متن در آن انجام نشد.", "The message box was found but the text could not be entered."),
            )
        }
        delay(400)

        val afterTyping = bridge.snapshot()
        val send = UiMatcher.findSendAction(afterTyping.elements)
            ?: return ActionResult.Failure(
                loc(
                    "کادر پیام پیدا شد و متن نوشته شد، اما دکمه ارسال قابل شناسایی نبود. پیام را دستی بفرست.",
                    "The message box was found and the text entered, but the send button could not be identified. Please send it yourself.",
                ),
            )
        if (!bridge.click(send.key)) {
            return ActionResult.Failure(
                loc("دکمه ارسال پیدا شد اما لمس نشد.", "The send button was found but could not be tapped."),
            )
        }
        delay(500)
        return ActionResult.Success(
            loc(
                "متن در ${app.label} نوشته و دکمه ارسال زده شد.",
                "The text was entered in ${app.label} and the send button was tapped.",
            ),
            detail = loc(
                "اندروید راهی برای تأیید تحویل پیام در اختیار برنامه‌ها نمی‌گذارد.",
                "Android does not give apps a way to confirm delivery.",
            ),
            autoDismiss = false,
        )
    }

    private suspend fun openConversation(bridge: AutomationBridge, contact: String): Boolean {
        // 1. Use the app's own search box when one is visible.
        val snapshot = bridge.snapshot()
        val search = UiMatcher.findSearchInput(snapshot.elements)
        if (search != null) {
            bridge.click(search.key)
            delay(500)
            val refreshed = bridge.snapshot()
            val field = refreshed.elements.firstOrNull { it.key == search.key }
                ?: UiMatcher.findTextInput(refreshed.elements)
            if (field != null && bridge.setText(field.key, contact)) {
                delay(1_400)
                val results = bridge.snapshot().elements
                val target = UiMatcher.best(results, ElementQuery(contact, MatchMode.ANY, requireClickable = true))
                if (target != null) {
                    bridge.click(target.key)
                    return true
                }
            }
        }
        // 2. Fall back to scanning the conversation list, scrolling a little.
        repeat(3) { attempt ->
            val elements = bridge.snapshot().elements
            val target = UiMatcher.best(elements, ElementQuery(contact, MatchMode.ANY, requireClickable = true))
            if (target != null) {
                bridge.click(target.key)
                return true
            }
            if (attempt < 2) {
                bridge.scroll(true)
                delay(600)
            }
        }
        return false
    }

    private suspend fun findMessageField(bridge: AutomationBridge): UiElement? {
        repeat(3) { attempt ->
            val elements = bridge.snapshot().elements
            UiMatcher.findTextInput(elements)?.let { return it }
            if (attempt < 2) {
                delay(500)
                bridge.scroll(true)
            }
        }
        return null
    }
}
