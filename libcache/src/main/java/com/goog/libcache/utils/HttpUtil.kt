package com.goog.libcache.utils

import java.lang.IllegalArgumentException
import java.lang.StringBuilder
import java.util.regex.Pattern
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

        var pair = true
        if (start == 0L && (end + 1) >= total && total > 0) {
            builder.append("HTTP/1.1 200 OK\r\n")
            pair = false
        } else {
            builder.append("HTTP/1.1 206 Partial Content\r\n")
        }

        if (!mime.isNullOrBlank()) {
            builder.append("Content-Type: $mime\r\n")
        }
        builder.append("Accept-Ranges: bytes\r\n")
        builder.append("Connection: keep-alive\r\n")

        if (end > start) {
            var ee = end
            if (total in 1..ee) {
                ee = total - 1
            }
            val length = ee - start + 1
            if(pair){
                builder.append("Content-Length: ").append(length).append("\r\n")
            }

            if (pair) {
                if (total > 0) {
                    builder.append("Content-Range: bytes ").append("$start-$ee/$total\r\n")
                } else {
                    builder.append("Content-Range: bytes ").append("$start-$ee/*\r\n")
                }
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