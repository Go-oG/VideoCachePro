package com.goog.libcache.core.source


interface Source {

    fun open(start: Long, end: Long)

    fun read(buffer: ByteArray): Int

    fun close()

    fun getUrl(): String

    fun length(): Long

    fun mime(): String

}
