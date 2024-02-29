package com.goog.libcache.components.request

///标识请求类型
enum class RequestType {
    UNKNOWN,

    //标识普通的Http请求
    NORMAL,

    HLS,
    DASH,
    RTSP,
    RTMP,
    SS;
}