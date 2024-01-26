package com.goog.libcache.diskusage

import java.io.File

interface DiskUsage {

    fun touch(file: File)
}
