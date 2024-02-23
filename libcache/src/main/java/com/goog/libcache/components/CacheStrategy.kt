package com.goog.libcache.components

import android.text.TextUtils
import com.goog.libcache.model.SourceInfo
import com.goog.libcache.utils.ContextUtil
import com.goog.libcache.utils.FileUtil
import com.goog.libcache.utils.NormalUtil
import java.io.File
import java.util.concurrent.Executors

///缓存策略
class CacheStrategy(cacheRoot: File? = null,
    val rejectMethod: RejectMethod = RejectMethod.None,
    val maxCacheCount: Int = -1,
    val maxCacheSize: Long = -1,
    val ignoreSize: Long = -1) {

    private val TAG = "CacheStrategy"

    private val workerThread = Executors.newSingleThreadExecutor()

    val cacheRoot: File = cacheRoot ?: obtainCacheRoot()

    fun allowCache(url: String, source: SourceInfo): Boolean {
        if (source.length > 0 && ignoreSize > 0 && source.length <= ignoreSize) {
            return false
        }
        if (maxCacheCount > 0 && getCachedCompletedFiles().size >= maxCacheCount) {
            if (rejectMethod == RejectMethod.RemoveOld && removeOldFile()) {
                return true
            }
            return rejectMethod == RejectMethod.RemoveMaxSize && removeMaxSizeFile()
        }
        if (maxCacheSize > 0 && countTotalSize(getCachedCompletedFiles()) >= maxCacheSize) {
            if (rejectMethod == RejectMethod.RemoveOld && removeOldFile()) {
                return true
            }
            return rejectMethod == RejectMethod.RemoveMaxSize && removeMaxSizeFile()
        }
        return true
    }

    fun touchFile(file: File) {
        workerThread.submit {
            FileUtil.setLastModifiedNow(file)
            val files = FileUtil.getLruListFiles(cacheRoot)
            trim(files)
        }
    }

    private fun trim(files: List<File>) {
//        var totalSize = countTotalSize(files)
//        var totalCount = files.size
//        for (file in files) {
//            val accepted = accept(file, totalSize, totalCount)
//            if (!accepted) {
//                val fileSize = file.length()
//                val deleted = file.delete()
//                if (deleted) {
//                    totalCount--
//                    totalSize -= fileSize
//                    LogUtil.i("Cache file $file is deleted because it exceeds cache limit", TAG)
//                } else {
//                    LogUtil.e("Error deleting file $file for trimming cache", TAG)
//                }
//            }
//        }
    }

    fun generateCacheFile(url: String): File {
        return File(cacheRoot, generateFileName(url))
    }

    fun generateFileName(url: String): String {
        val extension = getExtension(url)
        val name = NormalUtil.computeMD5(url)
        return if (TextUtils.isEmpty(extension)) name else "$name.$extension"
    }

    fun getCachedCompletedFiles(): List<File> {
        val resultList = mutableListOf<File>()
        val files = cacheRoot.listFiles()
        files?.let {
            for (item in it) {
                if (item.isDirectory || item.isHidden) {
                    continue
                }
                resultList.add(item)
            }
        }
        return resultList
    }

    private fun getExtension(url: String): String {
        val dotIndex = url.lastIndexOf('.')

        val slashIndex = url.lastIndexOf('/')

        return if (dotIndex != -1 && dotIndex > slashIndex && dotIndex + 2 + MAX_EXTENSION_LENGTH > url.length) url.substring(
                dotIndex + 1, url.length) else ""
    }

    private fun obtainCacheRoot(): File {
        val context = ContextUtil.getApp()
        var file = context.externalCacheDir
        if (file != null && file.exists()) {
            return file
        }
        if (file != null) {
            try {
                if (file.mkdirs()) {
                    return file
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        file = context.cacheDir
        if (file == null) {
            throw NullPointerException("Create cache root Dir Fail")
        }
        file.mkdirs()
        return file
    }

    private fun countTotalSize(files: List<File>): Long {
        var totalSize: Long = 0
        for (file in files) {
            totalSize += file.length()
        }
        return totalSize
    }

    private fun removeMaxSizeFile(): Boolean {
        val file = getCachedCompletedFiles()
        var maxFile: File? = null
        for (item in file) {
            if (maxFile == null) {
                maxFile = item
            } else {
                if (item.length() > maxFile.length()) {
                    maxFile = item
                }
            }
        }
        if (maxFile == null) {
            return false
        }
        maxFile.delete()
        return true
    }

    private fun removeOldFile(): Boolean {
        val file = getCachedCompletedFiles()
        var oldFile: File? = null
        for (item in file) {
            if (oldFile == null) {
                oldFile = item
            } else {
                if (item.lastModified() < oldFile.length()) {
                    oldFile = item
                }
            }
        }
        if (oldFile == null) {
            return false
        }
        oldFile.delete()
        return true
    }

    ///拒绝策略
    enum class RejectMethod {
        RemoveOld,
        RemoveMaxSize,
        None;
    }

    companion object {
        private const val MAX_EXTENSION_LENGTH = 4
    }

}