package com.goog.libcache.diskUsage

import java.io.File
import java.io.IOException

interface DiskUsage {

    fun touch(file: File)
}
