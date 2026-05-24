package com.goog.libcache.utils

import java.lang.IllegalArgumentException
import java.lang.StringBuilder
import kotlin.random.Random

object HttpUtil {
    private const val TAG = "HttpUtil"
    private const val HOST = "127.0.0.1"

    fun buildRangeHeader(start: Long, end: Long): String {
        if (start < 0) {
            throw IllegalArgumentException("start must >=0")
        }
        val builder = StringBuilder()
        builder.append("bytes=")
        builder.append(start)
        builder.append("-")
        if (end > start) {
            builder.append(end)
        }
        return builder.toString()
    }

    /**
     * 根据参数 构建响应头，start和end都应该为闭区间数值
     */
    fun buildResponseHeader(start: Long, end: Long, total: Long, mime: String?): String {
        if (start < 0) {
            throw IllegalArgumentException("start must >=0")
        }
        val builder = StringBuilder()

        val isFullContent = start == 0L && total > 0 && end + 1 >= total
        if (isFullContent) {
            builder.append("HTTP/1.1 200 OK\r\n")
        } else {
            builder.append("HTTP/1.1 206 Partial Content\r\n")
        }

        if (!mime.isNullOrBlank()) {
            builder.append("Content-Type: $mime\r\n")
        }
        builder.append("Accept-Ranges: bytes\r\n")

        if (end >= start) {
            val responseEnd: Long
            val contentLength: Long

            if (total > 0 && end >= total - 1) {
                responseEnd = total - 1
                contentLength = total - start
            } else {
                responseEnd = end
                contentLength = end - start + 1
            }

            builder.append("Content-Length: $contentLength\r\n")
            if (!isFullContent) {
                val totalStr = if (total > 0) "$total" else "*"
                builder.append("Content-Range: bytes $start-$responseEnd/$totalStr\r\n")
            }
        }

        builder.append("\r\n")
        return builder.toString()
    }

    fun build404Response(): String {
        val builder = StringBuilder()
        builder.append("HTTP/1.1 404 Not Found\r\n")
        builder.append("Content-Type: text/plan\r\n")
        builder.append("Content-Length: 0\r\n")
        builder.append("\r\n")
        return builder.toString()
    }

    private val random = Random.Default

    private val randomChars = listOf(
        'a',
        'b',
        'c',
        'd',
        'e',
        'f',
        'g',
        'h',
        'i',
        'j',
        'k',
        'l',
        'm',
        'n',
        'o',
        'p',
        'q',
        'r',
        's',
        't',
        'u',
        'v',
        'w',
        'x',
        'y',
        'z',
        '0',
        '1',
        '2', '3', '4', '5', '6', '7', '8', '9'
    )

    private fun randomString(length: Int = 8): String {
        val builder = StringBuilder("----")
        for (i in 0 until length) {
            val index = random.nextInt(randomChars.size)
            builder.append(randomChars[index])
        }
        return builder.toString()
    }

}