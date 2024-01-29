package com.goog.libcache

import com.goog.libcache.processor.DefaultRequestProcessorFactory
import com.goog.libcache.processor.RequestProcessorFactory
import com.goog.libcache.diskusage.DiskUsage
import com.goog.libcache.diskusage.UnlimitedDiskUsage
import com.goog.libcache.file.DefaultFileNameGenerator
import com.goog.libcache.file.FileNameGenerator
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.http.client.DefaultHttpClient
import com.goog.libcache.http.client.HttpClient
import com.goog.libcache.http.header.DefaultHeadersInjector
import com.goog.libcache.http.header.HeaderInjector
import com.goog.libcache.infoprovider.DatabaseSourceInfoProvider
import com.goog.libcache.infoprovider.SourceInfoProvider
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.listeners.ErrorListener
import com.goog.libcache.model.ExtraInfo
import com.goog.libcache.utils.ContextUtil
import java.io.File

interface ProxyCacheServer {

    fun dispatch(config: Config, request: LocalRequest, extraInfo: ExtraInfo)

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

    fun isCached(url: String): Boolean {
        val file = getCacheFile(url)
        return file != null && file.exists()
    }

    fun getCacheFile(url: String): File?

    fun isAlive(): Boolean


    class Builder {
        var cacheRoot: File? = null
        var fileNameGenerator: FileNameGenerator? = null
        var diskUsage: DiskUsage? = null
        var sourceInfoProvider: SourceInfoProvider? = null
        var headerInjector: HeaderInjector? = null
        var httpClient: HttpClient? = null
        var threadCount: Int? = null
        var socketMaxConnectCount: Int? = null
        var errorListener: ErrorListener? = null
        var maxRedirectCount: Int? = null
        var requestProcessorFactory: RequestProcessorFactory? = null

        @OptIn(PackagePrivate::class)
        fun build(): ProxyCacheServer {
            val client = httpClient ?: DefaultHttpClient()
            val fileRoot = cacheRoot ?: obtainCacheRoot()
            val nameGenerator = fileNameGenerator ?: DefaultFileNameGenerator()
            val disk = diskUsage ?: UnlimitedDiskUsage()
            val infoProvider = sourceInfoProvider ?: DatabaseSourceInfoProvider(ContextUtil.getApp())
            val header = headerInjector ?: DefaultHeadersInjector()
            val processorFactory = requestProcessorFactory ?: DefaultRequestProcessorFactory()

            val config = Config(
                    fileRoot, nameGenerator, disk, infoProvider, header, client, threadCount ?: 8,
                    socketMaxConnectCount ?: 12, errorListener, maxRedirectCount ?: 5,
                    processorFactory)
            return DefaultProxyCacheServer(config)
        }

        private fun obtainCacheRoot(): File {
            val context = ContextUtil.getApp()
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