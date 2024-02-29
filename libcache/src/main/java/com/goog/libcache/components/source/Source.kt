package com.goog.libcache.components.source

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.model.SourceInfo

abstract class Source(val uri: Uri,val context: ProxyContext) {
    protected val tag: String = this::class.java.simpleName

    abstract fun open(start: Long, end: Long)

    abstract fun read(buffer: ByteArray): Int

    abstract fun close()

    fun getSourceUrl(): Uri = getInfo().uri

    fun length(): Long = getInfo().length

    fun mime(): String = getInfo().mime

    abstract fun getInfo(): SourceInfo

}
