package com.goog.libcache.cache

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.model.CloseRange
import com.goog.libcache.model.RangeSet
import com.goog.libcache.utils.SQLUtil
import com.goog.libcache.utils.md5
open class RangeFile(val uri: Uri, val context: ProxyContext) {

    private val urlMD5 = uri.toString().md5()

    private val helper: ProxyCacheRangeHelper = ProxyCacheRangeHelper()

    private val range = RangeSet()

    init {
        for (item in helper.queryAll(urlMD5)) {
            range.addRange(item)
        }
    }

    @Synchronized
    fun close() {
        flush()
    }

    @Synchronized
    fun flush() {
        SQLUtil.runInTransaction {
            helper.deleteAll(urlMD5)
            helper.insertAll(urlMD5, getRanges())
        }
    }

    fun addOpen(start: Long, end: Long) {
        addClosed(start + 1, end - 1)
    }

    fun addClosedOpen(start: Long, end: Long) {
        addClosed(start, end - 1)
    }

    fun addOpenClosed(start: Long, end: Long) {
        addClosed(start + 1, end)
    }

    @Synchronized
    fun addClosed(start: Long, end: Long) {
        range.addClosed(start, end)
    }

    @Synchronized
    fun getRanges(): List<CloseRange> {
        return range.getRanges()
    }

    @Synchronized
    fun contains(offset: Long): Boolean {
        return range.contains(offset)
    }

    @Synchronized
    fun containsRange(range: CloseRange): Boolean {
        return this.range.contains(range)
    }

    @Synchronized
    fun rangeContaining(offset: Long): CloseRange? {
        return range.getOffsetRange(offset)
    }

}
