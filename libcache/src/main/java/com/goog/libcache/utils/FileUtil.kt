package com.goog.libcache.utils

import com.goog.libcache.components.logger.ProxyLogger
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.Collections
import java.util.Date
import java.util.LinkedList

object FileUtil {
    private const val TAG = "FileUtil"

    fun getLruListFiles(directory: File): List<File> {
        var result: List<File> = LinkedList()
        val files = directory.listFiles()
        if (files != null) {
            result = listOf(*files)
            Collections.sort(result, LastModifiedComparator())
        }
        return result
    }

    fun setLastModifiedNow(file: File) {
        if (!file.exists()) {
            return
        }

        val now = System.currentTimeMillis()
        val modified = file.setLastModified(now)
        if (modified) {
            return
        }
        modify(file)
        if (file.lastModified() < now) {
            ProxyLogger.w(
                "Last modified date ${Date(file.lastModified())} is not set for file ${file.absolutePath}"
            )
        }
    }

    fun modify(file: File) {
        val size = file.length()
        if (size == 0L) {
            recreateZeroSizeFile(file)
            return
        }
        val accessFile = RandomAccessFile(file, "rwd")
        accessFile.seek(size - 1)
        val lastByte = accessFile.readByte()
        accessFile.seek(size - 1)
        accessFile.write(lastByte.toInt())
        accessFile.close()
    }

    private fun recreateZeroSizeFile(file: File) {
        if (!file.delete() || !file.createNewFile()) {
            throw IOException("Error recreate zero-size file $file")
        }
    }

    private class LastModifiedComparator : Comparator<File> {
        override fun compare(lhs: File, rhs: File): Int {
            return compareLong(lhs.lastModified(), rhs.lastModified())
        }

        private fun compareLong(first: Long, second: Long): Int {
            return if (first < second) -1 else if (first == second) 0 else 1
        }
    }
}
