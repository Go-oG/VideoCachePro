package com.goog.libcache.source

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.model.CloseRange
import com.goog.libcache.model.SourceInfo
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap

///代表一个可供下载的http资源片段
open class DefaultSource(uri: Uri, env: ProxyContext) : Source(uri, env) {
    protected var stopFlag = false

    protected var sourceInfo: SourceInfo = env.sourceInfoProvider.getInfo(uri, env)

    private val segmentSet = Collections.newSetFromMap(ConcurrentHashMap<SourceSegment, Boolean>())

    override fun open(start: Long, end: Long): SourceSegment {
        val segment = SourceSegment(context.netClient, uri, CloseRange(start, end))
        segmentSet.add(segment)
        segment.open()
        return segment
    }

    override fun close() {
        stopFlag = true
        for(item in segmentSet){
            item.close()
        }
        segmentSet.clear()
    }

    override fun getInfo(): SourceInfo = sourceInfo

    override fun toString(): String {
        return "{sourceInfo='$sourceInfo}"
    }

}