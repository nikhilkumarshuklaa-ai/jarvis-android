package com.nikhil.jarvis

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.ResolveInfo
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import android.provider.Settings
import android.telecom.TelecomManager
import android.telephony.SmsManager

/**
 * Command engine: pehle local rules (fast, offline), baaki sab Claude ko jaata hai.
 * Risky kaam (call, SMS, reply, memory delete) hamesha "haan/nahi" confirmation maangte hain.
 */
class Router(c: Context) {
    private val ctx: Context = c.applicationContext
    private val mem = Memory.get(ctx)
    private val main = Handler(Looper.getMainLooper())

    private var pending: (() -> String)? = null
    @Volatile var stopRequested = false
    val hasPending: Boolean get() = pending != null

    // Devanagari -> Roman (token level), taaki Hindi voice commands bhi match ho.
    private val deva = mapOf(
        "खोलो" to "kholo", "खोल" to "khol", "चालू" to "chalu", "बंद" to "band", "कॉल" to "call",
        "कोल" to "call", "फोन" to "phone", "मैसेज" to "message", "मेसेज" to "message",
        "भेजो" to "bhejo", "भेज" to "bhej", "यूट्यूब" to "youtube", "फ्लैशलाइट" to "flashlight",
        "टॉर्च" to "torch", "वाईफाई" to "wifi", "वाई-फाई" to "wifi", "चलाओ" to "chalao",
        "बजाओ" to "bajao", "जलाओ" to "jalao", "बुझाओ" to "bujhao", "पढ़ो" to "padho",
        "हाँ" to "haan", "हां" to "haan", "नहीं" to "nahi", "को" to "ko", "में" to "mein",
        "पर" to "par", "पे" to "pe", "करो" to "karo", "कर" to "kar", "दो" to "do", "ओपन" to "open",
        "सेटिंग" to "settings", "सेटिंग्स" to "settings", "वॉल्यूम" to "volume", "बढ़ाओ" to "badhao",
        "घटाओ" to "ghatao", "कम" to "kam", "याद" to "yaad", "रखो" to "rakho", "भूल" to "bhool",
        "जाओ" to "jao", "जा" to "ja", "हो" to "ho", "खबर" to "khabar", "रिप्लाई" to "reply",
        "जवाब" to "jawab", "ब्लूटूथ" to "bluetooth", "नोटिफिकेशन" to "notification",
        "व्हाट्सएप" to "whatsapp", "व्हाट्सऐप" to "whatsapp", "वाट्सएप" to "whatsapp",
        "क्रोम" to "chrome", "कैमरा" to "camera", "गैलरी" to "gallery", "जीमेल" to "gmail",
        "गूगल" to "google", "मैप्स" to "maps", "इंस्टाग्राम" to "instagram", "फेसबुक" to "facebook",
        "टेलीग्राम" to "telegram", "सो" to "so", "सुनना" to "sunna", "बैक" to "back", "होम" to "home"
    )

    private fun norm(s: String): String =
        s.lowercase().trim().replace(Regex("[?!।,]"), " ").split(Regex("\\s+"))
            .joinToString(" ") { deva[it] ?: it }.trim()

    private fun has(t: String, vararg w: String) = w.any { t.contains(it) }

    fun process(raw: String): String {
        mem.logTurn("user", raw)
        val reply = try { route(raw, norm(raw)) } catch (e: Exception) { "Maaf karna, kuch gadbad hui: ${e.message}" }
        mem.logTurn("jarvis", reply)
        return reply
    }

    private fun done(tag: String, reply: String): String { mem.bump(tag); return reply }

