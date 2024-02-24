package com.goog.libcache.model

import com.google.common.collect.DiscreteDomain
import com.google.common.collect.Range
import com.google.common.collect.TreeRangeSet

///对Guava RangeSet的封装
class RangeSet2 {

    private val rangeSet = TreeRangeSet.create<Long>()

    fun add(range: Range<Long>) {
        rangeSet.add(range.canonical(DiscreteDomain.longs()))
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

    fun addClosed(start: Long, end: Long) {
        val range = Range.closed(start, end).canonical(DiscreteDomain.longs())
        rangeSet.add(range)
    }

    fun remove(range: Range<Long>) {
        rangeSet.remove(range.canonical(DiscreteDomain.longs()))
    }


    fun getRanges(): Set<Range<Long>> {
        return rangeSet.asRanges()
    }

    fun complement(): Set<Range<Long>> {
        return rangeSet.complement().asRanges()
    }

    fun contains(offset: Long): Boolean {
        return rangeSet.contains(offset)
    }

    fun containsRange(range: Range<Long>): Boolean {
        return rangeSet.encloses(range)
    }

    fun rangeContaining(offset: Long): Range<Long>? {
        return rangeSet.rangeContaining(offset)
    }


}