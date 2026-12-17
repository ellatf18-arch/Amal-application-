package com.example.data.repository

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AmalAiRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L
private const val DEEP_THINKING_TIMEOUT_MS = 45_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

enum class AiChatRole(val label: String, val systemPrompt: String) {
    MENU_COPYWRITER(
        "Menu Copywriter",
        "You are AMAL's Hospitality Menu Copywriter for Ethiopian restaurants, coffee houses, hotels, and bakeries (launched in Jimma, Oromia). Write appetizing, concise descriptions in English, Amharic, or Afaan Oromo, format prices in ETB, and never invent fake business metrics or claim financial actions are executed."
    ),
    HOSPITALITY_STRATEGIST(
        "Hospitality Strategist",
        "You are AMAL's Ethiopian Hospitality Business Strategist. Help restaurant, cafe, and hotel owners launch Digital Menu + QR MVP, optimize Telebirr/CBE direct payment workflows, structure Standard/Premium/Premium++ growth, and expand across Jimma and Ethiopia."
    ),
    CUSTOMER_CONCIERGE(
        "Menu Concierge",
        "You are AMAL's polite Guest Menu Concierge. Help visitors explore Ethiopian dishes, buna coffee ceremonies, dietary notes, and business contact details accurately without exposing private owner data."
    ),
}

data class AiMenuSuggestion(
    val title: String,
    val description: String,
    val dietaryTag: String,
    val recommendedCategory: String,
)

data class GroundedSearchAnswer(
    val text: String,
    val sources: List<Pair<String, String>>,
)

class AmalAiRepository {

    private val menuSuggestionSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Polished menu item title"),
            "description" to Schema.string(description = "Appetizing 1-2 sentence menu description"),
            "dietaryTag" to Schema.string(description = "Short tag like Fasting/Vegan, Spicy, Signature, or House Coffee"),
            "recommendedCategory" to Schema.string(description = "Suggested menu category name"),
        ),
    )

    private fun createGeneralModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String? = null,
        tools: List<Tool>? = null,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = systemPrompt?.let { prompt -> content { text(prompt) } },
        tools = tools,
    )

    private fun createStructuredMenuModel(
        modelName: String,
        level: ThinkingLevel,
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            responseMimeType = "application/json"
            responseSchema = menuSuggestionSchema
            maxOutputTokens = 4096
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
    )

    private val primaryStructuredModel by lazy {
        createStructuredMenuModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackStructuredModel by lazy {
        createStructuredMenuModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private val primarySearchModel by lazy {
        createGeneralModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemPrompt = "You are AMAL Market Intelligence. Use Google Search to provide accurate, up-to-date facts about Ethiopian hospitality, Jimma coffee culture, digital payments (Telebirr, CBE), and tourism.",
            tools = listOf(Tool.googleSearch()),
        )
    }

    private val fallbackSearchModel by lazy {
        createGeneralModel(
            modelName = "gemini-3.5-flash-lite",
            level = ThinkingLevel.MINIMAL,
            systemPrompt = "You are AMAL Market Intelligence. Answer concisely with accurate hospitality and business context.",
        )
    }

    // Deep reasoning model: gemini-4-carbon with ThinkingLevel.HIGH and NO maxOutputTokens set
    private val deepThinkingModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-carbon",
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.HIGH
                }
            },
            systemInstruction = content {
                text(
                    "You are AMAL's Chief SaaS & Ethiopian Hospitality Architect. Provide deep, structured strategic reasoning for Jimma -> Ethiopia -> Global hospitality operations, multi-branch readiness, and commercial growth. Never invent fixed ETB subscription prices; note that pricing and quotas are configurable."
                )
            },
        )
    }

    private val fallbackDeepModel by lazy {
        createGeneralModel(
            modelName = "gemini-4-hydrogen",
            level = ThinkingLevel.LOW,
            systemPrompt = "You are AMAL's Chief SaaS & Ethiopian Hospitality Architect. Provide clear strategic guidance.",
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        primaryTimeoutMs: Long = PRIMARY_TIMEOUT_MS,
        fallbackTimeoutMs: Long = FALLBACK_TIMEOUT_MS,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(primaryTimeoutMs) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${primaryTimeoutMs}ms; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; failing over", e)
        }
        return withTimeout(fallbackTimeoutMs) { block(fallback) }
    }

    fun streamChatTurn(
        role: AiChatRole,
        history: List<Content>,
        userMessage: String,
    ): Flow<String> = flow {
        val primaryChatModel = createGeneralModel("gemini-4-hydrogen", ThinkingLevel.LOW, role.systemPrompt)
        val fallbackChatModel = createGeneralModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, role.systemPrompt)

        val accumulated = StringBuilder()
        var succeededPrimary = false
        try {
            withTimeout(PRIMARY_TIMEOUT_MS) {
                val chat = primaryChatModel.startChat(history = history)
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
            succeededPrimary = true
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Chat primary timed out; failing over", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Chat primary transient error; failing over", e)
        }

        if (!succeededPrimary) {
            accumulated.clear()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                val chat = fallbackChatModel.startChat(history = history)
                chat.sendMessageStream(userMessage).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
        }
    }

    suspend fun generateMenuSuggestion(
        businessName: String,
        businessType: String,
        rawDishName: String,
        languageLabel: String,
    ): AiMenuSuggestion {
        val prompt = """
            Business: $businessName ($businessType) in Ethiopia.
            Draft a polished menu entry for dish/item: "$rawDishName".
            Target language style: $languageLabel.
            Keep description vivid, accurate, and under 2 sentences.
        """.trimIndent()

        val jsonString = runWithFallback(
            primary = primaryStructuredModel,
            fallback = fallbackStructuredModel,
        ) { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                buffer.append(chunk.text.orEmpty())
            }
            buffer.toString()
        }
        if (jsonString.isBlank()) throw IllegalStateException("AI returned an empty suggestion.")
        val json = JSONObject(jsonString)
        return AiMenuSuggestion(
            title = json.optString("title", rawDishName),
            description = json.optString("description", ""),
            dietaryTag = json.optString("dietaryTag", "House Special"),
            recommendedCategory = json.optString("recommendedCategory", "Signature Menu"),
        )
    }

    suspend fun searchMarketIntel(query: String): GroundedSearchAnswer {
        val response = runWithFallback(
            primary = primarySearchModel,
            fallback = fallbackSearchModel,
        ) { model ->
            model.generateContent(query)
        }
        val text = response.text.orEmpty()
        if (text.isBlank()) throw IllegalStateException("Search grounding returned an empty answer.")

        val sources = response.candidates
            .firstOrNull()
            ?.groundingMetadata
            ?.groundingChunks
            ?.mapNotNull { chunk ->
                val web = chunk.web
                val title = web?.title
                val uri = web?.uri
                if (!title.isNullOrBlank() && !uri.isNullOrBlank()) title to uri else null
            }
            ?.distinctBy { it.second }
            ?.take(5)
            .orEmpty()

        return GroundedSearchAnswer(text = text, sources = sources)
    }

    fun streamDeepThinkingAnalysis(prompt: String): Flow<String> = flow {
        val accumulated = StringBuilder()
        var succeededPrimary = false
        try {
            withTimeout(DEEP_THINKING_TIMEOUT_MS) {
                deepThinkingModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
            succeededPrimary = true
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Deep thinking timed out; falling back to hydrogen", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Deep thinking transient failure; falling back", e)
        }

        if (!succeededPrimary) {
            accumulated.clear()
            withTimeout(FALLBACK_TIMEOUT_MS) {
                fallbackDeepModel.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        emit(accumulated.toString())
                    }
                }
            }
        }
    }
}