    private fun route(raw: String, t: String): String {
        // 1) Pending confirmation
        pending?.let { p ->
            pending = null
            return when {
                Regex("\\b(no|nahi|nahin|cancel|mat|ruko|stop)\\b").containsMatchIn(t) -> "Theek hai, cancel kar diya."
                Regex("\\b(yes|yeah|haan|han|ha|ok|okay|confirm|karo|kar do|bhej do|sure|send)\\b").containsMatchIn(t) -> p()
                else -> "Mujhe samajh nahi aaya, isliye maine action cancel kar diya."
            }
        }

        // 2) Creator identity (hamesha fixed)
        if (Regex(
                "who (created|made|developed|built|owns)|your (creator|owner|maker)|whose assistant|" +
                    "kisne (banaya|bnaya|banai)|(tumhe|tujhe|aapko|tumko) kisne|" +
                    "(tera|tumhara|aapka) (creator|malik|owner)|(kiska|kis ka) assistant"
            ).containsMatchIn(t)
        ) return Identity.CREATOR_ANSWER

        // 3) Listening band
        if (has(t, "stop listening", "listening band", "band ho ja", "so ja", "go to sleep", "shut down jarvis")) {
            stopRequested = true
            return "Theek hai Nikhil, main listening band kar raha hoon. Dobara shuru karne ke liye app kholna."
        }

        // 4) Memory control
        Regex("^(?:remember|yaad rakh\\w*)\\s+(?:that\\s+|ki\\s+)?(.+)$").find(t)?.let {
            val f = it.groupValues[1]
            mem.remember(f)
            return done("remember", "Theek hai, yaad rakh liya: $f.")
        }
        if (has(t, "what do you remember", "kya yaad hai", "tumhe kya yaad")) {
            val f = mem.facts()
            return if (f.isEmpty()) "Abhi mujhe aapne kuch yaad rakhne ko nahi kaha." else "Mujhe ye yaad hai: " + f.joinToString(". ")
        }
        Regex("^(?:forget|bhool ja\\w*|bhool)\\s+(.+)$").find(t)?.let {
            val rest = it.groupValues[1]
            if (Regex("\\b(everything|all|sab|sabkuch)\\b").containsMatchIn(rest)) {
                pending = { mem.clearAll(); NotifStore.clear(); "Sab kuch bhula diya. Memory khaali hai." }
                return "Pakka saari memory delete kar doon? Haan ya nahi bolo."
            }
            val n = mem.forget(rest)
            return if (n > 0) "Theek hai, $n baat bhula di." else "Mujhe aisi koi baat yaad nahi thi."
        }

        // 5) Phone controls
        if (has(t, "flashlight", "torch", "flash light")) {
            val on = !Regex("\\b(off|band|bujha\\w*|bujhao|stop)\\b").containsMatchIn(t)
            return done("flashlight", torch(on))
        }
        if (has(t, "volume")) {
            val up = has(t, "up", "badhao", "badha", "increase", "zyada", "tez")
            val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            repeat(3) {
                am.adjustStreamVolume(
                    AudioManager.STREAM_MUSIC,
                    if (up) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER,
                    AudioManager.FLAG_SHOW_UI
                )
            }
            return done("volume", if (up) "Volume badha diya." else "Volume kam kar diya.")
        }
        if (has(t, "wifi", "wi-fi")) {
            val ok = launch(Intent(Settings.Panel.ACTION_INTERNET_CONNECTIVITY))
            return done("wifi", if (ok) "Android seedha Wi-Fi on off karne nahi deta. Maine Wi-Fi panel khol diya hai, wahan tap kar do." else "Wi-Fi panel nahi khul paya.")
        }
        if (has(t, "bluetooth")) {
            return done("bluetooth", if (launch(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))) "Bluetooth settings khol di." else "Settings nahi khuli.")
        }
        if (has(t, "settings")) {
            val i = when {
                has(t, "battery") -> Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS)
                has(t, "display", "brightness") -> Intent(Settings.ACTION_DISPLAY_SETTINGS)
                has(t, "sound") -> Intent(Settings.ACTION_SOUND_SETTINGS)
                has(t, "app") -> Intent(Settings.ACTION_APPLICATION_SETTINGS)
                else -> Intent(Settings.ACTION_SETTINGS)
            }
            return done("settings", if (launch(i)) "Settings khol di." else "Settings nahi khuli. Display over other apps permission on karo.")
        }

        // 6) Screen navigation (Accessibility)
        val acc = JarvisAccessibilityService.instance
        val accMsg = "Pehle Accessibility mein JARVIS Screen Control on karo."
        if (t == "back" || has(t, "peeche jao", "wapas jao", "go back")) return done("nav", if (acc == null) accMsg else { acc.back(); "Peeche aa gaya." })
        if (has(t, "go home", "home screen", "home jao", "home par jao")) return done("nav", if (acc == null) accMsg else { acc.home(); "Home par aa gaya." })
        if (has(t, "recent apps", "recents")) return done("nav", if (acc == null) accMsg else { acc.recents(); "Recent apps dikha diye." })
        if (has(t, "scroll down", "niche scroll", "neeche scroll")) return done("nav", if (acc == null) accMsg else if (acc.scroll(true)) "Scroll kar diya." else "Scroll karne layak kuch nahi mila.")
        if (has(t, "scroll up", "upar scroll")) return done("nav", if (acc == null) accMsg else if (acc.scroll(false)) "Upar scroll kar diya." else "Scroll karne layak kuch nahi mila.")
        Regex("^(?:click|tap|press|dabao)\\s+(?:on\\s+)?(.+)$").find(t)?.let {
            val target = it.groupValues[1]
            return done("nav", if (acc == null) accMsg else if (acc.clickText(target)) "$target daba diya." else "Screen par $target nahi mila.")
        }
        Regex("^type\\s+(.+)$").find(raw.lowercase().trim())?.let {
            return if (acc == null) accMsg else if (acc.typeText(it.groupValues[1])) "Likh diya." else "Koi text box select nahi hai."
        }

        // 7) YouTube
        if (has(t, "youtube")) {
            val stop = setOf(
                "play", "chalao", "chala", "do", "bajao", "baja", "on", "pe", "par", "me", "mein", "youtube",
                "open", "kholo", "khol", "search", "karo", "the", "a", "video", "song", "gana", "gaana",
                "ka", "ki", "ke", "ko", "jarvis", "please", "kar"
            )
            val q = t.split(" ").filter { it !in stop }.joinToString(" ").trim()
            if (q.isEmpty()) return done("youtube", openApp("youtube"))
            val url = Uri.parse("https://www.youtube.com/results?search_query=" + Uri.encode(q))
            val i = Intent(Intent.ACTION_VIEW, url).setPackage("com.google.android.youtube")
            val ok = launch(i) || launch(Intent(Intent.ACTION_VIEW, url))
            if (ok) main.postDelayed({ JarvisAccessibilityService.instance?.clickPlayFirstVideo() }, 4500)
            return done("youtube", if (ok) "YouTube par $q dhoondh raha hoon." else "YouTube nahi khul paya.")
        }

        // 8) Calls
        if (has(t, "call") && has(t, "end", "cut", "disconnect", "kaat", "band")) return done("call", endCall())
        if (has(t, "call") && has(t, "answer", "pick", "utha", "receive", "uthao")) return done("call", answerCall())
        if (has(t, "who is calling", "who's calling", "kaun call", "kiska call")) {
            val w = CallReceiver.lastCaller
            return if (w == null) "Mujhe abhi kisi incoming call ka number nahi mila. READ_CALL_LOG permission check karo." else "Last call $w ka tha."
        }
        val callName = Regex("^call\\s+(.+)$").find(t)?.groupValues?.get(1)
            ?: Regex("^(.+?)\\s+ko\\s+(?:call|phone)\\s+(?:karo|kar do|kardo|lagao|laga do)$").find(t)?.groupValues?.get(1)
        if (callName != null) {
            val name = callName.replace("please", "").trim()
            val c = findContact(name) ?: return "$name naam ka contact nahi mila."
            pending = {
                if (launch(Intent(Intent.ACTION_CALL, Uri.parse("tel:" + Uri.encode(c.second))))) done("call", "Call laga raha hoon.")
                else "Call nahi lag paya. Phone permission check karo."
            }
            return "${c.first} ko call karun? Haan ya nahi?"
        }

        // 9) SMS / reply
        val sms = Regex("^send (?:an? )?(?:sms|message|text) to (\\w+)(?: saying| that| with)? (.+)$").find(t)
            ?: Regex("^(\\w+) ko (?:sms |text )?message (?:bhejo|bhej do|karo|kar do|send karo)(?: ki| ke)? (.+)$").find(t)
        if (sms != null) {
            val name = sms.groupValues[1]; val msg = sms.groupValues[2]
            val c = findContact(name) ?: return "$name naam ka contact nahi mila."
            pending = { sendSms(c.second, msg) }
            return "${c.first} ko ye SMS bhejun: $msg. Haan ya nahi?"
        }
        Regex("^(?:reply|jawab do|jawab de|jawab)(?: karo)?(?: that| ki| ke)?\\s+(.+)$").find(t)?.let {
            val msg = it.groupValues[1]
            val n = NotifStore.latestMessage()?.takeIf { x -> x.reply != null }
                ?: return "Reply karne layak koi message notification nahi mila. Notification access on hai?"
            pending = { if (NotifStore.reply(ctx, n, msg)) done("reply", "Reply bhej diya.") else "Reply nahi ja paya." }
            return "${n.title} ko ye reply bhejun: $msg. Haan ya nahi?"
        }

        // 9b) SMS inbox padhna / OTP batana
        run {
            val both = t + " " + raw.lowercase()
            val wantOtp = has(both, "otp", "ओटीपी", "ओ टी पी")
            val ask = has(
                both, "kya", "क्या", "padho", "padh", "पढ़", "bata", "बता", "read", "dekho", "देख",
                "likha", "लिखा", "aaya", "आया", "latest", "last", "naya", "नया", "recent", "रिसेंट"
            )
            val smsWord = has(both, "sms", "message", "msg", "मैसेज", "मेसेज")
            val notSms = has(both, "whatsapp", "व्हाट्सएप", "व्हाट्सऐप", "वाट्सएप", "bhejo", "भेजो", "send")
            if (wantOtp && ask) return done("otp", readOtp())
            if (smsWord && ask && !notSms) return done("read_sms", readLatestSms())
        }

        // 10) Read / summarize notifications
        if (has(t, "alert padho", "otp padho", "read otp", "read alert", "important padho")) {
            val n = NotifStore.latestImportant() ?: return "Koi important alert nahi mila."
            return "${n.title}: ${n.text}. Dhyan rakhna, ye sensitive hai."
        }
        if (has(t, "padho", "padh", "read") && has(t, "message", "msg", "sms", "whatsapp")) {
            if (!JarvisNotificationListener.connected) return "Pehle Notification access on karo."
            val n = NotifStore.latestMessage() ?: return "Koi naya message nahi mila."
            return done("read_msg", "${n.title} ne bheja: ${n.text}")
        }
        if (has(t, "summar", "saransh") && has(t, "message", "notification")) {
            if (!JarvisNotificationListener.connected) return "Pehle Notification access on karo."
            val items = NotifStore.recent(8)
            if (items.isEmpty()) return "Abhi koi notification nahi hai."
            val txt = items.joinToString("\n") { n -> if (n.kind != null) "[sensitive alert hidden]" else "${n.title}: ${n.text}" }
            return Brain.ask(ctx, "Ye meri recent notifications hain. Chhota saar do aur batao kya zaroori hai:\n$txt")
        }
        if (has(t, "important") && has(t, "notification", "alert", "aaya")) {
            val c = NotifStore.importantCount()
            return if (c == 0) "Koi important alert nahi hai." else "$c important alert hain. Sunne ke liye bolo, alert padho."
        }

        // 11) Email (is version mein nahi)
        if (has(t, "email", "e-mail", "gmail", "inbox")) {
            return "Email module is version mein nahi hai. Gmail ke liye Google login setup chahiye. Wo agla part hai."
        }

        // 12) Open app
        Regex("^(?:open|launch|start|kholo|khol do|khol)\\s+(.+)$").find(t)?.let {
            return done("open_app", openApp(it.groupValues[1].removeSuffix(" app").trim()))
        }
        Regex("^(.+?)\\s+(?:kholo|khol do|khol|open karo|open kar do|chalu karo|chalao)$").find(t)?.let {
            return done("open_app", openApp(it.groupValues[1].removeSuffix(" app").trim()))
        }

        // 13) Research (internet)
        if (has(t, "research", "search", "dhundo", "dhoondo", "news", "khabar", "latest", "internet")) {
            return Brain.ask(ctx, raw, research = true)
        }

        // 14) Baaki sab: friend + analysis
        return Brain.ask(ctx, raw)
    }

    // ---------- SMS padhna ----------
    private fun spoken(code: String) = code.toCharArray().joinToString(" ")

    private fun readOtp(): String = try {
        val r = SmsReader.latestOtp(ctx)
        if (r == null) {
            "Haal ke messages mein koi OTP nahi mila."
        } else {
            val mins = (System.currentTimeMillis() - r.first.date) / 60000
            "${r.first.from} se OTP aaya hai: ${spoken(r.second)}. Ye $mins minute pehle aaya tha. Kisi ko batana mat."
        }
    } catch (e: SecurityException) {
        "SMS padhne ki permission nahi hai. App mein Basic permissions dobara allow karo."
    } catch (e: Exception) { "SMS padh nahi paya: ${e.message}" }

    private fun readLatestSms(): String = try {
        val l = SmsReader.latest(ctx, 1)
        if (l.isEmpty()) "Inbox mein koi message nahi mila."
        else "${l[0].from} ne bheja: ${l[0].body.take(300)}"
    } catch (e: SecurityException) {
        "SMS padhne ki permission nahi hai. App mein Basic permissions dobara allow karo."
    } catch (e: Exception) { "SMS padh nahi paya: ${e.message}" }

    // ---------- helpers ----------
    private fun launch(i: Intent): Boolean = try {
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK); ctx.startActivity(i); true
    } catch (e: Exception) { false }

    private fun torch(on: Boolean): String = try {
        val cm = ctx.getSystemService(Context.CAMERA_SERVICE) as CameraManager
        val id = cm.cameraIdList.firstOrNull {
            val c = cm.getCameraCharacteristics(it)
            c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true &&
                c.get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
        }
        if (id == null) "Is phone mein flashlight nahi mili."
        else { cm.setTorchMode(id, on); if (on) "Flashlight on kar di." else "Flashlight band kar di." }
    } catch (e: Exception) { "Flashlight control nahi ho paya: ${e.message}" }

    private fun openApp(name: String): String {
        val q = name.trim().lowercase()
        if (q.isEmpty()) return "Kaunsa app kholun?"
        val pm = ctx.packageManager
        val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
        fun label(r: ResolveInfo) = r.loadLabel(pm).toString().lowercase()
        val m = apps.firstOrNull { label(it) == q }
            ?: apps.firstOrNull { label(it).contains(q) }
            ?: apps.firstOrNull { label(it).length > 2 && q.contains(label(it)) }
            ?: return "$name naam ka app nahi mila."
        val i = pm.getLaunchIntentForPackage(m.activityInfo.packageName) ?: return "App launch nahi ho paya."
        return if (launch(i)) "${label(m)} khol raha hoon." else "App khol nahi paya. Display over other apps permission on karo."
    }

    private fun findContact(name: String): Pair<String, String>? = try {
        ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?", arrayOf("%$name%"), null
        )?.use { if (it.moveToFirst()) it.getString(0) to it.getString(1) else null }
    } catch (e: Exception) { null }

    @Suppress("DEPRECATION")
    private fun smsManager(): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java) else SmsManager.getDefault()

    private fun sendSms(num: String, msg: String): String = try {
        val sm = smsManager()
        sm.sendMultipartTextMessage(num, null, sm.divideMessage(msg), null, null)
        done("sms", "Message bhej diya.")
    } catch (e: SecurityException) {
        "SMS permission nahi hai. App mein permissions allow karo."
    } catch (e: Exception) { "SMS bhejne mein dikkat: ${e.message}" }

    @SuppressLint("MissingPermission")
    private fun endCall(): String = try {
        val tm = ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
        if (tm.endCall()) "Call kaat diya." else "Abhi koi active call nahi mili."
    } catch (e: SecurityException) { "Call end karne ke liye Phone (Answer calls) permission chahiye." }

    @SuppressLint("MissingPermission")
    private fun answerCall(): String = try {
        val tm = ctx.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
        tm.acceptRingingCall(); "Call utha raha hoon."
    } catch (e: SecurityException) { "Call uthane ke liye Phone (Answer calls) permission chahiye." }
}