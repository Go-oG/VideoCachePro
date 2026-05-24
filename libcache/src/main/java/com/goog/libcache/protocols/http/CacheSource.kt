package com.goog.libcache.protocols.http

import androidx.annotation.CallSuper
import com.goog.libcache.ProxyContext
import com.goog.libcache.cache.Cache
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.model.CacheException
import com.goog.libcache.source.Source
import com.goog.libcache.PLogger
import com.goog.libcache.model.CloseRange
import com.goog.libcache.model.RangeSet
import com.goog.libcache.source.SourceSegment
import java.io.OutputStream
import java.util.Collections
import java.util.concurrent.Callable
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

///边读边写的核心实现
abstract class CacheSource(val context: ProxyContext, val cache: Cache, var source: Source) {

    protected val tag: String = this::class.java.simpleName

    protected val wc = Object()

    protected val stopLock = Object()

    protected val stoppedFlag = AtomicBoolean(false)

    protected val cachedLen = AtomicLong(0)

    protected var mCacheListener: CacheListener? = null

    ///存储当前已经缓存了和即将缓存的范围
    private val pendingRangeSet: RangeSet = RangeSet()

    ///每个 range 的错误计数，key 为 "start-end"
    private val rangeErrorCount = ConcurrentHashMap<String, AtomicLong>()

    ///最大重试次数
    private val maxRetryPerRange = context.maxReadErrorCount

    private var threadSet = Collections.newSetFromMap(ConcurrentHashMap<Future<Boolean>, Boolean>())

    ///下载代数，每次 resetForNewRequest 递增，用于让旧 ReadThread 检测到自己已失效
    private val downloadGeneration = AtomicLong(0)

    init {
        for (item in cache.getCachedRanges()) {
            val sub = item.end - item.start + 1
            cachedLen.addAndGet(sub)
        }
    }

    open fun read(out: OutputStream, range: CloseRange): Long {
        loadSegmentSourceAsyncIfNeed(range)
        val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
        var totalLen = range.end - range.start + 1
        var readOffset = range.start
        while (!isStopped() && totalLen > 0) {
            val len = read(readOffset, buffer, buffer.size)
            if (len == -1) {
                break
            }
            out.write(buffer, 0, len)
            readOffset += len
            totalLen -= len
        }
        return readOffset - range.start
    }

    protected open fun read(readOffset: Long, buffer: ByteArray, length: Int): Int {
        var waitCount = 0
        while (!isStopped() && !cache.hasRange(CloseRange(readOffset, readOffset))) {
            // 每等待 2 次重新尝试提交下载任务，防止原 ReadThread
            // 已失败并从 pendingRangeSet 移除后无人重新提交
            if (waitCount > 0 && waitCount % 2 == 0) {
                val segmentSize = context.getSegmentMaxSize(source.getInfo())
                val rangeEnd = if (source.length() > 0) {
                    minOf(readOffset + segmentSize, source.length() - 1)
                } else {
                    readOffset + segmentSize
                }
                if (rangeEnd > readOffset) {
                    loadSegmentSourceAsyncIfNeed(CloseRange(readOffset, rangeEnd))
                }
            }
            waitCacheDataAvailable()
            waitCount++
            checkReadSourceErrors(readOffset, readOffset)
        }
        if (isStopped()) {
            throw CacheException("CacheSource has been stopped")
        }
        val read = cache.read(readOffset, buffer, length)
        if (cache.isCompleted() && cachedLen.get() < source.length()) {
            cachedLen.set(source.length())
            onCachePercentChanged(1f)
        }
        return read
    }

    @Synchronized
    private fun loadSegmentSourceAsyncIfNeed(range: CloseRange) {
        // 同时检查实际缓存和 pending 状态，防止 ReadThread 已结束但 range 残留
        if (cache.hasRange(range)) {
            notifyNewCacheDataAvailable()
            return
        }
        if (pendingRangeSet.contains(range)) {
            PLogger.i("loadSegmentSourceAsyncIfNeed()${range} already pending")
            return
        }

        PLogger.i("loadSegmentSourceAsyncIfNeed() load Source $range")

        val tmpRange = RangeSet()
        tmpRange.addRange(range)

        // 排除已缓存的范围
        for (item in cache.getCachedRanges()) {
            tmpRange.removeRange(item)
        }
        // 排除正在下载的范围
        for (item in pendingRangeSet.getRanges()) {
            tmpRange.removeRange(item)
        }
        val ranges = tmpRange.getRanges()
        if (ranges.isEmpty()) {
            return
        }

        for (item in ranges) {
            val s = item.start
            val e = item.end
            if (e < s) {
                PLogger.i("loadSegmentSourceAsyncIfNeed() 未知位置:$s..$e")
                continue
            }
            PLogger.i("loadSegmentSourceAsyncIfNeed() submit task $item adjust:$s..${e}")
            pendingRangeSet.addClosed(s, e)
            cleanupFinishedTasks()
            threadSet.add(context.taskPool.submitTask(ReadThread(CloseRange(s, e))))
        }
    }

