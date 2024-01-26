package com.goog.libcache.proxy

import com.goog.libcache.cache.Cache
import com.goog.libcache.sources.Source
import com.goog.libcache.model.CacheException
import com.goog.libcache.utils.LogUtil
import com.goog.libcache.utils.ProxyCacheUtils
import com.goog.libcache.utils.ProxyCacheUtils.assertBuffer
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.Volatile

open class ProxyCache(private val source: Source, private val cache: Cache) {

    private val wc = Object()
    private val stopLock = Any()

    private val readSourceErrorsCount: AtomicInteger = AtomicInteger()

    @Volatile
    private var sourceReaderThread: Thread? = null

    @Volatile
    private var stopped = false

    @Volatile
    private var percentsAvailable = -1

    fun read(buffer: ByteArray, offset: Long, length: Int): Int {
        assertBuffer(buffer, offset, length)
        while (!cache.isCompleted() && cache.available() < offset + length && !stopped) {
            readSourceAsync()
            waitForSourceData()
            checkReadSourceErrorsCount()
        }
        val read = cache.read(buffer, offset, length)
        if (cache.isCompleted() && percentsAvailable != 100) {
            percentsAvailable = 100
            onCachePercentChanged(100)
        }
        return read
    }

    private fun checkReadSourceErrorsCount() {
        val errorsCount = readSourceErrorsCount.get()
        if (errorsCount >= MAX_READ_SOURCE_ATTEMPTS) {
            readSourceErrorsCount.set(0)
            throw CacheException("Error reading source $errorsCount times")
        }
    }

    fun shutdown() {
        synchronized(stopLock) {
            LogUtil.d("Shutdown proxy for $source")
            try {
                stopped = true
                if (sourceReaderThread != null) {
                    sourceReaderThread!!.interrupt()
                }
                cache.close()
            } catch (e: CacheException) {
                onError(e)
            }
        }
    }

    @Synchronized
    private fun readSourceAsync() {
        val readingInProgress = sourceReaderThread != null && sourceReaderThread!!.state != Thread.State.TERMINATED
        if (!stopped && !cache.isCompleted() && !readingInProgress) {
            sourceReaderThread = Thread(SourceReaderRunnable(), "Source reader for $source")
            sourceReaderThread!!.start()
        }
    }

    private fun waitForSourceData() {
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
        val percents = if (zeroLengthSource) 100 else (cacheAvailable.toFloat() / sourceLength * 100).toInt()
        val percentsChanged = percents != percentsAvailable
        val sourceLengthKnown = sourceLength >= 0
        if (sourceLengthKnown && percentsChanged) {
            onCachePercentChanged(percents)
        }
        percentsAvailable = percents
    }

    protected open fun onCachePercentChanged(percent: Int) {}

    private fun readSource() {
        var sourceAvailable: Long = -1
        var offset: Long = 0
        try {
            offset = cache.available()
            source.open(offset)
            sourceAvailable = source.length()
            val buffer = ByteArray(ProxyCacheUtils.DEFAULT_BUFFER_SIZE)
            var readBytes: Int
            while (source.read(buffer).also { readBytes = it } != -1) {
                synchronized(stopLock) {
                    if (isStopped()) {
                        return
                    }
                    cache.append(buffer, readBytes)
                }
                offset += readBytes.toLong()
                notifyNewCacheDataAvailable(offset, sourceAvailable)
            }
            tryComplete()
            onSourceRead()
        } catch (e: Throwable) {
            readSourceErrorsCount.incrementAndGet()
            onError(e)
        } finally {
            closeSource()
            notifyNewCacheDataAvailable(offset, sourceAvailable)
        }
    }

    private fun onSourceRead() {
        percentsAvailable = 100
        onCachePercentChanged(percentsAvailable)
    }

    private fun tryComplete() {
        synchronized(stopLock) {
            if (!isStopped() && cache.available() == source.length()) {
                cache.complete()
            }
        }
    }

    private fun isStopped(): Boolean {
        return Thread.currentThread().isInterrupted || stopped
    }

    private fun closeSource() {
        try {
            source.close()
        } catch (e: CacheException) {
            onError(CacheException("Error closing source $source", e))
        }
    }

    protected open fun onError(e: Throwable?) {
        LogUtil.e("ProxyCache error", e)
    }

    private inner class SourceReaderRunnable : Runnable {
        override fun run() {
            readSource()
        }
    }

    companion object {
        private const val MAX_READ_SOURCE_ATTEMPTS = 1
    }
}
