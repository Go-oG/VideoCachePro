package com.goog.libcache.utils

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.lang.StringBuilder
import java.nio.charset.StandardCharsets

object IOUtil {

    fun linesFromByteArray(array: ByteArray): List<String> {
        return String(array, StandardCharsets.UTF_8).lines()
    }

    fun toLines(ins: InputStream): List<String> {
        val render = BufferedReader(InputStreamReader(ins, StandardCharsets.UTF_8))
        val result = mutableListOf<String>()
        while (true) {
            val line = render.readLine() ?: break
            if (line.isBlank()) {
                break
            }
            result.add(line)
        }
        return result
    }

    fun linesToByteArray(lines: List<String>): ByteArray {
        val builder = StringBuilder()
        for (item in lines) {
            builder.append(item).append("\r\n")
        }
        return builder.toString().toByteArray(StandardCharsets.UTF_8)
    }


}