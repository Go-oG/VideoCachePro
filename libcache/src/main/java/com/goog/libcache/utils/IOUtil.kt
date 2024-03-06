package com.goog.libcache.utils

import java.io.BufferedReader
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.lang.StringBuilder

object IOUtil {
    @Throws(Throwable::class)
    fun toByteArray(ins: InputStream): ByteArray {
        val buff = ByteArray(1024)
        var bytesRead: Int
        val bao = ByteArrayOutputStream()
        while (true) {
            bytesRead = ins.read(buff, 0, buff.size)
            if (bytesRead == -1) {
                break
            }
            bao.write(buff, 0, bytesRead)
        }

        return bao.toByteArray()
    }

    fun toLines(ins: InputStream): List<String> {
        val render = BufferedReader(InputStreamReader(ins))
        val result = mutableListOf<String>()
        while (true) {
            val line = render.readLine()
            if (line.isNullOrBlank()) {
                break
            }
            result.add(line)

        }

        return result
    }


    fun toByteArray2(lines: List<String>): ByteArray {
        val builder = StringBuilder()

        for (item in lines) {
            builder.append(item).append("\r\n")
        }
        return builder.toString().toByteArray()
    }
}