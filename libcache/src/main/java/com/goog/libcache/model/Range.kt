package com.goog.libcache.model

import java.util.Objects

class Range private constructor(val lower: Long, val lowerType: BoundType,
    val upper: Long, val upperType: BoundType) {

    fun lowerClose(): Long {
        if (lowerType == BoundType.CLOSE) {
            return lower
        }
        return lower + 1
    }

    fun upperClose(): Long {
        if (upperType == BoundType.CLOSE) {
            return upper
        }
        return upper - 1
    }

    fun include(other: Range): Boolean {
        return includeClose(other.lowerClose(),other.upperClose())
    }

    fun includeClose(lower: Long, upper: Long): Boolean {
        val cs = lowerClose()
        val ce = upperClose()
        return cs <= lower && upper <= ce
    }

    fun include(other: Long): Boolean {
        val cs = lowerClose()
        val ce = upperClose()
        return other in cs..ce
    }

    fun isClosed(): Boolean {
        return upperType == BoundType.CLOSE && lowerType == BoundType.CLOSE
    }
    fun isOpened(): Boolean {
        return upperType == BoundType.OPEN && lowerType == BoundType.OPEN
    }

    override fun toString(): String {
        return "[${lowerClose()}..${upperClose()}]"
    }

    override fun equals(other: Any?): Boolean {
        return other is Range && other.lowerClose() == lowerClose() && other.upperClose() == upperClose()
    }

    override fun hashCode(): Int {
        val ss = lowerClose()
        val ee = upperClose()
        return Objects.hash(ss, ee)
    }

    companion object {

        fun openClose(start: Long, end: Long): Range {
            return Range(start, BoundType.OPEN, end, BoundType.CLOSE)
        }

        fun opened(start: Long, end: Long): Range {
            return Range(start, BoundType.OPEN, end, BoundType.OPEN)
        }

        fun closeOpen(start: Long, end: Long): Range {
            return Range(start, BoundType.CLOSE, end, BoundType.OPEN)
        }

        fun closed(start: Long, end: Long): Range {
            return Range(start, BoundType.CLOSE, end, BoundType.CLOSE)
        }
    }

    enum class BoundType {
        OPEN,
        CLOSE
    }

}