
package com.nikhil.jarvis

import android.Manifest
import android.app.Dialog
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
import com.google.firebase.auth.FirebaseAuth
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.sin

class MainActivity : AppCompatActivity() {

    private lateinit var status: TextView
    private lateinit var out: TextView
    private lateinit var homeScreen: LinearLayout
    private lateinit var settingsScreen: LinearLayout
    private lateinit var clockText: TextView
    private lateinit var dateText: TextView
    private lateinit var serviceText: TextView
    private lateinit var visualizer: WaveformView

    private val router by lazy { Router(this) }

    private val bg = Color.parseColor("#040B16")
    private val card = Color.parseColor("#0A192B")
    private val cyan = Color.parseColor("#35DFFF")
    private val blue = Color.parseColor("#168BFF")
    private val white = Color.WHITE
    private val muted = Color.parseColor("#829DB9")
    private val green = Color.parseColor("#46F5B0")

    private val handler = Handler(Looper.getMainLooper())

    private val clockRunnable = object : Runnable {
        override fun run() {
            if (::clockText.isInitialized) {
                clockText.text = SimpleDateFormat(
                    "HH:mm:ss",
                    Locale.getDefault()
                ).format(Date())

                dateText.text = SimpleDateFormat(
                    "EEEE, dd MMMM yyyy",
                    Locale.getDefault()
                ).format(Date())
            }

            handler.postDelayed(this, 1000L)
        }
    }

    private fun dp(v: Int): Int =
        (v * resources.displayMetrics.density).toInt()

