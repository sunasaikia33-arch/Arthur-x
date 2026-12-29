package com.example.voice

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import com.example.data.prefs.AssistantLanguage
import com.example.data.prefs.VoiceTuning
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

/**
 * Real on-device SpeechRecognizer (STT) and TextToSpeech (TTS) engine supporting
 * English (en-IN), Hindi (hi-IN), and Assamese (as-IN) with barge-in interruption
 * and customizable pitch/speed per language.
 */
class VoiceEngine(private val context: Context) {

    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechRecognizer: SpeechRecognizer? = null

    private val _isListening = MutableStateFlow(false)
    val isListening: StateFlow<Boolean> = _isListening.asStateFlow()

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _statusNotice = MutableStateFlow<String?>(null)
    val statusNotice: StateFlow<String?> = _statusNotice.asStateFlow()

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            ttsReady = status == TextToSpeech.SUCCESS
            if (ttsReady) {
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _isSpeaking.value = true
                    }

                    override fun onDone(utteranceId: String?) {
                        _isSpeaking.value = false
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _isSpeaking.value = false
                    }
                })
            }
        }
    }

    fun startListening(
        language: AssistantLanguage,
        onFinalResult: (String) -> Unit,
        onErrorMessage: (String) -> Unit
    ) {
        // Barge-in: immediately interrupt active TTS playback when user starts speaking
        stopSpeaking()
        _partialTranscript.value = ""
        _statusNotice.value = null

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            val msg = "Speech recognition service is not available on this device."
            _statusNotice.value = msg
            onErrorMessage(msg)
            return
        }

        if (speechRecognizer == null) {
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(context)
        }

        val localeTag = when (language) {
            AssistantLanguage.HINDI -> "hi-IN"
            AssistantLanguage.ASSAMESE -> "as-IN"
            AssistantLanguage.ENGLISH, AssistantLanguage.AUTO -> "en-IN"
        }

        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                _isListening.value = true
            }

            override fun onBeginningOfSpeech() {}

            override fun onRmsChanged(rmsdB: Float) {
                _amplitude.value = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            }

            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                _isListening.value = false
                _amplitude.value = 0f
            }

            override fun onError(error: Int) {
                _isListening.value = false
                _amplitude.value = 0f
                val msg = when (error) {
                    SpeechRecognizer.ERROR_AUDIO -> "Audio recording error."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission is required."
                    SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that — try speaking again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Voice recognition network unavailable."
                    else -> "Voice input paused (code $error)."
                }
                _statusNotice.value = msg
                onErrorMessage(msg)
            }

            override fun onResults(results: Bundle?) {
                _isListening.value = false
                _amplitude.value = 0f
                val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty().trim()
                if (text.isNotEmpty()) {
                    _partialTranscript.value = text
                    onFinalResult(text)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (partial.isNotEmpty()) _partialTranscript.value = partial
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            speechRecognizer?.startListening(intent)
        } catch (e: Exception) {
            _isListening.value = false
            onErrorMessage(e.localizedMessage ?: "Failed to start microphone.")
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
        } catch (_: Exception) {}
        _isListening.value = false
        _amplitude.value = 0f
    }

    fun speak(text: String, language: AssistantLanguage, tuning: VoiceTuning) {
        val engine = tts ?: return
        if (!ttsReady) return
        val cleanText = text
            .replace(Regex("[*_`#]+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleanText.isEmpty()) return

        val detectedLang = if (language == AssistantLanguage.AUTO) detectScriptLanguage(cleanText) else language
        val desiredLocale = when (detectedLang) {
            AssistantLanguage.HINDI -> Locale("hi", "IN")
            AssistantLanguage.ASSAMESE -> Locale("as", "IN")
            else -> Locale("en", "IN")
        }

        val langStatus = engine.setLanguage(desiredLocale)
        if (langStatus == TextToSpeech.LANG_MISSING_DATA || langStatus == TextToSpeech.LANG_NOT_SUPPORTED) {
            // Gracefully notify user if device lacks Assamese/Hindi TTS pack
            if (detectedLang == AssistantLanguage.ASSAMESE) {
                val bnStatus = engine.setLanguage(Locale("bn", "IN"))
                if (bnStatus == TextToSpeech.LANG_MISSING_DATA || bnStatus == TextToSpeech.LANG_NOT_SUPPORTED) {
                    engine.setLanguage(Locale("en", "IN"))
                    _statusNotice.value = "Assamese TTS voice pack isn't installed on this device; using fallback voice."
                } else {
                    _statusNotice.value = "Using closest Indic voice pack for Assamese playback."
                }
            } else {
                engine.setLanguage(Locale.ENGLISH)
            }
        }

        engine.setPitch(tuning.pitch.coerceIn(0.6f, 1.5f))
        engine.setSpeechRate(tuning.speed.coerceIn(0.6f, 1.6f))
        engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun stopSpeaking() {
        try {
            tts?.stop()
        } catch (_: Exception) {}
        _isSpeaking.value = false
    }

    fun clearNotice() {
        _statusNotice.value = null
    }

    fun release() {
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
        } catch (_: Exception) {}
        try {
            tts?.stop()
            tts?.shutdown()
            tts = null
        } catch (_: Exception) {}
    }

    private fun detectScriptLanguage(sample: String): AssistantLanguage {
        val hasDevanagari = sample.any { it.code in 0x0900..0x097F }
        if (hasDevanagari) return AssistantLanguage.HINDI
        val hasAssamese = sample.any { it.code in 0x0980..0x09FF }
        if (hasAssamese) return AssistantLanguage.ASSAMESE
        return AssistantLanguage.ENGLISH
    }
}
