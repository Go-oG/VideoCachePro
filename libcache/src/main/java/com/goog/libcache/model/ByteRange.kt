package com.goog.libcache.model

class ByteRange(val start: Long, val end: Long, val total: Long) {

    init {
        check(start >= 0)
    }

    override fun toString(): String {
        return "$start-$end/$total"
    }

}
