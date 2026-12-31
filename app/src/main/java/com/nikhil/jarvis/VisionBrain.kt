package com.nikhil.jarvis

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

data class VisionEditResult(
    val bitmap: Bitmap?,
    val message: String
)

object VisionBrain {

    private const val ANALYSIS_MODEL = "gemini-3.1-flash-lite"
    private const val EDIT_MODEL = "gemini-3.1-flash-image"

    private val client = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(180, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private fun apiKey(context: Context): String {
        return Prefs.get(context, "claude_key")
    }

    private fun getImageBytes(
        context: Context,
        uri: Uri?,
        bitmap: Bitmap?
    ): ByteArray? {
        return try {
            when {
                uri != null -> {
                    val input = context.contentResolver.openInputStream(uri)
                        ?: return null

                    input.use {
                        val image = BitmapFactory.decodeStream(it)
                            ?: return null
                        compressImage(image)
                    }
                }

                bitmap != null -> compressImage(bitmap)

                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    fun analyze(
        context: Context,
        uri: Uri?,
        bitmap: Bitmap?,
        question: String
    ): String {

        val key = apiKey(context)

        if (key.isBlank()) {
            return "Gemini API key missing. Please check JARVIS Settings."
        }

        val bytes = getImageBytes(context, uri, bitmap)
            ?: return "Could not read the selected image."

        val parts = JSONArray()
            .put(
                JSONObject().put(
                    "text",
                    """
                    You are JARVIS Vision.
                    Analyze the supplied photograph accurately.
                    Answer in the user's language.
                    Do not invent details.
                    User question: $question
                    """.trimIndent()
                )
            )
            .put(
                JSONObject().put(
                    "inlineData",
                    JSONObject()
                        .put("mimeType", "image/jpeg")
                        .put(
                            "data",
                            Base64.encodeToString(bytes, Base64.NO_WRAP)
                        )
                )
            )

        val body = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put("parts", parts)
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.4)
                    .put("maxOutputTokens", 1000)
            )

        return sendRequest(key, ANALYSIS_MODEL, body).let { response ->

            if (response.startsWith("ERROR:")) {
                response.removePrefix("ERROR:")
            } else {
                try {
                    val json = JSONObject(response)

                    val output = json.optJSONArray("candidates")
                        ?.optJSONObject(0)
                        ?.optJSONObject("content")
                        ?.optJSONArray("parts")

                    val answer = StringBuilder()

                    if (output != null) {
                        for (i in 0 until output.length()) {
                            answer.append(
                                output.optJSONObject(i)
                                    ?.optString("text", "")
                                    .orEmpty()
                            )
                        }
                    }

                    answer.toString().ifBlank {
                        "JARVIS could not read the response."
                    }

                } catch (_: Exception) {
                    "Could not understand the AI response."
                }
            }
        }
    }

    fun editImage(
        context: Context,
        uri: Uri?,
        bitmap: Bitmap?,
        instruction: String
    ): VisionEditResult {

        val key = apiKey(context)

        if (key.isBlank()) {
            return VisionEditResult(
                null,
                "Gemini API key missing. Check JARVIS Settings."
            )
        }

        val bytes = getImageBytes(context, uri, bitmap)
            ?: return VisionEditResult(
                null,
                "Could not read the selected photo."
            )

        val prompt = """
            Edit the supplied original photograph according to this instruction:

            "$instruction"

            IMPORTANT:
            - Return an actual edited image, not just a written description.
            - Preserve the original person's identity and recognizable facial features.
            - Keep all parts unchanged unless the user specifically requests a change.
            - Make the requested edit look realistic and natural.
            - Preserve original composition and image quality where possible.
            - Do not add unnecessary objects, text, logos or watermarks.
        """.trimIndent()

        val parts = JSONArray()
            .put(
                JSONObject().put(
                    "inlineData",
                    JSONObject()
                        .put("mimeType", "image/jpeg")
                        .put(
                            "data",
                            Base64.encodeToString(bytes, Base64.NO_WRAP)
                        )
                )
            )
            .put(
                JSONObject().put("text", prompt)
            )

        val body = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject().put("parts", parts)
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put(
                        "responseModalities",
                        JSONArray()
                            .put("TEXT")
                            .put("IMAGE")
                    )
                    .put("temperature", 0.4)
            )

        val raw = sendRequest(key, EDIT_MODEL, body)

        if (raw.startsWith("ERROR:")) {
            return VisionEditResult(
                null,
                raw.removePrefix("ERROR:")
            )
        }

        return try {

            val json = JSONObject(raw)

            val candidates = json.optJSONArray("candidates")

            val outputParts = candidates
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")

            var outputBitmap: Bitmap? = null
            val text = StringBuilder()

            if (outputParts != null) {

                for (i in 0 until outputParts.length()) {

                    val part = outputParts.optJSONObject(i)
                        ?: continue

                    text.append(part.optString("text", ""))

                    val imageData = part.optJSONObject("inlineData")
                        ?: part.optJSONObject("inline_data")

                    val encoded = imageData
                        ?.optString("data")
                        .orEmpty()

                    if (encoded.isNotBlank()) {

                        val imageBytes = Base64.decode(
                            encoded,
                            Base64.DEFAULT
                        )

                        outputBitmap = BitmapFactory.decodeByteArray(
                            imageBytes,
                            0,
                            imageBytes.size
                        )
                    }
                }
            }

            if (outputBitmap == null) {

                VisionEditResult(
                    null,
                    text.toString().ifBlank {
                        "AI returned no edited image. Please try again."
                    }
                )

            } else {

                VisionEditResult(
                    outputBitmap,
                    text.toString().ifBlank {
                        "Image editing completed successfully."
                    }
                )
            }

        } catch (e: Exception) {

            VisionEditResult(
                null,
                "Could not process edited image: ${e.message}"
            )
        }
    }

    private fun sendRequest(
        key: String,
        model: String,
        body: JSONObject
    ): String {

        val request = Request.Builder()
            .url(
                "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent"
            )
            .header("x-goog-api-key", key)
            .post(
                body.toString().toRequestBody(
                    "application/json".toMediaType()
                )
            )
            .build()

        return try {

            client.newCall(request).execute().use { response ->

                val raw = response.body?.string().orEmpty()

                if (!response.isSuccessful) {

                    val errorText = try {

                        val error = JSONObject(raw)
                            .optJSONObject("error")

                        val details = error?.optJSONArray("details")

                        buildString {

                            append("Gemini API Error: ")
                            append(response.code)

                            append("\nStatus: ")
                            append(
                                error?.optString("status", "Unknown")
                            )

                            append("\nMessage: ")
                            append(
                                error?.optString(
                                    "message",
                                    "Unknown error"
                                )
                            )

                            if (details != null) {
                                append("\nDetails: ")
                                append(details.toString())
                            }
                        }

                    } catch (_: Exception) {

                        raw.take(2000)
                    }

                    "ERROR:$errorText"

                } else {

                    raw
                }
            }

        } catch (e: Exception) {

            "ERROR:Connection failed: ${e.message}"
        }
    }

    private fun compressImage(source: Bitmap): ByteArray {

        val maxSide = 1600
        val largest = maxOf(source.width, source.height)

        val scaled = if (largest > maxSide) {

            val ratio = maxSide.toFloat() / largest

            Bitmap.createScaledBitmap(
                source,
                (source.width * ratio).toInt().coerceAtLeast(1),
                (source.height * ratio).toInt().coerceAtLeast(1),
                true
            )

        } else {

            source
        }

        val output = ByteArrayOutputStream()

        scaled.compress(
            Bitmap.CompressFormat.JPEG,
            90,
            output
        )

        if (scaled !== source) {
            scaled.recycle()
        }

        return output.toByteArray()
    }
}
