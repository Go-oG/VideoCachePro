package com.goog.libcache.utils

import java.io.ByteArrayOutputStream
import java.io.InputStream

object IOUtil {
    @Throws(Throwable::class)
    fun toByteArray(ins: InputStream): ByteArray {
        val buff = ByteArray(8000)
        var bytesRead: Int
        val bao = ByteArrayOutputStream()
        while (ins.read(buff).also { bytesRead = it } != -1) {
            bao.write(buff, 0, bytesRead)
        }
        return bao.toByteArray()
    }
}