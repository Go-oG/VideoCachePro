package com.goog.libcache.handler.http

import androidx.annotation.CallSuper
import com.goog.libcache.ProxyEnv
import com.goog.libcache.cache.Cache
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.model.CacheException
import com.goog.libcache.model.ClosedRange
import com.goog.libcache.model.RangeSet2
import com.goog.libcache.source.Source
import com.goog.libcache.components.logger.ProxyLogger
import com.goog.libcache.utils.NormalUtil
import com.goog.libcache.utils.lowerClose
import com.goog.libcache.utils.upperClose
import com.google.common.collect.Range
import java.io.OutputStream
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

///实现缓存
abstract class CacheSource(val env: ProxyEnv, val cache: Cache, val source: Source) {
    protected val TAG: String = this::class.java.simpleName
    protected val wc = Object()
    protected val stopLock = Object()

    protected val readSourceErrorsCount: AtomicInteger = AtomicInteger()

    protected val stoppedFlag = AtomicBoolean(false)

    protected val cachePercent = AtomicInteger(0)

    protected var mCacheListener: CacheListener? = null

    @Volatile
    private var sourceReaderThread: Thread? = null

    ///存储当前已经缓存了和即将缓存的范围
    private val pendingRangeSet: RangeSet2 = RangeSet2()

    init {
        for (item in cache.getCachedRanges()) {
            pendingRangeSet.add(item)
        }
    }

    open fun read(out: OutputStream, range: ClosedRange) {
        loadSegmentSourceAsyncIfNeed(range)
        var readOffset = range.start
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

    private fun read(readOffset: Long, buffer: ByteArray, length: Int): Int {
        val range = Range.closed(readOffset, readOffset + length - 1)
        while (!cache.hasRange(range) && !stoppedFlag.get()) {
            waitDatCacheAvailable()
            checkReadSourceErrorsCount()
        }
        val read = cache.read(readOffset, buffer, length)
        if (cache.isCompleted() && cachePercent.get() != 100) {
            cachePercent.set(100)
            onCachePercentChanged(100)
        }

        return read
    }

    @Synchronized
    private fun loadSegmentSourceAsyncIfNeed(requestRange: ClosedRange) {
        ProxyLogger.i("loadSegmentSourceAsyncIfNeed() start:${requestRange}")
        val range = Range.closed(requestRange.start, requestRange.end)
        if (pendingRangeSet.containsRange(range)) {
            ProxyLogger.i("loadSegmentSourceAsyncIfNeed()${requestRange} already exists")
            return
        }
        ProxyLogger.i("loadSegmentSourceAsyncIfNeed() load Source $requestRange")

        val tmpRange = RangeSet2()
        tmpRange.add(range)

        for (item in pendingRangeSet.getRanges()) {
            tmpRange.remove(item)
        }
        for (item in tmpRange.getRanges()) {
            val s = item.lowerClose()
            val e = item.upperClose()
            if (e < s) {
                continue
            }
            ProxyLogger.i("loadSegmentSourceAsyncIfNeed() submit task $item adjust:$s..${e}")
            env.taskPool.submitTask {
                readSourceAsync(Range.closed(s, e))
            }
        }
        pendingRangeSet.add(range)

    }

    @CallSuper
    open fun shutdown() {
        synchronized(stopLock) {
            ProxyLogger.d("Shutdown proxy for $source")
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

    open fun setCacheListener(cacheListener: CacheListener) {
        this.mCacheListener = cacheListener
    }

    open fun removeCacheListener() {
        this.mCacheListener = null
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
            notifyNewCacheDataAvailable(0, 0)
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
                notifyNewCacheDataAvailable(writeOffset, source.length())
            }
            tryComplete()
            onSourceRead()
        } catch (e: Throwable) {
            readSourceErrorsCount.incrementAndGet()
            onError(e)
        } finally {
            cache.flush()
            closeSource()
            notifyNewCacheDataAvailable(writeOffset, source.length())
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

    private fun notifyNewCacheDataAvailable(cacheAvailable: Long, sourceAvailable: Long) {
        onCacheAvailable(cacheAvailable, sourceAvailable)
        synchronized(wc) { wc.notifyAll() }
    }

    protected open fun onCacheAvailable(cacheAvailable: Long, sourceLength: Long) {
        val zeroLengthSource = sourceLength == 0L
        val percents =
            if (zeroLengthSource) 100 else (cacheAvailable.toFloat() / sourceLength * 100).toInt()
        val percentsChanged = percents != cachePercent.get()
        val sourceLengthKnown = sourceLength >= 0
        if (sourceLengthKnown && percentsChanged) {
            onCachePercentChanged(percents)
        }
        cachePercent.set(percents)
    }

    protected open fun onCachePercentChanged(percent: Int) {

    }

    protected open fun onSourceRead() {
        cachePercent.set(100)
        onCachePercentChanged(100)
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
        ProxyLogger.e("ProxyCache error", e)
    }

}