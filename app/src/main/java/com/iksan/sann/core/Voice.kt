package com.iksan.sann.core

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import java.util.Locale

/** Suara bawaan Android: gratis. Semua fungsi dipanggil dari main thread. */
class Voice(private val context: Context) {
    private var recognizer: SpeechRecognizer? = null
    private var ready = false
    private var tts: TextToSpeech? = null

    init {
        tts = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val r = tts?.setLanguage(Locale("id", "ID"))
                ready = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }
    }

    fun speak(text: String, rate: Float) {
        if (!ready) return
        tts?.setSpeechRate(rate)
        tts?.speak(text.replace(Regex("[*#`_]"), "").take(3500), TextToSpeech.QUEUE_FLUSH, null, "sann")
    }

    fun stopSpeaking() { tts?.stop() }

    fun listen(onListening: (Boolean) -> Unit, onText: (String) -> Unit, fail: (String) -> Unit) {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) { fail("HP ini tidak punya layanan pengenalan suara."); return }
        stopSpeaking()
        recognizer?.destroy()
        val r = SpeechRecognizer.createSpeechRecognizer(context)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) = onListening(true)
            override fun onResults(results: Bundle?) {
                onListening(false)
                val t = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                if (t.isNullOrBlank()) fail("Suara tidak terdengar jelas.") else onText(t)
            }
            override fun onError(error: Int) {
                onListening(false)
                fail(when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Suara tidak terdengar."
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Pengenalan suara butuh internet (atau unduh bahasa Indonesia offline)."
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Izin mikrofon belum diberikan."
                    else -> "Pengenalan suara gagal (kode $error)."
                })
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() = onListening(false)
            override fun onPartialResults(partialResults: Bundle?) {}
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        r.startListening(Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "id-ID"))
    }

    fun release() { recognizer?.destroy(); recognizer = null; tts?.shutdown(); tts = null }
}
