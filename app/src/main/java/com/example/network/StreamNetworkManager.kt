package com.example.network

import android.net.Uri
import com.example.data.model.ChannelEntity
import com.example.data.model.NetworkSettings
import com.example.data.model.ProxyMode
import okhttp3.Dns
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

data class ResolvedStreamHeaders(
    val userAgent: String,
    val requestProperties: Map<String, String>,
    val profileLabel: String
)

object ChannelMatcher {
    private val parenSuffixRegex = Regex("""\s*[\[(][^)\]]*[\])]\s*""")
    private val qualityTokenRegex = Regex("""\b(uhd|fhd|hd|sd|4k|hevc|h\.?264|h\.?265|backup|mirror)\b""", RegexOption.IGNORE_CASE)
    private val whitespaceRegex = Regex("""\s+""")

    fun baseTvgId(tvgId: String?): String? {
        val raw = tvgId?.trim()?.takeIf { it.isNotBlank() } ?: return null
        return raw.substringBefore('@').lowercase()
    }

    fun normalizeName(name: String): String {
        return name
            .replace(parenSuffixRegex, " ")
            .replace(qualityTokenRegex, " ")
            .replace(Regex("""[^\p{L}\p{N}\s]"""), " ")
            .replace(whitespaceRegex, " ")
            .trim()
            .lowercase()
    }

    fun searchPrefix(name: String): String {
        val cleaned = name
            .replace(parenSuffixRegex, " ")
            .trim()
        return cleaned.split(" ").firstOrNull { it.isNotBlank() } ?: cleaned
    }

    fun isEquivalentChannel(source: ChannelEntity, candidate: ChannelEntity): Boolean {
        if (source.streamUrl == candidate.streamUrl) return false
        val srcId = baseTvgId(source.tvgId)
        val candId = baseTvgId(candidate.tvgId)
        if (srcId != null && candId != null && srcId == candId) {
            return true
        }
        val srcName = normalizeName(source.name)
        val candName = normalizeName(candidate.name)
        return srcName.isNotEmpty() && srcName == candName
    }
}

object StreamHeaderProfiles {
    private const val CHROME_ANDROID_UA =
        "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
    private const val VLC_PLAYER_UA = "VLC/3.0.20 LibVLC/3.0.20"

    const val PROFILE_COUNT = 3

    fun resolveHeaders(channel: ChannelEntity, profileIndex: Int): ResolvedStreamHeaders {
        val uri = runCatching { Uri.parse(channel.streamUrl) }.getOrNull()
        val hostOrigin = if (uri != null && !uri.scheme.isNullOrBlank() && !uri.host.isNullOrBlank()) {
            val portSuffix = if (uri.port > 0) ":${uri.port}" else ""
            "${uri.scheme}://${uri.host}$portSuffix"
        } else {
            null
        }

        return when (profileIndex) {
            1 -> {
                val props = buildMap {
                    val ref = channel.referrer?.takeIf { it.isNotBlank() }
                        ?: hostOrigin?.let { "$it/" }
                    if (!ref.isNullOrBlank()) put("Referer", ref)
                    if (!hostOrigin.isNullOrBlank()) put("Origin", hostOrigin)
                    put("Accept", "*/*")
                    put("Accept-Language", "fr-FR,fr;q=0.9,en-US;q=0.8,en;q=0.7")
                }
                ResolvedStreamHeaders(
                    userAgent = CHROME_ANDROID_UA,
                    requestProperties = props,
                    profileLabel = "Profil navigateur"
                )
            }

            2 -> {
                val props = buildMap {
                    put("Accept", "*/*")
                }
                ResolvedStreamHeaders(
                    userAgent = VLC_PLAYER_UA,
                    requestProperties = props,
                    profileLabel = "Profil lecteur TV"
                )
            }

            else -> {
                val props = buildMap {
                    if (!channel.referrer.isNullOrBlank()) {
                        put("Referer", channel.referrer)
                    }
                    put("Accept", "*/*")
                }
                ResolvedStreamHeaders(
                    userAgent = channel.userAgent?.takeIf { it.isNotBlank() } ?: "LibreTV/1.0 (Android)",
                    requestProperties = props,
                    profileLabel = "Profil source"
                )
            }
        }
    }
}

