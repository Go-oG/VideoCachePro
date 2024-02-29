package com.goog.libcache.utils

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream


object IOUtil {
    @Throws(Throwable::class)
    fun toByteArrayInputStream(ins: InputStream): ByteArrayInputStream {
        if (ins is ByteArrayInputStream) {
            return ins
        }

        val buff = ByteArray(8000)
        var bytesRead: Int
        val bao = ByteArrayOutputStream()
        while (ins.read(buff).also { bytesRead = it } != -1) {
            bao.write(buff, 0, bytesRead)
        }
        val data = bao.toByteArray()
        return ByteArrayInputStream(data)

    }
}