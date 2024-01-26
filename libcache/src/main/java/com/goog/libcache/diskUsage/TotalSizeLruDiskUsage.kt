package com.goog.libcache.diskUsage

import java.io.File

/**
 * [DiskUsage] that uses LRU (Least Recently Used) strategy and trims cache size to max size if needed.
 *
 * @author Alexey Danilov (danikula@gmail.com).
 */
class TotalSizeLruDiskUsage(maxSize: Long) : LruDiskUsage() {
    private val maxSize: Long

    init {
        if (maxSize <= 0) {
            throw IllegalArgumentException("Max size must be positive number!")
        }
        this.maxSize = maxSize
    }

    override fun accept(file: File?, totalSize: Long, totalCount: Int): Boolean {
        return totalSize <= maxSize
    }
}
