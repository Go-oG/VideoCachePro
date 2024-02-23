package com.goog.libcache.source

import com.goog.libcache.components.ProxyEnv
import com.goog.libcache.model.HttpResponse
import com.goog.libcache.model.RequestRange
import com.goog.libcache.model.SourceInfo
import java.lang.IllegalArgumentException

///代表一个http资源片段
class HttpUrlSource(val url: String, val env: ProxyEnv) : Source {

    protected val TAG = this::class.java.simpleName

    ///用于存放不同索引对应的资源
    private var stopFlag = false

    private var sourceInfo: SourceInfo = env.sourceInfoProvider.getInfo(url, env)

    private var response: HttpResponse? = null

    override fun open(start: Long, end: Long) {
        if (start < 0) {
            throw IllegalArgumentException("start must >0 current start:$start")
        }
        if (end < start) {
            throw IllegalArgumentException("end must > start, current end is $end current start:$start")
        }

        val header=env.httpClient.obtainHeaders(url)
        response= env.httpClient.getRequest(url, RequestRange(start, end), header)

    }

    override fun read(buffer: ByteArray): Int {
        val res = response ?: throw NullPointerException("你是否忘记调用Open")
        return res.body.inputStream.read(buffer, 0, buffer.size)
    }

    override fun close() {
        stopFlag = true
        response?.body?.inputStream?.close()
    }

    override fun getSourceUrl() = url

    @Synchronized
    override fun length(): Long {
        return sourceInfo.length
    }

    override fun segmentLength(): Long {
        return response?.contentLength ?: -1
    }

    override fun mime(): String {
        return sourceInfo.mime
    }

    override fun toString(): String {
        return "HttpUrlSource{sourceInfo='$sourceInfo}"
    }


}