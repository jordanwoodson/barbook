package com.barbook.app.ai

import com.barbook.app.model.AiAction
import com.barbook.app.model.AiLineAudit
import com.barbook.app.model.AiOption
import com.barbook.app.model.AiProvider
import com.barbook.app.model.AiRequest
import com.barbook.app.model.AiResponse
import com.barbook.app.model.AiWireProtocol
import com.barbook.app.model.ProviderConfig
import com.barbook.app.phonetics.PhoneticEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.UUID
import java.util.concurrent.TimeUnit

class AiStudioClient(
    private val phoneticEngine: PhoneticEngine,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()

    suspend fun runAssist(
        config: ProviderConfig,
        apiKey: String,
        temperature: Float,
        request: AiRequest
    ): Result<AiResponse> = withContext(Dispatchers.IO) {
        if (config.provider.requiresApiKey && apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Add a ${config.provider.label} API key in Settings first.")
            )
        }
        findBaseUrlPlaceholder(config.baseUrl)?.let { token ->
            return@withContext Result.failure(
                IllegalStateException("Replace $token in the ${config.provider.label} base URL in Settings first.")
            )
        }
        val systemPrompt = buildSystemPrompt(request)
        val userPrompt = buildUserPrompt(request)

        runCatching {
            val rawText = when (config.provider.protocol) {
                AiWireProtocol.ANTHROPIC -> callAnthropic(config, apiKey, temperature, systemPrompt, userPrompt)
                AiWireProtocol.OPENAI_COMPATIBLE,
                AiWireProtocol.AZURE_OPENAI -> callOpenAiCompatible(config, apiKey, temperature, systemPrompt, userPrompt)
            }
            if (request.action.isCritique) {
                AiResponse(
                    provider = config.provider,
                    model = config.model,
                    action = request.action,
                    options = emptyList(),
                    critiqueMarkdown = rawText.trim(),
                    targetSyllables = request.targetSyllables
                )
            } else {
                val parsed = parseOptions(rawText).map { opt ->
                    opt.copy(lineAudits = auditText(opt.text, request.bannedCliches))
                }
                AiResponse(
                    provider = config.provider,
                    model = config.model,
                    action = request.action,
                    options = parsed,
                    targetSyllables = request.targetSyllables
                )
            }
        }
    }

    suspend fun fetchModels(config: ProviderConfig, apiKey: String): Result<List<String>> =
        withContext(Dispatchers.IO) {
            if (config.provider.requiresApiKey && apiKey.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Enter an API key before fetching models.")
                )
            }
            findBaseUrlPlaceholder(config.baseUrl)?.let { token ->
                return@withContext Result.failure(
                    IllegalStateException("Replace $token in the ${config.provider.label} base URL before fetching models.")
                )
            }
            runCatching {
                val base = config.baseUrl.trimEnd('/')
                val modelsUrl = if (config.provider == AiProvider.VENICE) "$base/models?type=text" else "$base/models"
                val reqBuilder = Request.Builder().url(modelsUrl).get()
                applyAuthHeaders(reqBuilder, config.provider, apiKey)
                httpClient.newCall(reqBuilder.build()).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) {
                        throw IOException(friendlyHttpError(config.provider, response.code, body))
                    }
                    parseModelIds(config.provider, body)
                }
            }
        }

    fun parseModelIds(provider: AiProvider, body: String): List<String> {
        val parsed = json.parseToJsonElement(body)
        val array = when (parsed) {
            is JsonArray -> parsed
            is JsonObject -> parsed["data"] as? JsonArray ?: parsed["models"] as? JsonArray ?: JsonArray(emptyList())
            else -> JsonArray(emptyList())
        }
        val ids = array.mapNotNull { el ->
            val raw = when (el) {
                is JsonObject -> el["id"]?.jsonPrimitive?.contentOrNull
                    ?: el["name"]?.jsonPrimitive?.contentOrNull
                is JsonPrimitive -> el.contentOrNull
                else -> null
            }?.trim().orEmpty()
            if (raw.isEmpty()) null
            else if (provider == AiProvider.GEMINI) raw.removePrefix("models/")
            else raw
        }.distinct()
        return filterModels(provider, ids).ifEmpty { ids.sorted().take(80) }
    }

    private fun applyAuthHeaders(reqBuilder: Request.Builder, provider: AiProvider, apiKey: String) {
        val cleanKey = apiKey.trim()
        when (provider.protocol) {
            AiWireProtocol.ANTHROPIC -> {
                reqBuilder.header("x-api-key", cleanKey)
                reqBuilder.header("anthropic-version", ANTHROPIC_VERSION)
            }
            AiWireProtocol.AZURE_OPENAI -> {
                if (cleanKey.isNotEmpty()) {
                    reqBuilder.header("api-key", cleanKey)
                }
            }
            AiWireProtocol.OPENAI_COMPATIBLE -> {
                if (cleanKey.isNotEmpty()) {
                    reqBuilder.header("Authorization", "Bearer $cleanKey")
                }
            }
        }
        if (provider == AiProvider.OPENROUTER) {
            reqBuilder.header("HTTP-Referer", "https://github.com/jordanwoodson/barbook")
            reqBuilder.header("X-Title", "Barbook")
        }
    }

    private fun callOpenAiCompatible(
        config: ProviderConfig,
        apiKey: String,
        temperature: Float,
        systemPrompt: String,
        userPrompt: String
    ): String {
        val base = config.baseUrl.trimEnd('/')
        val payload = buildJsonObject {
            put("model", config.model)
            if (supportsTemperature(config.provider, config.model)) {
                put("temperature", temperature.coerceIn(0f, 1.5f).toDouble())
            }
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "system")
                    put("content", systemPrompt)
                })
                add(buildJsonObject {
                    put("role", "user")
                    put("content", userPrompt)
                })
            })
        }.toString()

        val reqBuilder = Request.Builder()
            .url("$base/chat/completions")
            .post(payload.toRequestBody(jsonMedia))
            .header("Content-Type", "application/json")
        applyAuthHeaders(reqBuilder, config.provider, apiKey)

        httpClient.newCall(reqBuilder.build()).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(friendlyHttpError(config.provider, response.code, body))
            }
            val root = json.parseToJsonElement(body).jsonObject
            val choice = root["choices"]?.jsonArray?.firstOrNull()?.jsonObject
                ?: throw IOException("Empty response from ${config.provider.label}.")
            val contentEl = choice["message"]?.jsonObject?.get("content")
                ?: throw IOException("No message content returned.")
            return when (contentEl) {
                is JsonPrimitive -> contentEl.content
                is JsonArray -> contentEl.mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.contentOrNull }.joinToString("")
                else -> contentEl.toString()
            }
        }
    }

    private fun callAnthropic(
        config: ProviderConfig,
        apiKey: String,
        temperature: Float,
        systemPrompt: String,
        userPrompt: String
    ): String {
        val base = config.baseUrl.trimEnd('/')
        val payload = buildJsonObject {
            put("model", config.model)
            put("max_tokens", 1200)
            put("temperature", temperature.coerceIn(0f, 1.0f).toDouble())
            put("system", systemPrompt)
            put("messages", buildJsonArray {
                add(buildJsonObject {
                    put("role", "user")
                    put("content", userPrompt)
                })
            })
        }.toString()

        val req = Request.Builder()
            .url("$base/messages")
            .post(payload.toRequestBody(jsonMedia))
            .header("Content-Type", "application/json")
            .header("x-api-key", apiKey.trim())
            .header("anthropic-version", ANTHROPIC_VERSION)
            .build()

        httpClient.newCall(req).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                throw IOException(friendlyHttpError(config.provider, response.code, body))
            }
            val root = json.parseToJsonElement(body).jsonObject
            val blocks = root["content"]?.jsonArray
                ?: throw IOException("Empty response from Anthropic.")
            return blocks
                .mapNotNull { (it as? JsonObject)?.takeIf { o -> o["type"]?.jsonPrimitive?.contentOrNull == "text" }?.get("text")?.jsonPrimitive?.contentOrNull }
                .joinToString("\n")
                .ifBlank { throw IOException("Anthropic returned no text content.") }
        }
    }

    fun auditText(text: String, bannedCliches: List<String>): List<AiLineAudit> {
        val loweredBans = bannedCliches.map { it.trim().lowercase() }.filter { it.isNotEmpty() }
        return text.lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { line ->
                val lowerLine = line.lowercase()
                val hits = loweredBans.filter { ban ->
                    if (' ' in ban) {
                        ban in lowerLine
                    } else {
                        Regex("\\b${Regex.escape(ban)}\\b").containsMatchIn(lowerLine)
                    }
                }
                AiLineAudit(
                    line = line,
                    syllableCount = phoneticEngine.countLineSyllables(line),
                    matchedCliches = hits
                )
            }
    }

    fun parseOptions(raw: String): List<AiOption> {
        val cleaned = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()

        val jsonStart = cleaned.indexOf('{')
        val jsonEnd = cleaned.lastIndexOf('}')
        if (jsonStart >= 0 && jsonEnd > jsonStart) {
            val slice = cleaned.substring(jsonStart, jsonEnd + 1)
            val parsed = runCatching {
                val obj = json.parseToJsonElement(slice).jsonObject
                val arr = obj["options"]?.jsonArray ?: return@runCatching emptyList()
                arr.mapIndexedNotNull { idx, item ->
                    val o = item as? JsonObject ?: return@mapIndexedNotNull null
                    val text = o["text"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    if (text.isEmpty()) return@mapIndexedNotNull null
                    AiOption(
                        id = UUID.randomUUID().toString(),
                        tag = o["tag"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty().ifEmpty { "Option ${idx + 1}" },
                        text = text,
                        note = o["note"]?.jsonPrimitive?.contentOrNull?.trim().orEmpty()
                    )
                }
            }.getOrDefault(emptyList())
            if (parsed.isNotEmpty()) return parsed
        }

        // Resilient fallback if a model answers with bulleted or numbered lines.
        val blocks = cleaned.split(Regex("\n\\s*\n"))
            .map { it.trim().replace(Regex("^(\\d+[.)]|[-*•])\\s+"), "") }
            .filter { it.isNotEmpty() }
            .take(5)
        if (blocks.size >= 2) {
            return blocks.mapIndexed { idx, block ->
                AiOption(id = UUID.randomUUID().toString(), tag = "Take ${idx + 1}", text = block)
            }
        }
        return listOf(
            AiOption(id = UUID.randomUUID().toString(), tag = "Suggestion", text = cleaned)
        )
    }

    private fun buildSystemPrompt(req: AiRequest): String = buildString {
        appendLine("You are a sharp, candid songwriting line editor inside a private studio notebook.")
        appendLine("Preserve the writer's voice, dialect, and emotional restraint. Prefer concrete nouns, active verbs, and earned slant/multisyllabic rhymes over stiff nursery rhymes.")
        if (req.artistVoice.isNotBlank()) {
            appendLine("Writer voice brief: ${req.artistVoice.trim()}")
        }
        if (req.bannedCliches.isNotEmpty()) {
            appendLine("STRICTLY AVOID these overused words/phrases: ${req.bannedCliches.joinToString(", ")}.")
        }
        if (req.action.isCritique) {
            appendLine("Respond with concise plain-text bullet points: 1) strongest line/detail, 2) flat rhythm or syllable spots, 3) vague/cliché wording with one concrete fix per item. Max 160 words. No cheerleading.")
        } else {
            appendLine("Return ONLY raw valid JSON matching this schema with no markdown fences or preamble:")
            appendLine("""{"options":[{"tag":"2-3 word angle","text":"lyric line or lines separated by \n","note":"brief <=8 word craft rationale"}]}""")
        }
    }

    private fun buildUserPrompt(req: AiRequest): String = buildString {
        append("Song: ${req.songTitle.ifBlank { "Untitled" }}")
        if (req.bpm > 0) append(" | ${req.bpm} BPM")
        if (req.musicalKey.isNotBlank()) append(" | Key ${req.musicalKey}")
        if (req.targetSyllables != null && req.targetSyllables > 0) {
            append(" | Target ~${req.targetSyllables} syllables per bar")
        }
        appendLine()
        if (req.activeRhymeEndWords.isNotEmpty()) {
            appendLine("Nearby end-rhyme sounds: ${req.activeRhymeEndWords.joinToString(", ")}")
        }
        appendLine()
        appendLine("Surrounding sheet:")
        appendLine(req.contextText.ifBlank { "(empty sheet)" })
        appendLine()
        appendLine("Active text to work on:")
        appendLine(req.focusText.ifBlank { "(cursor at end of sheet)" })
        appendLine()
        val task = when (req.action) {
            AiAction.PUNCH_UP -> "Provide 3 tightened rewrites of the active text with sharper concrete imagery and tighter verbs while staying close to the target syllable count."
            AiAction.SLANT_MULTIS -> "Provide 5 contextual phrase-level slant or multisyllabic rhyme options (short hooky fragments or end-phrases, not sterile single textbook words) that echo the final stressed vowels of the active text."
            AiAction.NEXT_BARS -> "Write 3 distinct 2-bar continuations that immediately follow the active text, matching its pocket, scheme, and concrete setting."
            AiAction.FLIP_LINE -> "Give 4 distinct rewrites of the active text tagged roughly: Sparser, Sharper image, Double meaning, Spoken."
            AiAction.CRITIQUE -> "Critique the surrounding sheet with concrete line-editor notes focusing on cadence, imagery specificity, and rhyme freshness."
            AiAction.CUSTOM -> req.customInstruction.trim().ifEmpty { "Provide 3 crisp editorial alternatives for the active text." }
        }
        appendLine("Task: $task")
    }

    private fun filterModels(provider: AiProvider, ids: List<String>): List<String> = when (provider) {
        AiProvider.OPENAI, AiProvider.AZURE_OPENAI -> ids
            .filter { id ->
                val lower = id.lowercase()
                (lower.startsWith("gpt-") || lower.startsWith("chatgpt-") ||
                    lower.startsWith("o1") || lower.startsWith("o3") || lower.startsWith("o4")) &&
                    NON_CHAT_TOKENS.none { it in lower }
            }
            .sortedDescending()
            .take(80)
        AiProvider.ANTHROPIC -> ids
            .filter { it.lowercase().startsWith("claude-") }
            .sortedDescending()
            .take(80)
        AiProvider.GEMINI -> ids
            .filter { id ->
                val lower = id.lowercase()
                (lower.startsWith("gemini-") || lower.startsWith("gemma-")) &&
                    NON_CHAT_TOKENS.none { it in lower } &&
                    !lower.contains("aqa")
            }
            .sortedDescending()
            .take(80)
        else -> ids
            .filter { id ->
                val lower = id.lowercase()
                NON_CHAT_TOKENS.none { it in lower }
            }
            .sorted()
            .take(80)
    }

    private fun friendlyHttpError(provider: AiProvider, code: Int, body: String): String {
        val detail = runCatching {
            val obj = json.parseToJsonElement(body).jsonObject
            obj["error"]?.jsonObject?.get("message")?.jsonPrimitive?.contentOrNull
        }.getOrNull()
        val prefix = when (code) {
            401 -> "${provider.label} rejected the API key (401)."
            403 -> "${provider.label} denied access (403)."
            404 -> "Model or endpoint not found at ${provider.label} (404)."
            429 -> "${provider.label} rate limit or quota exceeded (429)."
            in 500..599 -> "${provider.label} server error ($code)."
            else -> "${provider.label} returned HTTP $code."
        }
        return if (!detail.isNullOrBlank()) "$prefix ${detail.take(180)}" else prefix
    }

    companion object {
        private const val ANTHROPIC_VERSION = "2023-06-01"
        private val PLACEHOLDER_REGEX = Regex("\\{[a-zA-Z0-9_-]+\\}")
        private val NON_CHAT_TOKENS = listOf(
            "realtime", "audio", "transcribe", "tts", "image", "imagen",
            "embedding", "embed-", "moderation", "whisper", "dall-e",
            "sora", "veo", "flux", "stable-diffusion", "rerank", "-asr"
        )

        fun findBaseUrlPlaceholder(baseUrl: String): String? =
            PLACEHOLDER_REGEX.find(baseUrl)?.value

        fun supportsTemperature(provider: AiProvider, model: String): Boolean {
            if (provider != AiProvider.OPENAI && provider != AiProvider.AZURE_OPENAI) return true
            val slug = model.trim().lowercase().substringAfterLast('/')
            if (slug.contains("chat-latest") || slug == "gpt-5-chat") return true
            return !(slug.startsWith("o1") || slug.startsWith("o3") || slug.startsWith("o4") ||
                slug.startsWith("gpt-5") || slug.startsWith("gpt-6"))
        }
    }
}
