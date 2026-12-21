package com.example.utils

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

/**
 * Modular hook/adapter ready to feed real audio RMS volume levels (0f..1f)
 * into Tonny's mouth animation in the future without changing UI or state logic.
 */
interface AudioLevelProvider {
    val currentLevel: Float
    fun updateSimulatedSpeaking(isSpeaking: Boolean)
    fun updateMeasuredRms(normalizedLevel: Float)
    fun attachAnalyserSession(audioSessionId: Int) {}
    fun detachAnalyser() {}
}

class ToggleAudioLevelProvider(
    private val onLevelChanged: (Float) -> Unit = {}
) : AudioLevelProvider {
    @Volatile
    override var currentLevel: Float = 0f
        private set

    override fun updateSimulatedSpeaking(isSpeaking: Boolean) {
        val next = if (isSpeaking) 0.8f else 0f
        currentLevel = next
        onLevelChanged(next)
    }

    override fun updateMeasuredRms(normalizedLevel: Float) {
        val clamped = normalizedLevel.coerceIn(0f, 1f)
        currentLevel = clamped
        onLevelChanged(clamped)
    }
}

/**
 * Safe Spanish TextToSpeech wrapper with silent fallback when TTS is unavailable.
 * Drives open/closed mouth callbacks cleanly tied to active audio playback state
 * and exposes an AudioLevelProvider hook ready for real Visualizer/Analyser volume RMS.
 */
class TonnyTtsManager(
    context: Context,
    private val onSpeakingStarted: () -> Unit,
    private val onSpeakingFinished: () -> Unit,
    private val onAvailabilityChanged: (Boolean) -> Unit,
    onAudioLevelChanged: (Float) -> Unit = {}
) {
    private val mainHandler = Handler(Looper.getMainLooper())
    private var tts: TextToSpeech? = null
    private var isReady: Boolean = false
    private var isMuted: Boolean = false

    val audioLevelProvider: AudioLevelProvider = ToggleAudioLevelProvider(onAudioLevelChanged)

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val locale = Locale("es", "CO")
                    val langResult = tts?.setLanguage(locale)
                    if (langResult == TextToSpeech.LANG_MISSING_DATA || langResult == TextToSpeech.LANG_NOT_SUPPORTED) {
                        val fallback = tts?.setLanguage(Locale("es", "ES"))
                        isReady = fallback != TextToSpeech.LANG_MISSING_DATA && fallback != TextToSpeech.LANG_NOT_SUPPORTED
                    } else {
                        isReady = true
                    }
                    tts?.setSpeechRate(1.02f)
                    tts?.setPitch(1.0f)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            mainHandler.post {
                                audioLevelProvider.updateSimulatedSpeaking(true)
                                onSpeakingStarted()
                            }
                        }

                        override fun onDone(utteranceId: String?) {
                            mainHandler.post {
                                audioLevelProvider.updateSimulatedSpeaking(false)
                                onSpeakingFinished()
                            }
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            mainHandler.post {
                                audioLevelProvider.updateSimulatedSpeaking(false)
                                onSpeakingFinished()
                            }
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            mainHandler.post {
                                audioLevelProvider.updateSimulatedSpeaking(false)
                                onSpeakingFinished()
                            }
                        }
                    })
                    mainHandler.post { onAvailabilityChanged(isReady) }
                } else {
                    isReady = false
                    mainHandler.post { onAvailabilityChanged(false) }
                }
            }
        }.onFailure {
            isReady = false
            onAvailabilityChanged(false)
        }
    }

    fun setMuted(muted: Boolean) {
        isMuted = muted
        if (muted) stop()
    }

    /**
     * Speaks the text if TTS is supported and unmuted.
     * Returns true if real TTS started, or false so the caller can gracefully
     * fall back to a brief silent speaking simulation without breaking chat.
     */
    fun speak(text: String): Boolean {
        val clean = text.trim()
        if (clean.isEmpty() || isMuted) return false
        val engine = tts
        if (!isReady || engine == null) return false
        return runCatching {
            val id = "tonny-${UUID.randomUUID()}"
            val result = engine.speak(clean, TextToSpeech.QUEUE_FLUSH, null, id)
            result == TextToSpeech.SUCCESS
        }.getOrDefault(false)
    }

    fun stop() {
        runCatching { tts?.stop() }
        audioLevelProvider.updateSimulatedSpeaking(false)
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
        audioLevelProvider.updateSimulatedSpeaking(false)
    }
}
