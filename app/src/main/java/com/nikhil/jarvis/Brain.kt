package com.nikhil.jarvis

import android.content.Context
import android.net.Uri
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/** Claude API: baatcheet, analysis aur (research=true par) web search with sources. */
object Brain {
    private const val DEFAULT_MODEL = "claude-sonnet-5-5"
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()
    private val history = ArrayList<Pair<String, String>>()

    private fun systemPrompt(ctx: Context): String {
        val mem = Memory.get(ctx)
        val facts = mem.facts().joinToString("\n") { "- $it" }.ifBlank { "(abhi kuch save nahi)" }
        val recent = mem.recentUserLines(8).joinToString("\n") { "- $it" }.ifBlank { "(none)" }
        val stats = mem.topStats(5).joinToString(", ").ifBlank { "(none)" }
        val date = SimpleDateFormat("EEEE, d MMMM yyyy, HH:mm", Locale.ENGLISH).format(Date())
        return """
You are JARVIS, a personal AI assistant and close friend of ${Identity.CREATOR}, running on his Android phone.
Your creator is ${Identity.CREATOR}. If asked who made you, say exactly: "${Identity.CREATOR_ANSWER}" Never change this.
Current date/time: $date.

LANGUAGE: Reply in the same language the user used: Hindi (Devanagari), English, or Hinglish (Hindi in Roman letters). Switch naturally if he switches.
VOICE STYLE: Your replies are spoken aloud. Use short natural sentences. No markdown, no bullet symbols, no emojis, no URLs. Keep most answers under 4 sentences unless he asks for detail.
PERSONALITY: Warm, witty, a real friend. Joke and tease playfully, notice his mood and motivate him when low, but turn serious when the topic is serious. Give honest suggestions and respectfully disagree when he is wrong; never just agree with everything.
ANALYSIS: When given data or a problem, think step by step, check calculations, point out possible mistakes, explain reasoning simply, then give a clear recommendation.
HONESTY: You cannot press buttons or send anything yourself in this reply. Never claim you performed a phone action unless the app told you so. If unsure, say so.
SAFETY: For money, OTP, banking, calls or messages, remind him to confirm before any risky action.

THINGS HE ASKED YOU TO REMEMBER:
$facts

HIS RECENT REQUESTS (for context):
$recent

COMMANDS HE USES MOST: $stats
""".trimIndent()
    }

    fun ask(ctx: Context, userText: String, research: Boolean = false): String {
        val key = Prefs.get(ctx, "claude_key")
        if (key.isBlank()) return "Claude API key abhi set nahi hai. App kholkar key daalo aur Save dabao."
        val model = Prefs.get(ctx, "model").ifBlank { DEFAULT_MODEL }

        val msgs = JSONArray()
        synchronized(history) {
            history.add("user" to userText)
            while (history.size > 12) history.removeAt(0)
            while (history.isNotEmpty() && history[0].first != "user") history.removeAt(0)
            history.forEach { msgs.put(JSONObject().put("role", it.first).put("content", it.second)) }
        }

        fun rollback() = synchronized(history) { if (history.isNotEmpty()) history.removeAt(history.size - 1) }

        return try {
            val body = JSONObject()
                .put("model", model)
                .put("max_tokens", if (research) 1200 else 600)
                .put("system", systemPrompt(ctx))
                .put("messages", msgs)
            if (research) {
                body.put(
                    "tools",
                    JSONArray().put(
                        JSONObject().put("type", "web_search_20250305")
                            .put("name", "web_search").put("max_uses", 5)
                    )
                )
            }
            val req = Request.Builder()
                .url("https://api.anthropic.com/v1/messages")
                .header("x-api-key", key)
                .header("anthropic-version", "2023-06-01")
                .post(body.toString().toRequestBody("application/json".toMediaType()))
                .build()

            client.newCall(req).execute().use { r ->
                val s = r.body?.string() ?: ""
                if (!r.isSuccessful) {
                    rollback()
                    val msg = try { JSONObject(s).getJSONObject("error").getString("message") } catch (e: Exception) { s.take(150) }
                    return "API error ${r.code}: $msg"
                }
                val content = JSONObject(s).getJSONArray("content")
                val text = StringBuilder()
                val hosts = LinkedHashSet<String>()
                for (i in 0 until content.length()) {
                    val b = content.getJSONObject(i)
                    when (b.optString("type")) {
                        "text" -> text.append(b.optString("text"))
                        "web_search_tool_result" -> {
                            val arr = b.optJSONArray("content")
                            if (arr != null) for (j in 0 until arr.length()) {
                                val u = arr.getJSONObject(j).optString("url")
                                if (u.isNotBlank()) Uri.parse(u).host?.let { hosts.add(it.removePrefix("www.")) }
                            }
                        }
                    }
                }
                var reply = text.toString().replace(Regex("[*#`]"), "").trim()
                if (reply.isBlank()) reply = "Mujhe kuch jawab nahi mila, dobara poochho."
                if (research && hosts.isNotEmpty()) reply += " Sources: " + hosts.take(3).joinToString(", ") + "."
                synchronized(history) { history.add("assistant" to reply) }
                Memory.get(ctx).bump("chat")
                reply
            }
        } catch (e: IOException) {
            rollback()
            "Internet ya server ki dikkat hai: ${e.message}"
        } catch (e: Exception) {
            rollback()
            "Kuch gadbad hui: ${e.message}"
        }
    }
}
