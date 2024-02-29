package com.goog.libcache.components.sockets

import java.io.OutputStream

class EmptyOutputStream : OutputStream() {
    override fun write(b: Int) {
    }

    override fun write(b: ByteArray?) {

    }

    override fun write(b: ByteArray?, off: Int, len: Int) {

    }

    override fun close() {

    }

    override fun flush() {

    }

}
