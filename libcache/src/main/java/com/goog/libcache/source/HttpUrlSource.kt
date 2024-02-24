package com.goog.libcache.source

import com.goog.libcache.ProxyEnv
import com.goog.libcache.model.Response
import com.goog.libcache.model.RequestRange
import com.goog.libcache.model.SourceInfo
import java.lang.IllegalArgumentException

///代表一个http资源片段
open class HttpUrlSource(val url: String, val env: ProxyEnv) : Source {

    protected val TAG = this::class.java.simpleName

    ///用于存放不同索引对应的资源
    protected var stopFlag = false

    protected var sourceInfo: SourceInfo = env.sourceInfoProvider.getInfo(url, env)

    protected var response: Response? = null

    override fun open(start: Long, end: Long) {
        if (start < 0) {
            throw IllegalArgumentException("start must >0 current start:$start")
        }
        if (end < start) {
            throw IllegalArgumentException("end must > start, current end is $end current start:$start")
        }

        val header = env.httpClient.obtainHeaders(url)
        response = env.httpClient.getRequest(url, RequestRange(start, end), header)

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