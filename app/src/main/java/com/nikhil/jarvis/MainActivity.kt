package com.nikhil.jarvis

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat

class MainActivity : AppCompatActivity() {
    private lateinit var status: TextView
    private lateinit var out: TextView
    private val router by lazy { Router(this) }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun LinearLayout.label(t: String, bold: Boolean = false): TextView {
        val tv = TextView(this@MainActivity).apply { text = t; textSize = if (bold) 20f else 14f; setPadding(0, dp(10), 0, dp(4)) }
        addView(tv); return tv
    }

    private fun LinearLayout.btn(t: String, onClick: () -> Unit) {
        addView(Button(this@MainActivity).apply { text = t; isAllCaps = false; setOnClickListener { onClick() } })
    }

    private fun LinearLayout.field(hint: String, secret: Boolean): EditText {
        val e = EditText(this@MainActivity).apply {
            this.hint = hint
            inputType = if (secret) InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD else InputType.TYPE_CLASS_TEXT
        }
        addView(e); return e
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(16), dp(16), dp(32)) }
        setContentView(ScrollView(this).apply { addView(root) })

        root.label("JARVIS", true)
        root.label("Creator: ${Identity.CREATOR}")
        status = root.label("")

        root.label("1) API keys (encrypted storage mein save hoti hain)", true)
        val claude = root.field("Gemini API key (AIza...)", true)
        val pico = root.field("Picovoice AccessKey", true)
        val vip = root.field("Important keywords, comma se (jaise: boss, client, urgent)", false)
        root.btn("Keys save karo") {
            listOf("claude_key" to claude, "porcupine_key" to pico, "vip" to vip).forEach { (k, e) ->
                val v = e.text.toString().trim()
                if (v.isNotEmpty()) Prefs.set(this, k, v)
                e.setText("")
            }
            Toast.makeText(this, "Save ho gaya", Toast.LENGTH_SHORT).show()
            refresh()
        }

        root.label("2) Permissions", true)
        root.btn("Basic permissions allow karo") {
            val p = mutableListOf(
                Manifest.permission.RECORD_AUDIO, Manifest.permission.CALL_PHONE,
                Manifest.permission.ANSWER_PHONE_CALLS, Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CALL_LOG, Manifest.permission.READ_CONTACTS, Manifest.permission.SEND_SMS,
                Manifest.permission.READ_SMS
            )
            if (Build.VERSION.SDK_INT >= 33) p.add(Manifest.permission.POST_NOTIFICATIONS)
            ActivityCompat.requestPermissions(this, p.toTypedArray(), 1)
        }
        root.btn("Notification access on karo") { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        root.btn("Accessibility (screen control) on karo") { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        root.btn("Display over other apps allow karo") {
            startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
        }
        root.btn("Battery optimization hatao") {
            startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$packageName")))
        }

        root.label("3) JARVIS chalao", true)
        root.btn("Start JARVIS (Hey Jarvis sunna shuru)") {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                Toast.makeText(this, "Pehle Basic permissions allow karo", Toast.LENGTH_LONG).show()
            } else {
                Prefs.set(this, "enabled", "1")
                ContextCompat.startForegroundService(this, Intent(this, JarvisService::class.java))
                Handler(Looper.getMainLooper()).postDelayed({ refresh() }, 1500)
            }
        }
        root.btn("Stop JARVIS (mic band)") {
            startService(Intent(this, JarvisService::class.java).setAction(JarvisService.ACTION_STOP))
            Handler(Looper.getMainLooper()).postDelayed({ refresh() }, 1000)
        }
        val langBtn = Button(this).apply { isAllCaps = false }
        fun langLabel() { langBtn.text = "Bolne ki bhasha: " + (Prefs.get(this, "lang").ifBlank { "hi-IN" }) + " (tap karke badlo)" }
        langBtn.setOnClickListener {
            val cur = Prefs.get(this, "lang").ifBlank { "hi-IN" }
            Prefs.set(this, "lang", if (cur == "hi-IN") "en-IN" else "hi-IN"); langLabel()
        }
        langLabel(); root.addView(langBtn)

        root.label("4) Text se test (bina voice)", true)
        val input = root.field("Yahan command likho, jaise: flashlight on", false)
        root.btn("Bhejo") {
            val txt = input.text.toString().trim()
            if (txt.isNotEmpty()) {
                out.text = "..."
                Thread { val r = router.process(txt); runOnUiThread { out.text = r } }.start()
            }
        }
        out = root.label("")

        root.label("5) Privacy", true)
        root.btn("Saari memory delete karo") {
            Memory.get(this).clearAll(); NotifStore.clear()
            Toast.makeText(this, "Memory delete ho gayi", Toast.LENGTH_SHORT).show()
        }
        refresh()
    }

    override fun onResume() { super.onResume(); refresh() }

    private fun refresh() {
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        fun yn(b: Boolean) = if (b) "OK" else "NAHI"
        status.text = """
Service: ${JarvisService.status}
Gemini key: ${yn(Prefs.get(this, "claude_key").isNotBlank())}   Picovoice key: ${yn(Prefs.get(this, "porcupine_key").isNotBlank())}
Mic permission: ${yn(ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)}
Notification access: ${yn(JarvisNotificationListener.connected)}
Accessibility: ${yn(JarvisAccessibilityService.instance != null)}
Display over apps: ${yn(Settings.canDrawOverlays(this))}
Battery unrestricted: ${yn(pm.isIgnoringBatteryOptimizations(packageName))}
""".trim()
    }
}