package com.goog.libcache.components.sockets

import java.io.Closeable
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.Socket
import java.net.SocketAddress
import java.net.SocketException
import java.nio.channels.SocketChannel

class Socket2(private val socket: Socket?) : Closeable {
    @Throws(IOException::class)
    override fun close() {
        socket?.close()
    }

    @JvmOverloads
    @Throws(IOException::class)
    fun connect(endpoint: SocketAddress?, timeout: Int = 0) {
        socket?.connect(endpoint, timeout)
    }

    @Throws(IOException::class)
    fun bind(bindpoint: SocketAddress?) {
        socket?.bind(bindpoint)
    }

    val inetAddress: InetAddress?
        get() = socket?.inetAddress

    val localAddress: InetAddress?
        get() = socket?.localAddress

    val port: Int
        get() = socket?.port ?: -1

    val localPort: Int
        get() = socket?.localPort ?: -1

    val remoteSocketAddress: SocketAddress?
        get() = socket?.remoteSocketAddress

    val localSocketAddress: SocketAddress?
        get() = socket?.localSocketAddress

    val channel: SocketChannel?
        get() = socket?.channel


    @Throws(IOException::class)
    fun getInputStream(): InputStream {
        return socket?.getInputStream() ?: EmptyInputStream()
    }

    @Throws(IOException::class)
    fun getOutputStream(): OutputStream {
        return socket?.getOutputStream() ?: EmptyOutputStream()
    }

    @get:Throws(SocketException::class)
    @set:Throws(SocketException::class)
    var tcpNoDelay: Boolean
        get() = socket?.tcpNoDelay ?: false
        set(on) {
            socket?.tcpNoDelay = on
        }

    @Throws(SocketException::class)
    fun setSoLinger(on: Boolean, linger: Int) {
        socket?.setSoLinger(on, linger)
    }

    @get:Throws(SocketException::class)
    val soLinger: Int
        get() = socket?.soLinger ?: -1

    @Throws(IOException::class)
    fun sendUrgentData(data: Int) {
        socket?.sendUrgentData(data)
    }

    @get:Throws(SocketException::class)
    @set:Throws(SocketException::class)
    var oOBInline: Boolean
        get() {
            return socket?.oobInline ?: false
        }
        set(on) {
            if (socket != null) {
                socket.oobInline = on
            }
        }

    @get:Throws(SocketException::class)
    @set:Throws(SocketException::class)
    var soTimeout: Int
        get() {
            socket?.soTimeout
            return -1
        }
        set(timeout) {
            if (socket != null) {
                socket.soTimeout = timeout
            }
        }

    @get:Throws(SocketException::class)
    @set:Throws(SocketException::class)
    var sendBufferSize: Int
        get() = socket?.sendBufferSize ?: 0
        set(size) {
            socket?.sendBufferSize = size
        }

    @get:Throws(SocketException::class)
    @set:Throws(SocketException::class)
    var receiveBufferSize: Int
        get() {
            return socket?.receiveBufferSize ?: 0
        }
        set(size) {
            socket?.receiveBufferSize = size
        }

    @get:Throws(SocketException::class)
    @set:Throws(SocketException::class)
    var keepAlive: Boolean
        get() {
            return socket?.keepAlive ?: false
        }
        set(on) {
            socket?.keepAlive = on
        }

    @get:Throws(SocketException::class)
    @set:Throws(SocketException::class)
    var trafficClass: Int
        get() {
            return socket?.trafficClass ?: -1
        }
        set(tc) {
            socket?.trafficClass = tc
        }

    @get:Throws(SocketException::class)
    @set:Throws(SocketException::class)
    var reuseAddress: Boolean
        get() {
            return socket?.reuseAddress ?: false
        }
        set(on) {
            socket?.reuseAddress = on
        }

    @Throws(IOException::class)
    fun shutdownInput() {
        socket?.shutdownInput()
    }

    @Throws(IOException::class)
    fun shutdownOutput() {
        socket?.shutdownOutput()
    }

    override fun toString(): String {
        return socket?.toString() ?: "Socket[null]"
    }

    val isConnected: Boolean
        get() {
            return socket?.isConnected ?: false
        }
    val isBound: Boolean
        get() {
            return socket?.isBound ?: false
        }
    val isClosed: Boolean
        get() {
            return socket?.isClosed ?: true
        }
    val isInputShutdown: Boolean
        get() = socket?.isInputShutdown ?: true
    val isOutputShutdown: Boolean
        get() = socket?.isOutputShutdown ?: true

    fun setPerformancePreferences(connectionTime: Int, latency: Int, bandwidth: Int) {
        socket?.setPerformancePreferences(connectionTime, latency, bandwidth)
    }

    val isEmptySocket: Boolean
        get() = socket == null
}
