package com.goog.libcache.model

import java.io.BufferedReader

class Response(val code: Int, val headers: Map<String, String>, val body: ResponseBody) {

    val isSuccessful: Boolean
        get() = code in 200..299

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
            return (headers["Content-Type"] ?: headers["content-type"])
                ?: "application/octet-stream"
        }

    fun string(): String {
        val ins = body.inputStream ?: return ""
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
            } catch (_: Exception) {
            }
            try {
                ins.close()
            } catch (_: Exception) {
            }
        }
        return content.toString()
    }

    fun dispose() {}

}
