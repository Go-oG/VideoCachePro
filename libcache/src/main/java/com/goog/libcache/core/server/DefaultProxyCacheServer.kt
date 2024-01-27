package com.goog.libcache.core.server

import android.net.Uri
import com.goog.libcache.Config
import com.goog.libcache.model.ExtraInfo
import com.goog.libcache.model.ProxyError
import com.goog.libcache.ping.Pinger
import com.goog.libcache.utils.HttpUtil
import com.goog.libcache.utils.LogUtil
import com.goog.libcache.utils.NormalUtil
import java.io.File
import java.io.IOException
import java.lang.Exception
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.ExecutorService
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.ThreadPoolExecutor
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

open class DefaultProxyCacheServer(config: Config) : AbstractProxyCacheServer(config) {

    companion object {
        private const val PROXY_HOST = "127.0.0.1"
        private const val PROXY_URL_QUERY = "originPath"
    }

    private val clientsLock = Object()

    private val socketProcessor: ExecutorService

    private var serverSocket: ServerSocket

    private val serverRunning = AtomicBoolean(false)

    private var port = 0

    private var waitConnectionThread: Thread

    private var pinger: Pinger
    private lateinit var extraInfo: ExtraInfo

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
        socketProcessor =
            ThreadPoolExecutor(coreCount, maxCount, 60L, TimeUnit.SECONDS, LinkedBlockingQueue())
        try {
            ///设置本地监听端口并等待服务启动
            val inetAddress = InetAddress.getByName(PROXY_HOST)
            serverSocket = ServerSocket(0, config.socketMaxConnectCount, inetAddress)
            port = serverSocket.localPort
            extraInfo = ExtraInfo(PROXY_HOST, port)
            IgnoreHostProxySelector.install(PROXY_HOST, port)
            val startSignal = CountDownLatch(1)
            waitConnectionThread = Thread(ListenerRequestsRunnable(startSignal))
            waitConnectionThread.start()
            startSignal.await()
            pinger = Pinger(PROXY_HOST, port, config)
            LogUtil.i("Proxy cache server started. Is it alive? ${isAlive()}")
        } catch (e: IOException) {
            socketProcessor.shutdown()
            throw IllegalStateException("Error starting local proxy server", e)
        } catch (e: InterruptedException) {
            socketProcessor.shutdown()
            throw IllegalStateException("Error starting local proxy server", e)
        }
    }

    override fun getProxyUrl(url: String, allowCachedFileUri: Boolean): String {
        if (allowCachedFileUri && isCached(url)) {
            val cacheFile = getCacheFile(url)
            touchFileSafely(cacheFile)
            ///TODO 这里需要处理一下兼容性问题(FileProvider)
            return Uri.fromFile(cacheFile).toString()
        }
        if (isAlive()) {
            val originUrl = NormalUtil.encode(url)
            return String.format(
                "http://%s:%d/proxy?$PROXY_URL_QUERY=%s",
                PROXY_HOST,
                port,
                originUrl
            )
        }
        LogUtil.w("Server not alive，return origin url")
        return url
    }

    override fun parseProxyUrl(proxyUrl: String): String {
        return proxyUrl
    }

    override fun isAlive(): Boolean {
        return pinger.ping(2, 50)
    }

    override fun shutdown() {
        serverRunning.set(false)
        super.shutdown()
        waitConnectionThread.interrupt()
        try {
            if (!serverSocket.isClosed) {
                serverSocket.close()
            }
        } catch (e: IOException) {
            serverRunning.set(false)
            config.notifyError(
                ProxyError(
                    ProxyError.ERROR_SHUTDOWN,
                    "Error shutting down proxy server",
                    error = e
                )
            )
        }
    }

    private fun touchFileSafely(cacheFile: File) {
        try {
            config.diskUsage.touch(cacheFile)
        } catch (e: IOException) {
            LogUtil.e("Error touching file $cacheFile", e)
        }
    }

    private fun waitForRequest() {
        serverRunning.set(true)
        try {
            while (!Thread.currentThread().isInterrupted) {
                val socket = serverSocket.accept()
                LogUtil.i("Accept new socket $socket")
                socketProcessor.submit(SocketProcessorRunnable(socket))
            }
            serverRunning.set(false)
        } catch (e: IOException) {
            serverRunning.set(false)
            config.notifyError(
                ProxyError(
                    ProxyError.ERROR_WAIT_REQUEST,
                    "Error during waiting connection",
                    error = e
                )
            )
        }
    }

    private fun processSocket(socket: Socket) {
        try {
            val localRequest = HttpUtil.parseProxyRequest(socket)
            LogUtil.d("Request to cache proxy:$localRequest")
            if (pinger.isPingRequest(localRequest.url)) {
                pinger.responseToPing(socket)
            } else {
                dispatch(config, localRequest, extraInfo)
            }
        } catch (e: SocketException) {
            config.notifyError(
                ProxyError(
                    ProxyError.ERROR_PROCESS,
                    "Closing socket… Socket is closed by client",
                    error = e
                )
            )
        } catch (e: Exception) {
            config.notifyError(
                ProxyError(
                    ProxyError.ERROR_PROCESS,
                    "Error processing request",
                    error = e
                )
            )
        } finally {
            releaseSocket(socket)
            LogUtil.d("Opened connections: ${getClientsCount()}")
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
                ProxyError(
                    ProxyError.ERROR_CLOSE_SOCKET,
                    "Error closing socket input stream",
                    error = e
                )
            )
        }
    }

    private fun closeSocketOutput(socket: Socket) {
        try {
            if (!socket.isOutputShutdown) {
                socket.shutdownOutput()
            }
        } catch (e: IOException) {
            val s =
                "Failed to close socket on proxy side: {}. It seems client have already closed connection"
            config.notifyError(ProxyError(ProxyError.ERROR_CLOSE_SOCKET, s, error = e))
        }
    }

    private fun closeSocket(socket: Socket) {
        try {
            if (!socket.isClosed) {
                socket.close()
            }
        } catch (e: IOException) {
            config.notifyError(
                ProxyError(
                    ProxyError.ERROR_CLOSE_SOCKET,
                    "Error closing socket",
                    error = e
                )
            )
        }
    }

    ///用于监听本地客户端连接
    private inner class ListenerRequestsRunnable(private val startSignal: CountDownLatch) :
        Runnable {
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
