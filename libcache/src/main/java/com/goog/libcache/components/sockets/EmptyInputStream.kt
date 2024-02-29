package com.goog.libcache.components.sockets

import java.io.InputStream
import java.io.OutputStream

class EmptyInputStream : InputStream() {
    override fun read(): Int {
        return -1
    }

    override fun read(b: ByteArray?): Int {
        return -1
    }

    override fun read(b: ByteArray?, off: Int, len: Int): Int {
       return -1
    }

    override fun close() {

    }

    override fun skip(n: Long): Long {
        return -1
    }

    override fun available(): Int {
        return 0
    }

    override fun mark(readlimit: Int) {

    }

    override fun reset() {

    }

    override fun markSupported(): Boolean {
        return false
    }

}