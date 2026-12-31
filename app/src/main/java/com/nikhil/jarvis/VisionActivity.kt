package com.nikhil.jarvis

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class VisionActivity : AppCompatActivity() {

    private var selectedUri: Uri? = null
    private var selectedBitmap: Bitmap? = null

    private lateinit var imageView: ImageView
    private lateinit var questionInput: EditText
    private lateinit var resultText: TextView
    private lateinit var analyzeButton: Button

    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicturePreview()) {
            bitmap ->
            if (bitmap != null) {
                selectedBitmap = bitmap
                selectedUri = null
                imageView.setImageBitmap(bitmap)
                resultText.text = "Camera image selected. Ready for analysis."
            }
        }

    private val galleryLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) {
            uri ->
            if (uri != null) {
                selectedUri = uri
                selectedBitmap = null
                imageView.setImageURI(uri)
                resultText.text = "Gallery image selected. Ready for analysis."
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildVisionScreen()
    }

    private fun buildVisionScreen() {

        val background = Color.rgb(4, 11, 22)
        val cyan = Color.rgb(53, 223, 255)
        val white = Color.WHITE

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 24, 20, 24)
            setBackgroundColor(background)
        }

        val scroll = ScrollView(this)
        scroll.addView(root)

        val heading = TextView(this).apply {
            text = "JARVIS VISION"
            textSize = 27f
            setTextColor(cyan)
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
        }
        root.addView(heading)

        val subtitle = TextView(this).apply {
            text = "VISION INTELLIGENCE SYSTEM"
            textSize = 12f
            setTextColor(white)
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 24)
        }
        root.addView(subtitle)

        imageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            setBackgroundColor(Color.rgb(10, 25, 43))
            adjustViewBounds = true
            minimumHeight = 220
        }

        root.addView(
            imageView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                250
            )
        )

        val cameraButton = createButton("OPEN CAMERA")
        cameraButton.setOnClickListener {
            cameraLauncher.launch(null)
        }
        root.addView(cameraButton)

        val galleryButton = createButton("CHOOSE FROM GALLERY")
        galleryButton.setOnClickListener {
            galleryLauncher.launch("image/*")
        }
        root.addView(galleryButton)

        questionInput = EditText(this).apply {
            hint = "Ask JARVIS about this image..."
            setHintTextColor(Color.GRAY)
            setTextColor(white)
            textSize = 15f
            setPadding(16, 14, 16, 14)
            setBackgroundColor(Color.rgb(10, 25, 43))
        }

        root.addView(
            questionInput,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 20
            }
        )

        analyzeButton = createButton("ANALYZE IMAGE")
        analyzeButton.setOnClickListener {
            analyzeImage()
        }
        root.addView(analyzeButton)

        resultText = TextView(this).apply {
            text = "JARVIS VISION READY"
            textSize = 15f
            setTextColor(cyan)
            setPadding(16, 20, 16, 20)
            setBackgroundColor(Color.rgb(10, 25, 43))
        }

        root.addView(
            resultText,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 20
            }
        )

        setContentView(scroll)
    }

    private fun createButton(textValue: String): Button {
        return Button(this).apply {
            text = textValue
            textSize = 14f
            setTextColor(Color.WHITE)
            setBackgroundColor(Color.rgb(15, 105, 160))

            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = 12
            }
        }
    }

    private fun analyzeImage() {

        if (selectedUri == null && selectedBitmap == null) {
            Toast.makeText(
                this,
                "Please select or capture an image first.",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val question = questionInput.text.toString()
            .ifBlank { "Describe this image in detail." }

        analyzeButton.isEnabled = false
        resultText.text = "JARVIS IS ANALYZING THE IMAGE..."

        Thread {
            val answer = VisionBrain.analyze(
                this,
                selectedUri,
                selectedBitmap,
                question
            )

            runOnUiThread {
                resultText.text = answer
                analyzeButton.isEnabled = true
            }
        }.start()
    }
}