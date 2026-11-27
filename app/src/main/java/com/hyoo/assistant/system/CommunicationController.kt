package com.hyoo.assistant.system

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.SmsManager
import com.hyoo.assistant.domain.model.ActionResult
import com.hyoo.assistant.domain.model.Capability
import com.hyoo.assistant.domain.model.Choice
import com.hyoo.assistant.domain.model.loc
import com.hyoo.assistant.nlp.PersianNormalizer

/** Contacts, calls and messages using only public Android APIs. */
class CommunicationController(
    private val context: Context,
    private val permissions: PermissionManager,
) {

    data class ContactMatch(val name: String, val number: String, val contactId: Long)

    fun findContacts(query: String, limit: Int = 6): List<ContactMatch> {
        if (!permissions.has(Capability.CONTACTS)) return emptyList()
        val normalized = PersianNormalizer.normalize(query)
        if (normalized.isBlank()) return emptyList()
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
        )
        val results = mutableListOf<ContactMatch>()
        try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val idIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                while (cursor.moveToNext() && results.size < limit * 3) {
                    val name = cursor.getString(nameIndex) ?: continue
                    val number = cursor.getString(numberIndex) ?: continue
                    val normalizedName = PersianNormalizer.normalize(name)
                    val matches = normalizedName == normalized ||
                        normalizedName.startsWith(normalized) ||
                        normalizedName.contains(normalized) ||
                        normalized.contains(normalizedName)
                    if (matches) {
                        results += ContactMatch(name, number, cursor.getLong(idIndex))
                    }
                }
            }
        } catch (error: SecurityException) {
            return emptyList()
        }
        return results.distinctBy { it.contactId }.take(limit)
    }

    fun call(number: String, label: String?): ActionResult {
        val uri = Uri.parse("tel:${Uri.encode(number)}")
        val canCall = permissions.has(Capability.CALL)
        val intent = Intent(if (canCall) Intent.ACTION_CALL else Intent.ACTION_DIAL, uri)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            val who = label ?: number
            if (canCall) {
                ActionResult.Success(loc("در حال تماس با $who.", "Calling $who."), autoDismiss = false)
            } else {
                ActionResult.Success(
                    loc(
                        "اجازه تماس مستقیم ندارم؛ شماره $who را در صفحه تماس آماده کردم.",
                        "I can't place calls directly; prepared $who in the dialer.",
                    ),
                )
            }
        } catch (error: Exception) {
            ActionResult.Failure(loc("تماس برقرار نشد.", "Couldn't start the call."))
        }
    }

    fun openContact(contactId: Long): ActionResult {
        val uri = ContentUris.withAppendedId(ContactsContract.Contacts.CONTENT_URI, contactId)
        return launch(Intent(Intent.ACTION_VIEW, uri), loc("مخاطب باز شد.", "Contact opened."))
    }

    fun openContacts(): ActionResult = launch(
        Intent(Intent.ACTION_VIEW, ContactsContract.Contacts.CONTENT_URI),
        loc("مخاطبین باز شد.", "Contacts opened."),
    )

    fun createContact(name: String?): ActionResult {
        val intent = Intent(Intent.ACTION_INSERT, ContactsContract.Contacts.CONTENT_URI)
        if (!name.isNullOrBlank()) {
            intent.putExtra(ContactsContract.Intents.Insert.NAME, name)
        }
        return launch(intent, loc("فرم مخاطب جدید باز شد.", "Opened the new-contact form."))
    }

    fun openDialer(): ActionResult = launch(
        Intent(Intent.ACTION_DIAL),
        loc("صفحه شماره‌گیری باز شد.", "Dialer opened."),
    )

    fun openCallLog(): ActionResult = launch(
        Intent(Intent.ACTION_VIEW, Uri.parse("content://call_log/calls")),
        loc("تاریخچه تماس باز شد.", "Call log opened."),
    )

    fun openInbox(): ActionResult = launch(
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_MESSAGING),
        loc("پیام‌ها باز شد.", "Messages opened."),
    )

    fun openThread(number: String): ActionResult = launch(
        Intent(Intent.ACTION_VIEW, Uri.parse("sms:$number")),
        loc("گفتگوی پیامکی باز شد.", "Conversation opened."),
    )

    fun draftSms(number: String, text: String): ActionResult {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:$number"))
            .putExtra("sms_body", text)
        return launch(intent, loc("پیش‌نویس پیامک آماده شد.", "SMS draft ready."))
    }

    fun sendSms(number: String, text: String): ActionResult {
        if (!permissions.has(Capability.SMS)) {
            return ActionResult.NeedsPermission(
                Capability.SMS,
                loc("برای ارسال پیامک به اجازه پیامک نیاز دارم.", "I need SMS permission to send that message."),
            )
        }
        return try {
            @Suppress("DEPRECATION")
            val manager = SmsManager.getDefault()
            manager.sendTextMessage(number, null, text, null, null)
            ActionResult.Success(loc("پیامک ارسال شد.", "Message sent."))
        } catch (error: Exception) {
            ActionResult.Failure(loc("پیامک ارسال نشد: ${error.message}", "Couldn't send the message: ${error.message}"))
        }
    }

    fun contactChoices(matches: List<ContactMatch>): List<Choice> = matches.map { match ->
        Choice(
            id = "${match.contactId}:${match.number}",
            label = match.name,
            secondary = match.number,
        )
    }

    fun contactFromChoice(choiceId: String): ContactMatch? {
        val parts = choiceId.split(':', limit = 2)
        if (parts.size != 2) return null
        val id = parts[0].toLongOrNull() ?: return null
        return ContactMatch("", parts[1], id)
    }

    private fun launch(intent: Intent, message: com.hyoo.assistant.domain.model.Loc): ActionResult = try {
        context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        ActionResult.Success(message)
    } catch (error: Exception) {
        ActionResult.Failure(loc("برنامه مربوط باز نشد.", "Couldn't open that app."))
    }
}
