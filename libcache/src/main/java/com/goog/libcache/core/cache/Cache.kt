package com.goog.libcache.core.cache

import java.io.File

interface Cache {

    fun available(): Long

    fun getFile(): File

    fun read(buffer: ByteArray, offset: Long, length: Int): Int

    fun write(writeOffset: Long, buffer: ByteArray, offset: Int, length: Int)


    fun close()

    fun complete()

    fun isCompleted(): Boolean


}
