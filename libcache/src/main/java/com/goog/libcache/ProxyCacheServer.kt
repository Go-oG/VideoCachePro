package com.goog.libcache

import android.annotation.SuppressLint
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
import com.goog.libcache.components.logger.PLogger
import com.goog.libcache.components.source.DefaultSourceFactory
import com.goog.libcache.components.source.SourceFactory
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.listeners.ErrorListener
import com.goog.libcache.server.DefaultProxyCacheServer
import com.goog.libcache.utils.MB
import java.io.File

@SuppressLint("StaticFieldLeak")
interface ProxyCacheServer {

    companion object {
        private var mContext: Context? = null
        fun init(context: Context) {
            mContext = context.applicationContext
        }

        val context:Context
            get() {
                if(mContext==null){
                    throw NullPointerException("You should call init method in Application onCreate")
                }
                return mContext!!
            }
    }

    fun getProxyUrl(uri: Uri): Uri {
        return getProxyUrl(uri, true)
    }

    fun getProxyUrl(uri: Uri, allowUseCached: Boolean): Uri

    fun shutdownClient(uri: Uri)

    fun shutdownClients()

    fun shutdown()

    fun getClientsCount(): Int

    fun preCacheSource(uri: Uri, preCacheSize: Long?)

    fun isCached(uri: Uri): Boolean {
        val file = getCacheFile(uri)
        return file != null && file.exists()
    }

    fun getCacheFile(uri: Uri): File?

    fun isAlive(): Boolean

    fun getProxyPort(): Int

    fun addCacheListener(cacheListener: CacheListener, uri: Uri?)

    fun removeCacheListener(cacheListener: CacheListener?, uri: Uri?)

    fun clearCacheListener()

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

        fun build(): ProxyCacheServer {
            val ctx = context.applicationContext
            val factoryList = if (handlerFactoryList.isEmpty()) {
                listOf(HttpRequestHandlerFactory())
            } else {
                handlerFactoryList.toList()
            }
            PLogger.enable = enableLog

            val config = ProxyContext(
                    ctx,
                    maxReadErrorCount ?: 2,
                    socketMaxConnectCount ?: 60,
                    preCacheSize ?: (5 * MB),
                    cacheStrategy ?: CacheStrategy(obtainCacheRoot(ctx)),
                    taskPool ?: TaskPool(),
                    httpClient ?: DefaultHttpClient(),
                    sourceInfoProvider ?: DefaultSourceInfoProvider(),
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