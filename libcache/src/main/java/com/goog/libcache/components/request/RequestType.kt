package com.goog.libcache.components.request

///标识请求类型
enum class RequestType {
    //未知
    UNKNOWN,
    //标识普通的Http请求
    HTTP,
    HLS,
    DASH,
    SS,
    RTMP,
    RTSP;
}