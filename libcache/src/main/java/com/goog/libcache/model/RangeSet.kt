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

    fun addAll(ranges: Iterable<Range<Long>>) {
        for (item in ranges) {
            treeRange.add(item.canonical(DiscreteDomain.longs()))
        }
    }

    fun addRange(range: Range<Long>){
        treeRange.add(range.canonical(DiscreteDomain.longs()))
    }

    fun remove(offset: Long) {
        treeRange.remove(Range.closed(offset, offset))
    }

    fun removeRange(range: Range<Long>) {
        treeRange.remove(range)
    }

    fun removeAll() {
        treeRange = TreeRangeSet.create()
    }

    fun contains(offset: Long): Boolean {
        return treeRange.contains(offset)
    }

    fun contains(range: Range<Long>): Boolean {
        return treeRange.encloses(range)
    }

    fun isEmpty(): Boolean {
        return treeRange.isEmpty
    }

    fun getOffsetRange(offset: Long): Range<Long>? {
        return treeRange.rangeContaining(offset)
    }

    fun getRanges(): List<Range<Long>> {
        return treeRange.asRanges().toMutableList().sortedBy {
            it.lowerEndpoint()
        }
    }

    fun getRevertRanges(): List<Range<Long>> {
        return treeRange.complement().asRanges().toMutableList().sortedBy { it.lowerEndpoint() }
    }

    override fun toString(): String {
        return "RangeSet\n${getRanges()}"
    }
}