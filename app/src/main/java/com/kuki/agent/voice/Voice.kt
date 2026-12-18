package com.kuki.agent.voice

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale

class VoiceInput(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null
    var usingOnDevice: Boolean = false
        private set

    fun onDeviceAvailable(): Boolean {
        if (Build.VERSION.SDK_INT < 31) return false
        return try { SpeechRecognizer.isOnDeviceRecognitionAvailable(context) }
        catch (e: Exception) { false }
    }

    fun isAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(context)

    fun start(
        language: String,
        onDeviceOnly: Boolean,
        onPartial: (String) -> Unit,
        onLevel: (Float) -> Unit,
        onFinal: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        stop()
        val wantOnDevice = onDeviceAvailable()
        if (onDeviceOnly && !wantOnDevice) {
            onError("On-device speech isn't available on this phone, and you turned off online recognition. You can type instead.")
            return
        }
        if (!isAvailable() && !wantOnDevice) {
            onError("Speech recognition isn't available on this phone. You can type instead.")
            return
        }
        usingOnDevice = wantOnDevice
        recognizer = if (wantOnDevice && Build.VERSION.SDK_INT >= 31) {
            SpeechRecognizer.createOnDeviceSpeechRecognizer(context)
        } else {
            SpeechRecognizer.createSpeechRecognizer(context)
        }
        recognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) { onLevel(rmsdB) }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onError(error: Int) {
                onError(when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH -> "I didn't hear anything. Try again."
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "I didn't hear anything. Try again."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        "Microphone permission is off. Allow it in Setup."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        "Recognition needs a connection right now. You can type instead."
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "I'm still listening. One moment."
                    else -> "Listening failed. Try again or type your command."
                })
            }
            override fun onResults(results: Bundle?) {
                val list = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = list?.firstOrNull()?.trim().orEmpty()
                if (text.isEmpty()) onError("I didn't hear anything. Try again.")
                else onFinal(text)
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val list = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                list?.firstOrNull()?.let { if (it.isNotBlank()) onPartial(it) }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
            putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1200L)
        }
        try {
            recognizer?.startListening(intent)
        } catch (e: Exception) {
            onError("Listening failed. Try again or type your command.")
        }
    }

    fun stop() {
        try { recognizer?.stopListening() } catch (e: Exception) {}
        try { recognizer?.destroy() } catch (e: Exception) {}
        recognizer = null
    }

    fun cancel() {
        try { recognizer?.cancel() } catch (e: Exception) {}
        stop()
    }
}

class Speaker(context: Context) {
    private var tts: TextToSpeech? = null
    @Volatile private var ready = false
    /** Real playback state, driven by UtteranceProgressListener only. */
    var onSpeakingChanged: ((Boolean) -> Unit)? = null

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.US
                ready = true
                tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(id: String?) { onSpeakingChanged?.invoke(true) }
                    override fun onDone(id: String?) { onSpeakingChanged?.invoke(false) }
                    @Deprecated("deprecated") override fun onError(id: String?) {
                        onSpeakingChanged?.invoke(false)
                    }
                    override fun onError(id: String?, code: Int) {
                        onSpeakingChanged?.invoke(false)
                    }
                    override fun onStop(id: String?, interrupted: Boolean) {
                        onSpeakingChanged?.invoke(false)
                    }
                })
            }
        }
    }

    fun speak(text: String, speed: Float = 1.0f) {
        if (!ready || text.isBlank()) return
        tts?.setSpeechRate(speed.coerceIn(0.6f, 1.6f))
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "aiko-reply")
    }

    fun stop() {
        try { tts?.stop() } catch (e: Exception) {}
        onSpeakingChanged?.invoke(false)
    }
    fun shutdown() { try { tts?.shutdown() } catch (e: Exception) {} }
}
