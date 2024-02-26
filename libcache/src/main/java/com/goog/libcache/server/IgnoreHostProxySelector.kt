package com.goog.libcache.server

import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

 class IgnoreHostProxySelector(val proxySelector: ProxySelector, val hostToIgnore: String, val portToIgnore: Int) :
     ProxySelector() {

     override fun select(uri: URI): List<Proxy> {
         val ignored = hostToIgnore == uri.host && portToIgnore == uri.port
         return if (ignored) NO_PROXY_LIST else proxySelector.select(uri)
     }

     override fun connectFailed(uri: URI, address: SocketAddress, failure: IOException) {
         proxySelector.connectFailed(uri, address, failure)
     }

    companion object {
        private val NO_PROXY_LIST = listOf(Proxy.NO_PROXY)
        fun install(hostToIgnore: String, portToIgnore: Int) {
            val defaultProxySelector = getDefault()
            val ignoreHostProxySelector: ProxySelector =
                IgnoreHostProxySelector(defaultProxySelector, hostToIgnore, portToIgnore)
            setDefault(ignoreHostProxySelector)
        }
    }
}
