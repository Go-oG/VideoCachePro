package com.goog.libcache.processor.http

import com.goog.libcache.ProxyEnv
import com.goog.libcache.cache.FileCache
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.model.RequestRange
import com.goog.libcache.processor.request.RequestHandler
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

open class HttpRequestHandler(url: String, env: ProxyEnv) : RequestHandler(url, env) {

    @Volatile
    private var sourceProcessor: SourceProcessor? = null

    protected val clientsCount = AtomicInteger(0)

    override fun process(request: LocalRequest) {
        startProcessRequest()
        try {
            clientsCount.incrementAndGet()
            val out: OutputStream = BufferedOutputStream(request.socket.getOutputStream())
            val adjustRange = adjustRange(request.range)

            val responseHeaders = newResponseHeaders(adjustRange)
            out.write(responseHeaders.toByteArray(charset("UTF-8")))
            LogUtil.i("process()请求:${request}\n调整范围:$adjustRange\n响应头:$responseHeaders", TAG)
        //    if (fullUseCache(adjustRange)) {
              //  LogUtil.i(TAG,"完全使用缓存")
                responseByFullUseCache(out, adjustRange)
//            } else {
//                LogUtil.i(TAG,"部分使用缓存并开始读取资源")
//                responseWithCache(out, adjustRange)
//            }
        } finally {
            finishProcessRequest()
        }
    }

    private fun adjustRange(range: RequestRange): RequestRange {
        val processor = sourceProcessor!!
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
        val source = HttpUrlSource(url, env)
        val cache = FileCache(url, env)
        val sourceProcessor = HttpSourceProcessor(env, cache, source)
        sourceProcessor.setCacheListener(uiCacheListener)
        return sourceProcessor
    }

    //判断是否完全使用缓存
    protected fun fullUseCache(range: RequestRange): Boolean {
        if (range.start !in 0..range.end) {
            throw IllegalStateException()
        }
        val processor = sourceProcessor!!
        return processor.cache.hasRange(Range.closed(range.start, range.end))
    }

    protected fun newResponseHeaders(range: RequestRange): String {
        if (range.start !in 0..range.end) {
            throw IllegalStateException()
        }
        val processor = sourceProcessor!!

        val mime = processor.source.mime()
        val totalLength = processor.source.length()
        return HttpUtil.buildResponseHeader(range.start, range.end, totalLength, mime)
    }

    protected fun responseByFullUseCache(out: OutputStream, range: RequestRange) {
        var readOffset = range.start
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        val processor = sourceProcessor!!
        var remainLen=range.end-range.start

        var readBytes: Int
        while (true) {
            var bufferSize=remainLen
            if(bufferSize> DEFAULT_BUFFER_SIZE){
                bufferSize= DEFAULT_BUFFER_SIZE.toLong()
            }
            readBytes = processor.read(readOffset, buffer, bufferSize.toInt())
            if (readBytes == -1) {
                break
            }
            out.write(buffer, 0, readBytes)
            remainLen-=readBytes
            readOffset += readBytes.toLong()
        }
        out.flush()
    }

    protected fun responseWithCache(out: OutputStream, range: RequestRange) {
        range.checkRange()
        val httpUrlSource = HttpUrlSource(url, env)
        try {
            httpUrlSource.open(range.start, range.end)
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            var readBytes: Int
            while (true){
                readBytes=httpUrlSource.read(buffer)
                if(readBytes==-1){
                    break
                }
                out.write(buffer, 0, readBytes)
            }
            out.flush()
        } finally {
            httpUrlSource.close()
        }
    }



    private fun format(pattern: String, vararg args: Any): String {
        return String.format(Locale.US, pattern, *args)
    }

}
