package com.goog.libcache.components.request

import android.net.Uri
import com.goog.libcache.components.sockets.Socket2
import com.goog.libcache.model.CloseRange
import com.google.common.collect.Range
import java.io.InputStream
import java.io.OutputStream
import java.net.Socket

open class HttpLocalRequest(
    socket: Socket2,
    uri: Uri,
    type: RequestType,
    val method: String,
    val range: CloseRange,
    val contentType: String,
    val headers: Map<String, String>) : LocalRequest(socket, uri, type) {
    val partial: Boolean
        get() {
            if (range.start > 0) {
                return true
            }

            return range.end > range.start
        }

    fun isGET(): Boolean {
        return method.equals("GET", ignoreCase = true)
    }

    fun isHead(): Boolean {
        return method.equals("HEAD", ignoreCase = true)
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
        if(socket.isEmptySocket){
            return
        }
        val out = socket.getOutputStream()
        out.write(data)
        if (flush) {
            out.flush()
        }
    }

    override fun toString(): String {
        return "$uri $method  range:$range $contentType"
    }

}