package com.example.media

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import com.example.ai.PromptIntelligence
import com.example.data.AppLanguage
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

private const val TAG = "TtsManager"

class TtsManager(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = TextToSpeech(context.applicationContext, this)
    private var isReady = false

    private val _speakingMessageId = MutableStateFlow<String?>(null)
    val speakingMessageId: StateFlow<String?> = _speakingMessageId.asStateFlow()

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            isReady = true
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {}
                override fun onDone(utteranceId: String?) {
                    if (_speakingMessageId.value == utteranceId) {
                        _speakingMessageId.value = null
                    }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    if (_speakingMessageId.value == utteranceId) {
                        _speakingMessageId.value = null
                    }
                }
                override fun onError(utteranceId: String?, errorCode: Int) {
                    if (_speakingMessageId.value == utteranceId) {
                        _speakingMessageId.value = null
                    }
                }
            })
        } else {
            Log.w(TAG, "TTS init failed with status $status")
        }
    }

    fun toggleSpeak(messageId: String, rawText: String, fallbackLanguage: AppLanguage) {
        if (_speakingMessageId.value == messageId) {
            stop()
            return
        }
        val engine = tts ?: return
        if (!isReady) return

        val cleaned = rawText
            .replace(Regex("""```[\s\S]*?```"""), " code block omitted. ")
            .replace(Regex("""[*_#`~>\[\]]"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (cleaned.isBlank()) return

        val localeTag = PromptIntelligence.detectScriptLocale(cleaned, fallbackLanguage)
        val locale = Locale.forLanguageTag(localeTag)
        val langResult = engine.setLanguage(locale)
        if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.setLanguage(Locale.US)
        }
        engine.setSpeechRate(if (localeTag == "si-LK") 0.94f else 1.0f)
        _speakingMessageId.value = messageId
        engine.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, messageId)
    }

    fun stop() {
        runCatching { tts?.stop() }
        _speakingMessageId.value = null
    }

    fun shutdown() {
        stop()
        runCatching { tts?.shutdown() }
        tts = null
    }
}
