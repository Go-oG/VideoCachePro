package com.goog.libcache.handler

import android.net.Uri
import com.goog.libcache.ProxyContext
import com.goog.libcache.net.LocalRequest
import java.net.Socket

/**
 * RequestHandlerFactory工厂类,负责处理相应的请求
 */
interface RequestHandlerFactory {

    /**
     * 给定一个原始请求地址和本地代理端口
     * 生成一个代理地址，如果当前对象无法处理该请求则返回 null
     */
    fun obtainProxyUrl(context: ProxyContext,rawUri: Uri, port: Int,allowUseCache:Boolean): Uri?

    /**
     * 解析给定的Socket请求为LocalRequest,如果无法解析请返回null
     */
    fun parseSocketRequest(socket: Socket, lines:List<String>,body:ByteArray): LocalRequest?

    /**
     *创建一个请求处理者，该请求者必须能处理给定的LocalRequest
     */
    fun createRequestHandler(context: ProxyContext, request: LocalRequest): RequestHandler?

}