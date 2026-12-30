package com.syarifai.app.t3_feature.chat

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import java.util.Locale

/**
 * Lifecycle-aware wrapper around Android SpeechRecognizer.
 * Call [destroy] when the owning UI leaves composition.
 */
class VoiceInputHelper(
    context: Context,
    private val onResult: (String) -> Unit,
    private val onPartial: (String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onError: (String) -> Unit
) {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null
    private var listening = false
    private var destroyed = false

    fun isAvailable(): Boolean =
        SpeechRecognizer.isRecognitionAvailable(appContext)

    fun startListening() {
        if (destroyed) return
        if (!isAvailable()) {
            onError("Layanan pengenalan suara tidak tersedia di perangkat ini.")
            onListeningChanged(false)
            return
        }

        runCatching {
            val active = recognizer ?: SpeechRecognizer.createSpeechRecognizer(appContext).also {
                it.setRecognitionListener(listener)
                recognizer = it
            }
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault().toLanguageTag())
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            active.startListening(intent)
            setListening(true)
        }.onFailure {
            setListening(false)
            onError(it.message ?: "Tidak dapat memulai pengenalan suara.")
        }
    }

    fun stopListening() {
        if (destroyed) return
        runCatching { recognizer?.stopListening() }
        setListening(false)
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        runCatching { recognizer?.cancel() }
        runCatching { recognizer?.destroy() }
        recognizer = null
        setListening(false)
    }

    private fun setListening(value: Boolean) {
        if (listening != value) {
            listening = value
            onListeningChanged(value)
        }
    }

    private fun bestText(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
            ?.firstOrNull()
            ?.takeIf(String::isNotBlank)

    private val listener = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) { setListening(true) }
        override fun onBeginningOfSpeech() { setListening(true) }
        override fun onRmsChanged(rmsdB: Float) = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() { setListening(false) }
        override fun onError(error: Int) {
            setListening(false)
            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Terjadi masalah pada input audio."
                SpeechRecognizer.ERROR_CLIENT -> "Pengenalan suara dibatalkan."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Izin mikrofon tidak tersedia."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Jaringan bermasalah saat mengenali suara."
                SpeechRecognizer.ERROR_NO_MATCH -> "Ucapan tidak dikenali. Silakan coba lagi."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Layanan suara sedang sibuk."
                SpeechRecognizer.ERROR_SERVER -> "Layanan pengenalan suara mengalami gangguan."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Tidak ada ucapan yang terdeteksi."
                else -> "Pengenalan suara gagal (kode $error)."
            }
            onError(message)
        }
        override fun onResults(results: Bundle?) {
            setListening(false)
            bestText(results)?.let(onResult)
        }
        override fun onPartialResults(partialResults: Bundle?) {
            bestText(partialResults)?.let(onPartial)
        }
        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
