package com.nikhil.jarvis

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Foreground service (microphone type): wake word sunta hai, phir sunta-samajhta-bolta hai. */
class JarvisService : Service() {
    companion object {
        @Volatile var instance: JarvisService? = null
        @Volatile var status: String = "Band"
        const val ACTION_STOP = "com.nikhil.jarvis.STOP"
        const val CHANNEL = "jarvis_service"

        // false = bolte waqt tok nahi sakte (stable). true = earphone ke saath beech mein "Jarvis" bolke rok sakte ho.
        const val BARGE_IN = false

        fun ensureChannel(ctx: Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(NotificationChannel(CHANNEL, "JARVIS", NotificationManager.IMPORTANCE_LOW))
        }
    }

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private lateinit var speech: Speech
    private lateinit var wake: WakeWord
    private lateinit var router: Router
    private var wl: PowerManager.WakeLock? = null
    @Volatile private var busy = false
    @Volatile private var stopping = false
    @Volatile private var speaking = false
    private var speakGen = 0
    private var started = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        speech = Speech(this)
        router = Router(this)
        wake = WakeWord(this) { main.post { handleWake() } }
    }

    private fun buildNotification(): Notification {
        ensureChannel(this)
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, JarvisService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        return NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("JARVIS sun raha hai")
            .setContentText("\"Hey Jarvis\" bolo. Band karne ke liye Stop dabao.")
            .setOngoing(true).setContentIntent(open)
            .addAction(0, "Stop", stop).build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            Prefs.set(this, "enabled", "0")
            shutdown()
            return START_NOT_STICKY
        }
        try {
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(1, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
            } else startForeground(1, buildNotification())
        } catch (e: Exception) {
            status = "Service start error: ${e.message}"
            stopSelf(); return START_NOT_STICKY
        }
        if (!started) {
            started = true
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            wl = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "jarvis:wake").also { it.acquire() }
            startWake()
        }
        return START_STICKY
    }

    private fun startWake() {
        if (stopping) return
        val err = wake.start()
        status = err ?: "Sun raha hai (Hey Jarvis)"
    }

    private fun tone() {
        try { ToneGenerator(AudioManager.STREAM_MUSIC, 80).startTone(ToneGenerator.TONE_PROP_BEEP, 120) } catch (_: Exception) {}
    }

    private fun handleWake() {
        if (stopping) return
        if (speaking) {
            if (BARGE_IN) interrupt()
            return
        }
        if (busy) return
        busy = true
        wake.stop()
        tone()
        main.postDelayed({ listenTurn(0) }, 350)
    }

    /** Jarvis bol rahi thi aur tumne beech mein "Jarvis" bola: chup ho jao aur suno. */
    private fun interrupt() {
        speakGen++
        speaking = false
        wake.stop()
        speech.stopSpeaking()
        tone()
        main.postDelayed({ listenTurn(1) }, 400)
    }

    private fun listenTurn(round: Int) {
        speech.listen { text ->
            if (text.isNullOrBlank()) {
                if (round == 0) speech.speak("Kuch suna nahi. Dobara Hey Jarvis bolna.") { end() } else end()
                return@listen
            }
            scope.launch {
                val reply = router.process(text)
                main.post { speakReply(reply, round) }
            }
        }
    }

    private fun speakReply(text: String, round: Int) {
        val gen = ++speakGen
        speaking = true
        if (BARGE_IN) wake.start()
        speech.speak(text) {
            if (gen == speakGen) {
                speaking = false
                if (BARGE_IN) wake.stop()
                main.postDelayed({
                    if (gen == speakGen) afterReply(round)
                }, 250)
            }
        }
    }

    private fun afterReply(round: Int) {
        if (router.stopRequested) { shutdown(); return }
        if (router.hasPending || round < 3) listenTurn(round + 1) else end()
    }

    private fun end() {
        busy = false
        main.postDelayed({ startWake() }, 300)
    }

    /** Notification/call listener yahan se bolta hai. Busy ho to skip. */
    fun speakAlert(text: String) {
        main.post {
            if (busy || stopping) return@post
            busy = true
            wake.stop()
            speech.speak(text) { end() }
        }
    }

    private fun shutdown() {
        stopping = true
        status = "Band"
        wake.stop()
        speech.stopSpeaking()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        stopping = true
        wake.stop()
        speech.shutdown()
        scope.cancel()
        try { wl?.let { if (it.isHeld) it.release() } } catch (_: Exception) {}
        instance = null
        status = "Band"
        super.onDestroy()
    }
}