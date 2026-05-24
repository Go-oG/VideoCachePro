package com.goog.libcache.server

import com.goog.libcache.PLogger
import com.goog.libcache.ProxyContext
import com.goog.libcache.model.ProxyError
import com.goog.libcache.protocols.ProtocolFactory
import com.goog.libcache.utils.IOUtil
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.CountDownLatch
import java.util.concurrent.atomic.AtomicBoolean

open class DefaultProxyCacheServer(env: ProxyContext, factoryList: List<ProtocolFactory>) :
    AbstractProxyCacheServer(env, factoryList) {

    companion object {
        private const val PROXY_HOST = "127.0.0.1"
    }

    private var serverSocket: ServerSocket

    private val livingFlag = AtomicBoolean(false)

    private var port = -1

    private var waitConnectionThread: Thread

    init {
        try {
            val inetAddress = InetAddress.getByName(PROXY_HOST)
            serverSocket = ServerSocket(0, env.socketMaxConnectCount, inetAddress)
            port = serverSocket.localPort
            env.port = port
            IgnoreHostProxySelector.install(PROXY_HOST, port)
            val startSignal = CountDownLatch(1)
            waitConnectionThread = Thread(ListenerRequestsRunnable(startSignal))
            waitConnectionThread.start()
            startSignal.await()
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
            context.notifyError(ProxyError(ProxyError.ERROR_SHUTDOWN, "Error shutting down proxy server", error = e))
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
            context.notifyError(ProxyError(ProxyError.ERROR_WAIT_REQUEST, "Error during waiting connection", error = e))
        }
    }

    private fun processSocket(socket: Socket) {
        PLogger.i("$tag start parse raw socket data")
        val pair = readRawRequestData(socket)
        val rawBytes = pair.first

        if (isPrintableHttpData(rawBytes)) {
            PLogger.i("\r\n$tag raw Socket request:\r\n${String(rawBytes, StandardCharsets.UTF_8)}\r\n   ")
        } else {
            PLogger.i("$tag raw Socket request (binary, ${rawBytes.size} bytes): ${rawBytes.toHexString(64)}")
        }

        for (factory in factoryList) {
            val request = factory.parseSocketRequest(socket, pair.second, pair.first) ?: continue
            dispatchRequest(context, request)
            PLogger.i("$tag ${factory::class.java.simpleName} processSocket end")
            break
        }
    }

    private fun isTlsClientHello(data: ByteArray): Boolean {
        return data.size >= 3 && data[0] == 0x16.toByte() && data[1] == 0x03.toByte()
    }


    private fun isPrintableHttpData(data: ByteArray): Boolean {
        if (data.size < 4) return false
        for (i in 0 until minOf(data.size, 64)) {
            val b = data[i].toInt() and 0xFF
            if (b < 0x20 && b != '\r'.code && b != '\n'.code && b != '\t'.code) {
                return false
            }
        }
        return true
    }

    private fun ByteArray.toHexString(maxLen: Int = size): String {
        val end = minOf(size, maxLen)
        val sb = StringBuilder(end * 3)
        for (i in 0 until end) {
            val hex = (this[i].toInt() and 0xFF).toString(16).padStart(2, '0')
            sb.append(hex)
            if (i < end - 1) sb.append(' ')
        }
        if (end < size) sb.append(" ...")
        return sb.toString()
    }

    protected open fun readRawRequestData(socket: Socket): Pair<ByteArray, List<String>> {
        val array = readDataFromSocket(socket)
        val lines = IOUtil.linesFromByteArray(array)
        return Pair(array, lines)
    }

    private fun readDataFromSocket(socket: Socket): ByteArray {
        val ins = socket.getInputStream()
        val bao = ByteArrayOutputStream()
        val buff = ByteArray(4096)

        var bytesRead = ins.read(buff, 0, buff.size)
        if (bytesRead == -1) return ByteArray(0)
        bao.write(buff, 0, bytesRead)

        // HTTP: continue reading until \r\n\r\n
        while (true) {
            val data = bao.toByteArray()
            if (data.size >= 4) {
                val len = data.size
                if (data[len - 4] == '\r'.code.toByte() && data[len - 3] == '\n'.code.toByte() && data[len - 2] == '\r'.code.toByte() && data[len - 1] == '\n'.code.toByte()) {
                    break
                }
            }
            if (data.size > 65536) break
            bytesRead = ins.read(buff, 0, buff.size)
            if (bytesRead == -1) break
            bao.write(buff, 0, bytesRead)
        }
        return bao.toByteArray()
    }

    private inner class ListenerRequestsRunnable(private val startSignal: CountDownLatch) : Runnable {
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
}
