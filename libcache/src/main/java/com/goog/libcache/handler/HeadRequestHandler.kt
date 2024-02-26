package com.goog.libcache.handler

import com.goog.libcache.ProxyContext
import com.goog.libcache.model.LocalRequest
import java.lang.IllegalStateException

class HeadRequestHandler(url: String, context:  ProxyContext) : RequestHandler(url, context) {
    override fun process(request: LocalRequest) {
        if (!request.isHead()) {
            throw IllegalStateException("")
        }
        val client = context.httpClient
        val headers = mutableMapOf<String, String>()
        headers.putAll(request.headers)
        val hh = client.obtainHeaders(url)
        if (hh != null) {
            headers.putAll(hh)
        }
        val response = client.headRequest(url, headers)
        val outputStream = request.socketOutputStream
        outputStream.write(response.convert().toByteArray())
        outputStream.flush()
    }

    override fun isOnceProcessor() = true

    override fun getClientsCount() = 0

}