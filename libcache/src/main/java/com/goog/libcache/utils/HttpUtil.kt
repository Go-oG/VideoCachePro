package com.goog.libcache.utils

import android.net.Uri
import com.goog.libcache.model.LocalRequest
import com.goog.libcache.model.RequestRange
import rawhttp.core.RawHttp
import rawhttp.core.RawHttpHeaders
import java.lang.IllegalArgumentException
import java.lang.StringBuilder
import java.net.Socket
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.regex.Pattern
import kotlin.random.Random

object HttpUtil {
    private const val TAG = "HttpUtil"
    private const val HOST = "127.0.0.1"
    private const val CONTENT_TYPE = "Content-Type"
    private val RANGE_HEADER_PATTERN = Pattern.compile("bytes=(\\d+)-(\\d*)")

    private val rawHttp = RawHttp()

    fun buildRangeHeader(start: Long, end: Long): String {
        if (start < 0) {
            throw IllegalArgumentException("start must >=0")
        }
        val builder = StringBuilder()
        builder.append("bytes=")
        builder.append(start)
        builder.append("-")
        if (end > start) {
            builder.append(end)
        }
        return builder.toString()
    }

    /**
     * 根据参数 构建响应头，start和end都应该为闭区间数值
     */
    fun buildResponseHeader(start: Long, end: Long, total: Long, mime: String?): String {
        if (start < 0) {
            throw IllegalArgumentException("start must >=0")
        }

        val builder = StringBuilder()

        var pair = true
        if (start == 0L && (end + 1) >= total && total > 0) {
            builder.append("HTTP/1.1 200 OK\r\n")
            pair = false
        } else {
            builder.append("HTTP/1.1 206 Partial Content\r\n")
        }

        if (!mime.isNullOrBlank()) {
            builder.append("Content-Type: $mime\r\n")
        }
        builder.append("Accept-Ranges: bytes\r\n")
        builder.append("Connection: keep-alive\r\n")

        if (end > start) {
            var ee = end
            if (total in 1..ee) {
                ee = total - 1
            }
            val length = ee - start + 1
            builder.append("Content-Length: ").append(length).append("\r\n")
            if (pair) {
                if (total > 0) {
                    builder.append("Content-Range: bytes ").append("$start-$ee/$total\r\n")
                } else {
                    builder.append("Content-Range: bytes ").append("$start-$ee/*\r\n")
                }
            }
        }

        builder.append("\r\n")
        return builder.toString()
    }

    fun build404Response(): String {
        val header = RawHttpHeaders.newBuilder()
            .with("Content-Type", "text/plan")
            .with("Content-Length", "0")
            .build()
        var res = header.toString()
        res = "HTTP/1.1 404 Not Found\r\n$res"
        return res
    }

    fun obtainProxyUrl(url: String, port: Int): String {
        if (!url.startsWith("http")) {
            return url
        }

        val uri = Uri.parse(url)
        val scheme = uri.scheme
        val domain = uri.authority

        val builder = Uri.Builder()
            .scheme("http")
            .encodedAuthority("127.0.0.1:$port")
            .path(uri.path)
            .query(uri.query)
            .appendQueryParameter("oscheme", scheme)
            .appendQueryParameter("odomain", URLEncoder.encode(domain, "utf-8"))

        return builder.build().toString()
    }

    fun parseProxyUrl(proxyRequestUrl: String): String {
        var url = proxyRequestUrl
        if (!url.startsWith("http")) {
            url = "http://127.0.0.1:8080$url"
        }
        val uri = Uri.parse(url)
        val scheme = uri.getQueryParameter("oscheme") ?: "http"
        val domain = URLDecoder.decode(uri.getQueryParameter("odomain"), "utf-8")

        val builder = Uri.Builder()
            .scheme(scheme)
            .authority(domain)
            .path(uri.path)

        for (item in uri.queryParameterNames) {
            if (item == "oscheme" || item == "odomain") {
                continue
            }
            builder.appendQueryParameter(item, uri.getQueryParameter(item))
        }
        return builder.build().toString()
    }

    fun parseProxyRequest(socket: Socket): LocalRequest {
        val request = rawHttp.parseRequest(socket.getInputStream())
        val method: String = request.method
        val url: String = parseProxyUrl(request.uri.toString())
        val rawHeader = request.headers
        val headers: MutableMap<String, String> = mutableMapOf()
        rawHeader.forEach { s, s2 ->
            headers[s] = s2
        }
        val contentType = (headers[CONTENT_TYPE] ?: headers["content-type"]) ?: ""
        val rangeHeader = (headers["Range"] ?: headers["range"]) ?: ""
        val range = parseRange(rangeHeader)
        return LocalRequest(socket.getOutputStream(), url, method, range, contentType, headers)
    }

    private fun parseRange(s: String): RequestRange {
        val matcher = RANGE_HEADER_PATTERN.matcher(s)
        if (matcher.find()) {
            val startValue = matcher.group(1)!!
            val endValue = matcher.group(2)
            val start = startValue.trim().toLong()
            var end = -1L
            if (!endValue.isNullOrBlank()) {
                end = try {
                    endValue.trim().toLong()
                } catch (e: Exception) {
                    e.printStackTrace()
                    -1L
                }
            }
            return RequestRange(start, end)
        }

        return RequestRange(0, -1)
    }

    private val random = Random.Default
    private val randomChars = listOf(
        'a',
        'b',
        'c',
        'd',
        'e',
        'f',
        'g',
        'h',
        'i',
        'j',
        'k',
        'l',
        'm',
        'n',
        'o',
        'p',
        'q',
        'r',
        's',
        't',
        'u',
        'v',
        'w',
        'x',
        'y',
        'z',
        '0',
        '1',
        '2', '3', '4', '5', '6', '7', '8', '9'
    )
    private fun randomString(length: Int = 8): String {
        val builder = StringBuilder("----")
        for (i in 0 until length) {
            val index = random.nextInt(randomChars.size)
            builder.append(randomChars[index])
        }
        return builder.toString()
    }

}