package com.nikhil.jarvis

import ai.picovoice.porcupine.Porcupine
import ai.picovoice.porcupine.PorcupineException
import ai.picovoice.porcupine.PorcupineManager
import ai.picovoice.porcupine.PorcupineManagerCallback
import android.content.Context
import java.io.File

/**
 * Asli on-device wake word detection (Picovoice Porcupine).
 * assets/hey-jarvis.ppn ho to "Hey Jarvis"; warna built-in "Jarvis".
 */
class WakeWord(private val ctx: Context, private val onWake: () -> Unit) {
    private var mgr: PorcupineManager? = null

    private fun customPath(): String? {
        val name = "hey-jarvis.ppn"
        return try {
            if (ctx.assets.list("")?.contains(name) != true) null
            else {
                val out = File(ctx.filesDir, name)
                ctx.assets.open(name).use { i -> out.outputStream().use { o -> i.copyTo(o) } }
                out.absolutePath
            }
        } catch (e: Exception) { null }
    }

    /** Return: null = chalu ho gaya, warna error message. */
    fun start(): String? {
        val key = Prefs.get(ctx, "porcupine_key")
        if (key.isBlank()) return "Picovoice AccessKey set nahi hai"
        return try {
            stop()
            val b = PorcupineManager.Builder().setAccessKey(key).setSensitivity(0.7f)
            val custom = customPath()
            if (custom != null) b.setKeywordPath(custom) else b.setKeyword(Porcupine.BuiltInKeyword.JARVIS)
            val m = b.build(ctx, PorcupineManagerCallback { onWake() })
            m.start()
            mgr = m
            null
        } catch (e: PorcupineException) {
            "Wake word error: ${e.message}"
        } catch (e: Exception) {
            "Wake word error: ${e.message}"
        }
    }

    fun stop() {
        try { mgr?.stop() } catch (_: Exception) {}
        try { mgr?.delete() } catch (_: Exception) {}
        mgr = null
    }
}
