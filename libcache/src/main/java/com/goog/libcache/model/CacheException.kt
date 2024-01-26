package com.goog.libcache.model

open class CacheException : Exception {

    constructor(message: String?) : super(message)

    constructor(message: String?, cause: Throwable?) : super(message, cause)

    constructor(cause: Throwable?) : super("No explanation error", cause)
}
