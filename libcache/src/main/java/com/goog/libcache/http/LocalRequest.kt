package com.goog.libcache.http

import android.annotation.SuppressLint
import android.text.TextUtils
import com.goog.libcache.model.ByteRange
import com.goog.libcache.model.ProxyError
import com.goog.libcache.utils.NormalUtil
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.lang.String.format
import java.lang.UnsupportedOperationException
import java.net.Socket

class LocalRequest(
    val socket: Socket,
    val url: String,
    val method: String,
    val range: ByteRange,
    val contentType: String,
    val headers: Map<String, String>
) {

    val partial: Boolean get() {
            if (range.start > 0) {
                return true
            }
            return range.end > range.start
        }

    fun isGET(): Boolean {
        return method.equals("GET", ignoreCase = true)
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
            .append(
                if (addRange) format(
                    "Content-Range: bytes %d-%d/%d\n", range.start, totalLength - 1,
                    totalLength
                ) else ""
            )
            .append(if (mimeKnown) format("Content-Type: %s\n", mime) else "")
            .append("\n") // headers end
            .toString()
    }

    fun response(inputStream: InputStream, flush: Boolean) {
        val out = socket.getOutputStream()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var readBytes: Int
        while (true) {
            readBytes = inputStream.read(buffer, 0, buffer.size)
            if (readBytes == -1) {
                break
            }
            out.write(buffer, 0, readBytes)
        }
        if (flush) {
            out.flush()
        }
    }


    override fun toString(): String {
        return "LocalRequest:$url range:$range"
    }

}