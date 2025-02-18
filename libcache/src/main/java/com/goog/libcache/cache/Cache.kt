package com.goog.libcache.cache

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.model.CloseRange
import com.google.common.collect.Range
import java.io.File

abstract class Cache(val uri: Uri, val context: ProxyContext) {

    abstract fun read(readOffset: Long, buffer: ByteArray, length: Int): Int

    abstract fun write(writeOffset: Long, buffer: ByteArray, offset: Int, length: Int)

    abstract fun flush()

    abstract fun hasRange(range: CloseRange): Boolean

    abstract fun optRange(range: CloseRange, sourceLength: Long): List<CloseRange>

    abstract fun getCachedRanges(): List<CloseRange>

    abstract fun getCacheFile(): File

    abstract fun close()

    abstract fun tryComplete(sourceLength: Long)

    abstract fun isCompleted(): Boolean

}
