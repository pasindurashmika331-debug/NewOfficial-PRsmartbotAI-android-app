package com.example.ai

import android.graphics.Bitmap
import android.util.Log
import com.example.data.AppLanguage
import com.example.data.ChatAttachment
import com.example.data.ChatMessage
import com.example.data.ChatMode
import com.example.data.MessageContentType
import com.example.data.MessageRole
import com.example.data.UserMemory
import com.example.media.MediaUtils
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AspectRatio
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.ImageConfig
import com.google.firebase.ai.type.ImagePart
import com.google.firebase.ai.type.ImageSize
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.io.File

private const val TAG = "AiService"
private const val PRIMARY_CHAT_TIMEOUT_MS = 25_000L
private const val FALLBACK_CHAT_TIMEOUT_MS = 35_000L
private const val IMAGE_TIMEOUT_MS = 60_000L
private const val MAX_INLINE_BYTES = 18 * 1024 * 1024

private val TRANSIENT_HTTP_REGEX = Regex("""\b(?:429|503|504)\b""")
private val NON_TRANSIENT_HTTP_REGEX = Regex("""\b(?:400|401|403)\b""")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
    "timeout"
)

sealed interface AiResult<out T> {
    data class Success<T>(val data: T) : AiResult<T>
    data class Failure(val friendlyMessage: String) : AiResult<Nothing>
}

class AiService {

    private fun createChatModel(
        modelName: String,
        level: ThinkingLevel,
        systemPrompt: String
    ): GenerativeModel = Firebase.ai.generativeModel(
        modelName = modelName,
        generationConfig = generationConfig {
            thinkingConfig = thinkingConfig {
                thinkingLevel = level
            }
        },
        systemInstruction = content { text(systemPrompt) }
    )

