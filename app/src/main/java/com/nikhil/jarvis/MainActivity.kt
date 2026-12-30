package com.nikhil.jarvis

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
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
    private lateinit var homeScreen: LinearLayout
    private lateinit var settingsScreen: LinearLayout

    private val router by lazy { Router(this) }

    private val bg = Color.parseColor("#07111F")
    private val card = Color.parseColor("#0F2138")
    private val cyan = Color.parseColor("#38D9FF")
    private val white = Color.WHITE
    private val hintColor = Color.parseColor("#7F9BB8")

    private fun dp(v: Int) =
        (v * resources.displayMetrics.density).toInt()

    private fun panel(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                setColor(card)
                cornerRadius = dp(16).toFloat()
                setStroke(dp(1), Color.parseColor("#284766"))
            }
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.setMargins(0, dp(8), 0, dp(8))
            layoutParams = lp
        }
    }

    private fun label(
        parent: LinearLayout,
        text: String,
        size: Float = 14f,
        color: Int = white,
        bold: Boolean = false
    ): TextView {
        val tv = TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
            setPadding(0, dp(5), 0, dp(5))
        }
        parent.addView(tv)
        return tv
    }

    private fun actionButton(
        parent: LinearLayout,
        text: String,
        onClick: () -> Unit
    ) {
        val button = Button(this).apply {
            this.text = text
            isAllCaps = false
            setTextColor(white)
            textSize = 14f
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#183550"))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), cyan)
            }
            setOnClickListener { onClick() }
        }

        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(52)
        )
        lp.setMargins(0, dp(5), 0, dp(5))
        parent.addView(button, lp)
    }

    private fun field(
        parent: LinearLayout,
        hint: String,
        secret: Boolean
    ): EditText {
        val edit = EditText(this).apply {
            this.hint = hint
            setHintTextColor(hintColor)
            setTextColor(white)
            textSize = 14f
            maxLines = 1

            inputType = if (secret) {
                InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
            } else {
                InputType.TYPE_CLASS_TEXT
            }

            background = GradientDrawable().apply {
                setColor(Color.parseColor("#091A2D"))
                cornerRadius = dp(10).toFloat()
                setStroke(dp(1), Color.parseColor("#284766"))
            }

            setPadding(dp(12), dp(8), dp(12), dp(8))
        }

        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(54)
        )
        lp.setMargins(0, dp(5), 0, dp(5))
        parent.addView(edit, lp)

        return edit
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = bg
        window.navigationBarColor = bg

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(30))
        }

        scroll.addView(root)
        setContentView(scroll)

        homeScreen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        settingsScreen = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            visibility = View.GONE
        }

        root.addView(homeScreen)
        root.addView(settingsScreen)

        buildHome()
        buildSettings()
        refresh()
    }

    private fun buildHome() {

        label(
            homeScreen,
            "J.A.R.V.I.S",
            30f,
            cyan,
            true
        ).gravity = Gravity.CENTER

        label(
            homeScreen,
            "PERSONAL AI ASSISTANT",
            11f,
            hintColor,
            true
        ).gravity = Gravity.CENTER

        label(
            homeScreen,
            "Creator: ${Identity.CREATOR}",
            13f,
            hintColor
        ).gravity = Gravity.CENTER

        val orb = ArcReactorView(this)
        orb.setOnClickListener { toggleJarvis() }

        val orbLp = LinearLayout.LayoutParams(
            dp(250),
            dp(250)
        )
        orbLp.gravity = Gravity.CENTER
        orbLp.setMargins(0, dp(22), 0, dp(12))
        homeScreen.addView(orb, orbLp)

        label(
            homeScreen,
            "TAP THE CORE TO START / STOP",
            11f,
            cyan,
            true
        ).gravity = Gravity.CENTER

        val statusPanel = panel()
        label(statusPanel, "SYSTEM STATUS", 17f, cyan, true)

        status = label(
            statusPanel,
            "Loading system status...",
            13f,
            white
        )

        homeScreen.addView(statusPanel)

        val commandPanel = panel()
        label(commandPanel, "COMMAND CONSOLE", 17f, cyan, true)

        val input = field(
            commandPanel,
            "Type command: flashlight on",
            false
        )

        actionButton(commandPanel, "EXECUTE COMMAND") {
            val txt = input.text.toString().trim()

            if (txt.isNotEmpty()) {
                out.text = "Processing command..."

                Thread {
                    val result = router.process(txt)
                    runOnUiThread {
                        out.text = result
                    }
                }.start()
            }
        }

        out = label(
            commandPanel,
            "Command response will appear here.",
            13f,
            hintColor
        )

        homeScreen.addView(commandPanel)

        val langPanel = panel()
        label(langPanel, "VOICE LANGUAGE", 16f, cyan, true)

        val langBtn = Button(this).apply {
            isAllCaps = false
            setTextColor(white)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#183550"))
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), cyan)
            }
        }

        fun updateLanguage() {
            val language = Prefs.get(this, "lang")
                .ifBlank { "hi-IN" }

            langBtn.text = if (language == "hi-IN") {
                "Hindi (India)  •  Tap to change"
            } else {
                "English (India)  •  Tap to change"
            }
        }

        langBtn.setOnClickListener {
            val current = Prefs.get(this, "lang")
                .ifBlank { "hi-IN" }

            Prefs.set(
                this,
                "lang",
                if (current == "hi-IN") "en-IN" else "hi-IN"
            )

            updateLanguage()
        }

        updateLanguage()
        langPanel.addView(langBtn)
        homeScreen.addView(langPanel)

        actionButton(homeScreen, "⚙  OPEN SETTINGS") {
            homeScreen.visibility = View.GONE
            settingsScreen.visibility = View.VISIBLE
            refresh()
        }
    }

    private fun buildSettings() {

        label(
            settingsScreen,
            "SYSTEM SETTINGS",
            25f,
            cyan,
            true
        )

        actionButton(settingsScreen, "← BACK TO HOME") {
            settingsScreen.visibility = View.GONE
            homeScreen.visibility = View.VISIBLE
            refresh()
        }

        val keyPanel = panel()
        label(keyPanel, "API CONFIGURATION", 17f, cyan, true)

        val gemini = field(
            keyPanel,
            "Gemini API key",
            true
        )

        val pico = field(
            keyPanel,
            "Picovoice AccessKey",
            true
        )

        val vip = field(
            keyPanel,
            "Important keywords: boss, client, urgent",
            false
        )

        actionButton(keyPanel, "SAVE API KEYS") {
            listOf(
                "claude_key" to gemini,
                "porcupine_key" to pico,
                "vip" to vip
            ).forEach { (key, edit) ->
                val value = edit.text.toString().trim()

                if (value.isNotEmpty()) {
                    Prefs.set(this, key, value)
                }

                edit.setText("")
            }

            Toast.makeText(
                this,
                "Settings saved",
                Toast.LENGTH_SHORT
            ).show()

            refresh()
        }

        settingsScreen.addView(keyPanel)

        val permissionPanel = panel()
        label(permissionPanel, "PERMISSIONS", 17f, cyan, true)

        actionButton(permissionPanel, "ALLOW BASIC PERMISSIONS") {
            val permissions = mutableListOf(
                Manifest.permission.RECORD_AUDIO,
                Manifest.permission.CALL_PHONE,
                Manifest.permission.ANSWER_PHONE_CALLS,
                Manifest.permission.READ_PHONE_STATE,
                Manifest.permission.READ_CALL_LOG,
                Manifest.permission.READ_CONTACTS,
                Manifest.permission.SEND_SMS,
                Manifest.permission.READ_SMS
            )

            if (Build.VERSION.SDK_INT >= 33) {
                permissions.add(
                    Manifest.permission.POST_NOTIFICATIONS
                )
            }

            ActivityCompat.requestPermissions(
                this,
                permissions.toTypedArray(),
                1
            )
        }

        actionButton(permissionPanel, "NOTIFICATION ACCESS") {
            startActivity(
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            )
        }

        actionButton(permissionPanel, "ACCESSIBILITY / SCREEN CONTROL") {
            startActivity(
                Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            )
        }

        actionButton(permissionPanel, "DISPLAY OVER OTHER APPS") {
            startActivity(
                Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
            )
        }

        actionButton(permissionPanel, "BATTERY OPTIMIZATION") {
            startActivity(
                Intent(
                    Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                    Uri.parse("package:$packageName")
                )
            )
        }

        settingsScreen.addView(permissionPanel)

        val privacyPanel = panel()
        label(privacyPanel, "PRIVACY", 17f, cyan, true)

        actionButton(privacyPanel, "DELETE ALL JARVIS MEMORY") {
            Memory.get(this).clearAll()
            NotifStore.clear()

            Toast.makeText(
                this,
                "Memory deleted",
                Toast.LENGTH_SHORT
            ).show()
        }

        settingsScreen.addView(privacyPanel)
    }

    private fun toggleJarvis() {
        if (JarvisService.status.contains("RUNNING", true)) {
            startService(
                Intent(this, JarvisService::class.java)
                    .setAction(JarvisService.ACTION_STOP)
            )

            Prefs.set(this, "enabled", "0")

        } else {

            if (
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.RECORD_AUDIO
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                Toast.makeText(
                    this,
                    "Allow microphone permission in Settings first",
                    Toast.LENGTH_LONG
                ).show()
                return
            }

            Prefs.set(this, "enabled", "1")

            ContextCompat.startForegroundService(
                this,
                Intent(this, JarvisService::class.java)
            )
        }

        Handler(Looper.getMainLooper()).postDelayed(
            { refresh() },
            1200
        )
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        if (!::status.isInitialized) return

        val pm = getSystemService(POWER_SERVICE) as PowerManager

        fun yn(value: Boolean) =
            if (value) "✓ READY" else "✗ NOT READY"

        status.text = """
Service: ${JarvisService.status}
Gemini API: ${yn(Prefs.get(this, "claude_key").isNotBlank())}
Picovoice: ${yn(Prefs.get(this, "porcupine_key").isNotBlank())}
Microphone: ${yn(ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)}
Notifications: ${yn(JarvisNotificationListener.connected)}
Accessibility: ${yn(JarvisAccessibilityService.instance != null)}
Overlay: ${yn(Settings.canDrawOverlays(this))}
Battery: ${yn(pm.isIgnoringBatteryOptimizations(packageName))}
        """.trimIndent()
    }
}

