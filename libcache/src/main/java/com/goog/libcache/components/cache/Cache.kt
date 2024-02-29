package com.goog.libcache.components.cache

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.google.common.collect.Range
import java.io.File

abstract class Cache(val uri: Uri, val context: ProxyContext) {

    abstract fun read(readOffset: Long, buffer: ByteArray, length: Int): Int

    abstract fun write(writeOffset: Long, buffer: ByteArray, offset: Int, length: Int)

    abstract fun flush()

    abstract fun hasRange(range: Range<Long>): Boolean

    abstract fun optRange(range: Range<Long>, sourceLength: Long): List<Range<Long>>

    abstract fun getCachedRanges(): List<Range<Long>>

    abstract fun getCacheFile(): File

    abstract fun available(): Boolean

    abstract fun close()

    abstract fun complete()

    abstract fun tryComplete(sourceLength: Long)

    abstract fun isCompleted(): Boolean

    abstract fun completedLength(): Long

}
