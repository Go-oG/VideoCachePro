package com.goog.libcache.diskusage

import com.goog.libcache.utils.FileUtil
import com.goog.libcache.utils.LogUtil
import java.io.File
import java.util.concurrent.Callable
import java.util.concurrent.Executors

abstract class LruDiskUsage : DiskUsage {
    protected val TAG=this::class.java.simpleName
    private val workerThread = Executors.newSingleThreadExecutor()

    override fun touch(rootDir:File,file: File) {
        workerThread.submit(TouchCallable(file))
    }

    private fun touchInBackground(file: File) {
        FileUtil.setLastModifiedNow(file)
        val files = FileUtil.getLruListFiles(file.parentFile)
        trim(files)
    }

    protected abstract fun accept(file: File, totalSize: Long, totalCount: Int): Boolean

    private fun trim(files: List<File>) {
        var totalSize = countTotalSize(files)
        var totalCount = files.size
        for (file in files) {
            val accepted = accept(file, totalSize, totalCount)
            if (!accepted) {
                val fileSize = file.length()
                val deleted = file.delete()
                if (deleted) {
                    totalCount--
                    totalSize -= fileSize
                    LogUtil.i("Cache file $file is deleted because it exceeds cache limit",TAG)
                } else {
                    LogUtil.e("Error deleting file $file for trimming cache",TAG)
                }
            }
        }
    }

    private fun countTotalSize(files: List<File>): Long {
        var totalSize: Long = 0
        for (file in files) {
            totalSize += file.length()
        }
        return totalSize
    }

    private inner class TouchCallable(private val file: File) : Callable<Void?> {

        override fun call():Void? {
            touchInBackground(file)
            return null
        }
    }
}
