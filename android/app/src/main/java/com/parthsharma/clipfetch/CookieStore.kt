package com.parthsharma.clipfetch

import android.content.Context
import android.webkit.CookieManager
import java.io.File

/**
 * Private on-device Netscape cookie store (stored ONLY in app internal filesDir/cookies.txt).
 * Enables:
 *  - Instagram Stories & login-gated Reels (via authenticated IG sessionid cookie)
 *  - YouTube bot-check bypass ("Sign in to confirm you're not a bot")
 */
object CookieStore {
    private const val FILE_NAME = "cookies.txt"

    data class NetscapeCookie(
        val domain: String,
        val includeSubdomains: Boolean,
        val path: String,
        val secure: Boolean,
        val expiry: Long,
        val name: String,
        val value: String
    ) {
        fun toLine(): String =
            "$domain\t${if (includeSubdomains) "TRUE" else "FALSE"}\t$path\t${if (secure) "TRUE" else "FALSE"}\t$expiry\t$name\t$value"
    }

    fun getFile(context: Context): File = File(context.filesDir, FILE_NAME)

    fun hasCookiesFile(context: Context): Boolean {
        val f = getFile(context)
        return f.exists() && f.length() > 16L
    }

    private fun readAll(context: Context): MutableList<NetscapeCookie> {
        val f = getFile(context)
        if (!f.exists()) return mutableListOf()
        val out = mutableListOf<NetscapeCookie>()
        try {
            f.forEachLine { raw ->
                val line = raw.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEachLine
                val parts = line.split("\t")
                if (parts.size >= 7) {
                    out.add(
                        NetscapeCookie(
                            domain = parts[0],
                            includeSubdomains = parts[1].equals("TRUE", ignoreCase = true),
                            path = parts[2].ifBlank { "/" },
                            secure = parts[3].equals("TRUE", ignoreCase = true),
                            expiry = parts[4].toLongOrNull() ?: 0L,
                            name = parts[5],
                            value = parts[6]
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        return out
    }

    private fun writeAll(context: Context, list: List<NetscapeCookie>) {
        val f = getFile(context)
        if (list.isEmpty()) {
            if (f.exists()) f.delete()
            return
        }
        val sb = StringBuilder("# Netscape HTTP Cookie File\n# ClipFetch private local store\n\n")
        list.forEach { sb.append(it.toLine()).append('\n') }
        f.writeText(sb.toString())
    }

    /**
     * Merges cookies from Android WebView CookieManager for a domain (e.g. .instagram.com or .youtube.com)
     * into cookies.txt without wiping other platforms' cookies.
     */
    fun captureFromWebView(context: Context, urls: List<String>, targetDomain: String): Int {
        val cm = CookieManager.getInstance()
        try { cm.flush() } catch (_: Exception) {}

        val nowSec = (System.currentTimeMillis() / 1000L) + 86400L * 180L // 6 months
        val domainKey = targetDomain.trimStart('.').lowercase()
        val existing = readAll(context).filterNot {
            it.domain.trimStart('.').lowercase().endsWith(domainKey)
        }.toMutableList()

        val addedMap = linkedMapOf<String, NetscapeCookie>()
        for (u in urls) {
            val header = try { cm.getCookie(u).orEmpty() } catch (_: Exception) { "" }
            if (header.isBlank()) continue
            header.split(";").forEach { pair ->
                val idx = pair.indexOf('=')
                if (idx <= 0) return@forEach
                val name = pair.substring(0, idx).trim()
                val value = pair.substring(idx + 1).trim()
                if (name.isBlank()) return@forEach
                addedMap[name] = NetscapeCookie(
                    domain = if (targetDomain.startsWith(".")) targetDomain else ".$targetDomain",
                    includeSubdomains = true,
                    path = "/",
                    secure = true,
                    expiry = nowSec,
                    name = name,
                    value = value
                )
            }
        }
        if (addedMap.isEmpty()) return 0
        existing.addAll(addedMap.values)
        writeAll(context, existing)
        return addedMap.size
    }

    fun getCookieHeader(context: Context, domainSuffix: String): String {
        val key = domainSuffix.trimStart('.').lowercase()
        val matched = readAll(context).filter {
            val d = it.domain.trimStart('.').lowercase()
            d == key || d.endsWith(".$key")
        }
        if (matched.isEmpty()) return ""
        return matched.joinToString("; ") { "${it.name}=${it.value}" }
    }

    fun getCookieValue(context: Context, domainSuffix: String, cookieName: String): String {
        val key = domainSuffix.trimStart('.').lowercase()
        return readAll(context).firstOrNull {
            val d = it.domain.trimStart('.').lowercase()
            (d == key || d.endsWith(".$key")) && it.name == cookieName
        }?.value.orEmpty()
    }

    fun isInstagramLoggedIn(context: Context): Boolean =
        getCookieValue(context, "instagram.com", "sessionid").isNotBlank()

    fun isYouTubeLoggedIn(context: Context): Boolean =
        getCookieValue(context, "youtube.com", "LOGIN_INFO").isNotBlank() ||
            getCookieValue(context, "youtube.com", "SAPISID").isNotBlank() ||
            getCookieValue(context, "youtube.com", "__Secure-3PSID").isNotBlank() ||
            getCookieValue(context, "google.com", "SAPISID").isNotBlank()

    fun isFacebookLoggedIn(context: Context): Boolean =
        getCookieValue(context, "facebook.com", "c_user").isNotBlank() ||
            getCookieValue(context, "facebook.com", "xs").isNotBlank()

    fun isSnapchatLoggedIn(context: Context): Boolean =
        getCookieValue(context, "snapchat.com", "__Host-sc-a-session").isNotBlank() ||
            getCookieValue(context, "snapchat.com", "sc-a-session").isNotBlank() ||
            getCookieValue(context, "snapchat.com", "sc-a-nonce").isNotBlank() ||
            getCookieValue(context, "snapchat.com", "sc_at").isNotBlank() ||
            getCookieValue(context, "snapchat.com", "session").isNotBlank() ||
            getCookieValue(context, "snapchat.com", "u_sclid").isNotBlank()

    fun importRawNetscape(context: Context, text: String): Int {
        val parsed = mutableListOf<NetscapeCookie>()
        text.lineSequence().forEach { raw ->
            val line = raw.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val parts = line.split("\t")
            if (parts.size >= 7 && parts[5].isNotBlank()) {
                parsed.add(
                    NetscapeCookie(
                        domain = parts[0],
                        includeSubdomains = parts[1].equals("TRUE", ignoreCase = true),
                        path = parts[2].ifBlank { "/" },
                        secure = parts[3].equals("TRUE", ignoreCase = true),
                        expiry = parts[4].toLongOrNull() ?: 0L,
                        name = parts[5],
                        value = parts[6]
                    )
                )
            }
        }
        if (parsed.isEmpty()) return 0
        writeAll(context, parsed)
        return parsed.size
    }

    fun clearDomain(context: Context, domainSuffix: String) {
        val key = domainSuffix.trimStart('.').lowercase()
        val remaining = readAll(context).filterNot {
            val d = it.domain.trimStart('.').lowercase()
            d == key || d.endsWith(".$key")
        }
        writeAll(context, remaining)
    }

    fun clearAll(context: Context) {
        val f = getFile(context)
        if (f.exists()) f.delete()
        try {
            CookieManager.getInstance().removeAllCookies(null)
            CookieManager.getInstance().flush()
        } catch (_: Exception) {
        }
    }
}
