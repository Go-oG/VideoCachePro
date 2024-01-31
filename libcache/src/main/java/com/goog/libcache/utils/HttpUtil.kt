package com.goog.libcache.utils

import android.net.Uri
import android.util.Base64
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.model.ByteRange
import rawhttp.core.RawHttp
import rawhttp.core.RawHttpHeaders
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.lang.IllegalArgumentException
import java.lang.StringBuilder
import java.lang.UnsupportedOperationException
import java.net.Socket
import java.util.regex.Pattern
import kotlin.random.Random

object HttpUtil {
    private const val HOST = "127.0.0.1"
    private const val CONTENT_TYPE = "Content-Type"

    const val HTTP_TEMP_REDIRECT = 307
    const val HTTP_PERM_REDIRECT = 308
    const val HTTP_MULT_CHOICE = 300
    const val HTTP_MOVED_PERM = 301
    const val HTTP_MOVED_TEMP = 302
    const val HTTP_SEE_OTHER = 303
    const val HTTP_OK = 200
    const val HTTP_PARTIAL = 206

    private val RANGE_HEADER_PATTERN = Pattern.compile("bytes=(\\d+)-(\\d*)")

    private val rawHttp = RawHttp()

    fun build404Response(): String {
        val header = RawHttpHeaders.newBuilder()
            .with("Content-Type", "text/plan")
            .with("Content-Length", "0")
            .build()
        var res = header.toString()
        res = "HTTP/1.1 404 Not Found\r\n$res"
        return res
    }

    fun build200Response(content: String, mime: String): ByteArray {
        val length = content.toByteArray().size
        val header = RawHttpHeaders.newBuilder()
            .with("Content-Type", mime)
            .with("Content-Length", "$length")
            .build()
        var res = header.toString()
        res = "HTTP/1.1 200 OK\r\n$res"
        res += content
        return res.toByteArray()
    }

    fun build206Response(content: InputStream, mime: String, start: Long, total: Long):ByteArray {
        val data = IOUtil.toByteArray(content)
        val range = ByteRange(start, start + data.size, total).buildResponseHeader()
        val builder = StringBuilder()
        builder.append("HTTP/1.1 206 Partial Content").append("\r\n")
        builder.append("Content-Length: ").append(data.size).append("\r\n")
        builder.append("${range.first}: ").append(range.second).append("\r\n")
        builder.append("Content-Type: ").append(mime).append("\r\n").append("\r\n")

        val buffer = ByteArrayOutputStream()
        buffer.write(builder.toString().toByteArray())
        buffer.write(data)
        return buffer.toByteArray()
    }

    fun build206Header(contentLength: Long, mime: String): String {
        val builder = StringBuilder()
        builder.append("HTTP/1.1 206 Partial Content").append("\r\n")
        builder.append("Content-Length: ").append(contentLength).append("\r\n")
        builder.append("Content-Type: ").append(mime).append("\r\n").append("\r\n")
        return builder.toString()
    }

    fun buildMulti206Header(contentLength: Long, mime: String, list: List<ByteRange>): String {
        val builder = StringBuilder()
        builder.append("HTTP/1.1 206 Partial Content").append("\r\n")
        builder.append("Content-Length: ").append(contentLength).append("\r\n")
        val rs = randomString()

        builder.append("Content-Type: ").append("multipart/byteranges; boundary=").append(rs)
            .append("\r\n")
        builder.append("\r\n")
        for (item in list) {
            builder.append("Content-Type: ").append(mime).append("\r\n")
            val pair=item.buildResponseHeader()
            builder.append("Content-Range: ").append(pair.second).append("\r\n")
            builder.append("\r\n")
            builder.append(rs)
        }
        return builder.toString()
    }

    fun obtainProxyUrl(url: String, port: Int): String {
        if (!url.startsWith("http")) {
            throw IllegalArgumentException("url must http start")
        }
        val uri = Uri.parse(url)
        val authority = uri.authority
        val ss = Base64.encodeToString("$authority".toByteArray(), Base64.NO_PADDING)
        val builder = Uri.Builder()
            .scheme("http")
            .authority("127.0.0.1:$port")
            .path(uri.path)
            .query(uri.query)
            .appendQueryParameter("oschemg", ss)

        return builder.build().toString()
    }

    fun parseProxyUrl(proxyRequestUrl: String): String {
        var url = proxyRequestUrl
        if (!url.startsWith("http")) {
            url = "http://127.0.0.1:8080/$url"
        }
        val uri = Uri.parse(url)
        val origin = uri.getQueryParameter("oschemg")!!

        val builder = Uri.Builder()
            .scheme("http")
            .authority(origin)
            .path(uri.path)

        for (item in uri.queryParameterNames) {
            if (item == "oschemg") {
                builder.authority(uri.getQueryParameter(item))
            } else {
                builder.appendQueryParameter(item, uri.getQueryParameter(item))
            }
        }
        return builder.build().toString()
    }

    fun parseProxyRequest(socket: Socket): LocalRequest {
        val request = rawHttp.parseRequest(socket.getInputStream())
        val method: String = request.method
        val url: String = parseProxyUrl(request.uri.path)
        val rawHeader = request.headers
        val headers: MutableMap<String, String> = mutableMapOf()
        rawHeader.forEach { s, s2 ->
            headers[s] = s2
        }
        val contentType = (headers[CONTENT_TYPE] ?: headers["content-type"]) ?: ""
        val rangeHeader = (headers["Range"] ?: headers["range"]) ?: ""
        val range = parseRange(rangeHeader)
        return LocalRequest(socket, url, method, range, contentType, headers)
    }

    private fun parseRange(s: String): ByteRange {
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
            return ByteRange(start, end, -1)
        }
        throw UnsupportedOperationException("Unsupported current quest\n$s")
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