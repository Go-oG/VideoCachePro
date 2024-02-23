package com.goog.libcache.handler.http

import com.goog.libcache.components.ProxyEnv
import com.goog.libcache.cache.FileCache
import com.goog.libcache.components.httpclient.LocalRequest
import com.goog.libcache.model.RequestRange
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.source.HttpUrlSource
import com.goog.libcache.utils.HttpUtil
import com.goog.libcache.utils.LogUtil
import com.google.common.collect.Range
import java.io.BufferedOutputStream
import java.io.OutputStream
import java.lang.IllegalStateException
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.Volatile

///缓存实现相关
open class HttpRequestHandler(url: String, env: ProxyEnv) : RequestHandler(url, env) {

    @Volatile
    private var cacheSource: CacheSource? = null

    protected val clientsCount = AtomicInteger(0)

    override fun process(request: LocalRequest) {
        createCacheSourceIfNeed()
        clientsCount.incrementAndGet()
        try {
            val out: OutputStream = BufferedOutputStream(request.socket.getOutputStream())
            val adjustRange = adjustRange(request.range)
            val responseHeaders = newResponseHeaders(adjustRange)

            out.write(responseHeaders.toByteArray(charset("UTF-8")))
            LogUtil.i("\nprocess()请求:${request}\n调整后:$adjustRange\n响应头:$responseHeaders", TAG)

            responseByCacheSource(out, adjustRange)

            //  responseByOriginServer(out, adjustRange)

            //    if (fullUseCache(adjustRange)) {
            //  LogUtil.i(TAG,"完全使用缓存")

            //  responseByFullUseCache(out, adjustRange)
//            } else {
//                LogUtil.i(TAG,"部分使用缓存并开始读取资源")
//                responseWithCache(out, adjustRange)
//            }
        } finally {
            finishProcessRequest()
        }
    }

    private fun adjustRange(range: RequestRange): RequestRange {
        val processor = cacheSource!!
        val sourceLength: Long = processor.source.length()
        val s = range.start
        var e = range.end
        if (s in 0..e) {
            return range
        }

        if (e <= s) {
            e = s + 30 * 1024 * 1024
        }
        if (sourceLength in s..<e) {
            e = sourceLength
        }
        if (e < 0) {
            throw IllegalStateException()
        }
        return RequestRange(s, e)

    }

    ///通过CacheSource实现数据缓存和读取
    protected fun responseByCacheSource(out: OutputStream, range: RequestRange) {
        var readOffset = range.start
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        val processor = cacheSource!!
        var readBytes: Int
        while (true) {
            readBytes = processor.read(readOffset, buffer, buffer.size)
            if (readBytes == -1) {
                break
            }
            out.write(buffer, 0, readBytes)
            readOffset += readBytes.toLong()
        }
        out.flush()
    }



    ///该方法为直接转发服务端数据(不做任何缓存)
    protected fun responseByOriginServer(out: OutputStream, range: RequestRange) {
        range.checkRange()
        val urlSource = HttpUrlSource(url, env)
        try {
            urlSource.open(range.start, range.end)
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
        val source = HttpUrlSource(url, env)
        val cache = FileCache(url, env)
        val sourceProcessor = HttpCacheSource(env, cache, source)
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

    override fun oneOffHandleProcessor() = false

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
    protected fun fullUseCache(range: RequestRange): Boolean {
        if (range.start !in 0..range.end) {
            throw IllegalStateException()
        }
        val processor = cacheSource!!
        return processor.cache.hasRange(Range.closed(range.start, range.end))
    }

    protected fun newResponseHeaders(range: RequestRange): String {
        if (range.start !in 0..range.end) {
            throw IllegalStateException()
        }
        val processor = cacheSource!!

        val mime = processor.source.mime()
        val totalLength = processor.source.length()
        return HttpUtil.buildResponseHeader(range.start, range.end, totalLength, mime)
    }

    private fun format(pattern: String, vararg args: Any): String {
        return String.format(Locale.US, pattern, *args)
    }

}
