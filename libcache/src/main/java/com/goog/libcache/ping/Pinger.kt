package com.goog.libcache.ping

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.model.CacheException
import com.goog.libcache.components.logger.PLogger
import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.net.Socket
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale
import java.util.concurrent.Callable
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException

class Pinger(val host: String, val port: Int, val context: ProxyContext) {
    private val pingUrl: String
        get() = String.format(Locale.US, "http://%s:%d/%s", host, port, PING_REQUEST)

    fun ping(maxAttempts: Int, startTimeout: Int): Boolean {
        require(maxAttempts >= 1)
        require(startTimeout > 0)
        var timeout = startTimeout
        var attempts = 0
        while (attempts < maxAttempts) {
            try {
                val pingFuture = context.submitTask(PingCallable())
                val pinged = pingFuture[timeout.toLong(), TimeUnit.MILLISECONDS]
                if (pinged) {
                    return true
                }
            } catch (e: TimeoutException) {
                PLogger.w("Error pinging server (attempt: $attempts, timeout: $timeout). ")
            } catch (e: InterruptedException) {
                PLogger.e("Error pinging server due to unexpected error", e)
            } catch (e: ExecutionException) {
                PLogger.e("Error pinging server due to unexpected error", e)
            }
            attempts++
            timeout *= 2
        }
        val error = String.format(
            "Error pinging server (attempts: %d, max timeout: %d).Default proxies are: %s",
            attempts,
            timeout / 2,
            defaultProxies
        )
        PLogger.e(error, CacheException(error))
        return false
    }

    private val defaultProxies: List<Proxy>
        get() = try {
            val defaultProxySelector = ProxySelector.getDefault()
            defaultProxySelector.select(URI(pingUrl))
        } catch (e: URISyntaxException) {
            throw IllegalStateException(e)
        }

    private fun pingServer(): Boolean {
        val source = context.obtainSource(Uri.parse(pingUrl))
        return try {
            val expectedResponse = PING_RESPONSE.toByteArray()
            val seg = source.open(0, -1)
            val response = ByteArray(expectedResponse.size)
            seg.read(response)
            val pingOk = expectedResponse.contentEquals(response)
            PLogger.i("Ping response: `" + String(response) + "`, pinged? " + pingOk)
            pingOk
        } catch (e: CacheException) {
            PLogger.e("Error reading ping response", e)
            false
        } finally {
            source.close()
        }
    }

    private inner class PingCallable : Callable<Boolean> {
        override fun call(): Boolean {
            return pingServer()
        }
    }

    companion object {
        private const val PING_REQUEST = "ping"
        private const val PING_RESPONSE = "ping ok"

        @Throws(IOException::class)
        fun responseToPing(socket: Socket) {
            val out = socket.getOutputStream()
            out.write("HTTP/1.1 200 OK\n\n".toByteArray())
            out.write(PING_RESPONSE.toByteArray())
        }

        fun isPingRequest(request: String): Boolean {
            return PING_REQUEST == request
        }

    }


}
