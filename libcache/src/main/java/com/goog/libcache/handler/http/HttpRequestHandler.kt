package com.goog.libcache.handler.http

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.utils.HttpUtil
import com.goog.libcache.components.logger.PLogger
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.components.request.RequestType
import com.goog.libcache.model.CloseRange
import com.goog.libcache.utils.lowerClose
import com.goog.libcache.utils.upperClose
import com.google.common.collect.Range
import java.io.BufferedOutputStream
import java.io.OutputStream
import java.lang.IllegalStateException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.Volatile

///缓存实现相关
open class HttpRequestHandler(uri: Uri, context: ProxyContext) : RequestHandler(uri, context) {

    @Volatile
    private var cacheSource: CacheSource? = null

    protected val clientsCount = AtomicInteger(0)

    override fun processRequest(request: LocalRequest): Boolean {
        if (request !is HttpLocalRequest) {
            return false
        }
//        if (request.type != RequestType.HTTP) {
//            return false
//        }
        PLogger.i("$tag Process Request() 调整前:$request\n")
        createCacheSourceIfNeed()
        clientsCount.incrementAndGet()
        try {
            val adjustRange = adjustRange(request.range)
            val out: OutputStream = BufferedOutputStream(request.socket.getOutputStream())
            if (canUseCache(request, adjustRange)) {
                responseByCacheSource(out, adjustRange)
            } else {
                responseByOriginServer(out, adjustRange)
            }
        } finally {
            finishProcessRequest()
        }
        return true
    }

    protected open fun adjustRange(range: CloseRange): Range<Long> {
        val processor = cacheSource!!
        val sourceLength: Long = processor.source.length()
        val s = range.start
        var e = range.end

        if (e <= s) {
            e = s + context.getSegmentMaxSize(processor.source.getInfo())
        }
        if (sourceLength in s..<e) {
            e = sourceLength - 1
        }
        if (e < 0) {
            throw IllegalStateException()
        }
        return Range.closed(s, e)
    }

    ///通过CacheSource实现数据缓存和读取
    protected fun responseByCacheSource(out: OutputStream, range: Range<Long>) {
        val responseHeaders = newResponseHeaders(range)
        out.write(responseHeaders.toByteArray(charset("UTF-8")))
        PLogger.i("$tag responseByCacheSource()\n调整后:$range\n响应头:$responseHeaders\n\n")
        val processor = cacheSource!!
        processor.read(out, range)
        out.flush()
    }

    ///该方法为直接转发服务端数据(不做任何缓存)
    protected fun responseByOriginServer(out: OutputStream, range: Range<Long>) {
        val responseHeaders = newResponseHeaders(range)
        out.write(responseHeaders.toByteArray(charset("UTF-8")))
        PLogger.i("$tag responseByOriginServer()\n调整后:$range\n响应头:\n$responseHeaders\r\n")
        val urlSource = context.obtainSource(uri)

        try {
            urlSource.open(range.lowerClose(), range.upperClose())
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var readBytes: Int
            while (true) {
                readBytes = urlSource.read(buffer)
                if (readBytes == -1) {
                    break
                }
                out.write(buffer, 0, readBytes)
                out.flush()
            }
            out.flush()
        } finally {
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

    override fun isOnceProcessor() = false

    override fun getClientsCount(): Int {
        return clientsCount.get()
    }

    @Synchronized
    private fun finishProcessRequest() {
        if (clientsCount.decrementAndGet() <= 0) {
            cacheSource?.shutdown()
            cacheSource = null
        }
    }

    //判断是否能够使用
    protected fun canUseCache(request: LocalRequest, adjustRange: Range<Long>): Boolean {
        val source = cacheSource?.source
        ///长度未知时不允许使用缓存
        if (source == null || source.length() <= 0) {
            return false
        }
        if (request.preLoad) {
            return true
        }
        return context.cacheStrategy.allowCache(source.getInfo())
    }

    protected fun newResponseHeaders(range: Range<Long>): String {
        if (range.lowerEndpoint() !in 0..range.upperEndpoint()) {
            throw IllegalStateException()
        }
        val processor = cacheSource!!
        val mime = processor.source.mime()
        val totalLength = processor.source.length()
        return HttpUtil.buildResponseHeader(range.lowerEndpoint(), range.upperEndpoint(), totalLength, mime)
    }

}
