package com.goog.libcache.server

import com.goog.libcache.PackagePrivate
import com.goog.libcache.ProxyCacheServer
import com.goog.libcache.components.httpclient.LocalRequest
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.components.ProxyEnv
import com.goog.libcache.utils.LogUtil
import java.io.File
import java.lang.Exception
import java.util.concurrent.ConcurrentHashMap

@PackagePrivate
abstract class AbstractProxyCacheServer(val env: ProxyEnv) : ProxyCacheServer {
    protected val TAG=this::class.java.simpleName

    private val lockObj = Object()

    private val processorMap: MutableMap<String, RequestHandler> = ConcurrentHashMap()

    override fun dispatchRequest(env: ProxyEnv, request: LocalRequest) {
        val processor = processorMap[request.url]
        if (processor != null) {
            processor.process(request)
            return
        }

        for (factory in env.handlerFactoryList) {
            val handler = factory.obtainHandler(env, request)
            if (handler != null && !handler.oneOffHandleProcessor()) {
                processorMap[request.url] = handler
            }
            if (handler != null) {
                handler.process(request)
                return
            }
        }
        throw NullPointerException("can not find RequestHandler")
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
                LogUtil.e("Error registering cache listener", e,TAG)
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
                LogUtil.e("Error removeCacheListener", e,TAG)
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
                LogUtil.e("Error clearCacheListener", e,TAG)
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
        LogUtil.i("Shutdown proxy server start",TAG)
        shutdownClients()
        env.sourceInfoProvider.release()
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
        return env.cacheStrategy.generateCacheFile(url)
    }

    private fun getClients(url: String): RequestHandler? {
        return processorMap[url]
    }

}