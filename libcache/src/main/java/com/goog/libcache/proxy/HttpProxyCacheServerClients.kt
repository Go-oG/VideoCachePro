package com.goog.libcache.proxy

import android.os.Handler
import android.os.Looper
import android.os.Message
import com.goog.libcache.Config
import com.goog.libcache.cache.FileCache
import com.goog.libcache.http.GetRequest
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.sources.HttpUrlSource
import java.io.File
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import kotlin.concurrent.Volatile

 class HttpProxyCacheServerClients(url: String?, config: Config?) {
    private val clientsCount = AtomicInteger(0)
    private val url: String

    @Volatile
    private var proxyCache: HttpProxyCache? = null
    private val listeners: MutableList<CacheListener> = CopyOnWriteArrayList()
    private val uiCacheListener: CacheListener
    private val config: Config

    init {
        this.url = checkNotNull(url)
        this.config = checkNotNull(config)
        uiCacheListener = UiListenerHandler(url, listeners)
    }

    fun processRequest(request: GetRequest, socket: Socket) {
        startProcessRequest()
        try {
            clientsCount.incrementAndGet()
            proxyCache!!.processRequest(request, socket)
        } finally {
            finishProcessRequest()
        }
    }

    @Synchronized
    private fun startProcessRequest() {
        proxyCache = if (proxyCache == null) newHttpProxyCache() else proxyCache
    }

    @Synchronized
    private fun finishProcessRequest() {
        if (clientsCount.decrementAndGet() <= 0) {
            proxyCache!!.shutdown()
            proxyCache = null
        }
    }

    fun registerCacheListener(cacheListener: CacheListener) {
        listeners.add(cacheListener)
    }

    fun unregisterCacheListener(cacheListener: CacheListener?) {
        listeners.remove(cacheListener)
    }

    fun shutdown() {
        listeners.clear()
        if (proxyCache != null) {
            proxyCache!!.registerCacheListener(null)
            proxyCache!!.shutdown()
            proxyCache = null
        }
        clientsCount.set(0)
    }

    fun getClientsCount(): Int {
        return clientsCount.get()
    }

    private fun newHttpProxyCache(): HttpProxyCache {
        val source = HttpUrlSource(url, config.sourceInfoStorage, config.headerInjector)
        val cache = FileCache(config.generateCacheFile(url), config.diskUsage)
        val httpProxyCache = HttpProxyCache(source, cache)
        httpProxyCache.registerCacheListener(uiCacheListener)
        return httpProxyCache
    }

    private class UiListenerHandler(private val url: String, listeners: List<CacheListener>) :
        Handler(Looper.getMainLooper()), CacheListener {
        private val listeners: List<CacheListener>

        init {
            this.listeners = listeners
        }

        override fun onCacheUpdate(cacheFile: File, url: String, percentsAvailable: Int) {
            val message = obtainMessage()
            message.arg1 = percentsAvailable
            message.obj = cacheFile
            sendMessage(message)
        }

        override fun handleMessage(msg: Message) {
            for (cacheListener in listeners) {
                cacheListener.onCacheUpdate(msg.obj as File, url, msg.arg1)
            }
        }
    }
}
