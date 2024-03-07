package com.goog.libcache.components.request

import android.net.Uri
import com.goog.libcache.components.logger.PLogger
import com.goog.libcache.components.sockets.Socket2
import com.goog.libcache.model.ProxyError
import java.io.IOException
import java.net.Socket
import java.net.SocketException

abstract class LocalRequest(val socket: Socket2, val uri: Uri, val type: RequestType, val preLoad: Boolean) {

    fun releaseSocket() {
        socket.release()
    }
}