class SmartStreamDns(
    private val useSecureDns: Boolean,
    private val preferIpv4: Boolean
) : Dns {

    private data class CachedEntry(
        val addresses: List<InetAddress>,
        val expiresAtMs: Long
    )

    override fun lookup(hostname: String): List<InetAddress> {
        val trimmed = hostname.trim()
        // If hostname is already a literal IPv4/IPv6 address, delegate directly
        if (IPV4_REGEX.matches(trimmed) || trimmed.contains(':')) {
            return Dns.SYSTEM.lookup(trimmed)
        }

        val resolved = if (useSecureDns) {
            val cached = cache[trimmed]
            val now = System.currentTimeMillis()
            if (cached != null && now < cached.expiresAtMs) {
                cached.addresses
            } else {
                resolveViaDoh(trimmed)?.also { addrs ->
                    if (addrs.isNotEmpty()) {
                        if (cache.size > 256) cache.clear()
                        cache[trimmed] = CachedEntry(addrs, now + CACHE_TTL_MS)
                    }
                } ?: Dns.SYSTEM.lookup(trimmed)
            }
        } else {
            Dns.SYSTEM.lookup(trimmed)
        }

        return if (preferIpv4 && resolved.size > 1) {
            resolved.sortedBy { if (it is Inet4Address) 0 else 1 }
        } else {
            resolved
        }
    }

    private fun resolveViaDoh(hostname: String): List<InetAddress>? {
        val endpoints = listOf(
            "https://1.1.1.1/dns-query?name=$hostname&type=A",
            "https://8.8.8.8/resolve?name=$hostname&type=A"
        )
        for (url in endpoints) {
            val result = queryJsonDoh(url)
            if (!result.isNullOrEmpty()) return result
        }
        return null
    }

    private fun queryJsonDoh(url: String): List<InetAddress>? {
        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/dns-json")
                .build()
            bootstrapDohClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val bodyStr = response.body?.string() ?: return@use null
                val json = JSONObject(bodyStr)
                val answers = json.optJSONArray("Answer") ?: return@use null
                val ips = ArrayList<InetAddress>(answers.length())
                for (i in 0 until answers.length()) {
                    val item = answers.optJSONObject(i) ?: continue
                    val type = item.optInt("type", 0)
                    val data = item.optString("data", "").trim()
                    if ((type == 1 || type == 28) && (IPV4_REGEX.matches(data) || data.contains(':'))) {
                        runCatching { InetAddress.getByName(data) }.getOrNull()?.let { ips.add(it) }
                    }
                }
                ips.takeIf { it.isNotEmpty() }
            }
        }.getOrNull()
    }

    companion object {
        private const val CACHE_TTL_MS = 5 * 60 * 1000L
        private val IPV4_REGEX = Regex("""^\d{1,3}(\.\d{1,3}){3}$""")
        private val cache = ConcurrentHashMap<String, CachedEntry>()

        private val bootstrapDohClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(1500, TimeUnit.MILLISECONDS)
                .readTimeout(1500, TimeUnit.MILLISECONDS)
                .build()
        }
    }
}

object StreamNetworkClientFactory {
    fun createClient(settings: NetworkSettings): OkHttpClient {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .dns(
                SmartStreamDns(
                    useSecureDns = settings.useSecureDns,
                    preferIpv4 = settings.preferIpv4
                )
            )

        if (settings.isProxyActive) {
            val proxyType = when (settings.proxyMode) {
                ProxyMode.HTTP -> Proxy.Type.HTTP
                ProxyMode.SOCKS -> Proxy.Type.SOCKS
                ProxyMode.NONE -> Proxy.Type.DIRECT
            }
            if (proxyType != Proxy.Type.DIRECT) {
                builder.proxy(Proxy(proxyType, InetSocketAddress(settings.proxyHost.trim(), settings.proxyPort)))
            }
        }

        return builder.build()
    }
}
