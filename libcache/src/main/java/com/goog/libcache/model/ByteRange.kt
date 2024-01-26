package com.goog.libcache.model

class ByteRange(val start: Long, val end: Long, val total: Long) {

    init {
        check(start >= 0)
    }

    fun buildRequestHeader(): Pair<String, String> {
        val builder = StringBuilder()
        builder.append("bytes=")
        builder.append(start)
        builder.append("-")
        if (end > 0 && end > start) {
            if (total in 1..<end && total > start) {
                builder.append(total)
            } else {
                builder.append(end)
            }
        } else {
            if (total > start && total > 0) {
                builder.append(total)
            }
        }
        return Pair("Range", builder.toString())
    }

    fun buildResponseHeader(): Pair<String, String> {
        val builder = StringBuilder()
        ///注意这里是有一个空格的
        builder.append("bytes ")
        if (start in 0..<end) {
            builder.append(start)
            builder.append("-")
            builder.append(end)
        } else {
            builder.append("*")
        }
        builder.append("/")
        if (total >= end && total >= start) {
            builder.append(total)
        } else {
            builder.append("*")
        }
        return Pair("Content-Range", builder.toString())
    }

    override fun toString(): String {
        return "$start-$end/$total"
    }
}
