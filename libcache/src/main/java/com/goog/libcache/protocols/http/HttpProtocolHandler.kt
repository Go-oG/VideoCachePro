package com.goog.libcache.protocols.http

import android.net.Uri
import com.goog.libcache.PLogger
import com.goog.libcache.ProxyContext
import com.goog.libcache.model.CloseRange
import com.goog.libcache.net.HttpLocalRequest
import com.goog.libcache.net.LocalRequest
import com.goog.libcache.protocols.ProtocolHandler
import com.goog.libcache.source.SourceSegment
import com.goog.libcache.utils.HttpUtil
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.Volatile

///缓存实现相关
open class HttpProtocolHandler(uri: Uri, context: ProxyContext) : ProtocolHandler(uri, context) {

    @Volatile
    private var cacheSource: CacheSource? = null

    protected val clientsCount = AtomicInteger(0)

    override fun onProcessRequest(request: LocalRequest): Boolean {
        if (request !is HttpLocalRequest) {
            return false
        }
        PLogger.i("$tag Process Request() 调整前:$request\n")
        createCacheSourceIfNeed()
        // 关闭旧 source 以中断正在阻塞的网络 I/O，为新 seek 位置腾出线程
        cacheSource?.resetForNewRequest()
        clientsCount.incrementAndGet()
        try {
            val adjustRange = adjustRange(request.range)
            val out = request.socket.getOutputStream()
            if (canUseCache(request, adjustRange)) {
                responseByCacheSource(out, adjustRange)
            } else {
                responseByOriginServer(out, adjustRange)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        return true
    }

    override fun onProcessRequestFinish(request: LocalRequest) {
        request.dispose()
    }

    protected open fun adjustRange(range: CloseRange): CloseRange {
        val processor = cacheSource!!
        val sourceLength: Long = processor.source.length()
        val s = range.start
        var e = range.end

        if (e <= s) {
            e = s + context.getSegmentMaxSize(processor.source.getInfo())
        }
        if (sourceLength > 0 && sourceLength in s..<e) {
            e = sourceLength - 1
        }
        if (e < 0) {
            e = s + context.getSegmentMaxSize(processor.source.getInfo())
        }
        return CloseRange(s, e)
    }

    ///通过CacheSource实现数据缓存和读取
    protected fun responseByCacheSource(out: OutputStream, range: CloseRange) {
        val responseHeaders = newResponseHeaders(range)
        out.write(responseHeaders.toByteArray(charset("UTF-8")))
        out.flush()
        val total = cacheSource!!.read(out, range)
        PLogger.i("$tag cacheSource.read() Complete $total")
        out.flush()
    }

    ///该方法为直接转发服务端数据(同时做缓存)
    protected fun responseByOriginServer(out: OutputStream, range: CloseRange) {
        val responseHeaders = newResponseHeaders(range)
        out.write(responseHeaders.toByteArray(charset("UTF-8")))
        PLogger.i("$tag responseByOriginServer()\n调整后:$range\n响应头:\n$responseHeaders\r\n")
        val urlSource = context.obtainSource(uri)
        val shouldCache = cacheSource?.source?.getInfo()?.let {
            context.cacheStrategy.allowCache(it)
        } ?: false
        var segment: SourceSegment? = null
        try {
            segment = urlSource.open(range.start, range.end)
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var readBytes: Int
            var writeOffset = range.start
            while (true) {
                readBytes = segment.read(buffer)
                if (readBytes == -1) {
                    break
                }
                out.write(buffer, 0, readBytes)
                out.flush()
                // 同时写入缓存（遵循缓存策略）
                if (shouldCache) {
                    try {
                        cacheSource?.cache?.write(writeOffset, buffer, 0, readBytes)
                    } catch (_: Exception) {
                    }
                }
                writeOffset += readBytes
            }
            out.flush()
            // 下载完成后尝试标记缓存完成
            if (shouldCache) {
                try {
                    cacheSource?.let { cs ->
                        cs.cache.flush()
                        cs.tryComplete()
                    }
                } catch (_: Exception) {
                }
            }
        } finally {
            segment?.close()
            urlSource.close()
        }
    }

    @Synchronized
    private fun createCacheSourceIfNeed() {
        if (this.cacheSource != null) {
            return
        }

        val source = context.obtainSource(uri)
        val cache = context.obtainCache(uri)

        val sourceProcessor = HttpCacheSource(context, cache, source)
        sourceProcessor.setCacheListener(uiCacheListener)
        this.cacheSource = sourceProcessor
    }

    override fun shutdown() {
        super.shutdown()
        clientsCount.set(0)
        cacheSource?.removeCacheListener()
        cacheSource?.shutdown()
        cacheSource = null
    }

    //判断是否能够使用缓存响应
    protected fun canUseCache(request: LocalRequest, adjustRange: CloseRange): Boolean {
        val cs = cacheSource ?: return false
        if (request.preLoad) {
            return true
        }
        if (!context.cacheStrategy.allowCache(cs.source.getInfo())) {
            return false
        }
        // 检查请求的 range 是否与已缓存数据有交集，无缓存时走 origin-first 降低首帧延迟
        return cs.cache.getCachedRanges().any { cr ->
            cr.start <= adjustRange.end && cr.end >= adjustRange.start
        }
    }

    protected fun newResponseHeaders(range: CloseRange): String {
        if (range.start !in 0..range.end) {
            throw IllegalStateException()
        }
        val processor = cacheSource!!
        val mime = processor.source.mime()
        val totalLength = processor.source.length()

        return HttpUtil.buildResponseHeader(range.start, range.end, totalLength, mime)
    }

    override fun isOnceProcessor() = false

    override fun getClientsCount(): Int {
        return clientsCount.get()
    }

}
