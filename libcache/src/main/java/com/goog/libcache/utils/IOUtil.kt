package com.goog.libcache.utils

import java.io.ByteArrayOutputStream
import java.io.InputStream


object IOUtil {

    fun toByteArray(ins: InputStream): ByteArray {
        val buffer = ByteArrayOutputStream()
        val data = ByteArray(16384)
        var len: Int
        while (true) {
            len = ins.read(data, 0, data.size)
            if (len != -1) {
                buffer.write(data, 0, len)
            } else {
                break
            }
        }
        return buffer.toByteArray()

    }

}