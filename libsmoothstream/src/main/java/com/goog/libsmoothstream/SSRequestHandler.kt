package com.goog.libsmoothstream

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.components.request.HttpLocalRequest
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.components.request.LocalRequest

class SSRequestHandler(uri: Uri, env: ProxyContext) : RequestHandler<HttpLocalRequest>(uri, env) {
    override fun processRequest(request: HttpLocalRequest): Boolean {
        return false
    }

    override fun isOnceProcessor() = true

    override fun getClientsCount() = 1
}