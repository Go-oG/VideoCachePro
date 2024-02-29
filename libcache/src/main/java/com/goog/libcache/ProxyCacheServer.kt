package com.goog.libcache

import android.content.Context
import android.net.Uri
import com.goog.libcache.handler.http.HttpRequestHandlerFactory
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
import com.goog.libcache.handler.http.HttpUriParser
import com.goog.libcache.components.UriParser
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.listeners.ErrorListener
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.server.DefaultProxyCacheServer
import com.goog.libcache.utils.MB
import java.io.File

interface ProxyCacheServer {

    fun dispatchRequest(env: ProxyContext, request: LocalRequest)

    fun addCacheListener(cacheListener: CacheListener, uri: Uri?)

    fun removeCacheListener(cacheListener: CacheListener?, uri: Uri?)

    fun clearCacheListener()

    fun shutdownClient(uri: Uri)

    fun shutdownClients()

    fun shutdown()

    fun getClientsCount(): Int

    fun getProxyUrl(uri: Uri): Uri {
        return getProxyUrl(uri, true)
    }

    fun getProxyUrl(uri: Uri, allowUseCached: Boolean): Uri

    fun preCacheSource(uri: Uri, preCacheSize: Long?)

    fun isCached(uri: Uri): Boolean {
        val file = getCacheFile(uri)
        return file != null && file.exists()
    }

    fun getCacheFile(uri: Uri): File?

    fun isAlive(): Boolean

    fun getProxyContext(): ProxyContext

    fun getProxyPort():Int

    class Builder {
        var maxReadErrorCount: Int? = null
        var socketMaxConnectCount: Int? = null
        var preCacheSize: Long? = null

        val uriParser: UriParser? = null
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
                    uriParser ?: HttpUriParser(),
                    cacheStrategy ?: CacheStrategy(obtainCacheRoot(ctx)),
                    taskPool ?: TaskPool(),
                    httpClient ?: DefaultHttpClient(),
                    sourceInfoProvider ?: DefaultSourceInfoProvider(ctx),
                    sourceFactory ?: DefaultSourceFactory(),
                    cacheFactory ?: DefaultCacheFactory(),
                    errorListener
            )
            return DefaultProxyCacheServer(config, factoryList)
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