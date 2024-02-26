package com.goog.libcache.components.cache

import com.goog.libcache.ProxyContext
import com.goog.libcache.model.Range
import java.io.File

abstract class Cache(val url: String, val context: ProxyContext) {

    abstract fun read(readOffset: Long, buffer: ByteArray, length: Int): Int

    abstract fun write(writeOffset: Long, buffer: ByteArray, offset: Int, length: Int)

    abstract fun flush()

    abstract fun hasRange(range: Range): Boolean

    abstract fun optRange(range: Range, sourceLength: Long): List<Range>

    abstract fun getCachedRanges(): Set<Range>

    abstract fun getCacheFile(): File

    abstract fun available(): Boolean

    abstract fun close()

    abstract fun complete()

    abstract fun tryComplete(sourceLength: Long)

    abstract fun isCompleted(): Boolean

    abstract fun completedLength(): Long

}
