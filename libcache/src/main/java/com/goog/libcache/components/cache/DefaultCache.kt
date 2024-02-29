package com.goog.libcache.components.cache

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.model.CacheException
import com.goog.libcache.model.RangeSet
import com.goog.libcache.utils.NormalUtil
import com.goog.libcache.utils.lowerClose
import com.goog.libcache.utils.upperClose
import com.google.common.collect.BoundType
import com.google.common.collect.Range
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.lang.IllegalArgumentException

///默认缓存实现,将数据写入文件 并支持随机读写
open class DefaultCache(uri: Uri, context: ProxyContext) : Cache(uri, context) {
    companion object {
        private const val POSTFIX = "-.wzpdol"
    }

    private var file: File

    private var dataFile: RandomAccessFile

    private val rangeInfo: RangeFile

    init {
        file = context.obtainCachedFile(uri)
        rangeInfo = RangeFile(uri, context)

        dataFile = if (file.exists() && file.length() > 0) {
            RandomAccessFile(file, "r")
        } else {
            val tmpName = "${NormalUtil.computeMD5(file.name)}$POSTFIX"
            file = File(file.parentFile, tmpName)
            if (!file.exists()) {
                file.createNewFile()
            }
            RandomAccessFile(file, "rw")
        }
    }

    @Synchronized
    override fun read(readOffset: Long, buffer: ByteArray, length: Int): Int {
        val range = rangeInfo.rangeContaining(readOffset)
        if (range == null) {
            val format =
                "Error reading %d bytes from file[%d bytes] to buffer[%d bytes] ${rangeInfo.getRanges()}"
            throw CacheException(String.format(format, length, readOffset, buffer.size))
        }
        val end = range.upperClose()
        try {
            return if (end < readOffset + length-1) {
                dataFile.seek(readOffset)
                dataFile.read(buffer, 0, (end - readOffset).toInt())
            } else {
                dataFile.seek(readOffset)
                return dataFile.read(buffer, 0, length)
            }
        } catch (e: Exception) {
            val format =
                "Error reading %d bytes from file[%d bytes] to buffer[%d bytes]"
            throw CacheException(String.format(format, length, readOffset, buffer.size))
        }
    }

    @Synchronized
    override fun write(writeOffset: Long, buffer: ByteArray, offset: Int, length: Int) {
        try {
            if (isCompleted()) {
                throw CacheException("Error append cache: cache file $file is completed!")
            }
            dataFile.seek(writeOffset)
            dataFile.write(buffer, offset, length)
            rangeInfo.addClosedOpen(writeOffset, writeOffset + length.toLong())
        } catch (e: IOException) {
            e.printStackTrace()
            throw CacheException(e)
        }
    }

    override fun flush() {
        rangeInfo.flush()
    }

    override fun hasRange(range: Range<Long>): Boolean {
        return rangeInfo.containsRange(range)
    }

    //调整优化数据区间
    override fun optRange(range: Range<Long>, sourceLength: Long): List<Range<Long>> {
        val rangeList = rangeInfo.getRanges()
        val s = range.lowerClose()
        val e = range.upperClose()

        if (rangeList.isEmpty()) {
            return listOf(Range.closed(s, e))
        }
        val tmpRange = RangeSet()
        tmpRange.addClosed(s, e)

        for (item in rangeList) {
            val ss = item.lowerClose()
            val ee = item.upperClose()
            tmpRange.removeRange(Range.closed(ss, ee))
        }
        return tmpRange.getRanges().toList()
    }

    override fun getCachedRanges(): List<Range<Long>> {
        return rangeInfo.getRanges()
    }

    override fun getCacheFile() = file

    override fun available(): Boolean {
        return isCompleted()
    }

    override fun close() {
        try {
            dataFile.close()
            rangeInfo.close()
        } catch (e: Exception) {
            throw CacheException("Error closing file $dataFile", e)
        }
    }

    @Synchronized
    override fun complete() {
        if (isCompleted()) {
            return
        }
        close()
        rangeInfo.flush()
        val completedFile = context.obtainCachedFile(uri)
        val renamed = file.renameTo(completedFile)
        if (!renamed) {
            throw CacheException("Error renaming file $file to $completedFile for completion!")
        }
        file = completedFile
        try {
            dataFile = RandomAccessFile(file, "r")
            context.cacheStrategy.touchFile(file)
        } catch (e: IOException) {
            throw CacheException("Error opening $file as disc cache", e)
        }
    }

    override fun tryComplete(sourceLength: Long) {
        if (sourceLength <= 0) {
            return
        }
        val ranges = rangeInfo.getRanges().toList()
        if (ranges.size != 1) {
            return
        }
        val s = ranges[0].lowerClose()
        if (s != 0L) {
            return
        }
        var e = ranges[0].upperEndpoint()
        if (ranges[0].upperBoundType() == BoundType.CLOSED) {
            e += 1
        }
        if (e < sourceLength) {
            return
        }
        complete()
    }

    @Synchronized
    override fun isCompleted(): Boolean {
        return !isTempFile(file)
    }

    override fun completedLength(): Long {
        if (isCompleted()) {
            return file.length()
        }
        throw IllegalArgumentException()
    }

    private fun isTempFile(file: File): Boolean {
        return file.name.endsWith(POSTFIX)
    }

}