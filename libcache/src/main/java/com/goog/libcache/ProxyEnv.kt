package com.goog.libcache

import com.goog.libcache.processor.request.RequestHandlerFactory
import com.goog.libcache.diskusage.DiskUsage
import com.goog.libcache.file.FileNameGenerator
import com.goog.libcache.http.client.HttpClient
import com.goog.libcache.http.header.HeaderInjector
import com.goog.libcache.infoprovider.SourceInfoProvider
import com.goog.libcache.listeners.ErrorListener
import com.goog.libcache.model.ProxyError
import java.io.File
import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import kotlin.properties.Delegates

//代理运行环境
class ProxyEnv(
    val maxReadErrorCount: Int,
    val threadCount: Int,
    val socketMaxConnectCount: Int,
    val maxRedirectCount: Int,
    val cacheRoot: File,
    val fileNameGenerator: FileNameGenerator,
    val diskUsage: DiskUsage,
    val sourceInfoProvider: SourceInfoProvider,
    val headerInjector: HeaderInjector,
    val httpClient: HttpClient,
    val requestHandlerFactoryList: List<RequestHandlerFactory>,
    val errorListener: ErrorListener?) {

    private lateinit var threadPool: ExecutorService

    //记录当前的本地端口
    var port by Delegates.notNull<Int>()

    init {
        ///配置线程池
        initThreadPool()
    }

    private fun initThreadPool() {
        var coreCount = socketMaxConnectCount / 2
        if (coreCount < 2) {
            coreCount = 2
        }
        var maxCount = socketMaxConnectCount
        if (maxCount < coreCount) {
            maxCount = coreCount
        }
        threadPool = ThreadPoolExecutor(coreCount, maxCount, 60L, TimeUnit.SECONDS, LinkedBlockingQueue())
    }

    fun submitJob(runnable: Runnable) {
        threadPool.submit(runnable)
    }


    fun generateCacheFile(url: String): File {
        return File(cacheRoot, fileNameGenerator.generate(url))
    }

    fun generateHeader(url: String): Map<String, String>? {
        return headerInjector.addHeaders(url)
    }


    fun notifyError(error: ProxyError) {
        error.printStackTrace()
        errorListener?.onError(error)
    }

    fun shutdown(){}

}
