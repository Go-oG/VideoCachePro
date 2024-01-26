package com.goog.libcache

import com.goog.libcache.diskUsage.DiskUsage
import com.goog.libcache.file.DefaultFileNameGenerator
import com.goog.libcache.diskUsage.UnlimitedDiskUsage
import com.goog.libcache.file.FileNameGenerator
import com.goog.libcache.headers.DefaultHeadersInjector
import com.goog.libcache.headers.HeaderInjector
import com.goog.libcache.sourcestorage.DatabaseSourceInfoStorage
import com.goog.libcache.sourcestorage.SourceInfoStorage
import com.goog.libcache.utils.ContextUtil
import java.io.File

class Config(cacheRoot: File? = null,
             fileNameGenerator: FileNameGenerator? = null,
             diskUsage: DiskUsage? = null,
             sourceInfoStorage: SourceInfoStorage? = null,
             headerInjector: HeaderInjector? = null) {
    val cacheRoot: File
    val fileNameGenerator: FileNameGenerator
    val diskUsage: DiskUsage
    val sourceInfoStorage: SourceInfoStorage
    val headerInjector: HeaderInjector

    init {
        if (cacheRoot == null) {
            this.cacheRoot = obtainCacheRoot()
        } else {
            this.cacheRoot = cacheRoot
        }
        if (fileNameGenerator == null) {
            this.fileNameGenerator = DefaultFileNameGenerator()
        } else {
            this.fileNameGenerator = fileNameGenerator
        }
        if (diskUsage == null) {
            this.diskUsage = UnlimitedDiskUsage()
        } else {
            this.diskUsage = diskUsage
        }
        if (sourceInfoStorage == null) {
            this.sourceInfoStorage = DatabaseSourceInfoStorage(ContextUtil.getApp())
        } else {
            this.sourceInfoStorage = sourceInfoStorage
        }
        if (headerInjector == null) {
            this.headerInjector = DefaultHeadersInjector()
        } else {
            this.headerInjector = headerInjector
        }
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

    fun generateCacheFile(url: String): File {
        return File(cacheRoot, fileNameGenerator.generate(url))
    }

    companion object{
        private const val DEFAULT_MAX_SIZE = (512 * 1024 * 1024).toLong()
    }

}
