package com.goog.libcache.cache

import com.goog.libcache.diskusage.DiskUsage
import com.goog.libcache.model.CacheException
import com.goog.libcache.utils.FileUtil.makeDir
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile

class FileCache(var file: File, val diskUsage: DiskUsage) : Cache {

    private var dataFile: RandomAccessFile

    init {
        try {
            val directory = file.parentFile!!
            makeDir(directory)
            val completed = file.exists()
            this.file = if (completed) file else File(file.parentFile, file.name + TEMP_POSTFIX)
            dataFile = RandomAccessFile(this.file, if (completed) "r" else "rw")
        } catch (e: IOException) {
            throw CacheException("Error using file $file as disc cache", e)
        }
    }

    @Synchronized
    override fun available(): Long {
        return try {
            dataFile.length().toInt().toLong()
        } catch (e: IOException) {
            throw CacheException("Error reading length of file $file", e)
        }
    }

    override fun getCacheFile() = file

    @Synchronized
    override fun read(buffer: ByteArray, offset: Long, length: Int): Int {
        return try {
            dataFile.seek(offset)
            dataFile.read(buffer, 0, length)
        } catch (e: IOException) {
            val format =
                "Error reading %d bytes with offset %d from file[%d bytes] to buffer[%d bytes]"
            throw CacheException(String.format(format, length, offset, available(), buffer.size), e)
        }
    }

    override fun write(writeOffset: Long, buffer: ByteArray, offset: Int, length: Int) {
        try {
            if (isCompleted()) {
                throw CacheException("Error append cache: cache file $file is completed!")
            }
            dataFile.seek(writeOffset)
            dataFile.write(buffer, offset, length)
        } catch (e: IOException) {
            val format = "Error writing %d bytes to %s from buffer with size %d"
            throw CacheException(String.format(format, length, dataFile, buffer.size), e)
        }
    }

    @Synchronized
    override fun close() {
        try {
            dataFile.close()
            diskUsage.touch(file)
        } catch (e: IOException) {
            throw CacheException("Error closing file $file", e)
        }
    }

    @Synchronized
    override fun complete() {
        if (isCompleted()) {
            return
        }
        close()
        val fileName = file.name.substring(0, file.name.length - TEMP_POSTFIX.length)
        val completedFile = File(file.parentFile, fileName)
        val renamed = file.renameTo(completedFile)
        if (!renamed) {
            throw CacheException("Error renaming file $file to $completedFile for completion!")
        }
        file = completedFile
        try {
            dataFile = RandomAccessFile(file, "r")
            diskUsage.touch(file)
        } catch (e: IOException) {
            throw CacheException("Error opening $file as disc cache", e)
        }
    }

    @Synchronized
    override fun isCompleted(): Boolean {
        return !isTempFile(file)
    }

    private fun isTempFile(file: File?): Boolean {
        return file!!.name.endsWith(TEMP_POSTFIX)
    }

    companion object {
        private const val TEMP_POSTFIX = ".download"
    }
}
