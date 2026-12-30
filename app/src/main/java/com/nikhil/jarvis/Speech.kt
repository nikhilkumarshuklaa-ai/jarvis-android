package com.nikhil.jarvis

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import java.util.Locale
import java.util.UUID

/** Speech-to-text (SpeechRecognizer) aur Text-to-speech (TextToSpeech). */
class Speech(context: Context) {
    private val ctx = context.applicationContext
    private val main = Handler(Looper.getMainLooper())
    private var ready = false
    private val callbacks = HashMap<String, () -> Unit>()
    private var rec: SpeechRecognizer? = null
    private lateinit var tts: TextToSpeech

    init {
        tts = TextToSpeech(ctx) { status ->
            ready = status == TextToSpeech.SUCCESS
            if (ready) {
                tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {}
                    override fun onDone(utteranceId: String?) { finish(utteranceId) }
                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) { finish(utteranceId) }
                })
            }
        }
    }

    private fun finish(id: String?) {
        main.post { id?.let { callbacks.remove(it)?.invoke() } }
    }

    private fun clean(t: String) = t.replace(Regex("[*#`_]"), " ").take(3500)

    fun speak(text: String, done: () -> Unit) {
        main.post {
            if (!ready) { done(); return@post }
            val c = clean(text)
            val id = UUID.randomUUID().toString()
            callbacks[id] = done
            val hindi = c.any { it in '\u0900'..'\u097F' }
            tts.language = if (hindi) Locale("hi", "IN") else Locale("en", "IN")
            val want = if (hindi) "hi" else "en"
            try {
                tts.voices?.filter { it.locale.language == want }
                    ?.maxByOrNull { it.quality }
                    ?.let { tts.voice = it }
            } catch (_: Exception) {}
            tts.setSpeechRate(0.95f)
            tts.setPitch(1.0f)
            if (tts.speak(c, TextToSpeech.QUEUE_FLUSH, null, id) != TextToSpeech.SUCCESS) finish(id)
        }
    }

    fun stopSpeaking() { main.post { try { tts.stop() } catch (_: Exception) {} } }

    /** Ek baar sunta hai. Result null ho to kuch suna nahi / error. */
    fun listen(done: (String?) -> Unit) {
        main.post {
            if (!SpeechRecognizer.isRecognitionAvailable(ctx)) { done(null); return@post }
            rec?.destroy()
            val r = SpeechRecognizer.createSpeechRecognizer(ctx)
            rec = r
            var finished = false
            fun complete(s: String?) {
                if (finished) return
                finished = true
                main.post { try { r.destroy() } catch (_: Exception) {} }
                if (rec === r) rec = null
                done(s)
            }
            r.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(p: Bundle?) {}
                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(v: Float) {}
                override fun onBufferReceived(b: ByteArray?) {}
                override fun onEndOfSpeech() {}
                override fun onError(error: Int) { complete(null) }
                override fun onResults(b: Bundle?) {
                    complete(b?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull())
                }
                override fun onPartialResults(b: Bundle?) {}
                override fun onEvent(t: Int, b: Bundle?) {}
            })
            val lang = Prefs.get(ctx, "lang").ifBlank { "hi-IN" }
            val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, lang)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1500L)
            }
            r.startListening(i)
        }
    }

    fun shutdown() {
        main.post {
            try { rec?.destroy() } catch (_: Exception) {}
            try { tts.stop(); tts.shutdown() } catch (_: Exception) {}
        }
    }
}
