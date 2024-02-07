package com.goog.libcache.cache

import com.goog.libcache.utils.ContextUtil
import com.goog.libcache.utils.NormalUtil
import com.google.common.collect.Range
import com.google.common.collect.TreeRangeSet

class RangeFile(val url: String) {

    private val urlMD5 = NormalUtil.computeMD5(url)
    private val helper: ProxyCacheRangeHelper = ProxyCacheRangeHelper(ContextUtil.getApp())
    private val range = TreeRangeSet.create<Long>()

    init {
        for (item in helper.queryAll(urlMD5)) {
            range.add(item)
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
        range.add(Range.closed(start, end))
    }

    @Synchronized
    fun getRanges(): Set<Range<Long>> {
        return range.asRanges()
    }

    fun complement(): Set<Range<Long>> {
        return range.complement().asRanges()
    }

    fun contains(offset: Long): Boolean {
        return range.contains(offset)
    }

    fun containsRange(range: Range<Long>): Boolean {
        return this.range.encloses(range)
    }

    fun rangeContaining(offset: Long): Range<Long>? {
        return range.rangeContaining(offset)
    }

}