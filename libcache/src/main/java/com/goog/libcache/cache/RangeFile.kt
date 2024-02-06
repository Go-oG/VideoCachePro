package com.goog.libcache.cache

import com.google.common.collect.BoundType
import com.google.common.collect.Range
import com.google.common.collect.TreeRangeSet
import java.io.File
import java.io.FileReader
import java.io.FileWriter
import java.lang.StringBuilder

class RangeFile(val infoFile: File) {

    private val range = TreeRangeSet.create<Long>()

    init {
        parse()
    }

    private fun parse() {
        if (!infoFile.exists()) {
            return
        }
        val render = FileReader(infoFile)
        val lines = render.readLines()
        for (item in lines) {
            if (item.isBlank()) {
                continue
            }
            val sp = item.split("-")
            try {
                if (sp.size == 1) {
                    val v = sp[0].toLongOrNull() ?: -1
                    if (v >= 0) {
                        range.add(Range.closed(v, v))
                    }
                } else {
                    val s = sp[0].trim().toLong()
                    val e = sp[1].trim().toLong()
                    range.add(Range.closed(s, e))
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun close() {
        flush()
    }

    fun flush() {
        val builder = StringBuilder()
        for (item in getRanges()) {
            var s = item.lowerEndpoint()
            if (item.lowerBoundType() == BoundType.OPEN) {
                s += 1
            }
            var e = item.upperEndpoint()
            if (item.upperBoundType() == BoundType.OPEN) {
                e -= 1
            }
            builder.append(s).append("-").append(e).append("\n")
        }

        try {
            if (!infoFile.exists()) {
                infoFile.createNewFile()
            }
            val writer = FileWriter(infoFile)
            writer.write(builder.toString())
            writer.flush()
        } catch (e: Exception) {
            e.printStackTrace()
        }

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
        range.add(Range.closed(start, end))
    }

    fun getRanges(): Set<Range<Long>> {
        return range.asRanges()
    }

    fun complement(): Set<Range<Long>> {
        return range.complement().asRanges()
    }

    fun contains(offset: Long): Boolean {
        return range.contains(offset)
    }

    fun containsRange(range: Range<Long>): Boolean {
        return this.range.encloses(range)
    }

    fun rangeContaining(offset: Long): Range<Long>? {
        return range.rangeContaining(offset)
    }



}