package com.nikhil.jarvis

import android.content.Context
import android.provider.Telephony

/** SMS inbox se padhta hai (READ_SMS permission chahiye). */
object SmsReader {
    data class Sms(val from: String, val body: String, val date: Long)

    fun latest(ctx: Context, n: Int): List<Sms> {
        val out = ArrayList<Sms>()
        ctx.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            arrayOf(Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE),
            null, null, "${Telephony.Sms.DATE} DESC"
        )?.use { c ->
            while (c.moveToNext() && out.size < n) {
                out.add(Sms(c.getString(0) ?: "", c.getString(1) ?: "", c.getLong(2)))
            }
        }
        return out
    }

    private val otpRegex = Regex("(?<!\\d)\\d{4,8}(?!\\d)")

    /** Haal ke messages mein sabse naya OTP wala message aur uska code. */
    fun latestOtp(ctx: Context): Pair<Sms, String>? {
        for (s in latest(ctx, 15)) {
            val b = s.body.lowercase()
            if (b.contains("otp") || b.contains("code") || b.contains("verification") ||
                b.contains("one time") || b.contains("pin")
            ) {
                otpRegex.find(s.body)?.let { return s to it.value }
            }
        }
        return null
    }
}