package com.goog.libcache.core.processor.source

import androidx.annotation.CallSuper
import com.goog.libcache.Config
import com.goog.libcache.core.cache.Cache
import com.goog.libcache.core.source.Source
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.model.CacheException
import com.goog.libcache.utils.LogUtil
import com.goog.libcache.utils.NormalUtil
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

abstract class AbstractProcessor(val config: Config, val cache: Cache, val source: Source) :
    SourceProcessor {

    protected val wc = Object()

    protected val stopLock = Object()

    protected val readSourceErrorsCount: AtomicInteger = AtomicInteger()

    protected val stoppedFlag = AtomicBoolean(false)

    protected val cachePercent = AtomicInteger(-1)

    protected var cacheListener: CacheListener? = null

    @Volatile
    private var sourceReaderThread: Thread? = null

    override fun read(buffer: ByteArray, offset: Long, length: Int): Int {
        NormalUtil.assertBuffer(buffer, offset, length)

        while (cache.available() < offset + length && !stoppedFlag.get()) {
            readSourceAsync()
            waitDatCacheAvailable()
            checkReadSourceErrorsCount()
        }

        val read = cache.read(buffer, offset, length)
        if (cache.isCompleted() && cachePercent.get() != 100) {
            cachePercent.set(100)
            onCachePercentChanged(100)
        }
        return read
    }

    @CallSuper
    override fun shutdown() {
        synchronized(stopLock) {
            LogUtil.d("Shutdown proxy for $source")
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
        cacheListener = null
    }

    override fun setCacheListener(cacheListener: CacheListener) {
        this.cacheListener = cacheListener
    }

    override fun removeCacheListener() {
        this.cacheListener = null
    }

    override fun getSource() = source

    override fun getCache() = cache

    protected fun checkReadSourceErrorsCount() {
        val errorsCount = readSourceErrorsCount.get()
        if (errorsCount >= MAX_READ_SOURCE_ATTEMPTS) {
            readSourceErrorsCount.set(0)
            throw CacheException("Error reading source $errorsCount times")
        }
    }

    //读取异步资源
    @Synchronized
    private fun readSourceAsync() {
        var thread = sourceReaderThread
        val readingInProgress = thread != null && thread.state != Thread.State.TERMINATED
        if (!stoppedFlag.get() && !cache.isCompleted() && !readingInProgress) {
            thread = Thread(SourceReaderRunnable(), "Source reader for $source")
            thread.start()
            sourceReaderThread = thread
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

    protected fun readSource() {
        var sourceAvailable: Long = -1
        var writeOffset = 0L
        try {
            writeOffset = cache.available()
            source.open(writeOffset, -1)
            sourceAvailable = source.length()
            val buffer = ByteArray(NormalUtil.DEFAULT_BUFFER_SIZE)
            var readBytes: Int
            while (true) {
                readBytes = source.read(buffer)
                if (readBytes == -1) {
                    break
                }
                if (isStopped()) {
                    return
                }
                cache.write(writeOffset, buffer, 0, readBytes)
                writeOffset += readBytes
                notifyNewCacheDataAvailable(writeOffset, sourceAvailable)
            }
            tryComplete()
            onSourceRead()
        } catch (e: Throwable) {
            readSourceErrorsCount.incrementAndGet()
            onError(e)
        } finally {
            closeSource()
            notifyNewCacheDataAvailable(writeOffset, sourceAvailable)
        }
    }

    protected fun onSourceRead() {
        cachePercent.set(100)
        onCachePercentChanged(100)
    }

    protected fun tryComplete() {
        synchronized(stopLock) {
            if (!isStopped() && cache.available() == source.length()) {
                cache.complete()
            }
        }
    }

    protected fun isStopped(): Boolean {
        return Thread.currentThread().isInterrupted || stoppedFlag.get()
    }

    protected fun closeSource() {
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