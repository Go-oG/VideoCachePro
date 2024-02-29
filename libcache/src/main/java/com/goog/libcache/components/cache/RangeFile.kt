package com.goog.libcache.components.cache

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.model.RangeSet
import com.goog.libcache.utils.NormalUtil
import com.google.common.collect.Range

open class RangeFile(val uri: Uri, val context: ProxyContext) {

    private val urlMD5 = NormalUtil.computeMD5(uri.toString())

    private val helper: ProxyCacheRangeHelper = ProxyCacheRangeHelper(context.context)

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
        helper.deleteAll(urlMD5)
        helper.insertAll(urlMD5, getRanges())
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
    fun getRanges(): List<Range<Long>> {
        return range.getRanges()
    }


//    fun complement(): Set<Range> {
//        return range.complement()
//    }

    fun contains(offset: Long): Boolean {
        return range.contains(offset)
    }

    fun containsRange(range: Range<Long>): Boolean {
        return this.range.contains(range)
    }

    fun rangeContaining(offset: Long): Range<Long>? {
        return range.getOffsetRange(offset)
    }

}