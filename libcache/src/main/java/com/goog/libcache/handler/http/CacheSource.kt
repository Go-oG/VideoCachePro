package com.goog.libcache.handler.http

import androidx.annotation.CallSuper
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.cache.Cache
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.model.CacheException
import com.goog.libcache.components.source.Source
import com.goog.libcache.components.logger.PLogger
import com.goog.libcache.utils.NormalUtil
import com.goog.libcache.model.RangeSet
import com.goog.libcache.utils.isClosed
import com.goog.libcache.utils.lowerClose
import com.goog.libcache.utils.upperClose
import com.google.common.collect.Range
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

///边读边写的核心实现
abstract class CacheSource(val env: ProxyContext, val cache: Cache, val source: Source) {
    protected val tag: String = this::class.java.simpleName
    protected val wc = Object()

    protected val stopLock = Object()

    protected val readSourceErrorsCount: AtomicInteger = AtomicInteger()

    protected val stoppedFlag = AtomicBoolean(false)

    protected val cachedLen = AtomicLong(0)

    protected var mCacheListener: CacheListener? = null

    @Volatile
    private var sourceReaderThread: Thread? = null

    ///存储当前已经缓存了和即将缓存的范围
    private val pendingRangeSet: RangeSet = RangeSet()

    init {
        for (item in cache.getCachedRanges()) {
            pendingRangeSet.addRange(item)
            val sub = item.upperClose() - item.lowerClose() + 1
            cachedLen.addAndGet(sub)
        }
    }

    open fun read(out: OutputStream, range: Range<Long>) {
        loadSegmentSourceAsyncIfNeed(range)
        var readOffset = range.lowerClose()
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var readBytes: Int
        while (true) {
            readBytes = read(readOffset, buffer, buffer.size)
            if (readBytes == -1) {
                break
            }
            out.write(buffer, 0, readBytes)
            readOffset += readBytes.toLong()
            out.flush()
        }
        out.flush()
    }

    protected open fun read(readOffset: Long, buffer: ByteArray, length: Int): Int {
        val range = Range.closed(readOffset, readOffset + length - 1)
        while (!cache.hasRange(range) && !stoppedFlag.get()) {
            waitDatCacheAvailable()
            checkReadSourceErrorsCount()
        }
        val read = cache.read(readOffset, buffer, length)
        if (cache.isCompleted() && cachedLen.get() != source.length()) {
            if (cachedLen.get() < source.length()) {
                cachedLen.set(source.length())
                onCachePercentChanged(1f)
            }
        }
        return read
    }

    @Synchronized
    private fun loadSegmentSourceAsyncIfNeed(requestRange: Range<Long>) {
        PLogger.i("loadSegmentSourceAsyncIfNeed() start:${requestRange}")
        val range = if (requestRange.isClosed()) requestRange else Range.closed(requestRange.lowerClose(),
                requestRange.upperClose())
        if (pendingRangeSet.contains(range)) {
            PLogger.i("loadSegmentSourceAsyncIfNeed()${range} already exists")
            return
        }
        PLogger.i("loadSegmentSourceAsyncIfNeed() load Source $range")

        val tmpRange = RangeSet()
        tmpRange.addRange(range)

        for (item in pendingRangeSet.getRanges()) {
            tmpRange.removeRange(item)
        }
        for (item in tmpRange.getRanges()) {
            val s = item.lowerClose()
            val e = item.upperClose()
            if (e < s) {
                PLogger.i("loadSegmentSourceAsyncIfNeed() 未知位置:$s..$e")
                continue
            }
            PLogger.i("loadSegmentSourceAsyncIfNeed() submit task $item adjust:$s..${e}")
            env.taskPool.submitTask {
                readSourceAsync(Range.closed(s, e))
            }
        }
        pendingRangeSet.addRange(range)

    }

    @CallSuper
    open fun shutdown() {
        synchronized(stopLock) {
            PLogger.d("Shutdown proxy for $source")
            try {
                stoppedFlag.set(true)
                if (sourceReaderThread != null) {
                    sourceReaderThread!!.interrupt()
                }
                cache.close()
            } catch (e: CacheException) {
                onError(e)
            }
        }
        mCacheListener = null
    }

    protected open fun checkReadSourceErrorsCount() {
        val errorsCount = readSourceErrorsCount.get()
        if (errorsCount >= env.maxReadErrorCount) {
            readSourceErrorsCount.set(0)
            throw CacheException("Error reading source $errorsCount times")
        }
    }

    //异步读取资源
    @Synchronized
    private fun readSourceAsync(range: Range<Long>) {
        if (cache.isCompleted() || stoppedFlag.get()) {
            notifyNewCacheDataAvailable()
            return
        }
        val s = range.lowerClose()
        var e = range.upperClose()
        if (e <= 0) {
            e = -1
        }

        var writeOffset = s

        try {
            source.open(s, e)
            val buffer = ByteArray(NormalUtil.DEFAULT_BUFFER_SIZE)
            var readBytes: Int
            while (true) {
                readBytes = source.read(buffer)
                if (readBytes == -1 || isStopped()) {
                    break
                }
                cache.write(writeOffset, buffer, 0, readBytes)
                writeOffset += readBytes
                cachedLen.addAndGet(readBytes.toLong())
                notifyNewCacheDataAvailable()
            }
            tryComplete()
            onSourceRead()
        } catch (e: Throwable) {
            readSourceErrorsCount.incrementAndGet()
            onError(e)
        } finally {
            cache.flush()
            closeSource()
            notifyNewCacheDataAvailable()
        }
    }

    ///等待缓存资源可使用
    //实际是暂停当前线程
    private fun waitDatCacheAvailable() {
        synchronized(wc) {
            try {
                wc.wait(1000)
            } catch (e: InterruptedException) {
                throw CacheException("Waiting source data is interrupted!", e)
            }
        }
    }

    private fun notifyNewCacheDataAvailable() {
        onCacheAvailable()
        synchronized(wc) { wc.notifyAll() }
    }

    protected open fun onCacheAvailable() {
        if (cache.isCompleted()) {
            onCachePercentChanged(1f)
            return
        }
        val all = source.length()
        val cachesSize = cachedLen.get()
        if (all <= 0 || cachesSize < 0) {
            return
        }
        var percent = 1f * (cachesSize / all)
        if (percent > 1) {
            percent = 1f
        }
        onCachePercentChanged(percent)
    }

    protected open fun onCachePercentChanged(percent: Float) {

    }

    protected open fun onSourceRead() {
        onCachePercentChanged(1f)
    }

    protected open fun tryComplete() {
        synchronized(stopLock) {
            if (!isStopped()) {
                cache.tryComplete(source.length())
            }
        }
    }

    protected open fun isStopped(): Boolean {
        return Thread.currentThread().isInterrupted || stoppedFlag.get()
    }

    protected open fun closeSource() {
        try {
            source.close()
        } catch (e: CacheException) {
            onError(CacheException("Error closing source $source", e))
        }
    }

    protected open fun onError(e: Throwable?) {
        PLogger.e("ProxyCache error", e)
    }

    open fun setCacheListener(cacheListener: CacheListener) {
        this.mCacheListener = cacheListener
    }

    open fun removeCacheListener() {
        this.mCacheListener = null
    }


}