package com.goog.libcache.net

import java.io.InputStream

class ResponseBody(val contentType: String, val contentLength: Long, val inputStream: InputStream?) {
    fun dispose() {
        try {
            inputStream?.close()
        }catch (e:Exception){
            e.printStackTrace()
        }

    }
}