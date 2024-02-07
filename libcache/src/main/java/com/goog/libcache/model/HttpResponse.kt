package com.goog.libcache.model

import com.goog.libcache.utils.HttpUtil.HTTP_MOVED_PERM
import com.goog.libcache.utils.HttpUtil.HTTP_MOVED_TEMP
import com.goog.libcache.utils.HttpUtil.HTTP_MULT_CHOICE
import com.goog.libcache.utils.HttpUtil.HTTP_PERM_REDIRECT
import com.goog.libcache.utils.HttpUtil.HTTP_SEE_OTHER
import com.goog.libcache.utils.HttpUtil.HTTP_TEMP_REDIRECT
import java.io.BufferedInputStream
import java.io.BufferedReader
import java.io.StringReader
import java.io.StringWriter
import java.nio.charset.Charset

class HttpResponse(val code: Int, val headers: Map<String, String>, val body: HttpResponseBody) {

    val isSuccessful: Boolean
        get() = code in 200..299

    val isRedirect: Boolean
        get() = when (code) {
            HTTP_PERM_REDIRECT, HTTP_TEMP_REDIRECT,
            HTTP_MULT_CHOICE,
            HTTP_MOVED_PERM,
            HTTP_MOVED_TEMP,
            HTTP_SEE_OTHER -> true

            else -> false
        }
    val isSupportRangeRequest: Boolean
        get() {
            val s = headers["Accept-Ranges"] ?: headers["accept-ranges"]
            return !(s.isNullOrBlank() || "none".equals(s, ignoreCase = true))
        }


    val contentLength: Long
        get() {
            val s = headers["Content-Length"] ?: "-1"

            return try {
                s.toLongOrNull() ?: -1
            } catch (e: Exception) {
                -1L
            }

        }

    val mime: String
        get() {
            return headers["Content-Type"] ?: ""
        }

    fun string(): String {
        val ins = body.inputStream
        val reader = BufferedReader(ins.bufferedReader(Charsets.UTF_8))
        val content = StringBuilder()
        try {
            var line = reader.readLine()
            while (line != null) {
                content.append(line)
                line = reader.readLine()
            }
        } finally {
            try {
                reader.close()
            }catch (_:Exception){
            }
            try {
                ins.close()
            }catch (_:Exception){
            }
        }
        return content.toString()
    }


    fun dispose() {}

}
