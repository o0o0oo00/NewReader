package com.zcy.reader.source

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL
import java.net.URLEncoder
import java.nio.charset.Charset
import java.util.zip.GZIPInputStream

private const val UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 7) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0 Mobile Safari/537.36"

actual fun defaultHttpFetcher(): HttpFetcher = UrlConnectionFetcher

actual fun resolveUrl(base: String, ref: String): String {
    val r = ref.trim()
    if (r.isEmpty()) return ""
    if (r.startsWith("http://", true) || r.startsWith("https://", true)) return r
    if (r.startsWith("//")) return (if (base.startsWith("https")) "https:" else "http:") + r
    return runCatching { URI(base).resolve(r.replace(" ", "%20")).toString() }.getOrDefault(r)
}

actual fun encodeQuery(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

private object UrlConnectionFetcher : HttpFetcher {

    override suspend fun fetch(request: HttpRequest): HttpResponse = withContext(Dispatchers.IO) {
        val conn = (URL(request.url).openConnection() as HttpURLConnection).apply {
            requestMethod = request.method.uppercase()
            connectTimeout = 10_000
            readTimeout = 20_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", UA)
            setRequestProperty("Accept", "text/html,application/xhtml+xml,application/json;q=0.9,*/*;q=0.8")
            setRequestProperty("Accept-Language", "zh-CN,zh;q=0.9")
            setRequestProperty("Accept-Encoding", "gzip")
            request.headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        try {
            if (request.body != null && request.method.uppercase() != "GET") {
                conn.doOutput = true
                val bytes = request.body.toByteArray(Charsets.UTF_8)
                conn.setFixedLengthStreamingMode(bytes.size)
                conn.outputStream.use { it.write(bytes) }
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                throw HttpException(code, conn.url.toString())
            }
            val raw = (if (conn.contentEncoding?.contains("gzip", true) == true) {
                GZIPInputStream(conn.inputStream)
            } else {
                conn.inputStream
            }).use { readAll(it) }
            val encoding = conn.contentEncoding.orEmpty()
            val bytes = if (!encoding.contains("gzip", true) && raw.size > 2 &&
                raw[0] == 0x1f.toByte() && raw[1] == 0x8b.toByte()
            ) {
                GZIPInputStream(raw.inputStream()).use { readAll(it) }
            } else {
                raw
            }
            val contentType = conn.contentType
            val charset = request.charset?.takeIf { it.isNotBlank() }?.let(::charsetOrNull)
                ?: detectCharset(contentType, bytes)
            HttpResponse(
                url = conn.url.toString(),
                body = String(bytes, charset),
                contentType = contentType,
            )
        } finally {
            conn.disconnect()
        }
    }

    private fun readAll(input: java.io.InputStream): ByteArray {
        val out = ByteArrayOutputStream()
        input.use { it.copyTo(out) }
        return out.toByteArray()
    }

    private fun detectCharset(contentType: String?, bytes: ByteArray): Charset {
        Regex("charset\\s*=\\s*[\"']?([A-Za-z0-9_\\-]+)", RegexOption.IGNORE_CASE)
            .find(contentType.orEmpty())?.groupValues?.get(1)
            ?.let(::charsetOrNull)?.let { return it }
        val head = String(bytes, 0, minOf(bytes.size, 4096), Charsets.ISO_8859_1)
        Regex("charset\\s*=\\s*[\"']?([A-Za-z0-9_\\-]+)", RegexOption.IGNORE_CASE)
            .find(head)?.groupValues?.get(1)
            ?.let(::charsetOrNull)?.let { return it }
        val utf8 = String(bytes, Charsets.UTF_8)
        return if (utf8.contains('\uFFFD')) charsetOrNull("GBK") ?: Charsets.UTF_8 else Charsets.UTF_8
    }

    private fun charsetOrNull(name: String): Charset? =
        runCatching { Charset.forName(name) }.getOrNull()
}
