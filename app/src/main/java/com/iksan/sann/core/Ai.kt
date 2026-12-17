package com.iksan.sann.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class Turn(val fromUser: Boolean, val text: String)

enum class Provider(val label: String, val defaultBase: String, val defaultModel: String) {
    GEMINI("Gemini (gratis / berbayar)", "https://generativelanguage.googleapis.com/v1beta", "gemini-3.8-flash"),
    OPENAI_COMPATIBLE("OpenAI-compatible (OpenAI, OpenRouter, Groq, dll.)", "https://openrouter.ai/api/v1", "")
}

data class AiConfig(val provider: Provider, val baseUrl: String, val model: String, val apiKey: String)

/** Satu pintu untuk semua penyedia AI, jadi upgrade cukup ganti pengaturan. */
object AiClient {
    fun chat(cfg: AiConfig, system: String, turns: List<Turn>): String {
        require(cfg.apiKey.isNotBlank()) { "API key belum diisi. Buka tab Setelan." }
        require(cfg.model.isNotBlank()) { "Nama model belum diisi. Buka tab Setelan." }
        require(cfg.baseUrl.startsWith("https://")) { "Alamat server harus diawali https://" }
        val base = cfg.baseUrl.trimEnd('/')
        return if (cfg.provider == Provider.GEMINI) {
            val res = request("$base/models/${cfg.model}:generateContent", mapOf("x-goog-api-key" to cfg.apiKey), geminiBody(system, turns))
            parseGemini(res)
        } else {
            val res = request("$base/chat/completions", mapOf("Authorization" to "Bearer ${cfg.apiKey}"), openAiBody(cfg.model, system, turns))
            parseOpenAi(res)
        }
    }

    fun geminiBody(system: String, turns: List<Turn>): String {
        val contents = JSONArray()
        turns.forEach {
            contents.put(JSONObject().put("role", if (it.fromUser) "user" else "model")
                .put("parts", JSONArray().put(JSONObject().put("text", it.text))))
        }
        return JSONObject()
            .put("system_instruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", contents).toString()
    }

    fun openAiBody(model: String, system: String, turns: List<Turn>): String {
        val messages = JSONArray().put(JSONObject().put("role", "system").put("content", system))
        turns.forEach {
            messages.put(JSONObject().put("role", if (it.fromUser) "user" else "assistant").put("content", it.text))
        }
        return JSONObject().put("model", model).put("messages", messages).toString()
    }

    fun parseGemini(json: String): String {
        val parts = JSONObject(json).optJSONArray("candidates")?.optJSONObject(0)
            ?.optJSONObject("content")?.optJSONArray("parts")
        val text = buildString {
            for (i in 0 until (parts?.length() ?: 0)) {
                val p = parts!!.getJSONObject(i)
                if (!p.optBoolean("thought")) append(p.optString("text"))
            }
        }.trim()
        if (text.isEmpty()) throw IOException("AI tidak mengirim jawaban (mungkin diblokir filter keamanan).")
        return text
    }

    fun parseOpenAi(json: String): String {
        val msg = JSONObject(json).optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")
        val text = if (msg == null || msg.isNull("content")) "" else msg.optString("content").trim()
        if (text.isEmpty()) throw IOException("AI tidak mengirim jawaban.")
        return text
    }

    private fun request(url: String, headers: Map<String, String>, body: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        try {
            c.requestMethod = "POST"
            c.connectTimeout = 15_000
            c.readTimeout = 90_000
            c.doOutput = true
            c.instanceFollowRedirects = false
            c.setRequestProperty("Content-Type", "application/json")
            headers.forEach { (k, v) -> c.setRequestProperty(k, v) }
            c.outputStream.use { it.write(body.toByteArray()) }
            val code = c.responseCode
            if (code in 200..299) return c.inputStream.bufferedReader().use { it.readText() }
            val err = c.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
            val detail = runCatching { JSONObject(err).getJSONObject("error").getString("message") }.getOrDefault("").take(300)
            throw IOException(
                when (code) {
                    401, 403 -> "API key ditolak ($code). $detail"
                    404 -> "Model atau alamat server tidak ditemukan (404). $detail"
                    429 -> "Kuota habis atau terlalu cepat (429). Tunggu sebentar. $detail"
                    else -> "Server error $code. $detail"
                }
            )
        } finally {
            c.disconnect()
        }
    }
}
