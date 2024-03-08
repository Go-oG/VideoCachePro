package com.goog.libcache.source

import android.net.Uri
import com.goog.libcache.model.CloseRange
import com.goog.libcache.net.client.NetClient
import com.goog.libcache.net.Response
import java.lang.IllegalArgumentException
import java.util.UUID

class SourceSegment(
    private val client: NetClient,
    private val uri: Uri,
    val range: CloseRange,
    val listener: SourceDisposeListener?) {
    private var id = UUID.randomUUID().toString().replace("-", "")
    private var response: Response? = null
    private var closed = false

    fun open() {
        if (closed) {
            throw IllegalStateException("current segment has closed")
        }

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
        if (closed) {
            return
        }
        closed = true
        try {
            response?.dispose()
            response = null
        } catch (e: Exception) {
            e.printStackTrace()
        }
        listener?.onDispose(this)

    }

    override fun equals(other: Any?): Boolean {
        return other is SourceSegment && other.id == id
    }

    override fun hashCode(): Int {
        return id.hashCode()
    }

}