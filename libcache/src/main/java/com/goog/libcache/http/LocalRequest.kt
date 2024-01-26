package com.goog.libcache.http

import android.annotation.SuppressLint
import android.text.TextUtils
import com.goog.libcache.Config.Companion.RANGE_HEADER_PATTERN
import com.goog.libcache.Config.Companion.URL_PATTERN
import com.goog.libcache.model.ByteRange
import com.goog.libcache.model.ProxyError
import com.goog.libcache.utils.NormalUtil
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.lang.String.format
import java.lang.UnsupportedOperationException
import java.net.Socket

class LocalRequest(val socket: Socket, val url: String, val range: ByteRange) {

    override fun toString(): String {
        return "LocalRequest:$url range:$range"
    }

    val partial: Boolean
        get() {
            if (range.start > 0) {
                return true
            }
            return range.end > range.start
        }

    @SuppressLint("DefaultLocale")
    fun buildResponseHeader(mime: String?, totalLength: Long): String {
        val mimeKnown = !mime.isNullOrBlank()
        val lengthKnown = totalLength >= 0
        val contentLength = if (partial) totalLength - range.start else totalLength
        val addRange = lengthKnown && partial

        return StringBuilder()
            .append(if (partial) "HTTP/1.1 206 PARTIAL CONTENT\n" else "HTTP/1.1 200 OK\n")
            .append("Accept-Ranges: bytes\n")
            .append(if (lengthKnown) format("Content-Length: %d\n", contentLength) else "")
            .append(if (addRange) format("Content-Range: bytes %d-%d/%d\n", range.start, totalLength - 1,
                    totalLength) else "")
            .append(if (mimeKnown) format("Content-Type: %s\n", mime) else "")
            .append("\n") // headers end
            .toString()
    }


    companion object {

        public fun fromSocket(socket: Socket): LocalRequest {
            val pair = parse(socket.getInputStream())
            return LocalRequest(socket, pair.first, pair.second)
        }

        private fun parse(inputStream: InputStream?): Pair<String, ByteRange> {
            val reader = BufferedReader(InputStreamReader(inputStream, "UTF-8"))
            val stringRequest = StringBuilder()
            var line: String?
            while (!TextUtils.isEmpty(reader.readLine().also { line = it })) {
                stringRequest.append(line).append('\n')
            }
            val s = stringRequest.toString()
            val range = parseRange(s)
            val url = parseOriginUrl(s)
            return Pair(url, range)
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

        private fun parseOriginUrl(s: String): String {
            val matcher = URL_PATTERN.matcher(s)
            if (matcher.find()) {
                val url = matcher.group(1)
                if (!url.isNullOrBlank()) {
                    return NormalUtil.decode(url)
                }
            }
            throw ProxyError(ProxyError.ERROR_PROCESS, "Not find origin request url")

        }

    }

}