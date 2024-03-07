package com.goog.libcache.components.source

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.httpclient.HttpClient
import com.goog.libcache.model.Response
import com.google.common.collect.Range
import java.lang.IllegalArgumentException

class SourceSegment(private val uri: Uri, private val client: HttpClient, val start: Long, val end: Long) {
    private var response: Response? = null

    private val range = Range.closed(start, end)

    fun open() {
        if (start < 0) {
            throw IllegalArgumentException("start must >0 current start:$start")
        }
        if (end < start) {
            throw IllegalArgumentException("end must > start, current end is $end current start:$start")
        }
        val header = client.obtainHeaders(uri)
        response = client.getRequest(uri, range, header)
    }

    fun read(buffer: ByteArray): Int {
        val res = response ?: throw NullPointerException("你是否忘记调用Open")
        val ins = res.body.inputStream ?: return -1
        return ins.read(buffer, 0, buffer.size)
    }

    fun close() {
        response?.body?.inputStream?.close()
        response = null
    }


}