    ///为新请求重置下载状态：关闭旧 source 以中断阻塞的网络 I/O，清理待处理任务
    open fun resetForNewRequest() {
        // 递增代数，让所有旧的 ReadThread 检测到失效并退出
        downloadGeneration.incrementAndGet()
        // 先捕获并取消所有旧 Future
        val old = threadSet
        threadSet = Collections.newSetFromMap(ConcurrentHashMap())
        for (item in old) {
            item.cancel(true)
        }
        synchronized(this) {
            pendingRangeSet.removeAll()
        }
        // 关闭旧 source，这会关闭所有活跃的 HTTP InputStream，
        // 使阻塞在 segment.read() 的线程立即抛出 IOException 并退出
        try {
            source.close()
        } catch (_: Exception) {
        }
        // 创建新 source 供后续下载使用
        source = context.obtainSource(cache.uri)
        PLogger.i("$tag Reset for new request, cancelled ${old.size} active downloads")
    }

    @CallSuper
    open fun shutdown() {
        stoppedFlag.set(true)
        synchronized(stopLock) {
            try {
                val old = threadSet
                threadSet = Collections.newSetFromMap(ConcurrentHashMap())
                for (item in old) {
                    item.cancel(true)
                }
                source.close()
                cache.close()
            } catch (e: CacheException) {
                onError(e)
            }
        }
        mCacheListener = null
    }

    ///检查特定 range 的错误计数是否超限
    protected open fun checkReadSourceErrors(readOffset: Long, endOffset: Long) {
        val key = "${readOffset}-${endOffset}"
        val count = rangeErrorCount[key]?.get() ?: 0
        if (count >= maxRetryPerRange) {
            throw CacheException(
                "Error reading source at range $readOffset..$endOffset, $count errors"
            )
        }
    }

    //异步读取资源
    private fun readSourceAsync(range: CloseRange) {
        val myGeneration = downloadGeneration.get()
        var retryCount = 0
        var success = false

        while (!success && retryCount <= maxRetryPerRange && !stoppedFlag.get()
            && !Thread.currentThread().isInterrupted
            && downloadGeneration.get() == myGeneration) {
            if (cache.hasRange(range)) {
                success = true
                break
            }
            // 重试时跳过已缓存的部分，从断点续传
            var s = range.start
            if (retryCount > 0) {
                for (cr in cache.getCachedRanges()) {
                    if (cr.start <= s && cr.end >= s) {
                        s = cr.end + 1
                    }
                }
            }
            if (s > range.end) {
                success = true
                break
            }
            val e = range.end
            var writeOffset = s

            var segment: SourceSegment? = null
            try {
                segment = source.open(s, e)
                val buffer = ByteArray(8192)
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
                success = true
                tryComplete()
            } catch (ex: Throwable) {
                retryCount++
                val key = "${range.start}-${range.end}"
                rangeErrorCount.getOrPut(key) { AtomicLong(0) }.incrementAndGet()
                PLogger.e("Error reading source range $range, retry $retryCount/$maxRetryPerRange", ex)
                if (retryCount > maxRetryPerRange) {
                    onError(ex)
                }
            } finally {
                cache.flush()
                segment?.close()
                notifyNewCacheDataAvailable()
            }
        }

        // 无论成败都从 pendingRangeSet 移除，让 loadSegmentSourceAsyncIfNeed
        // 根据实际缓存状态决定是否需要重新提交
        removePendingRange(range)
    }

    @Synchronized
    private fun removePendingRange(range: CloseRange) {
        pendingRangeSet.removeRange(range)
        PLogger.i("$tag Removed failed range $range from pendingRangeSet for retry")
    }

    @Synchronized
    private fun cleanupFinishedTasks() {
        threadSet.removeAll { it.isDone || it.isCancelled }
    }

    ///等待缓存资源可用
    private fun waitCacheDataAvailable() {
        synchronized(wc) {
            try {
                wc.wait(500)
            } catch (e: InterruptedException) {
                Thread.currentThread().interrupt()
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
        var percent = 1f * cachesSize / all
        if (percent > 1) {
            percent = 1f
        }
        onCachePercentChanged(percent)
    }

    protected open fun onCachePercentChanged(percent: Float) {
    }

    open fun tryComplete() {
        synchronized(stopLock) {
            if (!isStopped()) {
                cache.tryComplete(source.length())
            }
        }
    }

    protected open fun isStopped(): Boolean {
        return Thread.currentThread().isInterrupted || stoppedFlag.get()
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


    private inner class ReadThread(private val range: CloseRange) : Callable<Boolean> {

        override fun call(): Boolean {
            readSourceAsync(range)
            return true
        }

    }

}
