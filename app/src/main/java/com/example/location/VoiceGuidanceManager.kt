package com.example.location

import android.content.Context
import android.media.AudioAttributes
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceGuidanceManager(context: Context) {
    private var tts: TextToSpeech? = null
    private var isReady = false
    private var lastSpokenKey: String? = null
    private var lastSpokenAtMs: Long = 0L
    private var currentSpeechRate: Float = 1.05f

    init {
        tts = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val idLocale = Locale.Builder().setLanguage("id").setRegion("ID").build()
                val res = tts?.setLanguage(idLocale)
                if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                    tts?.setLanguage(Locale.getDefault())
                }
                tts?.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build()
                )
                tts?.setSpeechRate(currentSpeechRate)
                isReady = true
            }
        }
    }

    fun speak(
        text: String,
        dedupeKey: String? = null,
        enabled: Boolean = true,
        speechRate: Float = 1.05f
    ) {
        if (!enabled || !isReady) return
        val clampedRate = speechRate.coerceIn(0.8f, 1.4f)
        if (kotlin.math.abs(clampedRate - currentSpeechRate) > 0.01f) {
            currentSpeechRate = clampedRate
            tts?.setSpeechRate(clampedRate)
        }
        val now = System.currentTimeMillis()
        if (dedupeKey != null && dedupeKey == lastSpokenKey && (now - lastSpokenAtMs) < 9000L) {
            return
        }
        lastSpokenKey = dedupeKey
        lastSpokenAtMs = now
        tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, dedupeKey ?: "veloway_tts")
    }

    fun shutdown() {
        tts?.stop()
        tts?.shutdown()
        tts = null
        isReady = false
    }
}
