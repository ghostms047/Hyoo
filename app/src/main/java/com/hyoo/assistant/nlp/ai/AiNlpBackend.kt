package com.hyoo.assistant.nlp.ai

import com.hyoo.assistant.domain.model.AssistantSettings
import com.hyoo.assistant.domain.model.CommandSpec
import com.hyoo.assistant.domain.model.Lang
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

/**
 * Optional AI interpretation layer. It only picks one of the command ids given
 * to it and returns structured JSON; it never executes anything and never picks
 * a command that the local engine did not offer.
 */
class AiNlpBackend(private val settingsProvider: () -> AssistantSettings) {

    data class AiInterpretation(
        val commandId: String,
        val confidence: Float,
        val query: String?,
        val message: String?,
    )

    suspend fun interpret(
        text: String,
        lang: Lang,
        candidates: List<CommandSpec>,
    ): AiInterpretation? = withContext(Dispatchers.IO) {
        val settings = settingsProvider()
        if (!settings.aiConfigured || settings.aiKey.isBlank() || candidates.isEmpty()) return@withContext null
        val commandList = candidates.joinToString("\n") { spec ->
            "${spec.id} — ${spec.title.get(lang)}"
        }
        val system = """
            You are the language-understanding layer of an Android assistant.
            Map the request to exactly one command id from the list.
            Reply with JSON only:
            {"commandId": "<id or null>", "confidence": 0.0, "query": "<search/text or null>", "message": "<message body or null>"}
            Rules: never invent ids; if nothing fits use null; confidence is 0..1;
            query is the search term or destination; message is the SMS body only.
        """.trimIndent()
        val body = JSONObject().apply {
            put("model", settings.aiModel)
            put("temperature", 0)
            put("max_tokens", 200)
            put("messages", org.json.JSONArray().apply {
                put(JSONObject().put("role", "system").put("content", system))
                put(
                    JSONObject().put("role", "user").put(
                        "content",
                        "Language: ${lang.name}\nRequest: $text\nCommands:\n$commandList",
                    ),
                )
            })
        }
        runCatching {
            val connection = (URL(settings.aiEndpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 6000
                readTimeout = 9000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
                setRequestProperty("Authorization", "Bearer ${settings.aiKey}")
            }
            OutputStreamWriter(connection.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(body.toString())
            }
            if (connection.responseCode !in 200..299) {
                connection.disconnect()
                return@runCatching null
            }
            val response = connection.inputStream.bufferedReader().use { it.readText() }
            connection.disconnect()
            parse(response, candidates)
        }.getOrNull()
    }

    private fun parse(response: String, candidates: List<CommandSpec>): AiInterpretation? {
        val content = JSONObject(response)
            .optJSONArray("choices")
            ?.optJSONObject(0)
            ?.optJSONObject("message")
            ?.optString("content")
            ?: return null
        val cleaned = content.substringAfter('{', "{").substringBeforeLast('}', "}") + "}"
        val json = runCatching { JSONObject(cleaned) }.getOrNull() ?: return null
        val id = json.optString("commandId").takeIf { it.isNotBlank() && it != "null" } ?: return null
        if (candidates.none { it.id == id }) return null
        return AiInterpretation(
            commandId = id,
            confidence = json.optDouble("confidence", 0.7).toFloat().coerceIn(0f, 1f),
            query = json.optString("query").takeIf { it.isNotBlank() && it != "null" },
            message = json.optString("message").takeIf { it.isNotBlank() && it != "null" },
        )
    }
}
