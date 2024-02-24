package com.goog.libcache.source

import com.goog.libcache.model.SourceInfo

interface Source {

    fun open(start: Long, end: Long)

    fun read(buffer: ByteArray): Int

    fun close()

    fun getSourceUrl(): String = getInfo().url

    fun length(): Long = getInfo().length

    fun mime(): String = getInfo().mime

    fun getInfo(): SourceInfo

}
