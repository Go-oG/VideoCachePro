package com.goog.videocachepro

import com.goog.libcache.PLogger
import okhttp3.Interceptor
import okhttp3.Response
import java.lang.StringBuilder

class NetIntercept : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        val response = chain.proceed(request)
        val builder = StringBuilder("Exoplayer请求\n")
        builder.append(request.url).append(" ").append(request.method).append("\n")
        for (item in request.headers.names()) {
            builder.append(item).append(":").append(request.headers[item]).append("\n")
        }

        builder.append("Exoplayer 响应:\n").append(response.code).append(" ${response.protocol.name}\n")
        for (item in response.headers.names()) {
            builder.append(item).append(":").append(response.headers[item]).append("\n")
        }
        builder.append("\n\n ")
        PLogger.i(builder.toString())
        return response
    }
}