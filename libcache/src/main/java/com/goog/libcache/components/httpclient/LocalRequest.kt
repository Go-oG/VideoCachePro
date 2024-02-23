package com.goog.libcache.components.httpclient

import com.goog.libcache.model.RequestRange
import java.io.InputStream
import java.net.Socket

class LocalRequest(
    val socket: Socket,
    val url: String,
    val method: String,
    val range: RequestRange,
    val contentType: String,
    val headers: Map<String, String>) {

    val partial: Boolean get() {
            if (range.start > 0) {
                return true
            }
            return range.end > range.start
        }

    fun isGET(): Boolean {
        return method.equals("GET", ignoreCase = true)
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

    fun response(data: ByteArray, flush: Boolean) {
        val out = socket.getOutputStream()
        out.write(data)
        if (flush) {
            out.flush()
        }
    }

    override fun toString(): String {
        return "$url $method  range:$range $contentType"
    }

}