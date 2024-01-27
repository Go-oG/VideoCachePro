package com.goog.libcache.core.processor.request

import com.goog.libcache.Config
import com.goog.libcache.core.cache.FileCache
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.core.processor.source.SourceProcessor
import com.goog.libcache.core.processor.source.HttpSourceProcessor
import com.goog.libcache.core.source.HttpUrlSource
import com.goog.libcache.model.ExtraInfo
import java.io.BufferedOutputStream
import java.io.OutputStream
import java.util.Locale
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.Volatile

open class HttpRequestProcessor(url: String, config: Config) :
    AbstractRequestProcessor(url, config) {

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
            if (isUseCache(request)) {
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
        val cache = FileCache(config.generateCacheFile(url), config.diskUsage)
        val sourceProcessor = HttpSourceProcessor(config, cache, source)
        sourceProcessor.setCacheListener(uiCacheListener)
        return sourceProcessor
    }

    protected fun isUseCache(request: LocalRequest): Boolean {
        val processor = sourceProcessor!!
        val sourceLength: Long = processor.getSource().length()
        val sourceLengthKnown = sourceLength > 0
        val cacheAvailable: Long = processor.getCache().available()
        if (!sourceLengthKnown || !request.partial) {
            return true
        }
        return request.range.start <= cacheAvailable + sourceLength * 0.2f
    }

    protected fun newResponseHeaders(request: LocalRequest): String {
        val processor = sourceProcessor!!
        val length: Long = if (processor.getCache().isCompleted()) processor.getCache()
            .available() else processor.getSource().length()
        return request.buildResponseHeader(processor.getSource().mime(), length)
    }

    protected fun responseWithCache(out: OutputStream, offset: Long) {
        var off = offset
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var readBytes: Int
        val processor = sourceProcessor!!
        while (true) {
            readBytes = processor.read(buffer, off, buffer.size)
            if (readBytes == -1) {
                break
            }
            out.write(buffer, 0, readBytes)
            off += readBytes.toLong()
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
