
package com.nikhil.jarvis

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import android.text.InputType
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : Activity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var email: EditText
    private lateinit var password: EditText
    private lateinit var loginButton: Button
    private lateinit var heading: TextView
    private lateinit var accountToggle: TextView

    private var registerMode = false

    private val white = Color.WHITE
    private val muted = Color.rgb(165, 174, 190)
    private val cyan = Color.rgb(55, 205, 255)
    private val silver = Color.rgb(135, 157, 177)
    private val black = Color.BLACK

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun rounded(
        color: Int,
        stroke: Int = Color.TRANSPARENT,
        radius: Int = 14
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (stroke != Color.TRANSPARENT) {
                setStroke(dp(1), stroke)
            }
        }
    }

    private fun makeText(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            gravity = Gravity.CENTER
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()

        if (auth.currentUser != null) {
            openDashboard()
            return
        }

        window.statusBarColor = Color.BLACK
        window.navigationBarColor = Color.BLACK
        window.decorView.systemUiVisibility = 0

        buildScreen()
    }

    private fun buildScreen() {

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
            isFillViewport = true
            overScrollMode = View.OVER_SCROLL_NEVER
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(12), dp(16), dp(12), dp(16))
        }

        scroll.addView(root)
        setContentView(scroll)

        // TOP BRAND

        val brand = makeText(
            "J.A.R.V.I.S",
            25f,
            cyan,
            true
        )

        root.addView(
            brand,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(38)
            )
        )

        root.addView(
            makeText(
                "PERSONAL INTELLIGENCE SYSTEM",
                9f,
                muted,
                true
            )
        )

        // NAVIGATION BAR

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(5), dp(10), dp(5), dp(10))
        }

        val navItems = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        listOf("Home", "About", "Pages").forEach {
            val item = makeText(it, 8f, muted)
            item.setPadding(dp(5), dp(5), dp(5), dp(5))
            navItems.addView(item)
        }

        nav.addView(
            navItems,
            LinearLayout.LayoutParams(0, dp(35), 1f)
        )

        val signInNav = makeText("Sign in", 9f, white, true)
        signInNav.setPadding(dp(5), 0, dp(5), 0)

        val registerNav = makeText("Register", 9f, black, true).apply {
            background = rounded(white, radius = 20)
            setPadding(dp(12), dp(7), dp(12), dp(7))
            setOnClickListener { switchMode(true) }
        }

        nav.addView(signInNav)
        nav.addView(registerNav)

        root.addView(nav)

        // MAIN GLASS PANEL

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(
                Color.rgb(5, 7, 11),
                silver,
                22
            )
            setPadding(dp(7), dp(12), dp(7), dp(12))
        }

        val panelParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(490)
        )

        panelParams.setMargins(0, dp(5), 0, dp(15))
        root.addView(panel, panelParams)

        // LEFT: ROBOT IMAGE

        val robotArea = FrameLayout(this).apply {
            background = rounded(
                Color.BLACK,
                Color.TRANSPARENT,
                16
            )
            clipToOutline = true
        }

        val robotImage = ImageView(this).apply {
            setImageResource(R.drawable.jarvis_robot)

            // FIX: SHOW FULL IMAGE WITHOUT CROPPING
            scaleType = ImageView.ScaleType.FIT_CENTER

            contentDescription = "JARVIS futuristic robot"
            adjustViewBounds = false
        }

        robotArea.addView(
            robotImage,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        )

        panel.addView(
            robotArea,
            LinearLayout.LayoutParams(0, -1, 0.90f)
        )

        // RIGHT LOGIN AREA

        val form = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(7), dp(8), dp(7), dp(8))
        }

        panel.addView(
            form,
            LinearLayout.LayoutParams(0, -1, 1.45f)
        )

        heading = makeText(
            "Hello!\nWelcome Back",
            19f,
            white,
            true
        )

        form.addView(
            heading,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(65)
            )
        )

        form.addView(
            makeText(
                "Sign in to access JARVIS",
                9f,
                muted
            )
        )

        // EMAIL

        email = EditText(this).apply {
            hint = "Enter Email"
            textSize = 11f
            setTextColor(Color.rgb(20, 25, 35))
            setHintTextColor(Color.rgb(110, 120, 140))
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setSingleLine(true)
            background = rounded(
                Color.rgb(242, 245, 250),
                Color.rgb(205, 215, 230),
                11
            )
            setPadding(dp(10), 0, dp(8), 0)
        }

        addInput(form, email)

        // PASSWORD

        password = EditText(this).apply {
            hint = "Enter Password"
            textSize = 11f
            setTextColor(Color.rgb(20, 25, 35))
            setHintTextColor(Color.rgb(110, 120, 140))
            inputType = InputType.TYPE_CLASS_TEXT or
                    InputType.TYPE_TEXT_VARIATION_PASSWORD
            setSingleLine(true)
            background = rounded(
                Color.rgb(242, 245, 250),
                Color.rgb(205, 215, 230),
                11
            )
            setPadding(dp(10), 0, dp(8), 0)
        }

        addInput(form, password)

        // RECOVER PASSWORD

        val forgot = makeText(
            "Recover Password?",
            9f,
            muted
        )

        forgot.gravity = Gravity.END
        forgot.setPadding(0, dp(7), 0, dp(8))

        forgot.setOnClickListener {
            val address = email.text.toString().trim()

            if (address.isEmpty()) {
                email.error = "Enter your email first"
                return@setOnClickListener
            }

            auth.sendPasswordResetEmail(address)
                .addOnSuccessListener {
                    toast("Password reset email sent")
                }
                .addOnFailureListener {
                    toast(it.localizedMessage ?: "Request failed")
                }
        }

        form.addView(forgot)

        // SIGN IN BUTTON

        loginButton = Button(this).apply {
            text = "SIGN IN"
            textSize = 12f
            isAllCaps = false
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.BLACK)
            background = rounded(white, radius = 10)
        }

        form.addView(
            loginButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(43)
            )
        )

        loginButton.setOnClickListener {
            authenticate()
        }

        // DIVIDER

        val divider = makeText(
            "────  OR CONTINUE WITH  ────",
            8f,
            muted
        )

        val dividerParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(35)
        )

        form.addView(divider, dividerParams)

        // SOCIAL BUTTONS

        val social = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        listOf("G", "●", "f").forEachIndexed { index, symbol ->

            val button = Button(this).apply {
                text = symbol
                textSize = 17f
                isAllCaps = false
                setTextColor(
                    when (index) {
                        0 -> Color.rgb(66, 133, 244)
                        2 -> Color.rgb(24, 119, 242)
                        else -> Color.BLACK
                    }
                )
                background = rounded(white, radius = 9)
                setOnClickListener {
                    toast("Social login is not configured yet")
                }
            }

            val lp = LinearLayout.LayoutParams(
                0,
                dp(38),
                1f
            )

            lp.setMargins(dp(3), 0, dp(3), 0)
            social.addView(button, lp)
        }

        form.addView(
            social,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(42)
            )
        )

        // CREATE ACCOUNT

        accountToggle = makeText(
            "Don't have an account? Create Account",
            9f,
            white,
            true
        )

        accountToggle.setPadding(0, dp(18), 0, dp(5))

        accountToggle.setOnClickListener {
            switchMode(!registerMode)
        }

        form.addView(accountToggle)

        // FOOTER

        root.addView(
            makeText(
                "SECURED BY FIREBASE AUTHENTICATION",
                9f,
                muted
            )
        )
    }

    private fun addInput(parent: LinearLayout, field: EditText) {
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            dp(43)
        )
        lp.setMargins(0, dp(13), 0, 0)
        parent.addView(field, lp)
    }

    private fun switchMode(register: Boolean) {

        registerMode = register

        heading.text = if (registerMode) {
            "Hello!\nCreate Account"
        } else {
            "Hello!\nWelcome Back"
        }

        loginButton.text = if (registerMode) {
            "CREATE ACCOUNT"
        } else {
            "SIGN IN"
        }

        accountToggle.text = if (registerMode) {
            "Already have an account? Sign In"
        } else {
            "Don't have an account? Create Account"
        }
    }

    // FIREBASE AUTHENTICATION

    private fun authenticate() {

        val mail = email.text.toString().trim()
        val pass = password.text.toString()

        if (mail.isEmpty()) {
            email.error = "Enter email"
            return
        }

        if (pass.isEmpty()) {
            password.error = "Enter password"
            return
        }

        if (pass.length < 6) {
            password.error = "Minimum 6 characters"
            return
        }

        loginButton.isEnabled = false

        loginButton.text = if (registerMode) {
            "CREATING ACCOUNT..."
        } else {
            "AUTHENTICATING..."
        }

        val task = if (registerMode) {
            auth.createUserWithEmailAndPassword(mail, pass)
        } else {
            auth.signInWithEmailAndPassword(mail, pass)
        }

        task.addOnCompleteListener { result ->

            if (result.isSuccessful) {
                toast("Authentication successful")
                openDashboard()
            } else {
                loginButton.isEnabled = true

                loginButton.text = if (registerMode) {
                    "CREATE ACCOUNT"
                } else {
                    "SIGN IN"
                }

                toast(
                    result.exception?.localizedMessage
                        ?: "Authentication failed"
                )
            }
        }
    }

    private fun openDashboard() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
