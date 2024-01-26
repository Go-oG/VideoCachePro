package com.goog.libcache.proxy

import android.net.Uri
import com.goog.libcache.Config
import com.goog.libcache.http.GetRequest
import com.goog.libcache.listeners.CacheListener
import com.goog.libcache.model.CacheException
import com.goog.libcache.utils.CheckUtil.checkAllNotNull
import com.goog.libcache.utils.LogUtil
import com.goog.libcache.utils.ProxyCacheUtils
import java.io.File
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors

class HttpProxyCacheServer(val config: Config) {

    private val clientsLock = Any()
    private val socketProcessor = Executors.newFixedThreadPool(8)
    private val clientsMap: MutableMap<String, HttpProxyCacheServerClients> = ConcurrentHashMap()
    private var serverSocket: ServerSocket
    private var port = 0
    private var waitConnectionThread: Thread
    private var pinger: Pinger

    init {
        try {
            val inetAddress = InetAddress.getByName(PROXY_HOST)
            serverSocket = ServerSocket(0, 8, inetAddress)
            port = serverSocket.localPort
            IgnoreHostProxySelector.install(PROXY_HOST, port)
            val startSignal = CountDownLatch(1)
            waitConnectionThread = Thread(WaitRequestsRunnable(startSignal))
            waitConnectionThread.start()
            startSignal.await() // freeze thread, wait for server starts
            pinger = Pinger(PROXY_HOST, port)
            LogUtil.i("Proxy cache server started. Is it alive? " + isAlive)
        } catch (e: IOException) {
            socketProcessor.shutdown()
            throw IllegalStateException("Error starting local proxy server", e)
        } catch (e: InterruptedException) {
            socketProcessor.shutdown()
            throw IllegalStateException("Error starting local proxy server", e)
        }
    }

    fun getProxyUrl(url: String?): String {
        return getProxyUrl(url, true)
    }

    fun getProxyUrl(url: String?, allowCachedFileUri: Boolean): String {
        if (allowCachedFileUri && isCached(url)) {
            val cacheFile = getCacheFile(url)
            touchFileSafely(cacheFile)
            return Uri.fromFile(cacheFile).toString()
        }
        return if (isAlive) appendToProxyUrl(url) else url!!
    }

    fun registerCacheListener(cacheListener: CacheListener, url: String) {
        checkAllNotNull(cacheListener, url)
        synchronized(clientsLock) {
            try {
                getClients(url).registerCacheListener(cacheListener)
            } catch (e: CacheException) {
                LogUtil.e("Error registering cache listener", e)
            }
        }
    }

    fun unregisterCacheListener(cacheListener: CacheListener?, url: String) {
        checkAllNotNull(cacheListener, url)
        synchronized(clientsLock) {
            try {
                getClients(url).unregisterCacheListener(cacheListener)
            } catch (e: CacheException) {
                LogUtil.e("Error registering cache listener", e)
            }
        }
    }

    fun unregisterCacheListener(cacheListener: CacheListener?) {
        checkNotNull(cacheListener)
        synchronized(clientsLock) {
            for (clients in clientsMap.values) {
                clients.unregisterCacheListener(cacheListener)
            }
        }
    }

    fun isCached(url: String?): Boolean {
        checkNotNull(url) { "Url can't be null!" }
        return getCacheFile(url).exists()
    }

    fun shutdown() {
        LogUtil.i("Shutdown proxy server")
        shutdownClients()
        config.sourceInfoStorage.release()
        waitConnectionThread.interrupt()
        try {
            if (!serverSocket.isClosed) {
                serverSocket.close()
            }
        } catch (e: IOException) {
            onError(CacheException("Error shutting down proxy server", e))
        }
    }

    private val isAlive: Boolean
        get() = pinger.ping(3, 70) // 70+140+280=max~500ms

    private fun appendToProxyUrl(url: String?): String {
        return String.format(Locale.US, "http://%s:%d/%s", PROXY_HOST, port, ProxyCacheUtils.encode(url))
    }

    private fun getCacheFile(url: String?): File {
        val cacheDir = config.cacheRoot
        val fileName = config.fileNameGenerator.generate(url!!)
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
        try {
            while (!Thread.currentThread().isInterrupted) {
                val socket = serverSocket.accept()
                LogUtil.d("Accept new socket $socket")
                socketProcessor.submit(SocketProcessorRunnable(socket))
            }
        } catch (e: IOException) {
            onError(CacheException("Error during waiting connection", e))
        }
    }

    private fun processSocket(socket: Socket) {
        try {
            val request: GetRequest = GetRequest.read(socket.getInputStream())
            LogUtil.d("Request to cache proxy:$request")
            val url: String = ProxyCacheUtils.decode(request.uri)
            if (pinger.isPingRequest(url)) {
                pinger.responseToPing(socket)
            } else {
                val clients = getClients(url)
                clients.processRequest(request, socket)
            }
        } catch (e: SocketException) {
            // There is no way to determine that client closed connection http://stackoverflow.com/a/10241044/999458
            // So just to prevent log flooding don't log stacktrace
            LogUtil.d("Closing socket… Socket is closed by client.")
        } catch (e: CacheException) {
            onError(CacheException("Error processing request", e))
        } catch (e: IOException) {
            onError(CacheException("Error processing request", e))
        } finally {
            releaseSocket(socket)
            LogUtil.d("Opened connections: $clientsCount")
        }
    }

    private fun getClients(url: String): HttpProxyCacheServerClients {
        synchronized(clientsLock) {
            var clients = clientsMap[url]
            if (clients == null) {
                clients = HttpProxyCacheServerClients(url, config)
                clientsMap[url] = clients
            }
            return clients
        }
    }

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
            // There is no way to determine that client closed connection http://stackoverflow.com/a/10241044/999458
            // So just to prevent log flooding don't log stacktrace
            LogUtil.d("Releasing input stream… Socket is closed by client.")
        } catch (e: IOException) {
            onError(CacheException("Error closing socket input stream", e))
        }
    }

    private fun closeSocketOutput(socket: Socket) {
        try {
            if (!socket.isOutputShutdown) {
                socket.shutdownOutput()
            }
        } catch (e: IOException) {
            LogUtil.e("Failed to close socket on proxy side: {}. It seems client have already closed connection.",
                    e)
        }
    }

    private fun closeSocket(socket: Socket) {
        try {
            if (!socket.isClosed) {
                socket.close()
            }
        } catch (e: IOException) {
            onError(CacheException("Error closing socket", e))
        }
    }

    private fun onError(e: Throwable) {
        LogUtil.e("HttpProxyCacheServer error", e)
    }

    private inner class WaitRequestsRunnable(private val startSignal: CountDownLatch) : Runnable {
        override fun run() {
            startSignal.countDown()
            waitForRequest()
        }
    }

    private inner class SocketProcessorRunnable(private val socket: Socket) : Runnable {
        override fun run() {
            processSocket(socket)
        }
    }

    companion object {
        private const val PROXY_HOST = "127.0.0.1"
    }

}
