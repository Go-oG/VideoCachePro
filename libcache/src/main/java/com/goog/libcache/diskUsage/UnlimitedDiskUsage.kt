package com.goog.libcache.diskUsage

import java.io.File
import java.io.IOException

class UnlimitedDiskUsage() : DiskUsage {
    @Throws(IOException::class)
    public override fun touch(file: File?) {
    }
}
