package com.goog.libcache.model

class CloseRange(val start: Long, val end: Long) {
    override fun toString(): String {
        return "[$start..$end]"
    }
}