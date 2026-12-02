package com.voraplay.app.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

data class TelegramDocument(
    val messageId: Long,
    val caption: String,
    val sizeBytes: Long
)

data class TelegramDocumentMatch(
    val title: String,
    val indexTitle: String,
    val files: List<TelegramDocument>
)

data class TelegramPlayback(
    val streamUrl: String,
    val filename: String,
    val mimeType: String,
    val sizeBytes: Long
)

/** Connects VoraPlay to the owner's authenticated FileBot Telegram document API. */
class TelegramLibraryClient(
    private val baseUrl: String,
    private val apiKey: String
) {
    suspend fun search(query: String): Result<List<TelegramDocumentMatch>> = withContext(Dispatchers.IO) {
        runCatching {
            validateConfiguration()
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val json = request("$baseUrl/api/voraplay/search?q=$encoded")
            val items = json.optJSONArray("items") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val files = item.optJSONArray("files") ?: continue
                    val parsedFiles = buildList {
                        for (j in 0 until files.length()) {
                            val file = files.optJSONObject(j) ?: continue
                            val id = file.optLong("message_id", 0L)
                            val size = file.optLong("size_bytes", 0L)
                            if (id > 0 && size > 0 && size <= 20L * 1024 * 1024 * 1024) {
                                add(TelegramDocument(
                                    messageId = id,
                                    caption = file.optString("caption").ifBlank { item.optString("title") },
                                    sizeBytes = size
                                ))
                            }
                        }
                    }
                    if (parsedFiles.isNotEmpty()) add(TelegramDocumentMatch(
                        title = item.optString("title").ifBlank { item.optString("index_title") },
                        indexTitle = item.optString("index_title"),
                        files = parsedFiles
                    ))
                }
            }
        }
    }

    suspend fun resolve(query: String, document: TelegramDocument): Result<TelegramPlayback> =
        withContext(Dispatchers.IO) {
            runCatching {
                validateConfiguration()
                val encoded = URLEncoder.encode(query.trim(), "UTF-8")
                val json = request(
                    "$baseUrl/api/voraplay/resolve?q=$encoded&message_id=${document.messageId}"
                )
                val streamUrl = json.optString("stream_url")
                val parsed = URL(streamUrl)
                val configured = URL(baseUrl)
                require(parsed.protocol.equals("https", true) &&
                    parsed.host.equals(configured.host, true) &&
                    parsed.port == configured.port &&
                    parsed.userInfo == null) {
                    "The backend returned an invalid playback URL."
                }
                val size = json.optLong("size_bytes", document.sizeBytes)
                require(size in 1..(20L * 1024 * 1024 * 1024)) { "FileBot returned a file size outside VoraPlay’s 20 GiB playback limit." }
                TelegramPlayback(
                    streamUrl = streamUrl,
                    filename = json.optString("filename").ifBlank { document.caption },
                    mimeType = json.optString("mime_type").ifBlank { "video/*" },
                    sizeBytes = size
                )
            }
        }

    private fun validateConfiguration() {
        val parsed = URL(baseUrl)
        require(parsed.protocol.equals("https", true) && parsed.host.isNotBlank() &&
            parsed.userInfo == null && parsed.query == null && parsed.ref == null) {
            "Enter your FileBot backend HTTPS URL in Settings."
        }
        require(apiKey.isNotBlank()) { "Enter your FileBot API key in Settings." }
    }

    private fun request(endpoint: String): JSONObject {
        val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 12000
            readTimeout = 15000
            instanceFollowRedirects = false
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-VoraPlay-Key", apiKey)
        }
        try {
            val code = connection.responseCode
            val body = (if (code in 200..299) connection.inputStream else connection.errorStream)
                .bufferedReader().use { it.readText() }
            if (code !in 200..299) {
                val detail = runCatching {
                    JSONObject(body).optString("detail").takeIf { it.isNotBlank() }
                }.getOrNull()
                val message = when (code) {
                    401 -> "FileBot rejected the VoraPlay API key."
                    503 -> "FileBot VoraPlay API is not configured."
                    413 -> detail ?: "FileBot rejected this document as too large."
                    else -> detail ?: "FileBot request failed ($code)."
                }
                throw IllegalStateException("$message (HTTP $code)")
            }
            require(body.length <= 512_000) { "FileBot response is too large." }
            return JSONObject(body)
        } finally {
            connection.disconnect()
        }
    }
}
