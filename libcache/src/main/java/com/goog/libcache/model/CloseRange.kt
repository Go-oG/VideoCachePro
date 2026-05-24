package com.goog.libcache.model

import com.google.common.collect.BoundType
import com.google.common.collect.DiscreteDomain
import com.google.common.collect.Range

class CloseRange(val start: Long, val end: Long) {
    companion object {
        fun fromRange(range: Range<Long>): CloseRange {
            var left = range.lowerEndpoint()
            var right = range.upperEndpoint()
            if (range.lowerBoundType() == BoundType.OPEN) {
                left += 1
            }
            if (range.upperBoundType() == BoundType.OPEN) {
                right -= 1
            }
            if (right < left) {
                right = left
            }
            return CloseRange(left, right)

        }
    }

    override fun toString(): String {
        return "[$start..$end]"
    }

    fun toRange(): Range<Long> {
        return Range.closed<Long>(start, end).canonical(DiscreteDomain.longs())
    }


}