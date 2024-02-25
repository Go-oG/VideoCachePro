package com.goog.libcache.server

import android.net.Uri
import com.goog.libcache.ProxyEnv
import com.goog.libcache.components.EmptyOutputStream
import com.goog.libcache.components.FileProvider
import com.goog.libcache.model.ProxyError
import com.goog.libcache.utils.HttpUtil
import com.goog.libcache.components.logger.ProxyLogger
import com.goog.libcache.model.LocalRequest
import com.goog.libcache.model.RequestRange
import java.io.File
import java.io.IOException
import java.lang.Exception
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

class DefaultProxyCacheServer(env: ProxyEnv) : AbstractProxyCacheServer(env) {
    companion object {
        private const val PROXY_HOST = "127.0.0.1"
        private const val PROXY_URL_QUERY = "originPath"
    }

    private val clientsLock = Object()

    private var serverSocket: ServerSocket

    private val livingFlag = AtomicBoolean(false)

    private var port = 0

    private var waitConnectionThread: Thread

    //  private var pinger: Pinger

    init {
        try {
            ///设置本地监听端口并等待服务启动
            val inetAddress = InetAddress.getByName(PROXY_HOST)
            serverSocket = ServerSocket(0, env.socketMaxConnectCount, inetAddress)
            port = serverSocket.localPort
            env.port = port

            IgnoreHostProxySelector.install(PROXY_HOST, port)
            val startSignal = CountDownLatch(1)
            waitConnectionThread = Thread(ListenerRequestsRunnable(startSignal))
            waitConnectionThread.start()
            startSignal.await()
            //  pinger = Pinger(PROXY_HOST, port, config)
            //   LogUtil.i("Proxy cache server started. Is it alive? ${isAlive()}")
        } catch (e: IOException) {
            env.shutdown()
            throw IllegalStateException("Error starting local proxy server", e)
        } catch (e: InterruptedException) {
            env.shutdown()
            throw IllegalStateException("Error starting local proxy server", e)
        }
    }

    override fun getProxyUrl(url: String, allowCachedFileUri: Boolean): String {
        if (allowCachedFileUri && isCached(url)) {
            val cacheFile = getCacheFile(url)
            touchFileSafely(cacheFile)
            val uri = FileProvider.fileToUri2(env.context, cacheFile)
            if (uri != null) {
                return uri.toString()
            }
        }
        if (isAlive()) {
            return HttpUtil.obtainProxyUrl(url, port)
        }
        ProxyLogger.w("Server not alive，return origin url")
        return url
    }

    override fun parseProxyUrl(proxyUrl: String): String {
        return HttpUtil.parseProxyUrl(proxyUrl)
    }

    override fun preCacheSource(url: String, preCacheSize: Long?) {
        var cacheSize = preCacheSize
        if (cacheSize == null || cacheSize <= 0) {
            cacheSize = env.preCacheSize
        }

        try {
            val range = RequestRange(0, cacheSize)
            val localRequest = LocalRequest(EmptyOutputStream(), url, "GET", range, "", mapOf())
            dispatchRequest(env, localRequest)
        } catch (e: SocketException) {
            env.notifyError(ProxyError(ProxyError.ERROR_PRE_LOAD, "SocketException socket maybe Closed by client", error = e))
        } catch (e: Exception) {
            env.notifyError(ProxyError(ProxyError.ERROR_PROCESS, "Error Pre Cache Source", error = e))
        }

    }

    override fun isAlive(): Boolean {
        return livingFlag.get()
    }

    override fun shutdown() {
        livingFlag.set(false)
        super.shutdown()
        waitConnectionThread.interrupt()
        try {
            if (!serverSocket.isClosed) {
                serverSocket.close()
            }
        } catch (e: IOException) {
            livingFlag.set(false)
            env.notifyError(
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
            env.cacheStrategy.touchFile(cacheFile)
        } catch (e: IOException) {
            ProxyLogger.e("Error touching file $cacheFile", e)
        }
    }

    private fun waitForRequest() {
        livingFlag.set(true)
        try {
            while (!Thread.currentThread().isInterrupted) {
                val socket = serverSocket.accept()
                env.taskPool.submitTask(SocketProcessorRunnable(socket))
            }
            livingFlag.set(false)
        } catch (e: IOException) {
            livingFlag.set(false)
            env.notifyError(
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
            ProxyLogger.d("Request to cache proxy:$localRequest")
//            if (pinger.isPingRequest(localRequest.url)) {
//                pinger.responseToPing(socket)
//            } else {
            dispatchRequest(env, localRequest)
            //  }
        } catch (e: SocketException) {
            env.notifyError(
                ProxyError(
                    ProxyError.ERROR_PROCESS,
                    "Closing socket… Socket is closed by client",
                    error = e
                )
            )
        } catch (e: Exception) {
            env.notifyError(
                ProxyError(
                    ProxyError.ERROR_PROCESS,
                    "Error processing request",
                    error = e
                )
            )
        } finally {
            releaseSocket(socket)
            ProxyLogger.d("Opened connections: ${getClientsCount()}")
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
            ProxyLogger.d("Releasing input stream… Socket is closed by client.")
        } catch (e: IOException) {
            env.notifyError(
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
            env.notifyError(ProxyError(ProxyError.ERROR_CLOSE_SOCKET, s, error = e))
        }
    }

    private fun closeSocket(socket: Socket) {
        try {
            if (!socket.isClosed) {
                socket.close()
            }
        } catch (e: IOException) {
            env.notifyError(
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
