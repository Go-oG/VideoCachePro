package com.goog.libcache.ping

import com.goog.libcache.ProxyEnv
import com.goog.libcache.model.CacheException
import com.goog.libcache.source.HttpUrlSource
import com.goog.libcache.components.logger.ProxyLogger
import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.net.Socket
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

class Pinger(host: String?, port: Int,val config: ProxyEnv) {
    private val TAG="Pinger"
    private val pingExecutor = Executors.newSingleThreadExecutor()
    private val host: String
    private val port: Int

    init {
        this.host = checkNotNull(host)
        this.port = port
    }

    fun ping(maxAttempts: Int, startTimeout: Int): Boolean {
        require(maxAttempts>=1)
        require(startTimeout>0)
        var timeout = startTimeout
        var attempts = 0
        while (attempts < maxAttempts) {
            try {
                val pingFuture = pingExecutor.submit(PingCallable())
                val pinged = pingFuture[timeout.toLong(), TimeUnit.MILLISECONDS]
                if (pinged) {
                    return true
                }
            } catch (e: TimeoutException) {
                ProxyLogger.w("Error pinging server (attempt: $attempts, timeout: $timeout). ")
            } catch (e: InterruptedException) {
                ProxyLogger.e("Error pinging server due to unexpected error", e)
            } catch (e: ExecutionException) {
                ProxyLogger.e("Error pinging server due to unexpected error", e)
            }
            attempts++
            timeout *= 2
        }
        val error = String.format("Error pinging server (attempts: %d, max timeout: %d).Default proxies are: %s", attempts, timeout / 2, defaultProxies)
        ProxyLogger.e(error, CacheException(error))
        return false
    }

    private val defaultProxies: List<Proxy>
        get() = try {
            val defaultProxySelector = ProxySelector.getDefault()
            defaultProxySelector.select(URI(pingUrl))
        } catch (e: URISyntaxException) {
            throw IllegalStateException(e)
        }

    fun isPingRequest(request: String): Boolean {
        return PING_REQUEST == request
    }

    @Throws(IOException::class)
    fun responseToPing(socket: Socket) {
        val out = socket.getOutputStream()
        out.write("HTTP/1.1 200 OK\n\n".toByteArray())
        out.write(PING_RESPONSE.toByteArray())
    }

    private fun pingServer(): Boolean {
        val pingUrl = pingUrl
        val source = HttpUrlSource(pingUrl,config)
        return try {
            val expectedResponse = PING_RESPONSE.toByteArray()
            source.open(0,-1)
            val response = ByteArray(expectedResponse.size)
            source.read(response)
            val pingOk = expectedResponse.contentEquals(response)
            ProxyLogger.i("Ping response: `" + String(response) + "`, pinged? " + pingOk)
            pingOk
        } catch (e: CacheException) {
            ProxyLogger.e("Error reading ping response", e)
            false
        } finally {
            source.close()
        }
    }

    private val pingUrl: String
        get() = String.format(Locale.US, "http://%s:%d/%s", host, port, PING_REQUEST)

    private inner class PingCallable : Callable<Boolean> {
        override fun call(): Boolean {
            return pingServer()
        }
    }

    companion object {
        private const val PING_REQUEST = "ping"
        private const val PING_RESPONSE = "ping ok"
    }
}
