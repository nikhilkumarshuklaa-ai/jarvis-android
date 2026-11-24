package com.nikhil.jarvis

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager

/** Incoming call par caller ka naam/number batata hai (READ_CALL_LOG + READ_CONTACTS chahiye). */
class CallReceiver : BroadcastReceiver() {
    companion object {
        @Volatile var lastCaller: String? = null
        private var lastT = 0L
    }

    override fun onReceive(c: Context, i: Intent) {
        if (i.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return
        if (i.getStringExtra(TelephonyManager.EXTRA_STATE) != TelephonyManager.EXTRA_STATE_RINGING) return
        @Suppress("DEPRECATION")
        val num = i.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)
        if (num.isNullOrBlank()) return
        val now = System.currentTimeMillis()
        if (now - lastT < 5000) return
        lastT = now
        val name = try {
            val uri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(num))
            c.contentResolver.query(uri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)
                ?.use { if (it.moveToFirst()) it.getString(0) else null }
        } catch (e: Exception) { null }
        val who = name ?: num
        lastCaller = who
        JarvisService.instance?.speakAlert("$who ka call aa raha hai. Utha doon? Hey Jarvis bolkar call utha do kaho.")
    }
}
