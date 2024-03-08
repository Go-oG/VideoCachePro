package com.goog.libcache.source

import android.net.Uri
import com.goog.libcache.model.CloseRange
import com.goog.libcache.net.client.NetClient
import com.goog.libcache.net.Response
import java.lang.IllegalArgumentException

class SourceSegment(private val client: NetClient, private val uri: Uri, val range: CloseRange) {
    private var response: Response? = null

    fun open() {
        if (range.start < 0) {
            throw IllegalArgumentException("start must >0 current start:${range.start}")
        }
        if (range.end < range.start) {
            throw IllegalArgumentException("end must > start, current end is ${range.end} current start:${range.start}")
        }
        response = client.getRequest(uri, range, null)
    }

    fun read(buffer: ByteArray): Int {
        val res = response ?: throw NullPointerException("你是否忘记调用Open")
        val ins = res.body.inputStream
        if (ins == null) {
            close()
            return -1
        }
        return ins.read(buffer, 0, buffer.size)
    }

    fun close() {
        response?.dispose()
        response = null
    }


}