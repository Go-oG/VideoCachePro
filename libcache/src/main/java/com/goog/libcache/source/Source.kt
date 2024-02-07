package com.goog.libcache.source


interface Source {

    fun open(start: Long, end: Long)

    fun read(buffer: ByteArray): Int

    fun close()

    fun getSourceUrl(): String

    fun length(): Long

    fun segmentLength():Long

    fun mime(): String

}
