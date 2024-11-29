package com.goog.libcache.protocols.http

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.net.HttpLocalRequest
import com.goog.libcache.net.LocalRequest
import com.goog.libcache.protocols.ProtocolHandler

class HeadProtocolHandler(uri: Uri, context: ProxyContext) : ProtocolHandler(uri, context) {

    override fun onProcessRequest(request: LocalRequest): Boolean {
        if (request !is HttpLocalRequest) {
            return false
        }

        if (!request.isHead()) {
            return false
        }

        val client = context.netClient
        val response = client.headRequest(uri, request.headers)
        val outputStream = request.socket.getOutputStream()
        outputStream.write(response.convert().toByteArray())
        outputStream.flush()
        return true
    }

    override fun onProcessRequestFinish(request: LocalRequest) {
        request.dispose()
    }

    override fun isOnceProcessor() = true

    override fun getClientsCount() = 0

}