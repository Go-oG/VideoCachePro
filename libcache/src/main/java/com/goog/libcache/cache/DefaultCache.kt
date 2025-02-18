package com.goog.libcache.cache

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.model.CacheException
import com.goog.libcache.model.CloseRange
import com.goog.libcache.model.RangeSet
import com.goog.libcache.utils.md5
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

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
            val tmpName = "${file.name.md5()}$POSTFIX"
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
        dataFile.seek(readOffset)

        val sub = range.end - readOffset + 1
        if (sub >= length) {
            return dataFile.read(buffer, 0, length)
        }
        return dataFile.read(buffer, 0, sub.toInt())
    }

    @Synchronized
    override fun write(writeOffset: Long, buffer: ByteArray, offset: Int, length: Int) {
        if (isCompleted()) {
            throw CacheException("Error append cache: cache file $file is completed!")
        }
        dataFile.seek(writeOffset)
        dataFile.write(buffer, offset, length)
        rangeInfo.addClosedOpen(writeOffset, writeOffset + length.toLong())
    }

    override fun flush() {
        rangeInfo.flush()
    }

    override fun hasRange(range: CloseRange): Boolean {
        val s = rangeInfo.rangeContaining(range.start) ?: return false
        return s.end >= range.end

    }

    //调整优化数据区间
    override fun optRange(range: CloseRange, sourceLength: Long): List<CloseRange> {
        val rangeList = rangeInfo.getRanges()
        val s = range.start
        val e = range.end

        if (rangeList.isEmpty()) {
            return listOf(range)
        }
        val tmpRange = RangeSet()
        tmpRange.addClosed(s, e)

        for (item in rangeList) {
            tmpRange.removeRange(item)
        }
        return tmpRange.getRanges().toList()
    }

    override fun getCachedRanges(): List<CloseRange> {
        return rangeInfo.getRanges()
    }

    override fun getCacheFile() = file

    override fun close() {
        try {
            dataFile.close()
            rangeInfo.close()
        } catch (e: Exception) {
            throw CacheException("Error closing file $dataFile", e)
        }
    }

    override fun tryComplete(sourceLength: Long) {
        if (isCompleted()) {
            return
        }
        if (sourceLength <= 0) {
            return
        }
        val ranges = rangeInfo.getRanges().toList()
        if (ranges.size != 1) {
            return
        }
        val first = ranges.first()
        val s = first.start
        if (s != 0L) {
            return
        }
        val e = first.end + 1
        if (e < sourceLength) {
            return
        }

        complete()
    }

    @Synchronized
    private fun complete() {
        if (isCompleted()) {
            return
        }
        rangeInfo.flush()
        close()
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

    override fun isCompleted(): Boolean {
        return !isTempFile(file)
    }

    private fun isTempFile(file: File): Boolean {
        return file.name.endsWith(POSTFIX)
    }

}