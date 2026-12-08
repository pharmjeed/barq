package com.pharmjeed.barq.audio

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

/**
 * System Arabic TTS (spec §7: Android TextToSpeech Locale("ar")). If no Arabic voice exists nothing is spoken and
 * the text stays on screen.
 */
class Speech(context: Context) : TextToSpeech.OnInitListener {
    private var tts: TextToSpeech? = null
    @Volatile
    private var ready = false
    @Volatile
    var hasArabic = false
        private set
    private var pending: String? = null
    private var counter = 0

    init {
        tts = try {
            TextToSpeech(context.applicationContext, this)
        } catch (e: Exception) {
            null
        }
    }

    override fun onInit(status: Int) {
        val engine = tts
        if (status != TextToSpeech.SUCCESS || engine == null) return
        val result = try {
            engine.setLanguage(Locale("ar"))
        } catch (e: Exception) {
            TextToSpeech.LANG_NOT_SUPPORTED
        }
        hasArabic = result != TextToSpeech.LANG_MISSING_DATA && result != TextToSpeech.LANG_NOT_SUPPORTED
        try {
            engine.setSpeechRate(0.9f)
        } catch (e: Exception) {
            // keep the default rate
        }
        ready = true
        val p = pending
        pending = null
        if (p != null) speak(p)
    }

    /** Speaks [text]; with [queue] it is spoken after what is already being said. */
    fun speak(text: String, queue: Boolean = false) {
        if (text.isBlank()) return
        if (!ready) {
            val p = pending
            pending = if (queue && p != null) "$p. $text" else text
            return
        }
        if (!hasArabic) return
        try {
            counter += 1
            val mode = if (queue) TextToSpeech.QUEUE_ADD else TextToSpeech.QUEUE_FLUSH
            tts?.speak(text, mode, null, "barq-$counter")
        } catch (e: Exception) {
            // speech is optional: the text is always shown
        }
    }

    fun stop() {
        pending = null
        try {
            tts?.stop()
        } catch (e: Exception) {
            // ignore
        }
    }

    fun shutdown() {
        try {
            tts?.shutdown()
        } catch (e: Exception) {
            // ignore
        }
        tts = null
        ready = false
    }
}
