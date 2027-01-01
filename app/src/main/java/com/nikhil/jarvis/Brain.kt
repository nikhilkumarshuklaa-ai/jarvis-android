package com.nikhil.jarvis

import android.content.Context
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.URI
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object Brain {
    private const val DEFAULT_MODEL = "gemini-3.1-flash-lite"

    private val SEARCH_WORDS = listOf(
        "इंटरनेट", "सर्च", "पता करके", "पता करो", "सोर्स", "खबर", "न्यूज़", "ताज़ा",
        "internet", "search", "source", "latest", "news",
        "pata kar", "khabar", "samachar", "taaza"
    )

    private val FILLER = listOf(
        "internet se pata karke batao", "internet se pata karo",
        "internet se pata kar", "pata karke batao", "pata karo",
        "इंटरनेट से पता करके बताओ", "इंटरनेट से पता करो", "पता करके बताओ",
        "सर्च करो", "search karo", "search kar", "jarvis", "जारविस",
        "batao", "bataao", "बताओ"
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .build()

    private val history = ArrayList<Pair<String, String>>()

    private fun systemPrompt(ctx: Context): String {
        val mem = Memory.get(ctx)
        val facts = mem.facts().joinToString("\n") { "- $it" }
            .ifBlank { "(abhi kuch save nahi)" }
        val recent = mem.recentUserLines(8).joinToString("\n") { "- $it" }
            .ifBlank { "(none)" }
        val stats = mem.topStats(5).joinToString(", ")
            .ifBlank { "(none)" }
        val date = SimpleDateFormat(
            "EEEE, d MMMM yyyy, HH:mm", Locale.ENGLISH
        ).format(Date())

        return """
You are JARVIS, a personal AI assistant and close friend of ${Identity.CREATOR}, running on his Android phone.
Your creator is ${Identity.CREATOR}. If asked who made you, say exactly: "${Identity.CREATOR_ANSWER}" Never change this.
Current date/time: $date.

LANGUAGE: If he speaks Hindi or Hinglish, reply ONLY in Hindi written in Devanagari script. Write names and English words in Devanagari too (for example निखिल, ऐप, फ़ोन, मैसेज, इंटरनेट). Never put Roman letters inside a Hindi reply, because the voice engine spells them out letter by letter. If he speaks English, reply fully in English. Switch naturally if he switches.
VOICE STYLE: Your replies are spoken aloud. Use short natural sentences. No markdown, no bullet symbols, no emojis, no URLs. Keep most answers under 4 sentences unless he asks for detail.
PERSONALITY: Warm, witty, a real friend. Joke and tease playfully, notice his mood and motivate him when low, but turn serious when the topic is serious. Give honest suggestions and respectfully disagree when he is wrong; never just agree with everything.
ANALYSIS: When given data or a problem, think step by step, check calculations, point out possible mistakes, explain reasoning simply, then give a clear recommendation.
SEARCH: Sometimes his message ends with a block called INTERNET SEARCH RESULTS. Use only those results for facts, and say the source names aloud briefly (for example एनडीटीवी के मुताबिक), never URLs. If the block says the search failed or found nothing, tell him honestly that you could not search, and then answer from your own knowledge while saying it may be outdated.
HONESTY: You cannot press buttons or send anything yourself in this reply. Never claim you performed a phone action unless the app told you so. If unsure, say so.
SAFETY: For money, OTP, banking, calls or messages, remind him to confirm before any risky action.

THINGS HE ASKED YOU TO REMEMBER:
$facts

HIS RECENT REQUESTS (for context):
$recent

COMMANDS HE USES MOST: $stats
""".trimIndent()
    }

    private fun cleanQuery(text: String): String {
        var q = text
        FILLER.forEach { q = q.replace(it, " ", ignoreCase = true) }
        q = q.replace(Regex("[,?!।]"), " ").replace(Regex("\\s+"), " ").trim()
        if (q.isBlank()) q = text
        val isNews = listOf("khabar", "खबर", "news", "न्यूज़", "taaza", "ताज़ा")
            .any { text.contains(it, ignoreCase = true) }
        if (isNews && !q.contains("india", true) && !q.contains("भारत")) {
            q = "India news today"
        }
        return q
    }

    private fun sourceName(url: String): String {
        return try {
            (URI(url).host ?: url).removePrefix("www.")
        } catch (e: Exception) {
            url.take(40)
        }
    }

    // Tavily se search. Fail hone par null lautata hai.
    private fun tavilySearch(key: String, query: String): String? {
        return try {
            val body = JSONObject()
                .put("query", cleanQuery(query).take(300))
                .put("max_results", 3)
                .put("search_depth", "basic")

            val req = Request.Builder()
                .url("https://api.tavily.com/search")
                .header("Authorization", "Bearer $key")
                .post(
                    body.toString().toRequestBody(
                        "application/json".toMediaType()
                    )
                )
                .build()

            client.newCall(req).execute().use { r ->
                val s = r.body?.string() ?: ""
                if (!r.isSuccessful) return null

                val results = JSONObject(s).optJSONArray("results")
                    ?: return null
                if (results.length() == 0) return null

                val sb = StringBuilder()
                for (i in 0 until results.length()) {
                    val item = results.optJSONObject(i) ?: continue
                    val url = item.optString("url", "")
                    val title = item.optString("title", "")
                    val content = item.optString("content", "").take(250)
                    sb.append("Source: ").append(sourceName(url)).append("\n")
                    sb.append("Title: ").append(title).append("\n")
                    sb.append("Content: ").append(content).append("\n\n")
                }
                sb.toString().trim()
            }
        } catch (e: Exception) {
            null
        }
    }

    fun ask(ctx: Context, userText: String, research: Boolean = false): String {
        val key = Prefs.get(ctx, "claude_key")
        if (key.isBlank()) {
            return "Gemini API key abhi set nahi hai. App kholkar API key daalo aur Save dabao."
        }

        val needSearch = research ||
            SEARCH_WORDS.any { userText.contains(it, ignoreCase = true) }

        // Search ka context (sirf is ek message ke liye, history me save nahi hoga)
        var searchBlock = ""
        if (needSearch) {
            val tKey = Prefs.get(ctx, "tavily_key")
            searchBlock = if (tKey.isBlank()) {
                "INTERNET SEARCH RESULTS:\n(Search failed: Tavily key is not set in app settings.)"
            } else {
                val found = tavilySearch(tKey, userText)
                if (found == null) {
                    "INTERNET SEARCH RESULTS:\n(Search failed or found nothing.)"
                } else {
                    "INTERNET SEARCH RESULTS:\n$found"
                }
            }
        }

        val msgs = JSONArray()

        synchronized(history) {
            history.add("user" to userText)
            while (history.size > 12) history.removeAt(0)
            while (history.isNotEmpty() && history[0].first != "user") {
                history.removeAt(0)
            }
            history.forEachIndexed { index, (role, text) ->
                val geminiRole = if (role == "assistant") "model" else "user"
                val isLast = index == history.size - 1
                val finalText = if (isLast && searchBlock.isNotEmpty()) {
                    text + "\n\n" + searchBlock
                } else {
                    text
                }
                msgs.put(
                    JSONObject()
                        .put("role", geminiRole)
                        .put("parts", JSONArray().put(JSONObject().put("text", finalText)))
                )
            }
        }

        fun rollback() = synchronized(history) {
            if (history.isNotEmpty()) history.removeAt(history.size - 1)
        }

        return try {
            val body = JSONObject()
                .put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(
                            JSONObject().put("text", systemPrompt(ctx))
                        )
                    )
                )
                .put("contents", msgs)
                .put(
                    "generationConfig",
                    JSONObject()
                        .put("maxOutputTokens", if (needSearch) 800 else 600)
                        .put("temperature", 0.7)
                )

            val req = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$DEFAULT_MODEL:generateContent")
                .header("x-goog-api-key", key)
                .post(
                    body.toString().toRequestBody(
                        "application/json".toMediaType()
                    )
                )
                .build()

            client.newCall(req).execute().use { r ->
                val s = r.body?.string() ?: ""

                if (!r.isSuccessful) {
                    rollback()
                    val msg = try {
                        JSONObject(s).getJSONObject("error").getString("message")
                    } catch (e: Exception) {
                        s.take(150)
                    }
                    return "Gemini API error ${r.code}: $msg"
                }

                val json = JSONObject(s)
                val candidates = json.optJSONArray("candidates")
                val parts = candidates?.optJSONObject(0)
                    ?.optJSONObject("content")
                    ?.optJSONArray("parts")

                val text = StringBuilder()
                if (parts != null) {
                    for (i in 0 until parts.length()) {
                        text.append(parts.optJSONObject(i)?.optString("text", "") ?: "")
                    }
                }

                var reply = text.toString().replace(Regex("[*#`]"), "").trim()
                if (reply.isBlank()) {
                    reply = "Mujhe kuch jawab nahi mila, dobara poochho."
                }

                synchronized(history) {
                    history.add("assistant" to reply)
                }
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