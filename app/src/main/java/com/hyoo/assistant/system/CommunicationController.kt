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

    /** All contacts with a score, computed once per query. */
    private data class ScoredContact(val match: ContactMatch, val score: Int)

    fun findContacts(query: String, limit: Int = 6): List<ContactMatch> =
        ranked(query).map { it.match }.distinctBy { it.contactId }.take(limit)

    /**
     * Close matches even when nothing is exact. Used to answer
     * "علی احمدی پیدا نشد. منظورت علی رضایی بود؟" instead of a bare failure.
     */
    fun suggestContacts(query: String, limit: Int = 3): List<ContactMatch> =
        ranked(query, minimum = 2).map { it.match }.distinctBy { it.contactId }.take(limit)

    private fun ranked(query: String, minimum: Int = 3): List<ScoredContact> {
        if (!permissions.has(Capability.CONTACTS)) return emptyList()
        val normalized = PersianNormalizer.normalize(query)
        if (normalized.isBlank()) return emptyList()
        val digits = query.filter { it.isDigit() }
        val uri = ContactsContract.CommonDataKinds.Phone.CONTENT_URI
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
        )
        val results = mutableListOf<ScoredContact>()
        try {
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numberIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val idIndex = cursor.getColumnIndexOrThrow(ContactsContract.CommonDataKinds.Phone.CONTACT_ID)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIndex) ?: continue
                    val number = cursor.getString(numberIndex) ?: continue
                    val score = scoreContact(name, number, normalized, digits)
                    if (score >= minimum) {
                        results += ScoredContact(ContactMatch(name, number, cursor.getLong(idIndex)), score)
                    }
                }
            }
        } catch (error: SecurityException) {
            return emptyList()
        }
        return results.sortedWith(
            compareByDescending<ScoredContact> { it.score }.thenBy { it.match.name.lowercase() },
        )
    }

    private fun scoreContact(name: String, number: String, query: String, digits: String): Int {
        val normalizedName = PersianNormalizer.normalize(name)
        val firstName = normalizedName.substringBefore(' ')
        val lastName = normalizedName.substringAfter(' ', "")
        var score = when {
            normalizedName == query -> 100
            firstName == query -> 96
            normalizedName.startsWith(query) -> 92
            lastName == query -> 90
            normalizedName.contains(query) -> 82
            query.contains(firstName) && firstName.length >= 3 -> 78
            else -> 0
        }
        if (score == 0 && query.length >= 3) {
            val distance = PersianNormalizer.levenshtein(firstName, query.substringBefore(' '), 2)
            if (distance <= 2) score = 66
        }
        if (score == 0) {
            // Persian query vs an English-saved name (and the reverse): compare
            // the Latin forms so علی still finds Ali.
            val queryLatin = PersianNormalizer.latinize(query)
            val nameLatin = PersianNormalizer.latinize(normalizedName)
            if (queryLatin.length >= 3 && nameLatin.isNotBlank()) {
                score = when {
                    nameLatin == queryLatin -> 90
                    nameLatin.contains(queryLatin) || queryLatin.contains(nameLatin) -> 80
                    PersianNormalizer.levenshtein(nameLatin, queryLatin, 3) <= 3 -> 64
                    else -> {
                        // Vowel spellings differ a lot (محمد → mhmd vs Mohammad);
                        // compare the consonant skeletons instead.
                        val nameSkeleton = latinSkeleton(nameLatin)
                        val querySkeleton = latinSkeleton(queryLatin)
                        if (nameSkeleton.length >= 2 && querySkeleton.length >= 2 &&
                            nameSkeleton.first() == querySkeleton.first() &&
                            PersianNormalizer.levenshtein(nameSkeleton, querySkeleton, 1) <= 1
                        ) {
                            68
                        } else {
                            0
                        }
                    }
                }
            }
        }
        if (score == 0 && query.contains(' ')) {
            val tokens = query.split(' ')
            val hits = tokens.count { token ->
                token.length >= 2 && (normalizedName.contains(token) || PersianNormalizer.tokenEquals(firstName, token))
            }
            if (hits > 0) score = 50 + hits * 8
        }
        if (digits.length >= 3) {
            val normalizedNumber = number.filter { it.isDigit() }
                .removePrefix("98")
                .removePrefix("0")
            val wanted = digits.removePrefix("98").removePrefix("0")
            if (normalizedNumber == wanted) score = maxOf(score, 100)
            else if (normalizedNumber.endsWith(wanted) && wanted.length >= 4) score = maxOf(score, 85)
            else if (normalizedNumber.contains(wanted) && wanted.length >= 4) score = maxOf(score, 74)
        }
        return score
    }

    /** First letter plus the consonants: `mohammad` → `mhmmd`. */
    private fun latinSkeleton(value: String): String = buildString {
        if (value.isEmpty()) return@buildString
        append(value.first())
        for (char in value.drop(1)) if (char !in "aeiou") append(char)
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
