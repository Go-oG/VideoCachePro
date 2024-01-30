package com.goog.libcache.cache

import java.io.File

interface Cache {

    fun available(): Long

    fun getCacheFile(): File

    fun read(buffer: ByteArray, offset: Long, length: Int): Int

    fun write(writeOffset: Long, buffer: ByteArray, offset: Int, length: Int)


    fun close()

    fun complete()

    fun isCompleted(): Boolean


}
