package com.goog.libcache

import android.content.Context
import com.goog.libcache.components.CacheStrategy
import com.goog.libcache.components.TaskPool
import com.goog.libcache.components.cache.Cache
import com.goog.libcache.components.cache.CacheFactory
import com.goog.libcache.handler.RequestHandlerFactory
import com.goog.libcache.components.httpclient.HttpClient
import com.goog.libcache.components.infoprovider.SourceInfoProvider
import com.goog.libcache.components.source.Source
import com.goog.libcache.components.source.SourceFactory
import com.goog.libcache.listeners.ErrorListener
import com.goog.libcache.model.ProxyError
import com.goog.libcache.model.SourceInfo
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Future
import java.util.concurrent.FutureTask
import kotlin.properties.Delegates

//存储运行环境相关的组件和相关信息
class ProxyContext(
    val context: Context,
    val maxReadErrorCount: Int,
    val socketMaxConnectCount: Int,
    val preCacheSize: Long,

    val cacheStrategy: CacheStrategy,

    val taskPool: TaskPool,
    val httpClient: HttpClient,

    val sourceInfoProvider: SourceInfoProvider,

    val sourceFactory: SourceFactory,
    val cacheFactory: CacheFactory,

    val handlerFactoryList: List<RequestHandlerFactory>,
    val errorListener: ErrorListener?
) {

    //记录当前的本地端口
    var port by Delegates.notNull<Int>()

    fun obtainSource(url: String): Source = sourceFactory.createSource(url, this)

    fun obtainCache(url: String): Cache = cacheFactory.createdCache(url, this)

    fun obtainCachedFile(url: String): File = cacheStrategy.generateCacheFile(url)

    fun obtainHeader(url: String):Map<String,String>?=httpClient.obtainHeaders(url)

    fun getSegmentMaxSize(source: SourceInfo): Long = cacheStrategy.getSegmentMaxSize(source)

    fun submitTask(task: Runnable) {
        taskPool.submitTask(task)
    }

    fun <T> submitTask(task: Callable<T>): Future<T> {
        return taskPool.submitTask(task)
    }

    fun notifyError(error: ProxyError) {
        error.printStackTrace()
        errorListener?.onError(error)
    }

    fun shutdown() {}

}
