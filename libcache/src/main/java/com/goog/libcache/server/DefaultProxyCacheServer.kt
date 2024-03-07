package com.goog.libcache.server

import com.goog.libcache.ProxyContext
import com.goog.libcache.model.ProxyError
import com.goog.libcache.components.logger.PLogger
import com.goog.libcache.handler.RequestHandlerFactory
import com.goog.libcache.utils.IOUtil
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.Exception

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
        PLogger.i("$tag start parse raw socket data")
        val pair = readRawRequestData(socket)
        PLogger.i("\r\n$tag raw Socket request:\r\n${String(pair.first)}\r\n   ")

        for (factory in factoryList) {
            val request = factory.parseSocketRequest(socket, pair.second, pair.first) ?: continue
            dispatchRequest(context, request)
            PLogger.i("$tag ${factory::class.java.simpleName} processSocket end")
            break
        }
    }

    protected open fun readRawRequestData(socket: Socket): Pair<ByteArray, List<String>> {
        //Method 1
//        val array = readDataFromSocket(socket)
//        val lines = IOUtil.linesFromByteArray(array)
//        return Pair(array, lines)

        //Method 2
        val lines = IOUtil.toLines(socket.getInputStream())
        val body = IOUtil.linesToByteArray(lines)
        return Pair(body, lines)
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
