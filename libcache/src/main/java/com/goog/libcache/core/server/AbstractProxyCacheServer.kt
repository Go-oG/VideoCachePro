package com.goog.libcache.core.server

import com.goog.libcache.Config
import com.goog.libcache.core.processor.DefaultRequestProcessorFactory
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.core.processor.RequestProcessorFactory
import com.goog.libcache.core.processor.request.RequestProcessor
import com.goog.libcache.model.ExtraInfo
import com.goog.libcache.model.ProxyError
import com.goog.libcache.utils.LogUtil
import java.io.File
import java.io.IOException
import java.lang.Exception
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList

abstract class AbstractProxyCacheServer(val config: Config) : ProxyCacheServer {
    private val lockObj = Object()

    private val processorMap: MutableMap<String, RequestProcessor> = ConcurrentHashMap()

    override fun dispatch(config: Config, request: LocalRequest, extraInfo: ExtraInfo) {
        var processor = processorMap[request.url]
        if (processor != null) {
            processor.process(request, extraInfo)
            return
        }
        processor = config.requestProcessorFactory.obtainProcessor(config, request)
        if (!processor.oneOffHandleProcessor()) {
            processorMap[request.url] = processor
        }
        processor.process(request, extraInfo)
    }

    override fun addCacheListener(cacheListener: CacheListener, url: String?) {
        synchronized(lockObj) {
            try {
                if (url.isNullOrBlank()) {
                    for (item in processorMap.values) {
                        item.addListener(cacheListener)
                    }
                } else {
                    getClients(url)?.addListener(cacheListener)
                }
            } catch (e: Exception) {
                LogUtil.e("Error registering cache listener", e)
            }
        }
    }

    override fun removeCacheListener(cacheListener: CacheListener?, url: String?) {
        synchronized(lockObj) {
            try {
                if (url.isNullOrBlank()) {
                    for (item in processorMap.values) {
                        if (cacheListener == null) {
                            item.clearListener()
                        } else {
                            item.removeListener(cacheListener)
                        }
                    }

                } else {
                    val client = getClients(url)
                    if (cacheListener == null) {
                        client?.clearListener()
                    } else {
                        client?.removeListener(cacheListener)
                    }
                }
            } catch (e: Exception) {
                LogUtil.e("Error removeCacheListener", e)
            }
        }
    }

    override fun clearCacheListener() {
        synchronized(lockObj) {
            try {
                for (item in processorMap.values) {
                    item.clearListener()
                }
            } catch (e: Exception) {
                LogUtil.e("Error clearCacheListener", e)
            }
        }
    }

    override fun shutdownClients() {
        synchronized(lockObj) {
            for (clients in processorMap.values) {
                clients.shutdown()
            }
            processorMap.clear()
        }
    }

    override fun shutdownClient(url: String) {
        synchronized(lockObj) {
            val client = getClients(url)
            client?.shutdown()
            processorMap.remove(url)
        }

    }

    override fun shutdown() {
        LogUtil.i("Shutdown proxy server start")
        shutdownClients()
        config.sourceInfoProvider.release()
    }

    override fun getClientsCount(): Int {
        synchronized(lockObj) {
            var count = 0
            for (clients in processorMap.values) {
                count += clients.getClientsCount()
            }
            return count
        }
    }

    override fun getCacheFile(url: String): File {
        val cacheDir = config.cacheRoot
        val fileName = config.fileNameGenerator.generate(url)
        return File(cacheDir, fileName)
    }

    private fun getClients(url: String): RequestProcessor? {
        return processorMap[url]
    }

}