class ArcReactorView(context: android.content.Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val handler = Handler(Looper.getMainLooper())

    private var rotation = 0f
    private var pulse = 0f
    private var pulseDirection = 1f

    private val animate = object : Runnable {
        override fun run() {
            rotation = (rotation + 1.1f) % 360f

            pulse += 0.025f * pulseDirection

            if (pulse >= 1f) pulseDirection = -1f
            if (pulse <= 0f) pulseDirection = 1f

            invalidate()
            handler.postDelayed(this, 16L)
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        handler.removeCallbacks(animate)
        handler.post(animate)
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(animate)
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val cx = width / 2f
        val cy = height / 2f
        val radius = minOf(cx, cy) - 10f

        if (radius <= 0f) return

        val cyan = Color.parseColor("#38D9FF")
        val deep = Color.parseColor("#12618A")

        // Outer energy glow
        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx,
            cy,
            radius * 1.12f,
            intArrayOf(
                Color.argb(55, 56, 217, 255),
                Color.argb(25, 18, 97, 138),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.25f, 0.68f, 1f),
            Shader.TileMode.CLAMP
        )

        canvas.drawCircle(cx, cy, radius * 1.12f, paint)
        paint.shader = null

        // Dark reactor body
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#091A2D")
        canvas.drawCircle(cx, cy, radius * 0.76f, paint)

        // Outer HUD rings
        paint.style = Paint.Style.STROKE
        paint.color = Color.argb(150, 56, 217, 255)
        paint.strokeWidth = 2f
        canvas.drawCircle(cx, cy, radius * 0.91f, paint)

        paint.color = Color.argb(90, 56, 217, 255)
        paint.strokeWidth = 1.5f
        canvas.drawCircle(cx, cy, radius * 0.82f, paint)

        // Rotating segmented rings
        canvas.save()
        canvas.rotate(rotation, cx, cy)

        paint.color = cyan
        paint.strokeWidth = 5f
        paint.strokeCap = Paint.Cap.SQUARE

        val ring = android.graphics.RectF(
            cx - radius * 0.70f,
            cy - radius * 0.70f,
            cx + radius * 0.70f,
            cy + radius * 0.70f
        )

        for (i in 0 until 12) {
            canvas.drawArc(
                ring,
                i * 30f + 4f,
                17f,
                false,
                paint
            )
        }

        paint.strokeWidth = 2f

        val inner = android.graphics.RectF(
            cx - radius * 0.53f,
            cy - radius * 0.53f,
            cx + radius * 0.53f,
            cy + radius * 0.53f
        )

        for (i in 0 until 8) {
            canvas.drawArc(
                inner,
                i * 45f + 8f,
                22f,
                false,
                paint
            )
        }

        canvas.restore()

        // Inner rotating energy spokes
        canvas.save()
        canvas.rotate(-rotation * 0.45f, cx, cy)

        paint.color = Color.argb(190, 56, 217, 255)
        paint.strokeWidth = 2f

        for (i in 0 until 8) {
            canvas.save()
            canvas.rotate(i * 45f, cx, cy)

            canvas.drawLine(
                cx,
                cy - radius * 0.25f,
                cx,
                cy - radius * 0.48f,
                paint
            )

            canvas.restore()
        }

        canvas.restore()

        // Pulsating reactor core
        val coreRadius = radius * (0.30f + pulse * 0.025f)

        paint.style = Paint.Style.FILL
        paint.shader = RadialGradient(
            cx,
            cy,
            coreRadius * 1.5f,
            intArrayOf(
                Color.WHITE,
                cyan,
                deep,
                Color.parseColor("#07111F")
            ),
            null,
            Shader.TileMode.CLAMP
        )

        canvas.drawCircle(cx, cy, coreRadius * 1.5f, paint)
        paint.shader = null

        paint.color = Color.argb(210, 56, 217, 255)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        canvas.drawCircle(cx, cy, coreRadius * 1.52f, paint)

        // Reactor title
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.typeface = Typeface.create(
            "sans-serif",
            Typeface.BOLD
        )

        paint.textSize = radius * 0.19f

        canvas.drawText(
            "JARVIS",
            cx,
            cy + radius * 0.055f,
            paint
        )

        paint.textSize = radius * 0.085f
        paint.color = Color.parseColor("#07111F")

        canvas.drawText(
            "CORE // ONLINE",
            cx,
            cy + radius * 0.23f,
            paint
        )

        // HUD markers
        paint.color = cyan
        paint.textSize = radius * 0.075f

        canvas.drawText(
            "◈",
            cx,
            cy - radius * 0.98f,
            paint
        )

        canvas.drawText(
            "◈",
            cx,
            cy + radius * 1.04f,
            paint
        )
    }
}
