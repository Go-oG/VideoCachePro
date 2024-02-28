package com.goog.libcache.model

import java.lang.IllegalStateException

class RangeSet {

    private var rangeList: MutableList<Range> = mutableListOf()

    fun add(offset: Long) {
        add(Range.closeOpen(offset, offset + 1))
    }

    fun add(range: Range) {
        addInner(range, true)
    }

    private fun addInner(range: Range, collate: Boolean) {
        if (rangeList.isEmpty()) {
            rangeList.add(range)
            return
        }

        val index = computeInsertIndex(range)
        if (index == -1) {
            return
        }
        this.rangeList.add(index, range)
        if (collate) {
            collate()
        }
    }

    fun addAll(ranges: Iterable<Range>) {
        for (item in ranges) {
            addInner(item, false)
        }
        collate()
    }

    fun remove(offset: Long) {
        if (rangeList.isEmpty()) {
            return
        }
        remove(Range.closeOpen(offset, offset + 1))
        collate()
    }

    fun remove(range: Range) {
        if (rangeList.isEmpty()) {
            return
        }
        val list = mutableListOf<Range>()
        for (item in rangeList) {
            if (item.upperClose() < range.lowerClose()) {
                list.add(item)
                continue
            }
            if (item.lowerClose() > range.upperClose()) {
                list.add(item)
                continue
            }

            val s1 = item.lower
            val e1 = range.lower
            if (s1 == e1) {
                list.add(Range.opened(s1, e1))
            } else {
                list.add(Range.closeOpen(s1, e1))
            }

            if (range.upperClose() < item.upperClose()) {
                val s2 = range.upperClose() + 1
                val e2 = item.upperClose()
                list.add(Range.closed(s2, e2))
            }
        }
        rangeList = list
        collate()
    }

    fun removeAll() {
        rangeList = mutableListOf()
    }

    fun contains(offset: Long): Boolean {
        for (item in rangeList) {
            if (item.include(offset)) {
                return true
            }
            if (item.lowerClose() >= offset) {
                return false
            }
        }
        return false
    }

    fun contains(range: Range): Boolean {
        for (item in rangeList) {
            if (item.include(range)) {
                return true
            }
            if (item.lowerClose() >= range.upperClose()) {
                return false
            }
        }
        return false
    }

    fun size():Int=rangeList.size

    fun isEmpty(): Boolean {
        return rangeList.isEmpty()
    }

    fun getOffsetRange(offset: Long): Range? {
        if (rangeList.isEmpty()) {
            return null
        }
        if (rangeList.size == 1) {
            if (rangeList.first().include(offset)) {
                return rangeList.first()
            }
        }

        var left = 0
        var right = rangeList.size
        while (left < right) {
            val center = (right - left) / 2
            val item = rangeList[center]
            if (item.include(offset)) {
                return item
            }
            if (right - left <= 1) {
                return null
            }
            if (item.lowerClose() > offset) {
                right = center
            }
            if (item.upperClose() < offset) {
                left = center
            }
        }
        return null
    }

    fun getRanges(): List<Range> {
        return rangeList
    }

    fun getRevertRanges(): List<Range> {
        val list = mutableListOf<Range>()
        if (rangeList.size <= 1) {
            return list
        }
        var preOffset: Long? = null
        for (item in rangeList) {
            if (preOffset != null) {
                val ss = item.lowerClose() - 1
                if (ss < preOffset) {
                    throw IllegalStateException()
                }
                list.add(Range.closed(preOffset, ss))
            }
            preOffset = item.upperClose() + 1
        }
        return list
    }

    ///整理并合并
    private fun collate() {
        var preRange: Range? = null
        val list = mutableListOf<Range>()
        for (next in rangeList) {
            if (preRange == null) {
                preRange = next
                continue
            }
            if (preRange.include(next)) {
                continue
            }

            if (next.lowerClose() > preRange.upperClose() + 1) {
                list.add(preRange)
                preRange = next
                continue
            }

            if (next.upperClose() >= preRange.upperClose()) {
                preRange = Range.closed(preRange.lowerClose(), next.upperClose())
            }
        }
        if (preRange != null) {
            list.add(preRange)
        }
        this.rangeList = list
    }

    /**
     *计算插入位置
     * 如果返回-1则不执行任何操作(表示已有对应范围存在)
     */
    private fun computeInsertIndex(range: Range): Int {
        if (rangeList.isEmpty()) {
            return 0
        }

        val lower = range.lowerClose()
        val upper = range.upperClose()

        if (rangeList.size == 1) {
            val first = rangeList.first()
            if (first.include(range)) {
                return -1
            }

            val firstVal = first.lowerClose()
            if (lower > firstVal) {
                return 1
            }
            if (lower < firstVal) {
                return 0
            }
            if (first.upperClose() > upper) {
                return 0
            }
            return 1
        }
        var left = 0
        var right = rangeList.size - 1
        while (left < right) {
            val m = left + (right - left) / 2
            val center = rangeList[m]
            if (center.includeClose(lower, upper)) {
                return -1
            }
            if ((right - left) <= 1) {
                if (rangeList[left].includeClose(lower, upper)) {
                    return -1
                }
                if (rangeList[right].includeClose(lower, upper)) {
                    return -1
                }
                if (lower < rangeList[left].lowerClose()) {
                    return left
                }
                if (lower < rangeList[right].lowerClose()) {
                    return right
                }
                return right + 1
            }
            if (lower >= center.lowerClose()) {
                val nextIndex = m + 1
                if (nextIndex < rangeList.size) {
                    val next = rangeList[nextIndex]
                    if (next.includeClose(lower, upper)) {
                        return -1
                    }
                    if (lower <= next.lowerClose()) {
                        return nextIndex
                    }
                }
                left = m
            } else {
                right = m
            }
        }

        throw IllegalStateException("$range size:${size()}")
    }

    override fun toString(): String {
        return "RangeSet\n${getRanges()}"
    }
}