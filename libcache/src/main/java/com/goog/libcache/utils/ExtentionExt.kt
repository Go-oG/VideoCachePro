package com.goog.libcache.utils

import com.google.common.collect.BoundType
import com.google.common.collect.Range


fun Range<Long>.lowerClose():Long{
    var v=this.lowerEndpoint()
    if(this.lowerBoundType()==BoundType.OPEN){
        v+=1
    }
    return  v
}

fun Range<Long>.upperClose():Long{
    var v=this.upperEndpoint()
    if(this.upperBoundType()==BoundType.OPEN){
        v-=1
    }
    return  v
}