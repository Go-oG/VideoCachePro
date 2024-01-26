package com.goog.libcache.utils

import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import java.util.Arrays
import java.util.Collections
import java.util.Date
import java.util.LinkedList

object FileUtil {

    fun makeDir(directory: File) {
        if (directory.exists()) {
            if (!directory.isDirectory) {
                throw IOException("File $directory is not directory!")
            }
        } else {
            val isCreated = directory.mkdirs()
            if (!isCreated) {
                throw IOException(String.format("Directory %s can't be created", directory.absolutePath))
            }
        }
    }

    fun getLruListFiles(directory: File): List<File> {
        var result: List<File> = LinkedList()
        val files = directory.listFiles()
        if (files != null) {
            result = Arrays.asList(*files)
            Collections.sort(result, LastModifiedComparator())
        }
        return result
    }

    fun setLastModifiedNow(file: File) {
        if (file.exists()) {
            val now = System.currentTimeMillis()
            val modified = file.setLastModified(now)
            if (!modified) {
                modify(file)
                if (file.lastModified() < now) {
                    LogUtil.w("Last modified date ${Date(file.lastModified())} is not set for file ${file.absolutePath}")
                }
            }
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
