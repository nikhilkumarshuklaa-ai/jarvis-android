package com.nikhil.jarvis

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

/**
 * Android 14 microphone foreground service ko boot se seedha start hone nahi deta.
 * Isliye boot par ek notification aata hai: tap karo to JARVIS khulta hai.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        if (i.action != Intent.ACTION_BOOT_COMPLETED) return
        if (Prefs.get(c, "enabled") != "1") return
        JarvisService.ensureChannel(c)
        val pi = PendingIntent.getActivity(
            c, 0, Intent(c, MainActivity::class.java).putExtra("autostart", true),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val n = NotificationCompat.Builder(c, JarvisService.CHANNEL)
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setContentTitle("JARVIS band hai")
            .setContentText("Phone restart hua. Tap karke JARVIS dobara chalu karo.")
            .setContentIntent(pi).setAutoCancel(true).build()
        try { NotificationManagerCompat.from(c).notify(2, n) } catch (_: SecurityException) {}
    }
}
