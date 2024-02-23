package com.goog.libcache.model

import java.lang.IllegalStateException

///应该都为闭区间
class RequestRange(val start: Long, val end: Long) {

    init {
        check(start >= 0)
    }

    fun isPartial(totalLength:Long):Boolean{
        if(totalLength<0||start>0){return true}
        if(end<0){
            return false
        }
        return end<totalLength
    }

    fun checkRange(){
        if(start !in 0..end){
            throw IllegalStateException()
        }
    }

    override fun toString(): String {
        return if (end > start) {
            "$start -> $end"
        } else {
            "$start -> +∞"
        }
    }


}