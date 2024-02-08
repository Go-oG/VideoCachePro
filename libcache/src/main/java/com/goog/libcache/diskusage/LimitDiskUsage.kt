package com.goog.libcache.diskusage

import java.io.File


open class LimitDiskUsage(val maxCount: Int, val maxSize: Long) : LruDiskUsage() {
    override fun accept(file: File, totalSize: Long, totalCount: Int): Boolean {
        if (maxCount > 0) {
            return totalCount <= maxCount
        }
        if (maxSize > 0) {
            return totalSize <= maxSize
        }

        return true
    }


    override fun collate(rootDir: File) {
    }
}