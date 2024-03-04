package com.goog.libcache.handler.http

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.utils.HttpUtil
import com.goog.libcache.components.logger.ProxyLogger
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.utils.lowerClose
import com.goog.libcache.utils.upperClose
import com.google.common.collect.Range
import java.io.BufferedOutputStream
import java.io.OutputStream
import java.lang.IllegalStateException
import java.util.Locale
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
        createCacheSourceIfNeed()
        clientsCount.incrementAndGet()
        try {
            val out: OutputStream = BufferedOutputStream(request.socket.getOutputStream())
            val adjustRange = adjustRange(request.range)
            val responseHeaders = newResponseHeaders(adjustRange)
            out.write(responseHeaders.toByteArray(charset("UTF-8")))
            ProxyLogger.i(
                "process()请求:${request}\n调整后:$adjustRange\n响应头:$responseHeaders\n\n"
            )
            if (canUseCache(adjustRange)) {
                responseByCacheSource(out, adjustRange)
            } else {
                responseByOriginServer(out, adjustRange)
            }
        } finally {
            finishProcessRequest()
        }
        return true
    }

    protected fun adjustRange(range: Range<Long>): Range<Long> {
        val processor = cacheSource!!
        val sourceLength: Long = processor.source.length()
        val s = range.lowerEndpoint()
        var e = range.upperEndpoint()
        if (s in 0..e) {
            return Range.closed(s, e)
        }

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
        val processor = cacheSource!!
        processor.read(out, range)
        out.flush()
    }

    ///该方法为直接转发服务端数据(不做任何缓存)
    protected fun responseByOriginServer(out: OutputStream, range: Range<Long>) {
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

    //判断是否完全使用缓存
    protected fun canUseCache(range: Range<Long>): Boolean {
        val source = cacheSource?.source
        ///长度未知时不允许使用缓存
        return !(source == null || source.length() <= 0)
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

    private fun format(pattern: String, vararg args: Any): String {
        return String.format(Locale.US, pattern, *args)
    }

}
