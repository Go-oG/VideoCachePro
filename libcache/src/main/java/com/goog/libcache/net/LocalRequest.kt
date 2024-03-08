package com.goog.libcache.net

import android.net.Uri
import com.goog.libcache.net.sockets.Socket2

abstract class LocalRequest(val socket: Socket2, val uri: Uri, val preLoad: Boolean) {

    open fun dispose() {
        socket.getOutputStream().flush()
        socket.release()
    }

}