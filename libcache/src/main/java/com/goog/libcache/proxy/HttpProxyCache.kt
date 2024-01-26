package com.goog.libcache.proxy

import com.goog.libcache.cache.FileCache
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.sources.HttpUrlSource
import java.io.BufferedOutputStream
import java.io.OutputStream
import java.util.Locale

class HttpProxyCache(private val source: HttpUrlSource, val cache: FileCache) : ProxyCache(source, cache) {
    private var listener: CacheListener? = null
    fun registerCacheListener(cacheListener: CacheListener?) {
        listener = cacheListener
    }

    fun processRequest(request: LocalRequest) {
        val out: OutputStream = BufferedOutputStream(request.socket.getOutputStream())
        val responseHeaders = newResponseHeaders(request)
        out.write(responseHeaders.toByteArray(charset("UTF-8")))
        val offset: Long = request.range.start
        if (isUseCache(request)) {
            responseWithCache(out, offset)
        } else {
            responseWithoutCache(out, offset)
        }
    }

    private fun isUseCache(request: LocalRequest): Boolean {
        val sourceLength: Long = source.length()
        val sourceLengthKnown = sourceLength > 0
        val cacheAvailable: Long = cache.available()
        return !sourceLengthKnown || !request.partial || request.range.start <= cacheAvailable + sourceLength * NO_CACHE_BARRIER
    }

    private fun newResponseHeaders(request: LocalRequest): String {
        val length: Long = if (cache.isCompleted()) cache.available() else source.length()
        return request.buildResponseHeader(source.mime, length)
    }

    private fun responseWithCache(out: OutputStream, offset: Long) {
        var off = offset
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var readBytes: Int
        while (read(buffer, off, buffer.size).also { readBytes = it } != -1) {
            out.write(buffer, 0, readBytes)
            off += readBytes.toLong()
        }
        out.flush()
    }

    private fun responseWithoutCache(out: OutputStream, offset: Long) {
        val newSourceNoCache = HttpUrlSource(source)
        try {
            var off = offset
            newSourceNoCache.open(off.toInt().toLong())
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

    override fun onCachePercentChanged(percent: Int) {
        listener?.run {
            onCacheUpdate(cache.file, source.url, percent)
        }
    }

    companion object {
        private const val NO_CACHE_BARRIER = .2f
    }
}