    private val squareImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.SQUARE_1x1)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private val landscapeImageModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-nano-banana-2.1",
            generationConfig = generationConfig {
                responseModalities = listOf(ResponseModality.IMAGE)
                imageConfig = ImageConfig.builder()
                    .setAspectRatio(AspectRatio.LANDSCAPE_16x9)
                    .setImageSize(ImageSize.SIZE_1K)
                    .build()
            }
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runChatWithFallback(
        systemPrompt: String,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = createChatModel("gemini-4-hydrogen", ThinkingLevel.LOW, systemPrompt)
        val fallback = createChatModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL, systemPrompt)

        // Try primary -> fallback; retry once on transient failure
        var lastError: Exception? = null
        for (attempt in 0..1) {
            try {
                return withTimeout(PRIMARY_CHAT_TIMEOUT_MS) { block(primary) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Primary chat timed out (attempt $attempt); trying fallback", e)
                lastError = e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientFailure(e)) throw e
                Log.w(TAG, "Primary chat transient error (attempt $attempt); trying fallback", e)
                lastError = e
            }

            try {
                return withTimeout(FALLBACK_CHAT_TIMEOUT_MS) { block(fallback) }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Fallback chat timed out (attempt $attempt)", e)
                lastError = e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (!isTransientFailure(e)) throw e
                lastError = e
            }

            if (attempt == 0) {
                delay(700L)
            }
        }
        throw lastError ?: IllegalStateException("Chat request failed")
    }

    suspend fun streamChatReply(
        prompt: String,
        history: List<ChatMessage>,
        attachments: List<ChatAttachment>,
        mode: ChatMode,
        memory: UserMemory,
        selectedLanguage: AppLanguage,
        onChunk: (String) -> Unit
    ): AiResult<String> {
        val systemPrompt = PromptIntelligence.buildSystemPrompt(mode, memory, selectedLanguage)
        val expandedPrompt = PromptIntelligence.expandShortPromptIfNeeded(prompt)

        val sdkHistory: List<Content> = history
            .filter { !it.isError && (it.contentType == MessageContentType.TEXT || it.text.isNotBlank()) }
            .takeLast(24)
            .map { msg ->
                val roleName = if (msg.role == MessageRole.USER) "user" else "model"
                val safeText = when (msg.contentType) {
                    MessageContentType.IMAGE -> msg.text.ifBlank { "[Generated an image]" }
                    MessageContentType.VIDEO -> msg.text.ifBlank { "[Generated a video]" }
                    MessageContentType.TEXT -> msg.text
                }
                content(roleName) { text(safeText) }
            }

        val currentContent = buildMultimodalContent(expandedPrompt, attachments)

        return try {
            val fullText = runChatWithFallback(systemPrompt) { model ->
                val chat = model.startChat(history = sdkHistory)
                val accumulated = StringBuilder()
                chat.sendMessageStream(currentContent).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
                accumulated.toString()
            }
            if (fullText.isNotBlank()) {
                AiResult.Success(fullText.trim())
            } else {
                AiResult.Failure("I didn't catch a response that time. Please try again.")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Chat streaming failed", e)
            AiResult.Failure(friendlyErrorMessage(e))
        }
    }

    private fun buildMultimodalContent(
        promptText: String,
        attachments: List<ChatAttachment>
    ): Content = content("user") {
        var totalBytes = 0
        attachments.forEach { attachment ->
            val file = File(attachment.localPath)
            if (!file.exists()) return@forEach
            if (attachment.isImage) {
                val bitmap = MediaUtils.decodeSampledBitmap(file, maxDimension = 1280)
                if (bitmap != null) {
                    image(bitmap)
                    totalBytes += bitmap.allocationByteCount
                }
            } else {
                val size = file.length().toInt()
                if (totalBytes + size <= MAX_INLINE_BYTES) {
                    when {
                        attachment.mimeType == "application/pdf" -> {
                            inlineData(file.readBytes(), "application/pdf")
                            totalBytes += size
                        }
                        attachment.mimeType.startsWith("text/") ||
                            attachment.name.endsWith(".txt", ignoreCase = true) ||
                            attachment.name.endsWith(".md", ignoreCase = true) -> {
                            val contentText = runCatching { file.readText().take(24_000) }.getOrDefault("")
                            if (contentText.isNotBlank()) {
                                text("Attached file (${attachment.name}):\n$contentText")
                            }
                        }
                        else -> {
                            // DOCX or other safe doc: pass filename context if raw inline isn't supported
                            val extractedText = MediaUtils.extractDocxPlainText(file)
                            if (extractedText.isNotBlank()) {
                                text("Attached document (${attachment.name}):\n${extractedText.take(24_000)}")
                            } else {
                                text("[Attached file: ${attachment.name}]")
                            }
                        }
                    }
                }
            }
        }
        if (promptText.isNotBlank()) {
            text(promptText)
        } else if (attachments.isNotEmpty()) {
            text("Please analyze the attached file(s) and summarize the key points clearly.")
        }
    }

    suspend fun generateImage(
        prompt: String,
        aspectRatio: String = "1:1",
        inputBitmaps: List<Bitmap> = emptyList()
    ): AiResult<Bitmap> {
        val model = if (aspectRatio == "16:9") landscapeImageModel else squareImageModel
        val finalContent: Content = if (inputBitmaps.isNotEmpty()) {
            content {
                inputBitmaps.take(3).forEach { image(it) }
                text(
                    "Transform the attached image according to this instruction while carefully preserving the main subject's identity, face, pose, and composition: $prompt"
                )
            }
        } else {
            content { text(prompt) }
        }

        var lastError: Exception? = null
        // Silently retry up to 3 times with backoff on transient errors
        for (attempt in 0..2) {
            try {
                val bitmap = withTimeout(IMAGE_TIMEOUT_MS) {
                    val response = model.generateContent(finalContent)
                    response.candidates.firstOrNull()
                        ?.content?.parts?.filterIsInstance<ImagePart>()
                        ?.firstOrNull()?.image
                }
                if (bitmap != null) {
                    return AiResult.Success(bitmap)
                }
                lastError = IllegalStateException("Empty image response")
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                Log.w(TAG, "Image generation timed out (attempt ${attempt + 1})", e)
                lastError = e
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Image generation failed (attempt ${attempt + 1})", e)
                lastError = e
                if (!isTransientFailure(e)) break
            }
            if (attempt < 2) {
                delay(900L * (attempt + 1))
            }
        }

        return AiResult.Failure(friendlyImageErrorMessage(lastError))
    }

    private fun friendlyErrorMessage(e: Exception): String {
        val msg = e.message.orEmpty().lowercase()
        return when {
            e is TimeoutCancellationException || e is RequestTimeoutException ->
                "That took a bit longer than expected. Please try sending again."
            "app check" in msg || "403" in msg ->
                "PR Smartbot AI is temporarily unable to reach the assistant service. Please try again shortly."
            "network" in msg || "unable to resolve host" in msg ->
                "Please check your internet connection and try again."
            else ->
                "Something interrupted the reply. Please try again in a moment."
        }
    }

    private fun friendlyImageErrorMessage(e: Exception?): String {
        val msg = e?.message.orEmpty().lowercase()
        return when {
            e is TimeoutCancellationException || e is RequestTimeoutException ->
                "Creating that image took too long. Please try again with a slightly simpler prompt."
            "billing" in msg || "blaze" in msg ->
                "Image generation isn't enabled for this Firebase project yet. You can enable the Blaze plan in Firebase to unlock it."
            "app check" in msg || "403" in msg ->
                "Image generation is temporarily unavailable. Please try again shortly."
            else ->
                "I couldn't generate that image right now. Please try again in a moment."
        }
    }
}
