package com.goog.libcache.core.server

import com.goog.libcache.Config
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.model.ExtraInfo
import java.io.File

interface ProxyCacheServer {

    fun dispatch(config: Config, request: LocalRequest,extraInfo: ExtraInfo)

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

    fun parseProxyUrl(proxyUrl:String):String


    fun isCached(url: String): Boolean {
        val file = getCacheFile(url)
        return file != null && file.exists()
    }

    fun getCacheFile(url: String): File?

    fun isAlive(): Boolean

}