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

object VisionBrain {

    private const val MODEL = "gemini-3.1-flash-lite"

    private val client = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(100, TimeUnit.SECONDS)
        .build()

    fun analyze(
        context: Context,
        uri: Uri?,
        bitmap: Bitmap?,
        question: String
    ): String {

        val apiKey = Prefs.get(context, "claude_key")
        if (apiKey.isBlank()) {
            return "Gemini API key is missing. Open JARVIS Settings and save your API key first."
        }

        val imageBytes = when {
            uri != null -> {
                val input = context.contentResolver.openInputStream(uri)
                    ?: return "Could not open the selected photo."
                input.use {
                    val original = BitmapFactory.decodeStream(it)
                        ?: return "Could not read this image."
                    compressImage(original)
                }
            }
            bitmap != null -> compressImage(bitmap)
            else -> return "No photo selected."
        }

        val encodedImage = Base64.encodeToString(imageBytes, Base64.NO_WRAP)

        val parts = JSONArray()
            .put(
                JSONObject().put(
                    "text",
                    """
You are JARVIS Vision, a helpful visual AI assistant.
Analyze only what is actually visible in the provided image.
Be accurate, clear and honest. If something is uncertain, say so.
Answer the user's question in the same language they used.
User question: $question
                    """.trimIndent()
                )
            )
            .put(
                JSONObject().put(
                    "inline_data",
                    JSONObject()
                        .put("mime_type", "image/jpeg")
                        .put("data", encodedImage)
                )
            )

        val body = JSONObject()
            .put(
                "contents",
                JSONArray().put(
                    JSONObject()
                        .put("role", "user")
                        .put("parts", parts)
                )
            )
            .put(
                "generationConfig",
                JSONObject()
                    .put("temperature", 0.4)
                    .put("maxOutputTokens", 900)
            )

        val request = Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/models/$MODEL:generateContent")
            .header("x-goog-api-key", apiKey)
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
                    val message = try {
                        JSONObject(raw).getJSONObject("error")
                            .optString("message", "Unknown API error")
                    } catch (_: Exception) {
                        raw.take(300)
                    }
                    return "Gemini API error ${response.code}: $message"
                }

                val json = JSONObject(raw)
                val candidates = json.optJSONArray("candidates")
                val responseParts = candidates
                    ?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")

                val answer = StringBuilder()
                if (responseParts != null) {
                    for (i in 0 until responseParts.length()) {
                        answer.append(
                            responseParts.optJSONObject(i)
                                ?.optString("text", "").orEmpty()
                        )
                    }
                }

                answer.toString().trim().ifBlank {
                    "I couldn't get a readable response. Please try again."
                }
            }
        } catch (e: Exception) {
            "Connection failed: ${e.message ?: "Please check your internet."}"
        }
    }

    private fun compressImage(source: Bitmap): ByteArray {
        val maxSide = 1600
        val largest = maxOf(source.width, source.height)

        val scaled = if (largest > maxSide) {
            val ratio = maxSide.toFloat() / largest.toFloat()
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
        scaled.compress(Bitmap.CompressFormat.JPEG, 85, output)

        if (scaled !== source) scaled.recycle()

        return output.toByteArray()
    }
}
