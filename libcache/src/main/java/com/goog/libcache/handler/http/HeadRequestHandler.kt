package com.goog.libcache.handler.http

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.components.request.LocalRequest
import com.goog.libcache.handler.RequestHandler

class HeadRequestHandler(uri: Uri, context: ProxyContext) : RequestHandler(uri, context) {
    override fun processRequest(request: LocalRequest): Boolean {
        if (request !is HttpLocalRequest) {
            return false
        }

        if (!request.isHead()) {
            return false
        }

        val client = context.httpClient
        val headers = mutableMapOf<String, String>()
        headers.putAll(request.headers)
        val hh = client.obtainHeaders(uri)
        if (hh != null) {
            headers.putAll(hh)
        }
        val response = client.headRequest(uri, headers)
        val outputStream = request.socket.getOutputStream()
        outputStream.write(response.convert().toByteArray())
        outputStream.flush()
        return true
    }

    override fun isOnceProcessor() = true

    override fun getClientsCount() = 0

}