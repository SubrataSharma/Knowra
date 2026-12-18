package com.knowra.core.network.ingestion

import android.net.Uri
import android.util.Log
import com.knowra.core.common.AppError
import com.knowra.core.common.Result
import com.knowra.core.common.model.CanonicalSource
import com.knowra.core.common.model.RetrievalStatus
import com.knowra.core.common.model.SourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.security.MessageDigest
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SourceIngestionEngine @Inject constructor() {

    private val tag = "SourceIngestion"

    /**
     * Normalizes a URL: enforces HTTPS, strips tracking query parameters (UTM, ref),
     * and removes anchor fragments.
     */
    fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""

        val withScheme = if (!trimmed.startsWith("http://", ignoreCase = true) && !trimmed.startsWith("https://", ignoreCase = true)) {
            "https://$trimmed"
        } else {
            trimmed
        }

        return try {
            val uri = java.net.URI(withScheme)
            val scheme = uri.scheme?.lowercase() ?: "https"
            val host = uri.host?.lowercase() ?: return withScheme
            val path = uri.path ?: ""
            val rawQuery = uri.query

            val cleanQuery = if (!rawQuery.isNullOrBlank()) {
                val params = rawQuery.split("&").filterNot { param ->
                    val key = param.substringBefore("=").lowercase()
                    key.startsWith("utm_") || key == "fbclid" || key == "gclid" || key == "ref" || key == "source"
                }
                if (params.isNotEmpty()) "?" + params.joinToString("&") else ""
            } else ""

            "$scheme://$host$path$cleanQuery"
        } catch (e: Exception) {
            withScheme.substringBefore("#")
        }
    }

    /**
     * Ingests a public research article or web page over HTTP.
     * Complies with robots/terms: does not bypass paywalls or credentials.
     */
    suspend fun ingestUrl(rawUrl: String): Result<CanonicalSource> = withContext(Dispatchers.IO) {
        val normalized = normalizeUrl(rawUrl)
        if (normalized.isBlank()) {
            return@withContext Result.failure(AppError.NetworkError.ServerError(400, "Invalid or empty URL."))
        }

        var connection: HttpURLConnection? = null
        try {
            val url = URL(normalized)
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 15_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "KnowraResearchEngine/1.0 (+https://knowra.ai/bot; research-ingestion)")
                setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
            }

            val statusCode = connection.responseCode

            if (statusCode == 401 || statusCode == 403) {
                return@withContext Result.failure(
                    AppError.NetworkError.ServerError(statusCode, "Source requires authentication or access is restricted by publisher terms.")
                )
            }

            if (statusCode == 404) {
                return@withContext Result.failure(
                    AppError.NetworkError.ServerError(statusCode, "Source not found at specified URL.")
                )
            }

            if (statusCode !in 200..299) {
                return@withContext Result.failure(
                    AppError.NetworkError.ServerError(statusCode, "Failed to retrieve source content (HTTP $statusCode).")
                )
            }

            val rawHtml = BufferedReader(InputStreamReader(connection.inputStream, StandardCharsets.UTF_8)).use {
                it.readText()
            }

            val canonicalUrl = extractCanonicalUrl(rawHtml) ?: normalized
            val title = extractTitle(rawHtml) ?: url.host ?: "Untitled Article"
            val publisher = extractPublisher(rawHtml, url.host ?: "Unknown Publisher")
            val author = extractAuthor(rawHtml)
            val extractedText = extractReadableText(rawHtml)
            val contentHash = computeSha256(extractedText)

            val sourceId = generateDeterministicSourceId(canonicalUrl)

            val canonicalSource = CanonicalSource(
                id = sourceId,
                canonicalUrl = canonicalUrl,
                originalUrl = rawUrl,
                publisher = publisher,
                author = author,
                title = title,
                retrievedAt = System.currentTimeMillis(),
                contentHash = contentHash,
                extractedText = extractedText,
                sourceType = SourceType.WEB_PAGE,
                retrievalStatus = RetrievalStatus.SUCCESS
            )

            Result.success(canonicalSource)
        } catch (e: Exception) {
            Log.e(tag, "Failed to ingest URL $rawUrl", e)
            Result.failure(AppError.NetworkError.Timeout("Error retrieving source: ${e.message}"))
        } finally {
            connection?.disconnect()
        }
    }

    /**
     * Ingests user-submitted research notes or raw text.
     */
    fun ingestUserText(title: String, rawText: String): CanonicalSource {
        val trimmed = rawText.trim()
        val contentHash = computeSha256(trimmed)
        val id = UUID.randomUUID().toString()

        return CanonicalSource(
            id = id,
            canonicalUrl = "user://$id",
            originalUrl = "user://$id",
            publisher = "User Researcher",
            author = null,
            title = title.ifBlank { "User Research Submission" },
            retrievedAt = System.currentTimeMillis(),
            contentHash = contentHash,
            extractedText = trimmed,
            sourceType = SourceType.USER_TEXT,
            retrievalStatus = RetrievalStatus.SUCCESS
        )
    }

    private fun extractTitle(html: String): String? {
        val ogMatch = Regex("<meta\\s+property=[\"']og:title[\"']\\s+content=[\"'](.*?)[\"']", RegexOption.IGNORE_CASE).find(html)
        if (ogMatch != null) return ogMatch.groupValues[1].trim()

        val titleMatch = Regex("<title>\\s*(.*?)\\s*</title>", RegexOption.IGNORE_CASE).find(html)
        return titleMatch?.groupValues?.get(1)?.trim()
    }

    private fun extractPublisher(html: String, fallbackHost: String): String {
        val ogSiteMatch = Regex("<meta\\s+property=[\"']og:site_name[\"']\\s+content=[\"'](.*?)[\"']", RegexOption.IGNORE_CASE).find(html)
        if (ogSiteMatch != null) return ogSiteMatch.groupValues[1].trim()

        return fallbackHost.removePrefix("www.")
    }

    private fun extractAuthor(html: String): String? {
        val authorMatch = Regex("<meta\\s+name=[\"']author[\"']\\s+content=[\"'](.*?)[\"']", RegexOption.IGNORE_CASE).find(html)
        return authorMatch?.groupValues?.get(1)?.trim()
    }

    private fun extractCanonicalUrl(html: String): String? {
        val canonicalMatch = Regex("<link\\s+rel=[\"']canonical[\"']\\s+href=[\"'](.*?)[\"']", RegexOption.IGNORE_CASE).find(html)
        return canonicalMatch?.groupValues?.get(1)?.trim()
    }

    private fun extractReadableText(html: String): String {
        var cleaned = html.replace(Regex("<script[^>]*>[\\s\\S]*?</script>", RegexOption.IGNORE_CASE), "")
        cleaned = cleaned.replace(Regex("<style[^>]*>[\\s\\S]*?</style>", RegexOption.IGNORE_CASE), "")
        cleaned = cleaned.replace(Regex("<header[^>]*>[\\s\\S]*?</header>", RegexOption.IGNORE_CASE), "")
        cleaned = cleaned.replace(Regex("<footer[^>]*>[\\s\\S]*?</footer>", RegexOption.IGNORE_CASE), "")
        cleaned = cleaned.replace(Regex("<nav[^>]*>[\\s\\S]*?</nav>", RegexOption.IGNORE_CASE), "")
        cleaned = cleaned.replace(Regex("<[^>]+>"), " ")
        cleaned = cleaned.replace(Regex("&[a-zA-Z]+;"), " ")
        cleaned = cleaned.replace(Regex("\\s+"), " ").trim()
        return cleaned
    }

    fun computeSha256(text: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        val bytes = md.digest(text.toByteArray(StandardCharsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun generateDeterministicSourceId(canonicalUrl: String): String {
        val hash = computeSha256(canonicalUrl)
        return "src-${hash.take(16)}"
    }
}
