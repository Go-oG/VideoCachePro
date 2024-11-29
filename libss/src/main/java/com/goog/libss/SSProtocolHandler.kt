package com.goog.libss

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.protocols.ProtocolHandler
import com.goog.libcache.net.LocalRequest

class SSProtocolHandler(uri: Uri, env: ProxyContext) : ProtocolHandler(uri, env) {
    override fun onProcessRequest(request: LocalRequest): Boolean {
        return false
    }

    override fun isOnceProcessor() = true

    override fun getClientsCount() = 1
}