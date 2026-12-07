package com.sonu.dd.core.network

import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.io.IOException
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.SocketAddress
import java.net.URI

/**
 * Live, process-wide network settings. Updated from DataStore by [com.sonu.dd.DDApplication]
 * so the single shared OkHttpClient never needs to be rebuilt.
 */
object NetworkConfig {
    @Volatile var secureDns: Boolean = true
    @Volatile var proxyEnabled: Boolean = false
    @Volatile var proxyHost: String = ""
    @Volatile var proxyPort: Int = 1080
    /** 0 = HTTP, 1 = SOCKS5 */
    @Volatile var proxyType: Int = 0

    const val USER_AGENT =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0 Mobile Safari/537.36"

    fun currentProxy(): Proxy {
        if (!proxyEnabled || proxyHost.isBlank()) return Proxy.NO_PROXY
        val type = if (proxyType == 1) Proxy.Type.SOCKS else Proxy.Type.HTTP
        return Proxy(type, InetSocketAddress.createUnresolved(proxyHost, proxyPort))
    }
}

/** Uses the user's proxy (if any) for every request. */
class DynamicProxySelector : ProxySelector() {
    override fun select(uri: URI?): List<Proxy> = listOf(NetworkConfig.currentProxy())
    override fun connectFailed(uri: URI?, sa: SocketAddress?, ioe: IOException?) = Unit
}

/**
 * DNS that prefers DNS-over-HTTPS (Cloudflare, then Google) to get around ISP DNS
 * blocking, falling back to the system resolver. Free, no account required.
 */
class SmartDns(bootstrapClient: OkHttpClient) : Dns {
    private val cloudflare = DnsOverHttps.Builder()
        .client(bootstrapClient)
        .url("https://cloudflare-dns.com/dns-query".toHttpUrl())
        .bootstrapDnsHosts(
            InetAddress.getByName("1.1.1.1"),
            InetAddress.getByName("1.0.0.1"),
        )
        .includeIPv6(false)
        .build()

    private val google = DnsOverHttps.Builder()
        .client(bootstrapClient)
        .url("https://dns.google/dns-query".toHttpUrl())
        .bootstrapDnsHosts(
            InetAddress.getByName("8.8.8.8"),
            InetAddress.getByName("8.8.4.4"),
        )
        .includeIPv6(false)
        .build()

    override fun lookup(hostname: String): List<InetAddress> {
        if (!NetworkConfig.secureDns || NetworkConfig.proxyEnabled) return Dns.SYSTEM.lookup(hostname)
        for (resolver in listOf(cloudflare, google)) {
            try {
                val result = resolver.lookup(hostname)
                if (result.isNotEmpty()) return result
            } catch (_: Exception) {
                // try the next resolver
            }
        }
        return Dns.SYSTEM.lookup(hostname)
    }
}
