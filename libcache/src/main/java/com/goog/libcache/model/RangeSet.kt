package com.goog.libcache.model

import com.google.common.collect.DiscreteDomain
import com.google.common.collect.Range
import com.google.common.collect.TreeRangeSet

class RangeSet {
    private var treeRange = TreeRangeSet.create<Long>()

    fun add(offset: Long) {
        addClosed(offset, offset)
    }

    fun addOpens(lower: Long, upper: Long) {
        addClosed(lower + 1, upper - 1)
    }

    fun addOpenClose(lower: Long, upper: Long) {
        addClosed(lower + 1, upper)
    }

    fun addCloseOpen(lower: Long, upper: Long) {
        addClosed(lower, upper - 1)
    }

    fun addClosed(lower: Long, upper: Long) {
        treeRange.add(Range.closed(lower, upper).canonical(DiscreteDomain.longs()))
    }

    fun addAll(ranges: Iterable<CloseRange>) {
        for (item in ranges) {
            treeRange.add(item.toRange())
        }
    }

    fun addRange(range: CloseRange) {
        treeRange.add(range.toRange())
    }

    fun remove(offset: Long) {
        treeRange.remove(Range.closed(offset, offset))
    }

    fun removeRange(range: CloseRange) {
        treeRange.remove(range.toRange())
    }

    fun removeAll() {
        treeRange = TreeRangeSet.create()
    }

    fun contains(offset: Long): Boolean {
        return treeRange.contains(offset)
    }

    fun contains(range: CloseRange): Boolean {
        return treeRange.encloses(range.toRange())
    }

    fun isEmpty(): Boolean {
        return treeRange.isEmpty
    }

    fun getOffsetRange(offset: Long): CloseRange? {
        val res = treeRange.rangeContaining(offset)
        if (res == null) {
            return null
        }
        return CloseRange.fromRange(res)
    }

    fun getRanges(): List<CloseRange> {
        return treeRange.asRanges().map { CloseRange.fromRange(it) }.toMutableList().sortedBy {
                it.start
            }
    }

    fun getRevertRanges(): List<CloseRange> {
        return treeRange.complement().asRanges().map { CloseRange.fromRange(it) }.toMutableList().sortedBy { it.start }
    }

    override fun toString(): String {
        return "RangeSet\n${getRanges()}"
    }
}