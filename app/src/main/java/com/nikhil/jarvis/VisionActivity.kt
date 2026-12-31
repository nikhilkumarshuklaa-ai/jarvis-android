package com.nikhil.jarvis

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class VisionActivity : AppCompatActivity() {

    private val bg = Color.rgb(3, 8, 19)
    private val panelColor = Color.rgb(9, 23, 42)
    private val cyan = Color.rgb(45, 220, 255)
    private val blue = Color.rgb(15, 116, 210)
    private val white = Color.WHITE
    private val muted = Color.rgb(130, 157, 185)

    private var originalBitmap: Bitmap? = null
    private var editedBitmap: Bitmap? = null
    private var selectedUri: Uri? = null
    private var isEditing = false

    private lateinit var originalView: ImageView
    private lateinit var editedView: ImageView
    private lateinit var promptInput: EditText
    private lateinit var statusText: TextView
    private lateinit var editButton: Button
    private lateinit var analyzeButton: Button
    private lateinit var saveButton: Button
    private lateinit var resultPanel: LinearLayout

    private val cameraLauncher =
        registerForActivityResult(ActivityResultContracts.TakePicturePreview()) {
            bitmap ->
            if (bitmap != null) {
                originalBitmap = bitmap
                selectedUri = null
                editedBitmap = null
                originalView.setImageBitmap(bitmap)
                editedView.setImageDrawable(null)
                resultPanel.visibility = View.GONE
                statusText.text = "PHOTO LOADED • READY"
            }
        }

    private val galleryLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) {
            uri ->
            if (uri != null) {
                selectedUri = uri
                originalBitmap = null
                editedBitmap = null
                originalView.setImageURI(uri)
                editedView.setImageDrawable(null)
                resultPanel.visibility = View.GONE
                statusText.text = "GALLERY IMAGE LOADED"
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = bg
        window.navigationBarColor = bg
        buildInterface()
    }

    private fun buildInterface() {

        val scroll = ScrollView(this).apply {
            setBackgroundColor(bg)
            isFillViewport = true
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(30))
            setBackgroundColor(bg)
        }

        scroll.addView(root)

        // TOP BAR
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val back = text("‹", 36f, cyan, true)
        back.setOnClickListener { finish() }
        top.addView(back, LinearLayout.LayoutParams(dp(45), dp(50)))

        val titleBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        titleBox.addView(text("J.A.R.V.I.S", 19f, white, true))
        titleBox.addView(text("VISION SYSTEM  /  V 1.0", 10f, cyan, true))

        top.addView(titleBox)
        top.addView(
            text("● ONLINE", 11f, Color.rgb(70, 245, 176), true),
            LinearLayout.LayoutParams(0, dp(40), 1f).apply {
                gravity = Gravity.CENTER_VERTICAL
            }
        )
        root.addView(top)

        addLine(root)

        // HERO
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(0, dp(22), 0, dp(20))
        }

        hero.addView(text("VISION INTELLIGENCE", 23f, cyan, true))
        hero.addView(text("SEE  •  UNDERSTAND  •  CREATE", 11f, muted, true))
        hero.addView(text("AI IMAGE LAB", 10f, blue, true))

        root.addView(hero)

        // ORIGINAL IMAGE PANEL
        root.addView(sectionHeader("01  /  SOURCE IMAGE"))

        val originalPanel = card()

        originalView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            minimumHeight = dp(190)
            setBackgroundColor(Color.rgb(4, 13, 27))
        }

        originalPanel.addView(
            originalView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(230)
            )
        )

        originalPanel.addView(
            text("ORIGINAL PHOTO", 10f, cyan, true).apply {
                setPadding(0, dp(10), 0, dp(2))
            }
        )

        root.addView(originalPanel)

        // IMPORT BUTTONS
        val importRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val camera = button("CAMERA")
        camera.setOnClickListener {
            cameraLauncher.launch(null)
        }

        val gallery = button("GALLERY")
        gallery.setOnClickListener {
            galleryLauncher.launch("image/*")
        }

        importRow.addView(camera, weightParams())
        importRow.addView(gallery, weightParams())

        root.addView(importRow)

        // EDIT PROMPT
        root.addView(sectionHeader("02  /  AI INSTRUCTIONS"))

        promptInput = EditText(this).apply {
            hint = "Example: Remove hair and make the head bald..."
            setHintTextColor(muted)
            setTextColor(white)
            textSize = 14f
            minLines = 2
            maxLines = 4
            gravity = Gravity.TOP
            setPadding(dp(15), dp(14), dp(15), dp(14))
            background = rounded(panelColor, cyan, 1)
        }

        root.addView(
            promptInput,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
            }
        )

        // QUICK PROMPTS
        root.addView(text("QUICK ACTIONS", 10f, muted, true).apply {
            setPadding(0, dp(15), 0, dp(8))
        })

        val quickRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        val quickRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        addQuick(quickRow1, "Remove hair", "Remove the hair from the head and create a realistic completely bald hairstyle. Preserve facial identity.")
        addQuick(quickRow1, "New background", "Replace the background with a beautiful professional studio background. Keep the person unchanged.")
        addQuick(quickRow2, "HD enhance", "Enhance image clarity, details, lighting and sharpness while keeping the original person and composition.")
        addQuick(quickRow2, "Cinematic", "Give this photograph a realistic cinematic color grade and professional portrait lighting.")

        root.addView(quickRow1)
        root.addView(quickRow2)

        // ACTION BUTTONS
        editButton = button("✦  GENERATE EDITED PHOTO")
        editButton.setOnClickListener { runImageEdit() }
        root.addView(editButton)

        analyzeButton = button("⌕  ANALYZE IMAGE")
        analyzeButton.setOnClickListener { runAnalysis() }
        root.addView(analyzeButton)

        // STATUS
        statusText = text(
            "SYSTEM READY • WAITING FOR IMAGE",
            11f,
            cyan,
            true
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(18), 0, dp(12))
        }
        root.addView(statusText)

        // RESULT
        resultPanel = card().apply {
            visibility = View.GONE
        }

        resultPanel.addView(sectionHeader("03  /  AI GENERATED RESULT"))

        editedView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            adjustViewBounds = true
            minimumHeight = dp(220)
            setBackgroundColor(Color.rgb(4, 13, 27))
        }

        resultPanel.addView(
            editedView,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(260)
            )
        )

        resultPanel.addView(
            text("GENERATED BY JARVIS VISION", 10f, cyan, true).apply {
                setPadding(0, dp(10), 0, dp(10))
            }
        )

        saveButton = button("SAVE TO GALLERY")
        saveButton.setOnClickListener { saveEditedImage() }
        resultPanel.addView(saveButton)

        val shareButton = button("SHARE IMAGE")
        shareButton.setOnClickListener { shareEditedImage() }
        resultPanel.addView(shareButton)

        root.addView(resultPanel)

        val footer = text(
            "JARVIS PERSONAL INTELLIGENCE SYSTEM",
            10f,
            muted,
            true
        )
        footer.gravity = Gravity.CENTER
        footer.setPadding(0, dp(25), 0, dp(5))
        root.addView(footer)

        setContentView(scroll)
    }

    private fun runImageEdit() {
        if (selectedUri == null && originalBitmap == null) {
            toast("Please select a photo first.")
            return
        }

        val instruction = promptInput.text.toString().trim()
        if (instruction.isBlank()) {
            toast("Please enter an editing instruction.")
            return
        }

        setBusy(true, "AI IMAGE ENGINE IS WORKING...")

        Thread {
            val result = VisionBrain.editImage(
                this,
                selectedUri,
                originalBitmap,
                instruction
            )

            runOnUiThread {
                setBusy(false, "EDIT REQUEST FINISHED")

                if (result.bitmap != null) {
                    editedBitmap = result.bitmap
                    editedView.setImageBitmap(result.bitmap)
                    resultPanel.visibility = View.VISIBLE
                    statusText.text = "✦ IMAGE GENERATED SUCCESSFULLY"
                } else {
                    toast(result.message)
                    statusText.text = "IMAGE GENERATION FAILED"
                }
            }
        }.start()
    }

    private fun runAnalysis() {
        if (selectedUri == null && originalBitmap == null) {
            toast("Please select a photo first.")
            return
        }

        val question = promptInput.text.toString()
            .ifBlank { "Describe this image in detail." }

        setBusy(true, "VISION ENGINE ANALYZING...")

        Thread {
            val answer = VisionBrain.analyze(
                this,
                selectedUri,
                originalBitmap,
                question
            )

            runOnUiThread {
                setBusy(false, "ANALYSIS COMPLETED")
                toast(answer)
            }
        }.start()
    }

    private fun setBusy(busy: Boolean, message: String) {
        editButton.isEnabled = !busy
        analyzeButton.isEnabled = !busy
        statusText.text = message

        editButton.alpha = if (busy) 0.5f else 1f
        analyzeButton.alpha = if (busy) 0.5f else 1f
    }

    private fun saveEditedImage() {
        val bitmap = editedBitmap ?: return

        try {
            val values = ContentValues().apply {
                put(
                    MediaStore.Images.Media.DISPLAY_NAME,
                    "JARVIS_EDIT_${System.currentTimeMillis()}.png"
                )
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "Pictures/JARVIS"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val uri = contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values
            ) ?: throw Exception("Could not create gallery file.")

            contentResolver.openOutputStream(uri)?.use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            } ?: throw Exception("Could not save image.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val complete = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                contentResolver.update(uri, complete, null, null)
            }

            toast("Image saved to Pictures/JARVIS")

        } catch (e: Exception) {
            toast("Save failed: ${e.message}")
        }
    }

    private fun shareEditedImage() {
        val bitmap = editedBitmap ?: return

        try {
            val values = ContentValues().apply {
                put(
                    MediaStore.Images.Media.DISPLAY_NAME,
                    "JARVIS_SHARE_${System.currentTimeMillis()}.png"
                )
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "Pictures/JARVIS"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }

            val uri = contentResolver.insert(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                values
            ) ?: throw Exception("Could not prepare image.")

            contentResolver.openOutputStream(uri)?.use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            } ?: throw Exception("Could not prepare image.")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val complete = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                contentResolver.update(uri, complete, null, null)
            }

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/png"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            startActivity(Intent.createChooser(shareIntent, "Share JARVIS Image"))

        } catch (e: Exception) {
            toast("Share failed: ${e.message}")
        }
    }

    private fun addQuick(
        row: LinearLayout,
        label: String,
        prompt: String
    ) {
        val b = button(label)
        b.textSize = 10f
        b.setOnClickListener {
            promptInput.setText(prompt)
        }
        row.addView(b, weightParams())
    }

    private fun sectionHeader(value: String): TextView {
        return text(value, 12f, cyan, true).apply {
            setPadding(0, dp(18), 0, dp(9))
        }
    }

    private fun card(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(12), dp(12), dp(12))
            background = rounded(panelColor, Color.rgb(27, 92, 130), 1)
        }
    }

    private fun button(value: String): Button {
        return Button(this).apply {
            text = value
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(white)
            isAllCaps = false
            background = rounded(blue, cyan, 1)
            minHeight = dp(48)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(dp(4), dp(7), dp(4), dp(7))
            }
        }
    }

    private fun text(
        value: String,
        size: Float,
        color: Int,
        bold: Boolean
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }
    }

    private fun addLine(root: LinearLayout) {
        val line = View(this).apply {
            setBackgroundColor(Color.rgb(28, 91, 125))
        }
        root.addView(
            line,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(1)
            )
        )
    }

    private fun rounded(
        color: Int,
        stroke: Int,
        width: Int
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(12).toFloat()
            setStroke(dp(width), stroke)
        }
    }

    private fun weightParams(): LinearLayout.LayoutParams {
        return LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        )
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
