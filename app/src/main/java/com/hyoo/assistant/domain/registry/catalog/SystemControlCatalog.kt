package com.hyoo.assistant.domain.registry.catalog

import com.hyoo.assistant.domain.model.ActionKind
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.CommandCategory
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.GlobalAction
import com.hyoo.assistant.domain.model.ParamType
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.domain.registry.spec

/** Navigation actions that need the optional accessibility service, plus help and routines. */
object SystemControlCatalog {

    fun commands(): List<CommandSpec> = buildList {
        add(
            spec("system.back", CommandCategory.ACCESSIBILITY, ActionKind.GLOBAL_ACTION, "بازگشت", "Go back") {
                fa("برگرد|بازگشت|بک|back")
                en("go back|back|previous screen")
                example(loc("برگرد", "Go back"))
                globalAction = GlobalAction.BACK
                needs(Capability.ACCESSIBILITY)
            },
        )
        add(
            spec("system.home", CommandCategory.ACCESSIBILITY, ActionKind.GLOBAL_ACTION, "صفحه خانه", "Go home") {
                fa("برو خانه|صفحه خانه|هوم|home")
                en("go home|home screen|home")
                example(loc("برو صفحه خانه", "Go home"))
                globalAction = GlobalAction.HOME
                needs(Capability.ACCESSIBILITY)
            },
        )
        add(
            spec("system.recents", CommandCategory.ACCESSIBILITY, ActionKind.GLOBAL_ACTION, "برنامه‌های اخیر", "Recent apps") {
                fa("برنامه‌های اخیر|تسک‌ها|اخیر|recents|recent apps")
                en("recent apps|recents|task switcher|open recent apps")
                example(loc("برنامه‌های اخیر رو باز کن", "Open recent apps"))
                globalAction = GlobalAction.RECENTS
                needs(Capability.ACCESSIBILITY)
            },
        )
        add(
            spec("system.shade", CommandCategory.ACCESSIBILITY, ActionKind.GLOBAL_ACTION, "پنل اعلان‌ها", "Notification shade") {
                fa("پنل اعلان|اعلان‌ها رو بکش|notification shade|نوار اعلان ; باز کن|بکش")
                en("notification shade|pull down notifications|open notifications")
                example(loc("پنل اعلان‌ها رو باز کن", "Open the notification shade"))
                globalAction = GlobalAction.NOTIFICATIONS
                needs(Capability.ACCESSIBILITY)
            },
        )
        add(
            spec("system.quicksettings", CommandCategory.ACCESSIBILITY, ActionKind.GLOBAL_ACTION, "تنظیمات سریع", "Quick settings") {
                fa("تنظیمات سریع|quick settings|پنل تنظیمات ; باز کن|بکش")
                en("quick settings|control center|tiles")
                example(loc("تنظیمات سریع رو باز کن", "Open quick settings"))
                globalAction = GlobalAction.QUICK_SETTINGS
                needs(Capability.ACCESSIBILITY)
            },
        )
        add(
            spec("system.lock", CommandCategory.ACCESSIBILITY, ActionKind.LOCK_SCREEN, "قفل صفحه", "Lock the screen") {
                fa("قفل کن|صفحه رو قفل|قفل صفحه|lock screen|lock phone")
                en("lock|lock screen|lock the phone|screen off")
                example(loc("گوشی رو قفل کن", "Lock the phone"))
                needs(Capability.ACCESSIBILITY)
            },
        )
        add(
            spec("system.powermenu", CommandCategory.ACCESSIBILITY, ActionKind.GLOBAL_ACTION, "منوی پاور", "Power menu") {
                fa("منوی پاور|دکمه پاور|power menu|خاموش کردن گوشی|restart")
                en("power menu|power button|restart menu|shutdown menu")
                example(loc("منوی پاور رو باز کن", "Open the power menu"))
                globalAction = GlobalAction.POWER_DIALOG
                needs(Capability.ACCESSIBILITY)
            },
        )
        add(
            spec("system.closeapp", CommandCategory.ACCESSIBILITY, ActionKind.GLOBAL_ACTION, "بستن برنامه فعلی", "Close the current app") {
                fa("این برنامه رو ببند|برنامه فعلی رو ببند|بستن برنامه|close app|به خانه برگرد")
                en("close this app|close the app|exit app|go home")
                example(loc("این برنامه رو ببند", "Close this app"))
                globalAction = GlobalAction.HOME
                needs(Capability.ACCESSIBILITY)
            },
        )
        add(
            spec("assistant.help", CommandCategory.ROUTINES, ActionKind.HELP, "راهنما", "Help") {
                fa("چیکار میتونی بکنی|چه کارهایی میتونی|کمک|help|راهنما|what can you do")
                en("help|what can you do|what can i say|capabilities")
                example(loc("چیکار میتونی بکنی؟", "What can you do?"))
            },
        )
        add(
            spec("assistant.repeat", CommandCategory.ROUTINES, ActionKind.REPEAT_LAST, "تکرار دستور قبلی", "Repeat the last command") {
                fa("دوباره|همونو انجام بده|تکرار کن|repeat|again")
                en("repeat|do that again|again|same again")
                example(loc("همون رو دوباره انجام بده", "Do that again"))
            },
        )
        add(
            spec("assistant.cancel", CommandCategory.ROUTINES, ActionKind.CANCEL_ACTION, "لغو", "Cancel") {
                fa("بیخیال|لغو|کنسل|cancel|never mind|ولش کن")
                en("never mind|cancel|forget it|stop that")
                example(loc("بیخیال", "Never mind"))
            },
        )
        add(
            spec("assistant.routine.run", CommandCategory.ROUTINES, ActionKind.RUN_ROUTINE, "اجرای روتین", "Run a routine") {
                fa("روتین|routine ; اجرا|اجرا کن|run|شروع")
                en("routine ; run|start|execute")
                example(loc("روتین خروج از خانه رو اجرا کن", "Run my leaving-home routine"))
                requireParam(ParamType.ROUTINE_NAME)
            },
        )
        listOf(
            RoutineDef("sleep", "حالت خواب", "Sleep mode", "میخوام بخوابم|حالت خواب|خواب|شب بخیر|going to sleep|good night|bedtime|time to sleep"),
            RoutineDef("morning", "حالت صبح", "Morning mode", "صبح بخیر|حالت صبح|بیدار شدم|good morning|morning routine"),
            RoutineDef("leaving", "خروج از خانه", "Leaving home", "دارم میرم|میخوام برم بیرون|از خونه میزنم بیرون|خونه رو ترک میکنم|i'm leaving|leaving home|going out"),
            RoutineDef("movie", "حالت فیلم", "Movie mode", "حالت فیلم|میخوام فیلم ببینم|فیلم ببینیم|movie mode|movie time"),
            RoutineDef("focus", "حالت تمرکز", "Focus mode", "حالت تمرکز|میخوام تمرکز کنم|تمرکز|focus mode|deep work"),
            RoutineDef("night", "حالت شب", "Night mode", "حالت شب|night mode|شب رو روشن کن"),
        ).forEach { r ->
            add(
                spec("routine.builtin.${r.id}", CommandCategory.ROUTINES, ActionKind.RUN_ROUTINE, r.faTitle, r.enTitle) {
                    fa(r.faTriggers)
                    en(r.enTriggers)
                    example(loc(r.faTitle, r.enTitle))
                    routineKey = r.id
                },
            )
        }
    }

    private data class RoutineDef(val id: String, val faTitle: String, val enTitle: String, val triggers: String) {
        // The title is a trigger too, so the example the UI shows always works.
        val faTriggers: String get() = "$triggers|$faTitle"
        val enTriggers: String get() = "$triggers|$enTitle"
    }
}
