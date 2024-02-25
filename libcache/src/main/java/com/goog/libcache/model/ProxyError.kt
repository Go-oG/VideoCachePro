package com.goog.libcache.model

import java.io.File
import java.lang.Exception

class ProxyError(val code: Int,
                 message: String,
                 val url: String? = null,
                 val cacheFile: File? = null,
                 error: Throwable? = null) : Exception(message, error) {

    companion object {
        const val ERROR_UNKNOWN = 0
        const val ERROR_SHUTDOWN = 1
        const val ERROR_CLOSE_SOCKET = 3
        const val ERROR_WAIT_REQUEST = 4
        const val ERROR_PROCESS=5
        const val ERROR_PRE_LOAD=6
    }

}