package com.goog.libss

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.handler.RequestHandler
import com.goog.libcache.net.LocalRequest

class SSRequestHandler(uri: Uri, env: ProxyContext) : RequestHandler(uri, env) {
    override fun onProcessRequest(request: LocalRequest): Boolean {
        return false
    }

    override fun isOnceProcessor() = true

    override fun getClientsCount() = 1
}