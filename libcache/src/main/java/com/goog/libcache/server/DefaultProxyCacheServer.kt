package com.goog.libcache.server

import com.goog.libcache.ProxyContext
import com.goog.libcache.model.ProxyError
import com.goog.libcache.components.logger.PLogger
import com.goog.libcache.handler.RequestHandlerFactory
import com.goog.libcache.utils.IOUtil
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.lang.Exception
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

open class DefaultProxyCacheServer(env: ProxyContext, factoryList: List<RequestHandlerFactory>) :
    AbstractProxyCacheServer(env, factoryList) {

    companion object {
        private const val PROXY_HOST = "127.0.0.1"
    }

    private val clientsLock = Object()

    private var serverSocket: ServerSocket

    private val livingFlag = AtomicBoolean(false)

    private var port = -1

    private var waitConnectionThread: Thread

    // private var pinger: Pinger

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

    override fun isAlive(): Boolean {
        return livingFlag.get()
    }

    override fun getProxyPort() = port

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
            context.notifyError(
                ProxyError(
                    ProxyError.ERROR_SHUTDOWN,
                    "Error shutting down proxy server",
                    error = e
                )
            )
        }
    }

    private fun waitForRequest() {
        livingFlag.set(true)
        try {
            while (!Thread.currentThread().isInterrupted) {
                val socket = serverSocket.accept()
                context.taskPool.submitTask(SocketProcessorRunnable(socket))
            }
            livingFlag.set(false)
        } catch (e: IOException) {
            livingFlag.set(false)
            context.notifyError(
                ProxyError(
                    ProxyError.ERROR_WAIT_REQUEST,
                    "Error during waiting connection",
                    error = e
                )
            )
        }
    }

    private fun processSocket(socket: Socket) {
        PLogger.i("$tag processSocket() start() $socket")
        val pair = readRawRequestData(socket)
        try {
            PLogger.i("$tag processSocket() convert\n${pair.second.joinToString("\n")}")
            for (factory in factoryList) {
                val localRequest = factory.parseSocketRequest(socket, pair.second, pair.first) ?: continue
                PLogger.i("$tag processSocket() Factory:${factory::class.java.simpleName}")

//            if (pinger.isPingRequest(localRequest.url)) {
//                pinger.responseToPing(socket)
//            } else {
                dispatchRequest(context, localRequest)
                //}
                break
            }

        } catch (e: SocketException) {
            context.notifyError(
                ProxyError(
                    ProxyError.ERROR_PROCESS,
                    "Closing socket… Socket is closed by client",
                        error = e)
            )
        } catch (e: Exception) {
            context.notifyError(
                ProxyError(
                    ProxyError.ERROR_PROCESS,
                    "Error processing request",
                    error = e
                )
            )
        } finally {
            releaseSocket(socket)
            PLogger.d("Opened connections: ${getClientsCount()}")
        }
    }

    protected open fun readRawRequestData(socket: Socket): Pair<ByteArray, List<String>> {
        //Method 1
        val array = readDataFromSocket(socket)
        val lines = IOUtil.linesFromByteArray(array)
        return Pair(array, lines)

        //Method 2
//        val lines = IOUtil.toLines(socket.getInputStream())
//        val body = IOUtil.linesToByteArray(lines)
//        return Pair(body,lines)
    }

    private fun readDataFromSocket(socket: Socket): ByteArray {
        val ins = socket.getInputStream()
        val buff = ByteArray(4096)
        var bytesRead: Int
        val bao = ByteArrayOutputStream()
        while (true) {
            if (ins.available() <= 0) {
                break
            }
            bytesRead = ins.read(buff, 0, buff.size)
            if (bytesRead == -1) {
                break
            }
            bao.write(buff, 0, bytesRead)
        }
        return bao.toByteArray()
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
            PLogger.d("Releasing input stream… Socket is closed by client.")
        } catch (e: IOException) {
            context.notifyError(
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
            context.notifyError(ProxyError(ProxyError.ERROR_CLOSE_SOCKET, s, error = e))
        }
    }

    private fun closeSocket(socket: Socket) {
        try {
            if (!socket.isClosed) {
                socket.close()
            }
        } catch (e: IOException) {
            context.notifyError(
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
