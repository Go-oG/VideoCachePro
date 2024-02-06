package com.goog.libcache.processor.request

import com.goog.libcache.Config
import com.goog.libcache.cache.FileCache
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.processor.source.HttpSourceProcessor
import com.goog.libcache.source.HttpUrlSource
import com.goog.libcache.model.ExtraInfo
import com.goog.libcache.processor.source.SourceProcessor
import com.google.common.collect.Range
import java.io.BufferedOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.Volatile

open class HttpRequestHandler(url: String, config: Config) : RequestHandler(url, config) {

    @Volatile
    private var sourceProcessor: SourceProcessor? = null

    protected val clientsCount = AtomicInteger(0)

    override fun process(request: LocalRequest, info: ExtraInfo) {
        startProcessRequest()
        try {
            clientsCount.incrementAndGet()
            val out: OutputStream = BufferedOutputStream(request.socket.getOutputStream())
            val responseHeaders = newResponseHeaders(request)
            out.write(responseHeaders.toByteArray(charset("UTF-8")))
            val offset: Long = request.range.start
            if (fullUseCache(request)) {
                responseWithCache(out, offset)
            } else {
                responseWithoutCache(out, offset)
            }
        } finally {
            finishProcessRequest()
        }
    }

    @Synchronized
    private fun startProcessRequest() {
        sourceProcessor = this.sourceProcessor ?: newSourceProcessor()
    }

    override fun shutdown() {
        super.shutdown()
        clientsCount.set(0)
        sourceProcessor?.removeCacheListener()
        sourceProcessor?.shutdown()
        sourceProcessor = null
    }

    override fun oneOffHandleProcessor() = false

    override fun getClientsCount(): Int {
        return clientsCount.get()
    }

    @Synchronized
    private fun finishProcessRequest() {
        if (clientsCount.decrementAndGet() <= 0) {
            sourceProcessor?.shutdown()
            sourceProcessor = null
        }
    }

    private fun newSourceProcessor(): SourceProcessor {
        val source = HttpUrlSource(url, config)
        val cache = FileCache(url, config)
        val sourceProcessor = HttpSourceProcessor(config, cache, source)
        sourceProcessor.setCacheListener(uiCacheListener)
        return sourceProcessor
    }

    //判断是否完全使用缓存
    protected fun fullUseCache(request: LocalRequest): Boolean {
        val processor = sourceProcessor!!
        val sourceLength: Long = processor.source.length()
        val sourceLengthKnown = sourceLength > 0
        ///如果资源长度未知 或者不是部分请求那么我们需要使用缓存(或者缓存资源)
        if (!sourceLengthKnown || !request.partial) {
            return true
        }
        val s = request.range.start
        val e = request.range.end
        return if (e >= s && e >= 0) {
            processor.cache.hasRange(Range.closed(s, e))
        } else {
            val end = request.range.start + sourceLength * 0.2f
            processor.cache.hasRange(Range.closedOpen(s, end.toLong()))
        }
    }

    protected fun newResponseHeaders(request: LocalRequest): String {
        val processor = sourceProcessor!!
        val length: Long = if (processor.cache.isCompleted()) processor.cache
            .completedLength() else processor.source.length()
        return request.buildResponseHeader(processor.source.mime(), length)
    }

    protected fun responseWithCache(out: OutputStream, offset: Long) {
        var readOffset = offset
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var readBytes: Int
        val processor = sourceProcessor!!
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

    protected fun responseWithoutCache(out: OutputStream, offset: Long) {
        val newSourceNoCache = HttpUrlSource(url, config)
        try {
            var off = offset
            newSourceNoCache.open(off.toInt().toLong(), -1)
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var readBytes: Int
            while (newSourceNoCache.read(buffer).also { readBytes = it } != -1) {
                out.write(buffer, 0, readBytes)
                off += readBytes.toLong()
            }
            out.flush()
        } finally {
            newSourceNoCache.close()
        }
    }

    private fun format(pattern: String, vararg args: Any): String {
        return String.format(Locale.US, pattern, *args)
    }

}
