package com.goog.libcache.cache

import android.health.connect.datatypes.units.Length
import com.google.common.collect.Range
import java.io.File

interface Cache {

    fun read(readOffset: Long, buffer: ByteArray, length: Int): Int

    fun write(writeOffset: Long, buffer: ByteArray, offset: Int, length: Int)

    fun hasRange(range: Range<Long>): Boolean

    fun optRange(range:Range<Long>,sourceLength:Long):List<Range<Long>>

    fun getCachedRanges(): Set<Range<Long>>

    fun getCacheFile(): File

    fun available(): Boolean

    fun close()

    fun complete()

    fun tryComplete(sourceLength: Long)

    fun isCompleted(): Boolean

    fun completedLength():Long

}
