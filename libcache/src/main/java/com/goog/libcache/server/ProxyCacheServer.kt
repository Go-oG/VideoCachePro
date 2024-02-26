package com.goog.libcache.server

import android.content.Context
import com.goog.libcache.ProxyContext
import com.goog.libcache.handler.HttpRequestHandlerFactory
import com.goog.libcache.handler.RequestHandlerFactory
import com.goog.libcache.components.CacheStrategy
import com.goog.libcache.components.TaskPool
import com.goog.libcache.components.cache.CacheFactory
import com.goog.libcache.components.cache.DefaultCacheFactory
import com.goog.libcache.components.httpclient.DefaultHttpClient
import com.goog.libcache.components.httpclient.HttpClient
import com.goog.libcache.components.infoprovider.DefaultSourceInfoProvider
import com.goog.libcache.components.infoprovider.SourceInfoProvider
import com.goog.libcache.components.logger.ProxyLogger
import com.goog.libcache.components.source.DefaultSourceFactory
import com.goog.libcache.components.source.SourceFactory
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.listeners.ErrorListener
import com.goog.libcache.model.LocalRequest
import com.goog.libcache.utils.MB
import java.io.File

interface ProxyCacheServer {

    fun dispatchRequest(env: ProxyContext, request: LocalRequest)

    fun addCacheListener(cacheListener: CacheListener, url: String?)

    fun removeCacheListener(cacheListener: CacheListener?, url: String?)

    fun clearCacheListener()

    fun shutdownClient(url: String)

    fun shutdownClients()

    fun shutdown()

    fun getClientsCount(): Int

    fun getProxyUrl(url: String): String {
        return getProxyUrl(url, true)
    }

    fun getProxyUrl(url: String, allowCachedFileUri: Boolean): String

    fun parseProxyUrl(proxyUrl: String): String

    fun preCacheSource(url: String, preCacheSize: Long?)

    fun isCached(url: String): Boolean {
        val file = getCacheFile(url)
        return file != null && file.exists()
    }

    fun getCacheFile(url: String): File?

    fun isAlive(): Boolean

    fun getProxyContext(): ProxyContext

    class Builder {
        var maxReadErrorCount: Int? = null
        var socketMaxConnectCount: Int? = null
        var preCacheSize: Long? = null

        var cacheStrategy: CacheStrategy? = null
        var taskPool: TaskPool? = null
        var httpClient: HttpClient? = null
        var sourceFactory: SourceFactory? = null
        var cacheFactory: CacheFactory? = null

        var sourceInfoProvider: SourceInfoProvider? = null
        var errorListener: ErrorListener? = null
        var enableLog: Boolean = true

        private val handlerFactoryList = mutableListOf<RequestHandlerFactory>()

        fun build(context: Context): ProxyCacheServer {
            val ctx = context.applicationContext
            val factoryList = if (handlerFactoryList.isEmpty()) {
                listOf(HttpRequestHandlerFactory())
            } else {
                handlerFactoryList.toList()
            }
            ProxyLogger.enable = enableLog

            val config = ProxyContext(
                    ctx,
                    maxReadErrorCount ?: 2,
                    socketMaxConnectCount ?: 8,
                    preCacheSize ?: (5 * MB),
                    cacheStrategy ?: CacheStrategy(obtainCacheRoot(ctx)),
                    taskPool ?: TaskPool(),
                    httpClient ?: DefaultHttpClient(),
                    sourceInfoProvider ?: DefaultSourceInfoProvider(ctx),
                    sourceFactory ?: DefaultSourceFactory(),
                    cacheFactory ?: DefaultCacheFactory(),
                    factoryList,
                    errorListener
            )

            return DefaultProxyCacheServer(config)
        }

        ///后添加的在最前面
        fun addHandlerFactory(factory: RequestHandlerFactory): Builder {
            handlerFactoryList.remove(factory)
            handlerFactoryList.add(0, factory)
            return this
        }

        private fun obtainCacheRoot(context: Context): File {
            var file = context.externalCacheDir
            if (file != null && file.exists()) {
                return file
            }
            if (file != null) {
                try {
                    if (file.mkdirs()) {
                        return file
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
            file = context.cacheDir
            if (file == null) {
                throw NullPointerException("Create cache root Dir Fail")
            }
            file.mkdirs()
            return file
        }

    }

}