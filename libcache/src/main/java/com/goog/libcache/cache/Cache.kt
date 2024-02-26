package com.goog.libcache.cache

import com.goog.libcache.model.Range
import java.io.File

interface Cache {

    fun read(readOffset: Long, buffer: ByteArray, length: Int): Int

    fun write(writeOffset: Long, buffer: ByteArray, offset: Int, length: Int)

    fun flush()

    fun hasRange(range: Range): Boolean

    fun optRange(range: Range,sourceLength:Long):List<Range>

    fun getCachedRanges(): Set<Range>

    fun getCacheFile(): File

    fun available(): Boolean

    fun close()

    fun complete()

    fun tryComplete(sourceLength: Long)

    fun isCompleted(): Boolean

    fun completedLength():Long

}
