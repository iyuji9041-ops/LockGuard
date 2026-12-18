package com.lockguard.protector.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

data class TelegramUpdate(
    val updateId: Long,
    val chatId: String,
    val text: String,
    val senderName: String
)

sealed interface TelegramResult<out T> {
    data class Success<T>(val data: T) : TelegramResult<T>
    data class Error(val message: String) : TelegramResult<Nothing>
}

object TelegramClient {
    private const val BASE_URL = "https://api.telegram.org/bot"

    suspend fun verifyBot(token: String): TelegramResult<String> = withContext(Dispatchers.IO) {
        val clean = token.trim()
        if (clean.isEmpty()) return@withContext TelegramResult.Error("Bot token is empty")
        return@withContext try {
            val json = getJson("${BASE_URL}$clean/getMe", timeoutMs = 15_000)
            if (json.optBoolean("ok")) {
                val username = json.optJSONObject("result")?.optString("username").orEmpty()
                TelegramResult.Success(if (username.isNotEmpty()) "@$username" else "Verified")
            } else {
                TelegramResult.Error(json.optString("description", "Invalid bot token"))
            }
        } catch (e: Exception) {
            TelegramResult.Error(e.message ?: "Network error")
        }
    }

    suspend fun sendMessage(
        token: String,
        chatId: String,
        text: String
    ): TelegramResult<Unit> = withContext(Dispatchers.IO) {
        val cleanToken = token.trim()
        val cleanChatId = chatId.trim()
        if (cleanToken.isEmpty() || cleanChatId.isEmpty()) {
            return@withContext TelegramResult.Error("Token or Chat ID missing")
        }
        return@withContext try {
            val payload = JSONObject().apply {
                put("chat_id", cleanChatId)
                put("text", text)
            }
            val json = postJson("${BASE_URL}$cleanToken/sendMessage", payload, timeoutMs = 15_000)
            if (json.optBoolean("ok")) {
                TelegramResult.Success(Unit)
            } else {
                TelegramResult.Error(json.optString("description", "Telegram API error"))
            }
        } catch (e: Exception) {
            TelegramResult.Error(e.message ?: "Network error")
        }
    }

    suspend fun sendLocation(
        token: String,
        chatId: String,
        latitude: Double,
        longitude: Double
    ): TelegramResult<Unit> = withContext(Dispatchers.IO) {
        val cleanToken = token.trim()
        val cleanChatId = chatId.trim()
        if (cleanToken.isEmpty() || cleanChatId.isEmpty()) {
            return@withContext TelegramResult.Error("Token or Chat ID missing")
        }
        return@withContext try {
            val payload = JSONObject().apply {
                put("chat_id", cleanChatId)
                put("latitude", latitude)
                put("longitude", longitude)
            }
            val json = postJson("${BASE_URL}$cleanToken/sendLocation", payload, timeoutMs = 15_000)
            if (json.optBoolean("ok")) {
                TelegramResult.Success(Unit)
            } else {
                TelegramResult.Error(json.optString("description", "Telegram API error"))
            }
        } catch (e: Exception) {
            TelegramResult.Error(e.message ?: "Network error")
        }
    }

    suspend fun getUpdates(
        token: String,
        offset: Long,
        longPollSeconds: Int = 25
    ): TelegramResult<List<TelegramUpdate>> = withContext(Dispatchers.IO) {
        val cleanToken = token.trim()
        if (cleanToken.isEmpty()) return@withContext TelegramResult.Error("Token missing")

        return@withContext try {
            val url = "${BASE_URL}$cleanToken/getUpdates?offset=$offset&timeout=$longPollSeconds&allowed_updates=%5B%22message%22%5D"
            val json = getJson(url, timeoutMs = (longPollSeconds + 10) * 1000)
            if (!json.optBoolean("ok")) {
                return@withContext TelegramResult.Error(json.optString("description", "getUpdates failed"))
            }
            val array = json.optJSONArray("result") ?: return@withContext TelegramResult.Success(emptyList())
            val updates = buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val item = array.optJSONObject(i) ?: continue
                    val updateId = item.optLong("update_id", 0L)
                    val msg = item.optJSONObject("message") ?: continue
                    val chat = msg.optJSONObject("chat") ?: continue
                    val chatId = chat.opt("id")?.toString().orEmpty()
                    val text = msg.optString("text", "").trim()
                    val from = msg.optJSONObject("from")
                    val senderName = from?.optString("first_name").orEmpty()
                    if (updateId > 0L && chatId.isNotEmpty() && text.isNotEmpty()) {
                        add(TelegramUpdate(updateId, chatId, text, senderName))
                    }
                }
            }
            TelegramResult.Success(updates)
        } catch (e: Exception) {
            TelegramResult.Error(e.message ?: "Network error")
        }
    }

    private fun getJson(urlString: String, timeoutMs: Int): JSONObject {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = timeoutMs
        }
        return readResponseJson(conn)
    }

    private fun postJson(urlString: String, body: JSONObject, timeoutMs: Int): JSONObject {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            doOutput = true
            connectTimeout = 15_000
            readTimeout = timeoutMs
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
        }
        OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
            writer.write(body.toString())
            writer.flush()
        }
        return readResponseJson(conn)
    }

    private fun readResponseJson(conn: HttpURLConnection): JSONObject {
        return try {
            val stream = if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream
            val text = BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            JSONObject(text)
        } finally {
            conn.disconnect()
        }
    }
}
