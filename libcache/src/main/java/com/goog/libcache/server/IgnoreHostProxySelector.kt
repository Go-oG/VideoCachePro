package com.goog.libcache.server

import com.goog.libcache.PackagePrivate
import java.io.IOException
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

@PackagePrivate
 class IgnoreHostProxySelector(defaultProxySelector: ProxySelector?, hostToIgnore: String?, portToIgnore: Int) :
     ProxySelector() {
     private val defaultProxySelector: ProxySelector
     private val hostToIgnore: String
     private val portToIgnore: Int

     init {
         this.defaultProxySelector = checkNotNull(defaultProxySelector)
         this.hostToIgnore = checkNotNull(hostToIgnore)
         this.portToIgnore = portToIgnore
     }

    override fun select(uri: URI): List<Proxy> {
        val ignored = hostToIgnore == uri.host && portToIgnore == uri.port
        return if (ignored) NO_PROXY_LIST else defaultProxySelector.select(uri)
    }

    override fun connectFailed(uri: URI, address: SocketAddress, failure: IOException) {
        defaultProxySelector.connectFailed(uri, address, failure)
    }

    companion object {
        private val NO_PROXY_LIST = listOf(Proxy.NO_PROXY)
        fun install(hostToIgnore: String?, portToIgnore: Int) {
            val defaultProxySelector = getDefault()
            val ignoreHostProxySelector: ProxySelector =
                IgnoreHostProxySelector(defaultProxySelector, hostToIgnore, portToIgnore)
            setDefault(ignoreHostProxySelector)
        }
    }
}
