package com.zcy.reader.source

data class HttpRequest(
    val url: String,
    val method: String = "GET",
    val headers: Map<String, String> = emptyMap(),
    val body: String? = null,
    /** 指定响应编码（如 GBK），为空时按响应头 / 页面 meta 自动探测。 */
    val charset: String? = null,
)

data class HttpResponse(
    val url: String,
    val body: String,
    val contentType: String? = null,
)

class HttpException(val status: Int, url: String) : Exception("HTTP $status: $url")

/** 可替换的网络实现，默认使用平台自带的 HttpURLConnection（Android / Desktop JVM 通用）。 */
fun interface HttpFetcher {
    suspend fun fetch(request: HttpRequest): HttpResponse
}

expect fun defaultHttpFetcher(): HttpFetcher

/** 按 base 解析相对地址。 */
expect fun resolveUrl(base: String, ref: String): String

/** URL 查询参数编码（UTF-8）。 */
expect fun encodeQuery(value: String): String
