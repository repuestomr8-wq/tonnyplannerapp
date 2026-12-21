package com.example.utils

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer

class SpeechCaptureHelper(
    private val context: Context,
    private val onPartialResult: (String) -> Unit,
    private val onFinalResult: (String) -> Unit,
    private val onErrorMessage: (String) -> Unit,
    private val onListeningChanged: (Boolean) -> Unit,
    private val onFallbackToText: () -> Unit = {}
) {
    private var recognizer: SpeechRecognizer? = null

    fun isAvailable(): Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(context)
    }.getOrDefault(false)

    fun startListening() {
        if (!isAvailable()) {
            onListeningChanged(false)
            onFallbackToText()
            return
        }

        stopListening()
        val speechRecognizer = runCatching {
            SpeechRecognizer.createSpeechRecognizer(context)
        }.getOrNull()

        if (speechRecognizer == null) {
            onListeningChanged(false)
            onFallbackToText()
            return
        }

        recognizer = speechRecognizer

        speechRecognizer.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                onListeningChanged(true)
            }

            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                onListeningChanged(false)
            }

            override fun onError(error: Int) {
                onListeningChanged(false)
                when (error) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS,
                    SpeechRecognizer.ERROR_AUDIO,
                    SpeechRecognizer.ERROR_CLIENT,
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                        // Silent fallback to text input when mic/recognizer isn't permitted or supported
                        onFallbackToText()
                    }
                    SpeechRecognizer.ERROR_NO_MATCH ->
                        onErrorMessage("No entendí el audio. Intenta de nuevo o escríbelo abajo.")
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        onErrorMessage("No se detectó voz. Puedes escribir tu mensaje abajo.")
                    else -> {
                        onFallbackToText()
                    }
                }
            }

            override fun onResults(results: Bundle?) {
                onListeningChanged(false)
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull().orEmpty()
                if (text.isNotBlank()) {
                    onFinalResult(text)
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                val matches = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val text = matches?.firstOrNull().orEmpty()
                if (text.isNotBlank()) {
                    onPartialResult(text)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        })

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "es-CO")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "es-ES")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }

        runCatching {
            onListeningChanged(true)
            speechRecognizer.startListening(intent)
        }.onFailure {
            onListeningChanged(false)
            onFallbackToText()
        }
    }

    fun stopListening() {
        runCatching {
            recognizer?.stopListening()
            recognizer?.destroy()
        }
        recognizer = null
        onListeningChanged(false)
    }

    fun destroy() {
        stopListening()
    }
}
