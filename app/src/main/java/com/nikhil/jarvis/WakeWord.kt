package com.nikhil.jarvis

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.util.Log
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * Offline wake word (Vosk). Sirf "jarvis" shabd pakadta hai.
 * Pehli baar model download hota hai (~40 MB), phir offline.
 */
class WakeWord(private val ctx: Context, private val onWake: () -> Unit) {
    companion object {
        private const val TAG = "WakeWord"
        private const val MODEL_URL =
            "https://alphacephei.com/vosk/models/vosk-model-small-en-us-0.15.zip"
        private const val MODEL_DIR = "vosk-model"
    }

    var onStatus: ((String) -> Unit)? = null

    private var model: Model? = null
    private var service: SpeechService? = null
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var preparing = false
    @Volatile private var wanted = false
    private var lastWake = 0L

    private fun say(msg: String) {
        Log.i(TAG, msg)
        onStatus?.let { cb -> main.post { cb(msg) } }
    }

    /** Return: null = chalu ho gaya (ya model ban raha hai), warna error message. */
    fun start(): String? {
        wanted = true
        if (service != null) return null
        if (model != null) return listen()
        if (preparing) return null
        preparing = true
        Thread {
            try {
                val dir = File(ctx.filesDir, MODEL_DIR)
                if (!File(dir, "ready").exists()) {
                    say("Wake word model download ho raha hai (pehli baar, internet chahiye)")
                    downloadModel(dir)
                }
                model = Model(dir.absolutePath)
                if (wanted) {
                    val err = listen()
                    if (err != null) say(err) else say("Wake word chalu: 'Jarvis' bolo")
                }
            } catch (e: Exception) {
                Log.e(TAG, "model error", e)
                say("Wake word error: ${e.message}")
            } finally {
                preparing = false
            }
        }.start()
        return null
    }

    private fun listen(): String? {
        return try {
            val m = model ?: return "Wake word model ready nahi hai"
            val rec = Recognizer(m, 16000.0f, "[\"jarvis\", \"[unk]\"]")
            val s = SpeechService(rec, 16000.0f)
            s.startListening(listener)
            service = s
            null
        } catch (e: Exception) {
            "Wake word error: ${e.message}"
        }
    }

    private val listener = object : RecognitionListener {
        override fun onPartialResult(hypothesis: String?) = check(hypothesis, "partial")
        override fun onResult(hypothesis: String?) = check(hypothesis, "text")
        override fun onFinalResult(hypothesis: String?) = check(hypothesis, "text")
        override fun onError(exception: Exception?) {
            Log.e(TAG, "vosk error", exception)
            say("Wake word error: ${exception?.message}")
        }
        override fun onTimeout() {}
    }

    private fun check(json: String?, key: String) {
        if (json == null) return
        val text = try { JSONObject(json).optString(key, "") } catch (e: Exception) { "" }
        if (text.contains("jarvis")) {
            val now = System.currentTimeMillis()
            if (now - lastWake > 3000) {
                lastWake = now
                main.post { onWake() }
            }
        }
    }

    fun stop() {
        wanted = false
        try { service?.stop() } catch (_: Exception) {}
        try { service?.shutdown() } catch (_: Exception) {}
        service = null
    }

    private fun downloadModel(dir: File) {
        dir.deleteRecursively()
        dir.mkdirs()
        val zip = File(ctx.cacheDir, "vosk-model.zip")
        val conn = URL(MODEL_URL).openConnection() as HttpURLConnection
        conn.connectTimeout = 15000
        conn.readTimeout = 30000
        try {
            if (conn.responseCode != 200) throw Exception("Download fail: HTTP ${conn.responseCode}")
            conn.inputStream.use { i -> zip.outputStream().use { o -> i.copyTo(o) } }
        } finally {
            conn.disconnect()
        }
        val root = dir.canonicalPath
        ZipInputStream(zip.inputStream()).use { zin ->
            var e = zin.nextEntry
            while (e != null) {
                val rel = e.name.substringAfter('/', "")
                if (rel.isNotEmpty()) {
                    val out = File(dir, rel)
                    if (!out.canonicalPath.startsWith(root)) throw Exception("Bad zip entry")
                    if (e.isDirectory) out.mkdirs()
                    else {
                        out.parentFile?.mkdirs()
                        out.outputStream().use { o -> zin.copyTo(o) }
                    }
                }
                e = zin.nextEntry
            }
        }
        zip.delete()
        File(dir, "ready").writeText("ok")
    }
}
