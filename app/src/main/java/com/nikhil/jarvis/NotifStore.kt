package com.nikhil.jarvis

import android.app.Notification
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.os.Bundle

/** kind: null = normal, "otp" / "money" / "vip" = important. Sirf RAM mein, disk par save nahi hota. */
data class Note(
    val pkg: String, val title: String, val text: String, val time: Long,
    val kind: String?, val messaging: Boolean, val reply: Notification.Action?
)

object NotifStore {
    private val list = ArrayList<Note>()

    @Synchronized fun add(n: Note) { list.add(n); while (list.size > 60) list.removeAt(0) }
    @Synchronized fun latestMessage(): Note? = list.lastOrNull { it.messaging && it.kind == null }
    @Synchronized fun latestImportant(): Note? = list.lastOrNull { it.kind != null }
    @Synchronized fun recent(n: Int): List<Note> = list.takeLast(n)
    @Synchronized fun importantCount(): Int = list.count { it.kind != null }
    @Synchronized fun clear() { list.clear() }

    fun reply(ctx: Context, n: Note, text: String): Boolean {
        val a = n.reply ?: return false
        val ris = a.remoteInputs ?: return false
        return try {
            val intent = Intent()
            val b = Bundle()
            for (r in ris) b.putCharSequence(r.resultKey, text)
            RemoteInput.addResultsToIntent(ris, intent, b)
            a.actionIntent.send(ctx, 0, intent)
            true
        } catch (e: Exception) { false }
    }
}
