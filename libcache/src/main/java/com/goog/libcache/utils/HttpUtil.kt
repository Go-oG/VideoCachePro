package com.goog.libcache.utils

import android.net.Uri
import com.goog.libcache.model.LocalRequest
import com.goog.libcache.model.Range
import com.goog.libcache.model.Response
import java.io.BufferedReader
import java.io.InputStreamReader
import java.lang.IllegalArgumentException
import java.lang.IllegalStateException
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
        val builder = StringBuilder()
        builder.append("HTTP/1.1 404 Not Found\r\n")
        builder.append("Content-Type: text/plan\r\n")
        builder.append("Content-Length: 0\r\n")
        builder.append("\r\n")
        return builder.toString()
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
        val inputStream = socket.getInputStream()
        val lines = mutableListOf<String>()
        val render = BufferedReader(InputStreamReader(inputStream))
        var line: String?
        while (true) {
            line = render.readLine()
            if (line != null) {
                if (line.isNotBlank()) {
                    lines.add(line)
                }
                continue
            }
            break

        }

        val headStr = lines.first()
        val method = getRequestMethod(headStr)
        if (!(method == "GET" || method == "HEAD")) {
            throw IllegalStateException("Illegal Request")
        }
        val url = getRequestUrl(headStr)
        val headers = getRequestHeader(lines.subList(0, lines.size))
        val contentType = (headers[CONTENT_TYPE] ?: headers["content-type"]) ?: ""
        val rangeHeader = (headers["Range"] ?: headers["range"]) ?: ""
        val range = parseRange(rangeHeader)
        return LocalRequest(socket.getOutputStream(), url, method, range, contentType, headers)
    }

    private fun getRequestMethod(s: String): String {
        if (s.startsWith("get", ignoreCase = true)) {
            return "GET"
        }
        if (s.startsWith("head", ignoreCase = true)) {
            return "HEAD"
        }
        return ""
    }

    private fun getRequestUrl(s: String): String {
        val firstIndex = s.indexOf(" ")
        val index = s.lastIndexOf(" ")
        if (firstIndex < 0 || index < 0 || index <= firstIndex) {
            throw IllegalArgumentException("Illegal request head: $s")
        }

        return s.substring(firstIndex + 1, index).trim()
    }

    private fun getRequestHeader(lines: List<String>): Map<String, String> {
        val headers = mutableMapOf<String, String>()
        for (item in lines) {
            val index = item.indexOf(":")
            if (index <= 0) {
                continue
            }
            val name = item.substring(0, index).trim()
            val value = item.substring(index + 1).trim()
            headers[name] = value
        }
        return headers
    }

    private fun parseRange(s: String): Range {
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
            return Range.closed(start, end)
        }

        return Range.closed(0, -1)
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