package com.goog.libcache.components.source

import com.goog.libcache.ProxyContext
import com.goog.libcache.model.SourceInfo

abstract class Source(val url: String,val context: ProxyContext) {
    protected val tag: String = this::class.java.simpleName

    abstract fun open(start: Long, end: Long)

    abstract fun read(buffer: ByteArray): Int

    abstract fun close()

    fun getSourceUrl(): String = getInfo().url

    fun length(): Long = getInfo().length

    fun mime(): String = getInfo().mime

    abstract fun getInfo(): SourceInfo

}
