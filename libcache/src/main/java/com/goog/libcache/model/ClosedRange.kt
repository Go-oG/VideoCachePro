package com.goog.libcache.model

///都是闭区间的范围
class ClosedRange(val start: Long, val end: Long) {
    init {
        check(start in 0..end)
    }
}
