package com.goog.libcache.utils

import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

object ProxyThreadPool {
    private lateinit var threadPool: ExecutorService

    private val initFlag = AtomicBoolean(false)

    fun init(coreCount: Int, maxCount: Int) {
        if (initFlag.get()) {
            return
        }
        initFlag.set(true)
        threadPool =
            ThreadPoolExecutor(coreCount, maxCount, 60L, TimeUnit.SECONDS, LinkedBlockingQueue())
    }

    fun submit(runnable: Runnable) {
        threadPool.submit(runnable)
    }

    fun shutdown() {
        threadPool.shutdown()
    }


}
