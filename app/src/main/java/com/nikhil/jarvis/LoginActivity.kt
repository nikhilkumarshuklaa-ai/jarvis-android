package com.nikhil.jarvis

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.*
import com.google.firebase.auth.FirebaseAuth

class LoginActivity : Activity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var email: EditText
    private lateinit var password: EditText
    private lateinit var loginButton: Button
    private lateinit var heading: TextView
    private var registerMode = false

    private val cyan = Color.rgb(53, 223, 255)
    private val white = Color.WHITE
    private val muted = Color.rgb(145, 157, 175)

    private fun shape(color: Int, stroke: Int = Color.TRANSPARENT): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = 14f
            if (stroke != Color.TRANSPARENT) setStroke(1, stroke)
        }
    }

    private fun text(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ) = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        gravity = Gravity.CENTER
        if (bold) typeface = Typeface.DEFAULT_BOLD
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

        val scroll = ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(22, 28, 22, 28)
        }

        scroll.addView(root)
        setContentView(scroll)

        // BRAND

        root.addView(
            text("J.A.R.V.I.S", 27f, cyan, true)
        )

        root.addView(
            text("PERSONAL INTELLIGENCE SYSTEM", 10f, muted, true)
        )

        // ROBOT / VISUAL AREA

        val visual = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = shape(Color.rgb(5, 13, 25), Color.rgb(35, 91, 125))
            setPadding(12, 22, 12, 22)
        }

        val core = TextView(this).apply {
            text = "◈"
            textSize = 105f
            gravity = Gravity.CENTER
            setTextColor(cyan)
        }

        visual.addView(core)

        visual.addView(
            text("JARVIS NEURAL INTERFACE", 12f, cyan, true)
        )

        visual.addView(
            text("SECURE ACCESS • SYSTEM 3.0.1", 9f, muted)
        )

        val visualParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            190
        )
        visualParams.setMargins(0, 25, 0, 20)
        root.addView(visual, visualParams)

        // LOGIN PANEL

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(
                Color.rgb(9, 17, 29),
                Color.rgb(39, 76, 105)
            )
            setPadding(20, 24, 20, 22)
        }

        heading = text("Hello!\nWelcome Back", 25f, white, true)
        panel.addView(heading)

        panel.addView(
            text(
                "Sign in to access your JARVIS system",
                11f,
                muted
            )
        )

        // EMAIL

        email = EditText(this).apply {
            hint = "Enter Email"
            setTextColor(white)
            setHintTextColor(muted)
            textSize = 14f
            inputType = 33
            singleLine = true
            background = shape(Color.rgb(232, 239, 247))
            setPadding(15, 5, 15, 5)
        }

        addField(panel, email)

        // PASSWORD

        password = EditText(this).apply {
            hint = "Enter Password"
            setTextColor(white)
            setHintTextColor(muted)
            textSize = 14f
            inputType = 129
            singleLine = true
            background = shape(Color.rgb(232, 239, 247))
            setPadding(15, 5, 15, 5)
        }

        addField(panel, password)

        // FORGOT PASSWORD

        val forgot = text("Recover Password?", 11f, cyan)
        forgot.gravity = Gravity.END
        forgot.setPadding(0, 5, 0, 15)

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
                    toast(it.message ?: "Request failed")
                }
        }

        panel.addView(forgot)

        // SIGN IN

        loginButton = Button(this).apply {
            text = "SIGN IN"
            isAllCaps = false
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.BLACK)
            background = shape(white)
        }

        panel.addView(
            loginButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                52
            )
        )

        loginButton.setOnClickListener {
            authenticate()
        }

        // DIVIDER

        panel.addView(
            text("────────  OR CONTINUE WITH  ────────", 10f, muted)
        )

        // SOCIAL BUTTONS - VISUAL ONLY

        val social = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        listOf("G", "●", "f").forEachIndexed { index, symbol ->
            val button = Button(this).apply {
                text = symbol
                textSize = 19f
                isAllCaps = false
                setTextColor(
                    if (index == 0) Color.rgb(66, 133, 244)
                    else Color.BLACK
                )
                background = shape(white)
                setOnClickListener {
                    toast("Social login is not configured yet")
                }
            }

            val lp = LinearLayout.LayoutParams(0, 48, 1f)
            lp.setMargins(5, 12, 5, 12)
            social.addView(button, lp)
        }

        panel.addView(social)

        // CREATE ACCOUNT

        val account = text(
            "Don't have an account? Create Account",
            12f,
            white
        )

        account.setPadding(0, 15, 0, 0)

        account.setOnClickListener {
            registerMode = !registerMode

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

            account.text = if (registerMode) {
                "Already have an account? Sign In"
            } else {
                "Don't have an account? Create Account"
            }
        }

        panel.addView(account)

        val panelParams = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.WRAP_CONTENT
        )
        root.addView(panel, panelParams)

        root.addView(
            text("SECURED BY FIREBASE AUTHENTICATION", 9f, muted)
                .apply {
                    setPadding(0, 20, 0, 0)
                }
        )
    }

    private fun addField(parent: LinearLayout, field: EditText) {
        val lp = LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            53
        )
        lp.setMargins(0, 15, 0, 0)
        parent.addView(field, lp)
    }

    private fun authenticate() {

        val mail = email.text.toString().trim()
        val pass = password.text.toString()

        if (mail.isEmpty() || pass.isEmpty()) {
            toast("Enter email and password")
            return
        }

        if (pass.length < 6) {
            toast("Password must contain at least 6 characters")
            return
        }

        loginButton.isEnabled = false

        val task = if (registerMode) {
            auth.createUserWithEmailAndPassword(mail, pass)
        } else {
            auth.signInWithEmailAndPassword(mail, pass)
        }

        task.addOnCompleteListener { result ->
            loginButton.isEnabled = true

            if (result.isSuccessful) {
                toast("Authentication successful")
                openDashboard()
            } else {
                toast(result.exception?.message ?: "Authentication failed")
            }
        }
    }

    private fun openDashboard() {
        startActivity(
            android.content.Intent(this, MainActivity::class.java)
        )
        finish()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
