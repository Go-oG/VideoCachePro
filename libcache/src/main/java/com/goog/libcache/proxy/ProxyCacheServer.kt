package com.goog.libcache.proxy

import android.net.Uri
import com.goog.libcache.Config
import com.goog.libcache.http.LocalRequest
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.model.CacheException
import com.goog.libcache.model.ProxyError
import com.goog.libcache.ping.Pinger
import com.goog.libcache.utils.LogUtil
import com.goog.libcache.utils.NormalUtil
import java.io.File
import java.io.IOException
import java.lang.Exception
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class ProxyCacheServer(val config: Config) {

    companion object {
        private const val PROXY_HOST = "127.0.0.1"
        private const val PROXY_URL_QUERY = "originPath"
    }

    private val clientsLock = Object()

    private val socketProcessor: ExecutorService

    ///一个Url对应一个代理
    private val clientsMap: MutableMap<String, ProxyCacheServerClients> = ConcurrentHashMap()

    private var serverSocket: ServerSocket

    private val serverRunning = AtomicBoolean(false)

    private var port = 0

    private var waitConnectionThread: Thread

    private var pinger: Pinger

    init {
        ///配置线程池
        var coreCount = config.socketMaxConnectCount / 2
        if (coreCount < 2) {
            coreCount = 2
        }
        var maxCount = config.socketMaxConnectCount
        if (maxCount < coreCount) {
            maxCount = coreCount
        }
        socketProcessor = ThreadPoolExecutor(coreCount, maxCount, 60L, TimeUnit.SECONDS, LinkedBlockingQueue())

        try {
            ///设置本地监听端口并等待服务启动
            val inetAddress = InetAddress.getByName(PROXY_HOST)
            serverSocket = ServerSocket(0, config.socketMaxConnectCount, inetAddress)
            port = serverSocket.localPort
            IgnoreHostProxySelector.install(PROXY_HOST, port)
            val startSignal = CountDownLatch(1)
            waitConnectionThread = Thread(ListenerRequestsRunnable(startSignal))
            waitConnectionThread.start()
            startSignal.await()
            pinger = Pinger(PROXY_HOST, port)
            LogUtil.i("Proxy cache server started. Is it alive? $isAlive")
        } catch (e: IOException) {
            socketProcessor.shutdown()
            throw IllegalStateException("Error starting local proxy server", e)
        } catch (e: InterruptedException) {
            socketProcessor.shutdown()
            throw IllegalStateException("Error starting local proxy server", e)
        }
    }

    fun getProxyUrl(url: String): String {
        return getProxyUrl(url, true)
    }

    fun getProxyUrl(url: String, allowCachedFileUri: Boolean): String {
        if (allowCachedFileUri && isCached(url)) {
            val cacheFile = getCacheFile(url)
            touchFileSafely(cacheFile)
            ///TODO 这里需要处理一下兼容性问题(FileProvider)
            return Uri.fromFile(cacheFile).toString()
        }
        return if (isAlive) buildProxyUrl(url) else url
    }

    fun isCached(url: String): Boolean {
        return getCacheFile(url).exists()
    }

    fun shutdown() {
        serverRunning.set(false)
        LogUtil.i("Shutdown proxy server start")
        shutdownClients()
        config.sourceInfoProvider.release()
        waitConnectionThread.interrupt()

        try {
            if (!serverSocket.isClosed) {
                serverSocket.close()
            }
        } catch (e: IOException) {
            serverRunning.set(false)
            config.notifyError(ProxyError(ProxyError.ERROR_SHUTDOWN, "Error shutting down proxy server", error = e))
        }
    }


    fun registerCacheListener(cacheListener: CacheListener, url: String) {
        synchronized(clientsLock) {
            try {
                getClients(url).registerCacheListener(cacheListener)
            } catch (e: Exception) {
                LogUtil.e("Error registering cache listener", e)
            }
        }
    }

    fun unregisterCacheListener(cacheListener: CacheListener, url: String) {
        synchronized(clientsLock) {
            try {
                getClients(url).unregisterCacheListener(cacheListener)
            } catch (e: CacheException) {
                LogUtil.e("Error registering cache listener", e)
            }
        }
    }

    fun unregisterCacheListener(cacheListener: CacheListener) {
        synchronized(clientsLock) {
            for (clients in clientsMap.values) {
                clients.unregisterCacheListener(cacheListener)
            }
        }
    }

    private fun buildProxyUrl(url: String): String {
        val originUrl = NormalUtil.encode(url)
        return String.format("http://%s:%d/proxy?$PROXY_URL_QUERY=%s", PROXY_HOST, port, originUrl)
    }

    private fun getCacheFile(url: String): File {
        val cacheDir = config.cacheRoot
        val fileName = config.fileNameGenerator.generate(url)
        return File(cacheDir, fileName)
    }

    private fun touchFileSafely(cacheFile: File) {
        try {
            config.diskUsage.touch(cacheFile)
        } catch (e: IOException) {
            LogUtil.e("Error touching file $cacheFile", e)
        }
    }

    private fun shutdownClients() {
        synchronized(clientsLock) {
            for (clients in clientsMap.values) {
                clients.shutdown()
            }
            clientsMap.clear()
        }
    }


    private fun waitForRequest() {
        serverRunning.set(true)
        try {
            while (!Thread.currentThread().isInterrupted) {
                val socket = serverSocket.accept()
                LogUtil.d("Accept new socket $socket")
                socketProcessor.submit(SocketProcessorRunnable(socket))
            }
            serverRunning.set(false)
        } catch (e: IOException) {
            serverRunning.set(false)
            config.notifyError(ProxyError(ProxyError.ERROR_WAIT_REQUEST, "Error during waiting connection", error = e))
        }
    }

    private fun processSocket(socket: Socket) {
        try {
            val localRequest=LocalRequest.fromSocket(socket)
            LogUtil.d("Request to cache proxy:$localRequest")
            if (pinger.isPingRequest(localRequest.url)) {
                pinger.responseToPing(socket)
            } else {
                val clients = getClients(localRequest.url)
                clients.processRequest(localRequest)
            }
        } catch (e: SocketException) {
            config.notifyError(
                    ProxyError(ProxyError.ERROR_PROCESS, "Closing socket… Socket is closed by client", error = e))
        } catch (e: Exception) {
            config.notifyError(ProxyError(ProxyError.ERROR_PROCESS, "Error processing request", error = e))
        } finally {
            releaseSocket(socket)
            LogUtil.d("Opened connections: $clientsCount")
        }
    }

    private fun getClients(url: String): ProxyCacheServerClients {
        synchronized(clientsLock) {
            var clients = clientsMap[url]
            if (clients == null) {
                clients = ProxyCacheServerClients(url, config)
                clientsMap[url] = clients
            }
            return clients
        }
    }

    private val isAlive: Boolean get() = pinger.ping(2, 50)

    private val clientsCount: Int
        get() {
            synchronized(clientsLock) {
                var count = 0
                for (clients in clientsMap.values) {
                    count += clients.getClientsCount()
                }
                return count
            }
        }

    private fun releaseSocket(socket: Socket) {
        closeSocketInput(socket)
        closeSocketOutput(socket)
        closeSocket(socket)
    }

    private fun closeSocketInput(socket: Socket) {
        try {
            if (!socket.isInputShutdown) {
                socket.shutdownInput()
            }
        } catch (e: SocketException) {
            LogUtil.d("Releasing input stream… Socket is closed by client.")
        } catch (e: IOException) {
            config.notifyError(
                    ProxyError(ProxyError.ERROR_CLOSE_SOCKET, "Error closing socket input stream", error = e))
        }
    }

    private fun closeSocketOutput(socket: Socket) {
        try {
            if (!socket.isOutputShutdown) {
                socket.shutdownOutput()
            }
        } catch (e: IOException) {
            val s = "Failed to close socket on proxy side: {}. It seems client have already closed connection"
            config.notifyError(ProxyError(ProxyError.ERROR_CLOSE_SOCKET, s, error = e))
        }
    }

    private fun closeSocket(socket: Socket) {
        try {
            if (!socket.isClosed) {
                socket.close()
            }
        } catch (e: IOException) {
            config.notifyError(ProxyError(ProxyError.ERROR_CLOSE_SOCKET, "Error closing socket", error = e))
        }
    }

    ///用于监听本地客户端连接
    private inner class ListenerRequestsRunnable(private val startSignal: CountDownLatch) : Runnable {
        override fun run() {
            startSignal.countDown()
            waitForRequest()
        }
    }

    ///处理客户端的请求
    private inner class SocketProcessorRunnable(private val socket: Socket) : Runnable {
        override fun run() {
            processSocket(socket)
        }
    }


}