    private fun rounded(
        color: Int,
        stroke: Int = Color.TRANSPARENT,
        radius: Int = 18
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != Color.TRANSPARENT) {
                setStroke(dp(1), stroke)
            }
        }
    }

    private fun panel(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(15))
            background = rounded(card, Color.parseColor("#193A58"))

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
            setPadding(0, dp(4), 0, dp(4))
            letterSpacing = if (bold) 0.06f else 0f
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
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(cyan)
            background = rounded(
                Color.parseColor("#102C46"),
                Color.parseColor("#267DA4"),
                12
            )
            setOnClickListener { onClick() }
        }

        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(50)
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
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 14f
            maxLines = 1

            inputType = if (secret) {
                InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
            } else {
                InputType.TYPE_CLASS_TEXT
            }

            background = rounded(
                Color.parseColor("#061321"),
                Color.parseColor("#244A69"),
                10
            )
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

    private fun sectionTitle(
        parent: LinearLayout,
        title: String,
        subtitle: String
    ) {
        label(parent, title, 16f, cyan, true)
        label(parent, subtitle, 11f, muted)
    }

    private fun metricCard(
        parent: LinearLayout,
        title: String,
        value: String,
        detail: String
    ) {
        val item = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(
                Color.parseColor("#0B2034"),
                Color.parseColor("#1B4967"),
                13
            )
        }

        label(item, title, 10f, muted, true)
        label(item, value, 16f, cyan, true)
        label(item, detail, 10f, muted)

        val lp = LinearLayout.LayoutParams(
            0,
            LinearLayout.LayoutParams.WRAP_CONTENT,
            1f
        )
        lp.setMargins(dp(3), dp(4), dp(3), dp(4))
        parent.addView(item, lp)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor = bg
        window.navigationBarColor = bg
        window.decorView.systemUiVisibility = 0

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(15), dp(17), dp(28))
        }

        scroll.addView(root)

        val frame = android.widget.FrameLayout(this)
        frame.addView(scroll)
        setContentView(frame)

        if (savedInstanceState == null) {
            frame.addView(SplashView(this) { v -> frame.removeView(v) })
        }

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

        handler.post(clockRunnable)
    }

    private fun buildHome() {

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val brand = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        label(brand, "J.A.R.V.I.S", 25f, cyan, true)
        label(brand, "ADVANCED AI INTERFACE", 9f, muted, true)

        top.addView(
            brand,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val version = TextView(this).apply {
            text = "SYSTEM 4.0"
            textSize = 10f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(green)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            background = rounded(
                Color.parseColor("#0C2C2A"),
                Color.parseColor("#1D7967"),
                9
            )
        }

        top.addView(version)
        homeScreen.addView(top)

        label(
            homeScreen,
            "PERSONAL INTELLIGENCE • HOLOGRAPHIC CONTROL",
            9f,
            muted,
            true
        )

        val clockPanel = panel()

        label(clockPanel, "LOCAL SYSTEM TIME", 9f, muted, true)

        clockText = label(
            clockPanel,
            "--:--:--",
            30f,
            white,
            true
        )

        dateText = label(
            clockPanel,
            "Loading date...",
            11f,
            muted
        )

        homeScreen.addView(clockPanel)

        val reactorPanel = panel().apply {
            gravity = Gravity.CENTER
            setPadding(dp(8), dp(12), dp(8), dp(12))
        }

        val reactor = ArcReactorView(this)
        reactor.setOnClickListener { toggleJarvis() }

        val reactorLp = LinearLayout.LayoutParams(
            dp(260),
            dp(260)
        )
        reactorLp.gravity = Gravity.CENTER
        reactorPanel.addView(reactor, reactorLp)

        label(
            reactorPanel,
            "TOUCH CORE TO ACTIVATE",
            10f,
            cyan,
            true
        ).gravity = Gravity.CENTER

        label(
            reactorPanel,
            "VOICE INTERFACE • READY FOR COMMAND",
            9f,
            muted
        ).gravity = Gravity.CENTER

        homeScreen.addView(reactorPanel)

        val visualPanel = panel()

        sectionTitle(
            visualPanel,
            "NEURAL SIGNAL",
            "VISUAL INTERFACE ACTIVITY"
        )

        visualizer = WaveformView(this)

        visualPanel.addView(
            visualizer,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(65)
            )
        )

        homeScreen.addView(visualPanel)

        val systemPanel = panel()

        sectionTitle(
            systemPanel,
            "SYSTEM OVERVIEW",
            "LIVE APPLICATION DIAGNOSTICS"
        )

        serviceText = label(
            systemPanel,
            "SERVICE STATUS: CHECKING",
            12f,
            green,
            true
        )

        val metrics = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        metricCard(metrics, "AI ENGINE", "GEMINI", "API integration")
        metricCard(metrics, "VOICE", "ACTIVE", "Voice module")
        metricCard(metrics, "SECURITY", "LOCAL", "Device settings")

        systemPanel.addView(metrics)

        status = label(
            systemPanel,
            "Loading system diagnostics...",
            11f,
            muted
        )

        homeScreen.addView(systemPanel)

        val commandPanel = panel()

        sectionTitle(
            commandPanel,
            "COMMAND TERMINAL",
            "ENTER A COMMAND TO CONTROL JARVIS"
        )

        val input = field(
            commandPanel,
            "Example: flashlight on",
            false
        )

        actionButton(commandPanel, "▶  EXECUTE COMMAND") {
            val txt = input.text.toString().trim()

            if (txt.isNotEmpty()) {
                out.text = "PROCESSING REQUEST..."
                out.setTextColor(cyan)

                Thread {
                    val result = try {
                        router.process(txt)
                    } catch (e: Exception) {
                        "Command error: ${e.message}"
                    }

                    runOnUiThread {
                        out.text = result
                    }
                }.start()
            } else {
                Toast.makeText(
                    this,
                    "Please enter a command",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        label(commandPanel, "SYSTEM RESPONSE", 10f, muted, true)

        out = label(
            commandPanel,
            "Awaiting your command...",
            13f,
            white
        )

        homeScreen.addView(commandPanel)

        val visionPanel = panel()

        sectionTitle(
            visionPanel,
            "VISION INTELLIGENCE",
            "AI POWERED CAMERA & IMAGE ANALYSIS"
        )

        label(
            visionPanel,
            "SEE • UNDERSTAND • ANALYZE",
            12f,
            white,
            true
        )

        actionButton(visionPanel, "◈  LAUNCH VISION AI") {
            try {
                startActivity(
                    Intent(this, VisionActivity::class.java)
                )
            } catch (e: Exception) {
                Toast.makeText(
                    this,
                    "Vision AI could not be opened: ${e.message}",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

        homeScreen.addView(visionPanel)

        val langPanel = panel()

        sectionTitle(
            langPanel,
            "VOICE CONFIGURATION",
            "SELECT YOUR PREFERRED LANGUAGE"
        )

        val langBtn = Button(this).apply {
            isAllCaps = false
            setTextColor(white)
            background = rounded(
                Color.parseColor("#102C46"),
                Color.parseColor("#267DA4"),
                12
            )
        }

        fun updateLanguage() {
            val language = Prefs.get(this, "lang")
                .ifBlank { "hi-IN" }

            langBtn.text = if (language == "hi-IN") {
                "HINDI (INDIA)  •  TAP TO CHANGE"
            } else {
                "ENGLISH (INDIA)  •  TAP TO CHANGE"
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

        actionButton(homeScreen, "⚙  SYSTEM SETTINGS") {
            homeScreen.visibility = View.GONE
            settingsScreen.visibility = View.VISIBLE
            refresh()
        }

        label(
            homeScreen,
            "DESIGNED & DEVELOPED BY ${Identity.CREATOR}",
            9f,
            muted,
            true
        ).gravity = Gravity.CENTER
    }

    private fun buildSettings() {

        label(
            settingsScreen,
            "SYSTEM CONTROL",
            25f,
            cyan,
            true
        )

        label(
            settingsScreen,
            "CONFIGURATION • PERMISSIONS • PRIVACY",
            10f,
            muted,
            true
        )

        actionButton(settingsScreen, "←  BACK TO JARVIS") {
            settingsScreen.visibility = View.GONE
            homeScreen.visibility = View.VISIBLE
            refresh()
        }

        val keyPanel = panel()

        sectionTitle(
            keyPanel,
            "API CONFIGURATION",
            "CONFIGURE YOUR AI AND VOICE SERVICES"
        )

        val gemini = field(keyPanel, "Gemini API key", true)
        val pico = field(keyPanel, "Picovoice AccessKey", true)
        val tavily = field(keyPanel, "Tavily API key (internet search)", true)
        val vip = field(keyPanel, "Important keywords: boss, client, urgent", false)

        actionButton(keyPanel, "SAVE CONFIGURATION") {

            listOf(
                "claude_key" to gemini,
                "porcupine_key" to pico,
                "tavily_key" to tavily,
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

        sectionTitle(
            permissionPanel,
            "PERMISSION CONTROL",
            "MANAGE DEVICE ACCESS"
        )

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

        sectionTitle(
            privacyPanel,
            "PRIVACY & MEMORY",
            "MANAGE LOCALLY STORED JARVIS DATA"
        )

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

        // ACCOUNT SECURITY

        val accountPanel = panel()

        sectionTitle(
            accountPanel,
            "ACCOUNT SECURITY",
            "MANAGE YOUR JARVIS LOGIN SESSION"
        )

        label(
            accountPanel,
            "Sign out from your account and return to the secure login screen.",
            11f,
            muted
        )

        actionButton(accountPanel, "⏻  SECURE LOGOUT") {
            logoutUser()
        }

        settingsScreen.addView(accountPanel)
    }

    // =====================================
    // PREMIUM MATTE BLACK LOGOUT DIALOG
    // =====================================

    private fun logoutUser() {

        val dialog = Dialog(this)

        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(22), dp(24), dp(22))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#111820"))
                cornerRadius = dp(22).toFloat()
                setStroke(dp(1), Color.parseColor("#65717D"))
            }
        }

        // HEADER

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val icon = TextView(this).apply {
            text = "⇥"
            textSize = 30f
            setTextColor(Color.parseColor("#DCE3EA"))
            gravity = Gravity.CENTER
        }

        header.addView(
            icon,
            LinearLayout.LayoutParams(dp(48), dp(48))
        )

        val title = TextView(this).apply {
            text = "Logout"
            textSize = 23f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(12), 0, 0, 0)
        }

        header.addView(
            title,
            LinearLayout.LayoutParams(0, -2, 1f)
        )

        val close = TextView(this).apply {
            text = "✕"
            textSize = 19f
            setTextColor(Color.parseColor("#AAB4BE"))
            gravity = Gravity.CENTER
            background = rounded(
                Color.parseColor("#202832"),
                Color.parseColor("#46515D"),
                12
            )
            setOnClickListener { dialog.dismiss() }
        }

        header.addView(
            close,
            LinearLayout.LayoutParams(dp(42), dp(42))
        )

        container.addView(header)

        // DIVIDER

        val divider = View(this).apply {
            setBackgroundColor(Color.parseColor("#35414D"))
        }

        val dividerParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(1)
        )
        dividerParams.setMargins(0, dp(18), 0, dp(16))
        container.addView(divider, dividerParams)

        // MESSAGE

        val message = TextView(this).apply {
            text = "Are you sure you want to logout from your JARVIS account?"
            textSize = 15f
            setTextColor(Color.parseColor("#C5CDD5"))
            gravity = Gravity.CENTER_VERTICAL
            setLineSpacing(dp(5).toFloat(), 1f)
        }

        container.addView(message)

        // BUTTONS

        val buttons = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        val cancel = Button(this).apply {
            text = "Cancel"
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            background = rounded(
                Color.parseColor("#202832"),
                Color.parseColor("#65717D"),
                12
            )
            setOnClickListener {
                dialog.dismiss()
            }
        }

        val logout = Button(this).apply {
            text = "Logout"
            isAllCaps = false
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#101820"))
            background = rounded(
                Color.parseColor("#DCE3EA"),
                Color.parseColor("#FFFFFF"),
                12
            )

            setOnClickListener {

                dialog.dismiss()

                try {
                    startService(
                        Intent(
                            this@MainActivity,
                            JarvisService::class.java
                        ).setAction(JarvisService.ACTION_STOP)
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                }

                Prefs.set(this@MainActivity, "enabled", "0")

                FirebaseAuth.getInstance().signOut()

                val loginIntent = Intent(
                    this@MainActivity,
                    LoginActivity::class.java
                ).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TASK
                }

                startActivity(loginIntent)
                finish()
            }
        }

        val cancelParams = LinearLayout.LayoutParams(
            0,
            dp(50),
            1f
        ).apply {
            setMargins(dp(4), dp(20), dp(4), 0)
        }

        val logoutParams = LinearLayout.LayoutParams(
            0,
            dp(50),
            1f
        ).apply {
            setMargins(dp(4), dp(20), dp(4), 0)
        }

        buttons.addView(cancel, cancelParams)
        buttons.addView(logout, logoutParams)

        container.addView(buttons)

        dialog.setContentView(container)
        dialog.setCancelable(true)

        dialog.window?.apply {
            setBackgroundDrawableResource(
                android.R.color.transparent
            )
            setDimAmount(0.75f)
        }

        dialog.show()

        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.88f).toInt(),
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
    }

    // =====================================
    // END PREMIUM LOGOUT DIALOG
    // =====================================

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

        handler.postDelayed(
            { refresh() },
            1200L
        )
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    override fun onDestroy() {
        handler.removeCallbacks(clockRunnable)
        super.onDestroy()
    }

    private fun refresh() {

        if (!::status.isInitialized) return

        val pm = getSystemService(POWER_SERVICE) as PowerManager

        fun yn(value: Boolean) =
            if (value) "✓ READY" else "✗ NOT READY"

        val running = JarvisService.status.contains(
            "RUNNING",
            true
        )

        serviceText.text = if (running) {
            "● JARVIS SERVICE: RUNNING"
        } else {
            "● JARVIS SERVICE: STOPPED"
        }

        serviceText.setTextColor(
            if (running) green else muted
        )

        status.text = """
SERVICE: ${JarvisService.status}
GEMINI API: ${yn(Prefs.get(this, "claude_key").isNotBlank())}
PICOVOICE: ${yn(Prefs.get(this, "porcupine_key").isNotBlank())}
TAVILY SEARCH: ${yn(Prefs.get(this, "tavily_key").isNotBlank())}
MICROPHONE: ${yn(ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)}
NOTIFICATIONS: ${yn(JarvisNotificationListener.connected)}
ACCESSIBILITY: ${yn(JarvisAccessibilityService.instance != null)}
OVERLAY: ${yn(Settings.canDrawOverlays(this))}
BATTERY: ${yn(pm.isIgnoringBatteryOptimizations(packageName))}
        """.trimIndent()
    }
}

class WaveformView(context: android.content.Context) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val handler = Handler(Looper.getMainLooper())
    private var phase = 0f

    private val animate = object : Runnable {
        override fun run() {
            phase += 0.12f
            invalidate()
            handler.postDelayed(this, 35L)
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

        val bars = 31
        val gap = width.toFloat() / (bars + 1)
        val centerY = height / 2f

        for (i in 0 until bars) {
            val wave = sin(phase + i * 0.42f)
            val wave2 = sin(phase * 0.7f + i * 0.21f)

            val barHeight = (
                height * 0.12f +
                    height * 0.30f * kotlin.math.abs(wave) +
                    height * 0.16f * kotlin.math.abs(wave2)
                )

            val x = gap * (i + 1)

            paint.color = if (i % 3 == 0) {
                Color.parseColor("#168BFF")
            } else {
                Color.parseColor("#35DFFF")
            }

            paint.strokeWidth = 3.5f
            paint.strokeCap = Paint.Cap.ROUND

            canvas.drawLine(
                x,
                centerY - barHeight / 2f,
                x,
                centerY + barHeight / 2f,
                paint
            )
        }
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

        val cyan = Color.parseColor("#35DFFF")
        val deep = Color.parseColor("#12618A")

        paint.style = Paint.Style.FILL

        paint.shader = RadialGradient(
            cx,
            cy,
            radius * 1.12f,
            intArrayOf(
                Color.argb(65, 53, 223, 255),
                Color.argb(25, 18, 97, 138),
                Color.TRANSPARENT
            ),
            floatArrayOf(0.25f, 0.68f, 1f),
            Shader.TileMode.CLAMP
        )

        canvas.drawCircle(cx, cy, radius * 1.12f, paint)
        paint.shader = null

        paint.color = Color.parseColor("#07182A")
        paint.style = Paint.Style.FILL
        canvas.drawCircle(cx, cy, radius * 0.76f, paint)

        paint.style = Paint.Style.STROKE
        paint.color = Color.argb(180, 53, 223, 255)
        paint.strokeWidth = 2f
        canvas.drawCircle(cx, cy, radius * 0.91f, paint)

        paint.color = Color.argb(90, 53, 223, 255)
        paint.strokeWidth = 1.5f
        canvas.drawCircle(cx, cy, radius * 0.82f, paint)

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

        canvas.save()
        canvas.rotate(-rotation * 0.45f, cx, cy)

        paint.color = Color.argb(190, 53, 223, 255)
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

        paint.color = Color.argb(210, 53, 223, 255)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        canvas.drawCircle(cx, cy, coreRadius * 1.52f, paint)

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

        paint.textSize = radius * 0.075f
        paint.color = Color.parseColor("#07111F")

        canvas.drawText(
            "CORE // ONLINE",
            cx,
            cy + radius * 0.23f,
            paint
        )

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
