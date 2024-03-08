package com.goog.libcache.net

import java.io.BufferedReader
import java.io.InputStreamReader

open class Response(val code: Int, val headers: Map<String, String>, val body: ResponseBody) {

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

    open fun string(): String {
        val content = StringBuilder()
        for (item in lines()) {
            content.append(item).append("\n")
        }
        return content.toString()
    }

    open fun lines(): List<String> {
        val ins = body.inputStream ?: return listOf()
        val reader = ins.bufferedReader(Charsets.UTF_8)
        val list = mutableListOf<String>()
        try {
            while (true) {
                val line = reader.readLine()
                if (line.isNullOrBlank()) {
                    break
                }
                list.add(line)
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
        return list
    }

    open fun convert(): String {
        val builder = StringBuilder()
        builder.append("HTTP/1.1 200 OK\r\n")
        for (item in headers) {
            builder.append("${item.key}: ${item.value}\r\n")
        }
        builder.append("\r\n")
        val ins = body.inputStream
        if (ins != null) {
            val buffer = BufferedReader(InputStreamReader(ins))
            while (true) {
                val line = buffer.readLine() ?: break
                builder.append(line)
            }
        }
        return builder.toString()
    }

    open fun dispose() {
        body.dispose()
    }

}
