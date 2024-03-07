package com.goog.libcache.components

import android.net.Uri
import android.text.TextUtils
import com.goog.libcache.model.SourceInfo
import com.goog.libcache.utils.FileUtil
import com.goog.libcache.utils.MB
import com.goog.libcache.utils.NormalUtil
import java.io.File
import java.util.concurrent.Executors

///缓存策略
open class CacheStrategy(
    val cacheRoot: File,
    val rejectMethod: RejectMethod = RejectMethod.None,
    val maxCacheCount: Int = -1,
    val maxCacheSize: Long = -1,
    val ignoreSize: Long = -1
) {

    private val TAG = "CacheStrategy"

    private val workerThread = Executors.newSingleThreadExecutor()

    /**
     * 判断当前资源是否允许缓存
     * @return true 允许缓存
     */
    open fun allowCache(source: SourceInfo): Boolean {
        if (source.length > 0 && ignoreSize > 0 && source.length < ignoreSize) {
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

    /***
     * 返回每次获取资源片段的最大长度
     * @return 单位 byte
     */
    open fun getSegmentMaxSize(source: SourceInfo): Long {
        return 20 * MB
    }

    /**
     * 生成缓存文件的名字
     */
    open fun generateFileName(uri: Uri): String {
        val extension = getExtension(uri)
        val name = NormalUtil.computeMD5(uri.toString())
        return if (TextUtils.isEmpty(extension)) name else "$name.$extension"
    }

    /**
     * 生成最终的缓存文件
     */
    open fun generateCacheFile(url: Uri): File {
        return File(cacheRoot, generateFileName(url))
    }

    /**
     * 获取已经缓存完成的文件
     */
    open fun getCachedCompletedFiles(): List<File> {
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

    open fun touchFile(file: File) {
        workerThread.submit {
            FileUtil.setLastModifiedNow(file)
            val files = FileUtil.getLruListFiles(cacheRoot)
            trim(files)
        }
    }

    protected open fun trim(files: List<File>) {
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

    private fun getExtension(uri: Uri): String {
        val path = uri.lastPathSegment
        if (path.isNullOrBlank()) {
            return ""
        }

        val dotIndex = path.lastIndexOf('.')
        if (dotIndex == -1) {
            return ""
        }
        return path.substring(dotIndex + 1)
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