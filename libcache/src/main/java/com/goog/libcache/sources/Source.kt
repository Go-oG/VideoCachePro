package com.goog.libcache.sources


interface Source {

    fun open(offset: Long)

    fun length(): Long

    fun read(buffer: ByteArray): Int




    fun close()
}
