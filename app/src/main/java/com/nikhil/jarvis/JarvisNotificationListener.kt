package com.nikhil.jarvis

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Notifications padhta hai, important (OTP/bank/UPI/VIP keywords) pehchanta hai. */
class JarvisNotificationListener : NotificationListenerService() {
    companion object {
        @Volatile var connected = false
        private var lastAlert = 0L
        private val otp = Regex("\\b(otp|one[- ]time password|verification code|passcode)\\b", RegexOption.IGNORE_CASE)
        private val money = Regex(
            "(debited|credited|\\bupi\\b|a/c|acct|\\btxn\\b|transaction|fraud|suspicious|blocked|₹|\\brs\\.?\\s?\\d|\\binr\\b)",
            RegexOption.IGNORE_CASE
        )
        private val msgPkgs = setOf(
            "com.whatsapp", "com.whatsapp.w4b", "org.telegram.messenger",
            "com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms"
        )
    }

    override fun onListenerConnected() { connected = true }
    override fun onListenerDisconnected() { connected = false }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        try {
            if (sbn.packageName == packageName) return
            val n = sbn.notification
            if ((n.flags and Notification.FLAG_GROUP_SUMMARY) != 0) return
            if ((n.flags and Notification.FLAG_ONGOING_EVENT) != 0) return
            val ex = n.extras
            val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString() ?: ""
            val text = (ex.getCharSequence(Notification.EXTRA_BIG_TEXT)
                ?: ex.getCharSequence(Notification.EXTRA_TEXT))?.toString() ?: ""
            if (text.isBlank()) return

            val all = "$title $text"
            val vip = Prefs.get(this, "vip").split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }
            val kind = when {
                otp.containsMatchIn(all) -> "otp"
                money.containsMatchIn(all) -> "money"
                vip.any { all.lowercase().contains(it) } -> "vip"
                else -> null
            }
            val messaging = n.category == Notification.CATEGORY_MESSAGE || sbn.packageName in msgPkgs
            val reply = n.actions?.firstOrNull { it.remoteInputs?.isNotEmpty() == true }
            NotifStore.add(Note(sbn.packageName, title, text, System.currentTimeMillis(), kind, messaging, reply))

            if (kind != null) {
                val now = System.currentTimeMillis()
                if (now - lastAlert > 20_000) {
                    lastAlert = now
                    val msg = when (kind) {
                        "otp" -> "Nikhil, ek OTP aaya hai. Sunna ho to bolo, alert padho."
                        "money" -> "Ek bank ya payment alert aaya hai. Sunna ho to bolo, alert padho."
                        else -> "Ek zaroori notification aaya hai, $title ki taraf se."
                    }
                    JarvisService.instance?.speakAlert(msg)
                }
            }
        } catch (_: Exception) {}
    }
}
