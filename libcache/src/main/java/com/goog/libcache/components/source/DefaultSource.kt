package com.goog.libcache.components.source

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.logger.PLogger
import com.goog.libcache.model.Response
import com.goog.libcache.model.SourceInfo
import com.google.common.collect.Range
import java.lang.IllegalArgumentException

///代表一个可供下载的http资源片段
open class DefaultSource(uri: Uri, env: ProxyContext) : Source(uri, env) {

    ///用于存放不同索引对应的资源
    protected var stopFlag = false

    protected var sourceInfo: SourceInfo = env.sourceInfoProvider.getInfo(uri, env)

    protected var response: Response? = null

    override fun open(start: Long, end: Long) {
        if (start < 0) {
            throw IllegalArgumentException("start must >0 current start:$start")
        }
        if (end < start) {
            throw IllegalArgumentException("end must > start, current end is $end current start:$start")
        }
        val header = context.httpClient.obtainHeaders(uri)
        response = context.httpClient.getRequest(uri, Range.closed(start, end), header)
        PLogger.i("$tag openRawSource() [$start..$end]")
    }

    override fun read(buffer: ByteArray): Int {
        val res = response ?: throw NullPointerException("你是否忘记调用Open")
        val ins = res.body.inputStream ?: return -1

        return ins.read(buffer, 0, buffer.size)
    }

    override fun close() {
        stopFlag = true
        response?.body?.inputStream?.close()
    }

    override fun getInfo(): SourceInfo = sourceInfo

    override fun toString(): String {
        return "{sourceInfo='$sourceInfo}"
    }

}