package com.goog.libcache.cache

interface Cache {

    fun available(): Long

    fun read(buffer: ByteArray, offset: Long, length: Int): Int

    fun append(data: ByteArray, length: Int)

    fun close()

    fun complete()

    fun isCompleted(): Boolean
}
