package com.goog.libcache.model
import java.io.InputStream

class HttpResponseBody(val contentType:String?,val contentLength:Long,val inputStream: InputStream)