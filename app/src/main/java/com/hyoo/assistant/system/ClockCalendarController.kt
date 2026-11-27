package com.hyoo.assistant.system

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.provider.CalendarContract
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Lang
import com.hyoo.assistant.domain.model.loc
import java.text.DateFormat
import java.util.Calendar
import java.util.Date
import java.util.TimeZone

/** Alarms, timers and calendar. */
class ClockCalendarController(
    private val context: Context,
    private val permissions: PermissionManager,
) {

    fun setAlarm(hour: Int, minute: Int, label: String?): ActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM)
            .putExtra(AlarmClock.EXTRA_HOUR, hour.coerceIn(0, 23))
            .putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!label.isNullOrBlank()) intent.putExtra(AlarmClock.EXTRA_MESSAGE, label)
        return launch(
            intent,
            loc(
                "آلارم برای ${formatTime(hour, minute)} تنظیم شد.",
                "Alarm set for ${formatTime(hour, minute)}.",
            ),
        )
    }

    fun setTimer(durationMs: Long, label: String? = null): ActionResult {
        val intent = Intent(AlarmClock.ACTION_SET_TIMER)
            .putExtra(AlarmClock.EXTRA_LENGTH, durationMs.toInt().coerceAtLeast(1000))
            .putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!label.isNullOrBlank()) intent.putExtra(AlarmClock.EXTRA_MESSAGE, label)
        val minutes = durationMs / 60_000
        return launch(
            intent,
            loc(
                "تایمر $minutes دقیقه‌ای تنظیم شد.",
                "Timer set for $minutes minutes.",
            ),
        )
    }

    fun showAlarms(): ActionResult = launch(
        Intent(AlarmClock.ACTION_SHOW_ALARMS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        loc("آلارم‌ها باز شد.", "Alarms opened."),
    )

    fun showTimers(): ActionResult = launch(
        Intent("android.intent.action.SHOW_TIMERS").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        loc(
            "ساعت را باز کردم؛ تایمرهای در حال اجرا آنجا هستند.",
            "Opened the clock; running timers are listed there.",
        ),
    )

    fun cancelTimer(): ActionResult {
        // Android has no public API to cancel another app's timer; be explicit.
        val opened = launchQuiet(Intent("android.intent.action.SHOW_TIMERS"))
        return ActionResult.Unsupported(
            loc(
                if (opened) {
                    "اندروید اجازه لغو تایمرهای سیستم را به برنامه‌ها نمی‌دهد؛ صفحه تایمرها را باز کردم."
                } else {
                    "اندروید اجازه لغو تایمرهای سیستم را به برنامه‌ها نمی‌دهد."
                },
                "Android doesn't let apps cancel system timers, so I opened the timer screen instead.",
            ),
        )
    }

    fun agenda(dayOffset: Int, lang: Lang): ActionResult {
        if (!permissions.has(Capability.CALENDAR_READ)) {
            return ActionResult.NeedsPermission(
                Capability.CALENDAR_READ,
                loc("برای خواندن برنامه‌ها به اجازه تقویم نیاز دارم.", "I need calendar access to read your schedule."),
            )
        }
        val now = System.currentTimeMillis()
        val start = Calendar.getInstance().apply {
            timeInMillis = now
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            add(Calendar.DAY_OF_YEAR, dayOffset.coerceAtLeast(0))
        }.timeInMillis
        val days = if (dayOffset >= 7) 7 else 1
        val end = start + days * 24L * 60 * 60 * 1000
        val events = queryInstances(start, end)
        if (events.isEmpty()) {
            return ActionResult.Success(
                loc(
                    if (dayOffset == 0) "امروز رویدادی در تقویم نداری." else "رویدادی پیدا نشد.",
                    if (dayOffset == 0) "Nothing on your calendar today." else "No events found.",
                ),
            )
        }
        val lines = events.take(5).joinToString("\n") { event ->
            "${formatTimestamp(event.start)} ${event.title}"
        }
        return ActionResult.Success(
            loc(
                "${events.size} رویداد: $lines",
                "${events.size} events: $lines",
            ),
            autoDismiss = false,
        )
    }

    fun nextEvent(): ActionResult {
        if (!permissions.has(Capability.CALENDAR_READ)) {
            return ActionResult.NeedsPermission(
                Capability.CALENDAR_READ,
                loc("برای دیدن رویداد بعدی به اجازه تقویم نیاز دارم.", "I need calendar access for that."),
            )
        }
        val now = System.currentTimeMillis()
        val events = queryInstances(now, now + 30L * 24 * 60 * 60 * 1000)
        val next = events.minByOrNull { it.start }
            ?: return ActionResult.Success(loc("رویداد بعدی نداری.", "You have no upcoming events."))
        return ActionResult.Success(
            loc(
                "رویداد بعدی: ${next.title} در ${formatTimestamp(next.start)}.",
                "Next event: ${next.title} at ${formatTimestamp(next.start)}.",
            ),
        )
    }

    fun searchEvents(query: String): ActionResult {
        if (!permissions.has(Capability.CALENDAR_READ)) {
            return ActionResult.NeedsPermission(
                Capability.CALENDAR_READ,
                loc("برای جستجو در تقویم به اجازه نیاز دارم.", "I need calendar access to search."),
            )
        }
        val now = System.currentTimeMillis()
        val events = queryInstances(now - 30L * 24 * 60 * 60 * 1000, now + 90L * 24 * 60 * 60 * 1000)
            .filter { it.title.contains(query, ignoreCase = true) }
        if (events.isEmpty()) {
            return ActionResult.Success(loc("«$query» در تقویم پیدا نشد.", "No calendar events matched \"$query\"."))
        }
        val lines = events.take(4).joinToString("\n") { "${formatTimestamp(it.start)} ${it.title}" }
        return ActionResult.Success(
            loc("${events.size} رویداد پیدا شد:\n$lines", "${events.size} events found:\n$lines"),
            autoDismiss = false,
        )
    }

    fun createEvent(title: String, startMillis: Long): ActionResult {
        if (!permissions.has(Capability.CALENDAR_WRITE)) {
            val editor = Intent(Intent.ACTION_INSERT)
                .setData(CalendarContract.Events.CONTENT_URI)
                .putExtra(CalendarContract.Events.TITLE, title)
                .putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, startMillis)
                .putExtra(CalendarContract.EXTRA_EVENT_END_TIME, startMillis + 30 * 60 * 1000)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            return launch(
                editor,
                loc(
                    "اجازه نوشتن در تقویم را ندارم؛ فرم رویداد را با عنوان «$title» باز کردم.",
                    "I can't write to the calendar; opened the event form with \"$title\".",
                ),
            )
        }
        val calendarId = defaultCalendarId()
            ?: return ActionResult.NeedsPermission(
                Capability.CALENDAR_WRITE,
                loc("تقویم قابل نوشتنی پیدا نشد.", "No writable calendar was found."),
            )
        val values = ContentValues().apply {
            put(CalendarContract.Events.CALENDAR_ID, calendarId)
            put(CalendarContract.Events.TITLE, title)
            put(CalendarContract.Events.DTSTART, startMillis)
            put(CalendarContract.Events.DTEND, startMillis + 30 * 60 * 1000)
            put(CalendarContract.Events.EVENT_TIMEZONE, TimeZone.getDefault().id)
            put(CalendarContract.Events.HAS_ALARM, 1)
        }
        return try {
            val uri = context.contentResolver.insert(CalendarContract.Events.CONTENT_URI, values)
            if (uri == null) {
                ActionResult.Failure(loc("رویداد ذخیره نشد.", "Couldn't save the event."))
            } else {
                val eventId = ContentUris.parseId(uri)
                val reminder = ContentValues().apply {
                    put(CalendarContract.Reminders.EVENT_ID, eventId)
                    put(CalendarContract.Reminders.MINUTES, 10)
                    put(CalendarContract.Reminders.METHOD, CalendarContract.Reminders.METHOD_ALERT)
                }
                context.contentResolver.insert(CalendarContract.Reminders.CONTENT_URI, reminder)
                ActionResult.Success(
                    loc(
                        "«$title» برای ${formatTimestamp(startMillis)} ثبت شد.",
                        "\"$title\" saved for ${formatTimestamp(startMillis)}.",
                    ),
                )
            }
        } catch (error: Exception) {
            ActionResult.Failure(loc("ثبت رویداد انجام نشد: ${error.message}", "Couldn't create the event: ${error.message}"))
        }
    }

    fun deleteEvent(query: String): ActionResult {
        if (!permissions.has(Capability.CALENDAR_WRITE)) {
            return ActionResult.NeedsPermission(
                Capability.CALENDAR_WRITE,
                loc("برای حذف رویداد به اجازه تقویم نیاز دارم.", "I need calendar access to delete an event."),
            )
        }
        val now = System.currentTimeMillis()
        val matches = queryInstances(now - 24L * 60 * 60 * 1000, now + 60L * 24 * 60 * 60 * 1000)
            .filter { it.title.contains(query, ignoreCase = true) }
        if (matches.isEmpty()) {
            return ActionResult.Success(loc("رویدادی با «$query» پیدا نشد.", "No event matched \"$query\"."))
        }
        var deleted = 0
        matches.take(3).forEach { event ->
            val uri = ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, event.id)
            deleted += context.contentResolver.delete(uri, null, null)
        }
        return if (deleted > 0) {
            ActionResult.Success(loc("$deleted رویداد حذف شد.", "$deleted event(s) deleted."))
        } else {
            ActionResult.Failure(loc("حذف انجام نشد.", "Couldn't delete the event."))
        }
    }

    private data class EventInfo(val id: Long, val title: String, val start: Long)

    private fun queryInstances(startMillis: Long, endMillis: Long): List<EventInfo> {
        val builder = CalendarContract.Instances.CONTENT_URI.buildUpon()
        ContentUris.appendId(builder, startMillis)
        ContentUris.appendId(builder, endMillis)
        val projection = arrayOf(
            CalendarContract.Instances.EVENT_ID,
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
        )
        val events = mutableListOf<EventInfo>()
        return try {
            context.contentResolver.query(builder.build(), projection, null, null, CalendarContract.Instances.BEGIN)?.use { cursor ->
                val idIndex = cursor.getColumnIndexOrThrow(CalendarContract.Instances.EVENT_ID)
                val titleIndex = cursor.getColumnIndexOrThrow(CalendarContract.Instances.TITLE)
                val beginIndex = cursor.getColumnIndexOrThrow(CalendarContract.Instances.BEGIN)
                while (cursor.moveToNext()) {
                    events += EventInfo(
                        id = cursor.getLong(idIndex),
                        title = cursor.getString(titleIndex) ?: "رویداد",
                        start = cursor.getLong(beginIndex),
                    )
                }
            }
            events.sortedBy { it.start }
        } catch (error: Exception) {
            emptyList()
        }
    }

    private fun defaultCalendarId(): Long? {
        val projection = arrayOf(CalendarContract.Calendars._ID, CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL)
        return try {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                projection,
                "${CalendarContract.Calendars.CALENDAR_ACCESS_LEVEL} >= ?",
                arrayOf(CalendarContract.Calendars.CAL_ACCESS_CONTRIBUTOR.toString()),
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getLong(0) else null
            }
        } catch (error: Exception) {
            null
        }
    }

    private fun launch(intent: Intent, message: com.hyoo.assistant.domain.model.Loc): ActionResult {
        return if (launchQuiet(intent)) {
            ActionResult.Success(message)
        } else {
            ActionResult.Unsupported(loc("برنامه ساعت/تقویم در دسترس نیست.", "The clock or calendar app isn't available."))
        }
    }

    private fun launchQuiet(intent: Intent): Boolean = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (error: Exception) {
        false
    }

    private fun formatTime(hour: Int, minute: Int): String =
        String.format(java.util.Locale.US, "%02d:%02d", hour, minute)

    private fun formatTimestamp(millis: Long): String =
        DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(millis))
}
