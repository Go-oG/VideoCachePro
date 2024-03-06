package com.goog.libcache.components

import java.util.concurrent.Callable
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.SynchronousQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit

open class TaskPool(val maxThreadCount: Int = 16,
    val keepAliveTime: Int = 30) {
    private lateinit var threadPool: ExecutorService

    init {
        if (maxThreadCount < 2) {
            throw IllegalArgumentException("maxThreadCount must >=2")
        }

        initThreadPool()
    }

    private fun initThreadPool() {
        var coreCount = maxThreadCount / 2
        if (coreCount < 2) {
            coreCount = 2
        }
        var maxCount = maxThreadCount
        if (maxCount < coreCount) {
            maxCount = coreCount
        }
        threadPool = ThreadPoolExecutor(coreCount, maxCount,
                60L, TimeUnit.SECONDS,
                SynchronousQueue())
    }

    fun submitTask(task: Runnable) {
        threadPool.submit(task)
    }

    fun <T> submitTask(task: Callable<T>): Future<T> {
        return threadPool.submit(task)
    }


}