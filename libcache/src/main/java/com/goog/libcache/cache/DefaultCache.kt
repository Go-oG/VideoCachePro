package com.goog.libcache.cache

import android.net.Uri
import com.goog.libcache.PLogger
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
        val completedFile = context.obtainCachedFile(uri)
        rangeInfo = RangeFile(uri, context)

        if (completedFile.exists() && completedFile.length() > 0) {
            file = completedFile
            dataFile = RandomAccessFile(file, "r")
        } else {
            val tmpName = "${completedFile.name.md5()}$POSTFIX"
            val tmpFile = File(completedFile.parentFile, tmpName)
            val hasExistingData = tmpFile.exists() && tmpFile.length() > 0
            file = tmpFile
            if (!tmpFile.exists()) {
                tmpFile.createNewFile()
            }
            dataFile = RandomAccessFile(file, "rw")
            // 如果复用上次会话的临时文件,跳到文件末尾继续写
            if (hasExistingData) {
                val existingRanges = rangeInfo.getRanges()
                if (existingRanges.isEmpty()) {
                    // 文件存在但 range 数据丢失，状态不一致，清空重新开始
                    PLogger.w("Temp file exists but no range data, truncating $tmpFile")
                    dataFile.setLength(0)
                } else {
                    dataFile.seek(file.length())
                }
            }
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
            PLogger.i("Error append cache: cache file $file is completed!")
            return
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
        if (ranges.isEmpty()) {
            return
        }
        if (ranges.first().start != 0L) {
            return
        }
        // 检查所有区间是否有间隙，防止不完整文件被标记为完成
        var coveredEnd = -1L
        for (r in ranges) {
            if (r.start > coveredEnd + 1 && coveredEnd >= 0) {
                return
            }
            coveredEnd = maxOf(coveredEnd, r.end)
        }
        if (coveredEnd + 1 < sourceLength) {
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