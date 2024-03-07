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
import com.google.common.collect.Collections2
import com.google.common.collect.Range
import com.google.common.collect.Sets
import java.io.OutputStream
import java.util.Collections
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArraySet
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

///边读边写的核心实现
abstract class CacheSource(val context: ProxyContext, val cache: Cache, val source: Source) {
    protected val tag: String = this::class.java.simpleName
    protected val wc = Object()
    protected val stopLock = Object()
    protected val readSourceErrorsCount: AtomicInteger = AtomicInteger()
    protected val stoppedFlag = AtomicBoolean(false)
    protected val cachedLen = AtomicLong(0)
    protected var mCacheListener: CacheListener? = null

    ///存储当前已经缓存了和即将缓存的范围
    private val pendingRangeSet: RangeSet = RangeSet()

    private val threadSet = Collections.newSetFromMap(ConcurrentHashMap<Future<Boolean>, Boolean>())

    init {
        for (item in cache.getCachedRanges()) {
            pendingRangeSet.addRange(item)
            val sub = item.upperClose() - item.lowerClose() + 1
            cachedLen.addAndGet(sub)
        }
    }

    open fun read(out: OutputStream, range: Range<Long>): Long {
        loadSegmentSourceAsyncIfNeed(range)

        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)

        var totalLen = range.upperClose() - range.lowerClose() + 1
        PLogger.i("$tag read() range:$range total:$totalLen")

        var readOffset = range.lowerClose()

        while (!isStopped() && totalLen > 0) {
            val len = read(readOffset, buffer, buffer.size)
            if (len == -1) {
                break
            }
            out.write(buffer, 0, len)
            readOffset += len
            totalLen -= len
        }
        return readOffset - range.lowerClose()
    }

    protected open fun read(readOffset: Long, buffer: ByteArray, length: Int): Int {
        var e = readOffset + length
        if (e >= source.length()) {
            e = source.length()
        }
        e -= 1

        while (!stoppedFlag.get() && !cache.hasRange(readOffset, e)) {
            waitCacheDataAvailable()
            checkReadSourceErrorsCount()
        }
        val read = cache.read(readOffset, buffer, length)
        if (cache.isCompleted() && cachedLen.get() < source.length()) {
            cachedLen.set(source.length())
            onCachePercentChanged(1f)
        }
        return read
    }

    @Synchronized
    private fun loadSegmentSourceAsyncIfNeed(requestRange: Range<Long>) {
        val range = if (requestRange.isClosed()) requestRange else Range.closed(
            requestRange.lowerClose(),
            requestRange.upperClose()
        )
        if (pendingRangeSet.contains(range)) {
            PLogger.i("loadSegmentSourceAsyncIfNeed()${range} already exists")
            notifyNewCacheDataAvailable()
            return
        }

        PLogger.i("loadSegmentSourceAsyncIfNeed() load Source $range")

        val tmpRange = RangeSet()
        tmpRange.addRange(range)

        for (item in pendingRangeSet.getRanges()) {
            tmpRange.removeRange(item)
        }
        val ranges = tmpRange.getRanges()
        if (ranges.isEmpty()) {
            return
        }

        for (item in ranges) {
            val s = item.lowerClose()
            val e = item.upperClose()
            if (e < s) {
                PLogger.i("loadSegmentSourceAsyncIfNeed() 未知位置:$s..$e")
                continue
            }
            PLogger.i("loadSegmentSourceAsyncIfNeed() submit task $item adjust:$s..${e}")
            pendingRangeSet.addClosed(s, e)
            val task = ReadThread(Range.closed(s, e))
            threadSet.add(context.taskPool.submitTask(task))
        }
    }

    @CallSuper
    open fun shutdown() {
        synchronized(stopLock) {
            PLogger.d("Shutdown proxy for $source")
            try {
                stoppedFlag.set(true)
                for (item in threadSet) {
                    item.cancel(true)
                }
                threadSet.clear()
                cache.close()
            } catch (e: CacheException) {
                onError(e)
            }
        }
        mCacheListener = null
    }

    protected open fun checkReadSourceErrorsCount() {
        val errorsCount = readSourceErrorsCount.get()
        if (errorsCount >= context.maxReadErrorCount) {
            readSourceErrorsCount.set(0)
            throw CacheException("Error reading source $errorsCount times")
        }
    }

    //异步读取资源
    private fun readSourceAsync(range: Range<Long>) {
        if (cache.hasRange(range) || stoppedFlag.get()) {
            notifyNewCacheDataAvailable()
            return
        }
        val s = range.lowerClose()
        var e = range.upperClose()
        if (e < s) {
            e = -1
        }
        var writeOffset = s

        try {
            val segment = source.open(s, e)
            val buffer = ByteArray(NormalUtil.DEFAULT_BUFFER_SIZE)
            var readBytes: Int
            while (!isStopped() && !Thread.currentThread().isInterrupted) {
                readBytes = segment.read(buffer)
                if (readBytes == -1) {
                    break
                }
                cache.write(writeOffset, buffer, 0, readBytes)
                writeOffset += readBytes
                cachedLen.addAndGet(readBytes.toLong())
                notifyNewCacheDataAvailable()
            }
            tryComplete()
        } catch (e: Throwable) {
            readSourceErrorsCount.incrementAndGet()
            onError(e)
        } finally {
            cache.flush()
            closeSource()
            notifyNewCacheDataAvailable()
        }
    }

    ///等待缓存资源可用
    //实际是暂停当前线程
    private fun waitCacheDataAvailable() {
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


    private inner class ReadThread(private val range: Range<Long>) : Callable<Boolean> {

        private var cancelFlag = false

        override fun call(): Boolean {
            readSourceAsync(range)
            return true
        }

    }

}