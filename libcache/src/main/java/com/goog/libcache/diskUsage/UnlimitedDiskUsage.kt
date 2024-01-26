package com.goog.libcache.diskUsage

import java.io.File
import java.io.IOException

class UnlimitedDiskUsage() : DiskUsage {

    override fun touch(file: File) {
    }
}
