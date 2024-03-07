package com.goog.libcache.server

import android.net.Uri
import com.goog.libcache.ProxyCacheServer
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.FileProvider
import com.goog.libcache.components.logger.PLogger
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.handler.RequestHandlerFactory
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.components.request.RequestType
import com.goog.libcache.components.sockets.Socket2
import com.goog.libcache.model.CloseRange
import com.goog.libcache.model.ProxyError
import com.goog.libcache.utils.toType
import java.io.File
import java.io.IOException
import java.lang.Exception
import java.net.SocketException
import java.util.concurrent.ConcurrentHashMap

abstract class AbstractProxyCacheServer(val context: ProxyContext,
    val factoryList: List<RequestHandlerFactory>) : ProxyCacheServer {
    protected val tag: String = this::class.java.simpleName

    private val lockObj = Object()

    private val processorMap: MutableMap<Uri, RequestHandler> = ConcurrentHashMap()

    fun dispatchRequest(env: ProxyContext, request: LocalRequest) {
        PLogger.i("$tag dispatchRequest() start $request")
        val processor = processorMap[request.uri]
        if (processor != null) {
            PLogger.i("${processor::class.java.simpleName} processRequest()")
            processor.processRequest(request)
            return
        }

        for (factory in factoryList) {
            val handler = factory.createRequestHandler(env, request) ?: continue
            PLogger.i("$request By ${factory::class.java.simpleName} handle")
            if (!handler.isOnceProcessor()) {
                processorMap[request.uri] = handler
            }
            PLogger.i("${handler::class.java.simpleName} processRequest()")
            handler.processRequest(request)
            return
        }

        request.releaseSocket()
        throw NullPointerException("can not find RequestHandler")
    }

    override fun getProxyUrl(uri: Uri, allowUseCached: Boolean): Uri {
        PLogger.i("$tag getProxyUrl() $uri $allowUseCached")
        val port = getProxyPort()
        if (!isAlive() || port <= 0) {
            PLogger.w("$tag Server not alive，return origin url")
            return uri
        }

//        if (allowUseCached && isCached(uri)) {
//            val cacheFile = getCacheFile(uri)
//            touchFileSafely(cacheFile)
//            val fileUri = FileProvider.fileToUri2(context.context, cacheFile)
//            if (fileUri != null) {
//                return fileUri
//            }
//        }

        for (factory in factoryList) {
            val proxyUri = factory.obtainProxyUrl(uri, port)
            if (proxyUri != null) {
                return proxyUri
            }
        }

        PLogger.w("$tag Server not support url，return origin url")

        return uri
    }

    override fun preCacheSource(uri: Uri, preCacheSize: Long?) {
        val type = uri.toType()
        if (type != RequestType.HTTP) {
            PLogger.w("current uri($uri) not support pre cache")
            return
        }

        var cacheSize = preCacheSize
        if (cacheSize == null || cacheSize <= 0) {
            cacheSize = context.preCacheSize
        }
        context.taskPool.submitTask {
            try {
                val range = CloseRange(0, cacheSize)
                val localRequest =
                    HttpLocalRequest(Socket2(null), uri, RequestType.HTTP, true, "GET", range,  mapOf())
                dispatchRequest(context, localRequest)
            } catch (e: SocketException) {
                context.notifyError(
                        ProxyError(ProxyError.ERROR_PRE_LOAD, "SocketException socket maybe Closed by client",
                                error = e))
            } catch (e: Exception) {
                context.notifyError(ProxyError(ProxyError.ERROR_PROCESS, "Error Pre Cache Source", error = e))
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

    override fun shutdownClient(uri: Uri) {
        synchronized(lockObj) {
            val client = getClients(uri)
            client?.shutdown()
            processorMap.remove(uri)
        }

    }

    override fun shutdown() {
        PLogger.i("Shutdown proxy server start")
        shutdownClients()
        context.sourceInfoProvider.release()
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

    override fun getCacheFile(uri: Uri): File {
        return context.cacheStrategy.generateCacheFile(uri)
    }

    override fun addCacheListener(cacheListener: CacheListener, uri: Uri?) {
        synchronized(lockObj) {
            try {
                if (uri == null) {
                    for (item in processorMap.values) {
                        item.addListener(cacheListener)
                    }
                } else {
                    getClients(uri)?.addListener(cacheListener)
                }
            } catch (e: Exception) {
                PLogger.e("Error registering cache listener", e)
            }
        }
    }

    override fun removeCacheListener(cacheListener: CacheListener?, uri: Uri?) {
        synchronized(lockObj) {
            try {
                if (uri == null) {
                    for (item in processorMap.values) {
                        if (cacheListener == null) {
                            item.clearListener()
                        } else {
                            item.removeListener(cacheListener)
                        }
                    }

                } else {
                    val client = getClients(uri)
                    if (cacheListener == null) {
                        client?.clearListener()
                    } else {
                        client?.removeListener(cacheListener)
                    }
                }
            } catch (e: Exception) {
                PLogger.e("Error removeCacheListener", e)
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
                PLogger.e("Error clearCacheListener", e)
            }
        }
    }

    protected open fun touchFileSafely(cacheFile: File) {
        try {
            context.cacheStrategy.touchFile(cacheFile)
        } catch (e: IOException) {
            PLogger.e("Error touching file $cacheFile", e)
        }
    }

    private fun getClients(url: Uri): RequestHandler? {
        return processorMap[url]
    }

}