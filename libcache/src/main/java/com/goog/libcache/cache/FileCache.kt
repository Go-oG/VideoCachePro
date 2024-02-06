package com.goog.libcache.cache

import com.goog.libcache.Config
import com.goog.libcache.model.CacheException
import com.goog.libcache.utils.NormalUtil
import com.google.common.collect.BoundType
import com.google.common.collect.Range
import com.google.common.collect.TreeRangeSet
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.lang.IllegalArgumentException

class FileCache(val url: String, val config: Config) : Cache {
    companion object {
        private const val POSTFIX = "-.wzpDOL"
    }

    private var file: File
    private var dataFile: RandomAccessFile
    private val rangeInfo: RangeFile

    init {
        val name = config.fileNameGenerator.generate(url)
        val tmpName = ".${NormalUtil.computeMD5(name)}$POSTFIX"

        val tmpInfoName = "${tmpName}-info"
        rangeInfo = RangeFile(File(config.cacheRoot, tmpInfoName))

        file = File(config.cacheRoot, name)
        dataFile = if (file.exists() && file.length() > 0) {
            RandomAccessFile(file, "r")
        } else {
            file = File(config.cacheRoot, tmpName)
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
                "Error reading %d bytes from file[%d bytes] to buffer[%d bytes]"
            throw CacheException(String.format(format, length, readOffset, buffer.size))
        }
        var end = range.upperEndpoint()
        if (range.upperBoundType() == BoundType.CLOSED) {
            end += 1
        }
        try {
            return if (end < readOffset + length) {
                dataFile.seek(readOffset)
                dataFile.read(buffer, 0, (end - readOffset).toInt())
            } else {
                dataFile.seek(readOffset)
                dataFile.read(buffer, 0, length)
            }
        } catch (e: Exception) {
            val format =
                "Error reading %d bytes from file[%d bytes] to buffer[%d bytes]"
            throw CacheException(String.format(format, length, readOffset, buffer.size))
        }
    }

    override fun write(writeOffset: Long, buffer: ByteArray, offset: Int, length: Int) {
        try {
            if (isCompleted()) {
                throw CacheException("Error append cache: cache file $file is completed!")
            }
            dataFile.seek(writeOffset)
            dataFile.write(buffer, offset, length)
            rangeInfo.addClosedOpen(writeOffset, writeOffset + length.toLong())

        } catch (e: IOException) {
            val format = "Error writing %d bytes to %s from buffer with size %d"
            throw CacheException(String.format(format, length, dataFile, buffer.size), e)
        }
    }

    override fun hasRange(range: Range<Long>): Boolean {
        return rangeInfo.containsRange(range)
    }

    //调整优化数据区间
    override fun optRange(range: Range<Long>, sourceLength: Long): List<Range<Long>> {
        val rangeList = rangeInfo.getRanges()

        var s = range.lowerEndpoint()
        if (range.lowerBoundType() == BoundType.OPEN) {
            s += 1
        }
        var e = range.upperEndpoint()
        if (e <= 0) {
            e = sourceLength
            if (e <= 0) {
                e = s + 50 * 1024 * 1024
            }
        } else {
            if (range.upperBoundType() == BoundType.OPEN) {
                e -= 1
            }
        }
        if (rangeList.isEmpty()) {
            return listOf(Range.closed(s, e))
        }
        val tmpRange = TreeRangeSet.create<Long>()
        tmpRange.add(Range.closed(s, e))
        for (item in rangeList) {
            var ss = item.lowerEndpoint()
            if (item.lowerBoundType() == BoundType.OPEN) {
                ss += 1
            }
            var ee = item.upperEndpoint()
            if (item.upperBoundType() == BoundType.OPEN) {
                ee -= 1
            }
            tmpRange.remove(Range.closed(ss, ee))
        }
        return tmpRange.asDescendingSetOfRanges().toList()
    }

    override fun getCachedRanges(): Set<Range<Long>> {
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
        val name = config.fileNameGenerator.generate(url)
        val completedFile = File(file.parentFile, name)
        val renamed = file.renameTo(completedFile)
        if (!renamed) {
            throw CacheException("Error renaming file $file to $completedFile for completion!")
        }
        file = completedFile
        try {
            dataFile = RandomAccessFile(file, "r")
            config.diskUsage.touch(file)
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
        val s = ranges[0].lowerEndpoint()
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