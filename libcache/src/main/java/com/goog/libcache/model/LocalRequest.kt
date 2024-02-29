package com.goog.libcache.model

import com.google.common.collect.Range
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket

class LocalRequest(
    val socketOutputStream: OutputStream,
    val url: String,
    val method: String,
    val range: Range<Long>,
    val contentType: String,
    val headers: Map<String, String>
) {

    val partial: Boolean
        get() {
            if (range.lowerEndpoint() > 0) {
                return true
            }
            return range.upperEndpoint() > range.lowerEndpoint()
        }

    fun isGET(): Boolean {
        return method.equals("GET", ignoreCase = true)
    }
    fun isHead(): Boolean {
        return method.equals("HEAD", ignoreCase = true)
    }

    fun response(inputStream: InputStream, flush: Boolean) {
        val out = socketOutputStream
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
        val out = socketOutputStream
        out.write(data)
        if (flush) {
            out.flush()
        }
    }

    override fun toString(): String {
        return "$url $method  range:$range $contentType"
    }

}