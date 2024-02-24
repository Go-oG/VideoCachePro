package com.goog.libcache.cache

import com.goog.libcache.ProxyEnv
import com.goog.libcache.model.RangeSet2
import com.goog.libcache.utils.NormalUtil
import com.google.common.collect.Range
import com.google.common.collect.TreeRangeSet

class RangeFile(val url: String, val env: ProxyEnv) {

    private val urlMD5 = NormalUtil.computeMD5(url)

    private val helper: ProxyCacheRangeHelper = ProxyCacheRangeHelper(env.context)

    private val range = RangeSet2()

    init {
        for (item in helper.queryAll(urlMD5)) {
            range.addClosed(item.lowerEndpoint(),item.upperEndpoint())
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
    fun getRanges(): Set<Range<Long>> {
        return range.getRanges()
    }

    fun complement(): Set<Range<Long>> {
        return range.complement()
    }

    fun contains(offset: Long): Boolean {
        return range.contains(offset)
    }

    fun containsRange(range: Range<Long>): Boolean {
        return this.range.containsRange(range)
    }

    fun rangeContaining(offset: Long): Range<Long>? {
        return range.rangeContaining(offset)
    }

}