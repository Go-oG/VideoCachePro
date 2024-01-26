package com.goog.libcache.diskusage

import java.io.File

class UnlimitedDiskUsage() : DiskUsage {

    override fun touch(file: File) {
    }
}
