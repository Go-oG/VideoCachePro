package com.goog.libcache.diskusage

import java.io.File

interface DiskUsage {

    fun touch(rootDir: File,file: File)

    ///整理项目
    fun collate(rootDir:File)
}
