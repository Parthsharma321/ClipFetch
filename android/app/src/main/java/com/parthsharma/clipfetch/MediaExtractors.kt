package com.parthsharma.clipfetch

import android.util.Log
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

data class ChapterItem(
    val title: String,
    val startSec: Long,
    val endSec: Long
)

data class PhotoItem(
    val index: Int,
    val url: String,
    val width: Int = 0,
    val height: Int = 0,
    val ext: String = "jpg",
    val filesize: Long = 0L,
    val exactSize: Boolean = false
)

data class FormatInfo(
    val formatId: String,
    val ext: String,
    val kind: String, // "video+audio" | "video" | "audio"
    val width: Int,
    val height: Int,
    val fps: Int,
    val vcodec: String,
    val acodec: String,
    val protocol: String,
    val tbr: Double,
    val filesize: Long,
    val exactSize: Boolean,
    val url: String = "",
    val note: String = "",
    val httpHeaders: Map<String, String> = emptyMap()
)

data class StoryItem(
    val index: Int,
    val isVideo: Boolean,
    val url: String,
    val thumbUrl: String?,
    val width: Int,
    val height: Int,
    val durationSec: Long,
    val filesize: Long,
    val exactSize: Boolean,
    val vcodec: String = "avc1",
    val acodec: String = "mp4a",
    val httpHeaders: Map<String, String> = emptyMap(),
    val audioUrl: String? = null,
    val timestampSec: Long = 0L,
    val extraFormats: List<FormatInfo> = emptyList()
)

data class LoadedMedia(
    val platform: String,
    val mediaType: String, // "video" | "audio" | "photo" | "carousel"
    val url: String,
    val targetUrl: String,
    val title: String,
    val author: String,
    val durationSec: Long,
    val uploadYear: String,
    val thumbUrl: String?,
    val hasVideos: Boolean,
    val hasPhotos: Boolean,
    val isAudioOnly: Boolean,
    val availableQualities: List<Int>,
    val formats: List<FormatInfo>,
    val photos: List<PhotoItem>,
    val chapters: List<ChapterItem> = emptyList(),
    val previewUrl: String? = null,
    val previewAudioUrl: String? = null,
    val previewHeaders: Map<String, String> = emptyMap(),
    val viewCount: Long = 0L,
    val spotifyPreviewUrl: String? = null,
    val spotifyTitle: String? = null,
    val spotifyArtist: String? = null,
    val storyItems: List<StoryItem> = emptyList()
)

data class WebPageFetchResult(
    val finalUrl: String,
    val html: String,
    val nextData: String = "",
    val universalData: String = "",
    val videoUrls: List<String> = emptyList(),
    val imageUrls: List<String> = emptyList(),
    val interceptedMedia: List<String> = emptyList(),
    val title: String = "",
    val httpStatus: Int = 0
)

object MediaExtractors {

    private const val TAG = "ClipFetchPerf"
    const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    const val MOBILE_UA =
        "Mozilla/5.0 (Linux; Android 13; SM-A127F) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    /** Real Chromium WebView fetcher (registered by MainActivity) to bypass API Gateway TLS/HTTP2 400 checks. */
    @Volatile var webPageFetcher: ((url: String, waitForMedia: Boolean, timeoutMs: Long) -> WebPageFetchResult?)? = null

    /** Authenticated same-origin Instagram JSON fetcher running inside Chromium WebView with live session cookies. */
    @Volatile var igBrowserJsonFetcher: ((apiUrls: List<String>, username: String) -> Map<String, String>)? = null

    /** Navigates authenticated WebView directly to /stories/<user>/ and intercepts live GraphQL/script story JSON. */
    @Volatile var igStoriesPageFetcher: ((username: String, userId: String) -> List<String>)? = null
    @Volatile var fbStoriesPageFetcher: ((storyUrl: String) -> List<String>)? = null

    private val mediaCache = object : LinkedHashMap<String, LoadedMedia>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, LoadedMedia>?): Boolean = size > 12
    }

    fun clearCacheFor(url: String) {
        synchronized(mediaCache) { mediaCache.remove(url.trim()) }
    }

    private fun JSONObject.optStr(key: String, fallback: String = ""): String {
        if (!has(key) || isNull(key)) return fallback
        val v = optString(key, fallback)
        return if (v.isBlank() || v == "null") fallback else v
    }

    private fun JSONObject.optLongSafe(key: String, fallback: Long = 0L): Long {
        if (!has(key) || isNull(key)) return fallback
        val v = optDouble(key, fallback.toDouble())
        return if (v.isNaN() || v.isInfinite()) fallback else v.toLong()
    }

    private fun JSONObject.optIntSafe(key: String, fallback: Int = 0): Int {
        if (!has(key) || isNull(key)) return fallback
        val v = optDouble(key, fallback.toDouble())
        return if (v.isNaN() || v.isInfinite()) fallback else v.toInt()
    }

    fun detectPlatform(url: String): String {
        val low = url.lowercase()
        return when {
            "spotify.com" in low || "spotify.link" in low -> "spotify"
            "snapchat.com" in low -> "snapchat"
            "tiktok.com" in low -> "tiktok"
            "instagram.com" in low -> "instagram"
            "facebook.com" in low || "fb.watch" in low -> "facebook"
            "x.com" in low || "twitter.com" in low || "fxtwitter.com" in low || "vxtwitter.com" in low -> "twitter"
            else -> "youtube"
        }
    }

    fun cleanDisplayTitle(raw: String, fallback: String = "media", description: String = ""): String {
        val isGenericSocial = Regex(
            """^(?:video|reel|photo|post|clip)\s+by\s+""",
            RegexOption.IGNORE_CASE
        ).containsMatchIn(raw.trim())

        val candidate = if (isGenericSocial && description.isNotBlank()) {
            description.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotBlank() && !it.startsWith("#") }
                ?: description.lineSequence().map { it.trim() }.firstOrNull { it.isNotBlank() }
                ?: raw
        } else {
            raw
        }

        val stripped = candidate.replace(
            Regex("""^(?:video|reel|photo|post|clip)\s+by\s+[^:\-|\n]{1,60}(?:\s*[:\-|]\s*|\s*$)""", RegexOption.IGNORE_CASE),
            ""
        ).trim()

        val base = stripped.ifBlank {
            raw.replace(Regex("""^(?:video|reel|photo|post|clip)\s+by\s+""", RegexOption.IGNORE_CASE), "").trim()
        }.ifBlank { fallback }

        return base.replace(Regex("""\s+"""), " ").take(95).trim()
    }

    fun cleanTitle(raw: String, fallback: String = "media", description: String = ""): String {
        val display = cleanDisplayTitle(raw, fallback, description)
        return display.replace(Regex("""[<>:"/\\|?*\x00-\x1f]"""), "_").take(85).trim()
    }

    private fun isProxyTargetUrl(url: String): Boolean {
        val low = url.lowercase(java.util.Locale.US)
        return "sc-cdn.net" in low || "snapchat.com" in low ||
            "tiktok.com" in low || "tikwm.com" in low || "tiktokcdn" in low
    }

    private fun httpGet(url: String, referer: String = "", timeoutMs: Int = 10000): String {
        val conn = openMaybeProxiedConnection(url, isProxyTargetUrl(url))
        conn.requestMethod = "GET"
        conn.instanceFollowRedirects = true
        conn.connectTimeout = timeoutMs
        conn.readTimeout = timeoutMs
        conn.setRequestProperty("User-Agent", UA)
        conn.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
        if (referer.isNotBlank()) conn.setRequestProperty("Referer", referer)
        return try {
            if (conn.responseCode in 200..299) {
                conn.inputStream.bufferedReader().use { it.readText() }
            } else ""
        } finally {
            conn.disconnect()
        }
    }

    private fun openMaybeProxiedConnection(url: String, forSnapchat: Boolean): HttpURLConnection {
        if (forSnapchat) {
            val ctx = ClipFetchApp.appContext
            val rawProxy = ctx?.getSharedPreferences(ClipFetchApp.PREFS_NAME, android.content.Context.MODE_PRIVATE)
                ?.getString("snapchat_proxy", "")?.trim().orEmpty()
            if (rawProxy.isNotBlank()) {
                try {
                    val uri = java.net.URI(if ("://" in rawProxy) rawProxy else "http://$rawProxy")
                    val host = uri.host
                    val port = if (uri.port > 0) uri.port else 8080
                    if (!host.isNullOrBlank()) {
                        val type = if (uri.scheme?.startsWith("socks", ignoreCase = true) == true) {
                            java.net.Proxy.Type.SOCKS
                        } else java.net.Proxy.Type.HTTP
                        val proxy = java.net.Proxy(type, java.net.InetSocketAddress(host, port))
                        return URL(url).openConnection(proxy) as HttpURLConnection
                    }
                } catch (_: Exception) {
                }
            }
        }
        return URL(url).openConnection() as HttpURLConnection
    }

    private fun unwrapSnapCdnUrl(raw: String): String {
        val m = Regex("""/aps/bolt_web/([A-Za-z0-9+/=_-]{16,})""").find(raw) ?: return raw
        return try {
            var b64 = m.groupValues[1].replace('-', '+').replace('_', '/')
            while (b64.length % 4 != 0) b64 += "="
            val decoded = String(android.util.Base64.decode(b64, android.util.Base64.DEFAULT), Charsets.UTF_8)
            if (decoded.startsWith("https://") && "sc-cdn.net" in decoded) decoded else raw
        } catch (_: Exception) {
            raw
        }
    }

    fun headContentLength(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 3500): Long {
        if (!url.startsWith("http")) return 0L
        val isProxied = isProxyTargetUrl(url)
        // 1. Try HEAD first (fastest, zero body bytes)
        try {
            val conn = openMaybeProxiedConnection(url, isProxied)
            conn.requestMethod = "HEAD"
            conn.instanceFollowRedirects = true
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("User-Agent", headers["User-Agent"] ?: UA)
            headers.forEach { (k, v) ->
                if (!k.equals("User-Agent", ignoreCase = true) && !k.equals("Accept-Encoding", ignoreCase = true)) {
                    conn.setRequestProperty(k, v)
                }
            }
            val code = conn.responseCode
            val cl = if (code in 200..299) conn.contentLengthLong else -1L
            conn.disconnect()
            if (cl > 0L) return cl
        } catch (_: Exception) {
        }
        // 2. Fallback: GET Range: bytes=0-0 (Instagram/X CDNs always return exact total in Content-Range!)
        return try {
            val conn = openMaybeProxiedConnection(url, isProxied)
            conn.requestMethod = "GET"
            conn.instanceFollowRedirects = true
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            conn.setRequestProperty("User-Agent", headers["User-Agent"] ?: UA)
            headers.forEach { (k, v) ->
                if (!k.equals("User-Agent", ignoreCase = true) && !k.equals("Accept-Encoding", ignoreCase = true)) {
                    conn.setRequestProperty(k, v)
                }
            }
            conn.setRequestProperty("Range", "bytes=0-0")
            val code = conn.responseCode
            val cr = conn.getHeaderField("Content-Range")
            val total = cr?.substringAfter("/")?.trim()?.toLongOrNull()
                ?: if (code == 200 && conn.contentLengthLong > 0L) conn.contentLengthLong else 0L
            conn.disconnect()
            if (total > 0L) total else 0L
        } catch (_: Exception) {
            0L
        }
    }

    private fun probeVideoMeta(url: String, headers: Map<String, String>): Triple<Int, Int, Long> {
        if (!url.startsWith("http")) return Triple(0, 0, 0L)
        val mmr = android.media.MediaMetadataRetriever()
        return try {
            val h = headers.ifEmpty { mapOf("User-Agent" to MOBILE_UA) }
            mmr.setDataSource(url, h)
            val rawW = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val rawH = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            val durMs = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val (w, hOut) = if (rot == 90 || rot == 270) rawH to rawW else rawW to rawH
            Triple(w, hOut, if (durMs > 0L) (durMs + 500L) / 1000L else 0L)
        } catch (_: Exception) {
            Triple(0, 0, 0L)
        } finally {
            try { mmr.release() } catch (_: Exception) {}
        }
    }

    private fun parallelHeadSizes(tasks: List<Pair<String, Map<String, String>>>, timeoutMs: Int = 3500): List<Long> {
        if (tasks.isEmpty()) return emptyList()
        val pool = Executors.newFixedThreadPool(minOf(6, tasks.size))
        return try {
            val futures = tasks.map { (u, h) ->
                pool.submit(Callable {
                    var sz = headContentLength(u, h, timeoutMs = timeoutMs)
                    if (sz <= 0L && timeoutMs >= 5000) {
                        sz = headContentLength(u, h, timeoutMs = timeoutMs)
                    }
                    sz
                })
            }
            val waitMs = (timeoutMs * 2L + 1500L).coerceAtLeast(5000L)
            futures.map {
                try {
                    it.get(waitMs, TimeUnit.MILLISECONDS)
                } catch (_: Exception) {
                    0L
                }
            }
        } finally {
            pool.shutdownNow()
        }
    }

    private fun upgradeYtImage(url: String): String {
        return if (("ggpht.com" in url || "googleusercontent.com" in url) && "=" in url) {
            url.substringBefore("=") + "=s0"
        } else url
    }

    private fun findJsonObject(obj: Any?, target: String): JSONObject? {
        when (obj) {
            is JSONObject -> {
                if (obj.has(target)) return obj.optJSONObject(target)
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val found = findJsonObject(obj.opt(keys.next()), target)
                    if (found != null) return found
                }
            }
            is JSONArray -> {
                for (i in 0 until obj.length()) {
                    val found = findJsonObject(obj.opt(i), target)
                    if (found != null) return found
                }
            }
        }
        return null
    }

    private fun extractYoutubeVideoId(url: String): String? {
        val m1 = Regex("""youtu\.be/([A-Za-z0-9_-]{11})""").find(url)
        if (m1 != null) return m1.groupValues[1]
        val m2 = Regex("""[?&]v=([A-Za-z0-9_-]{11})""").find(url)
        if (m2 != null) return m2.groupValues[1]
        val m3 = Regex("""/(?:shorts|embed|live)/([A-Za-z0-9_-]{11})""").find(url)
        if (m3 != null) return m3.groupValues[1]
        return null
    }

    private fun fetchYoutubeVisitorData(videoId: String): String {
        return try {
            val conn = URL("https://www.youtube.com/watch?v=$videoId").openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.connectTimeout = 5000
            conn.readTimeout = 6000
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
            ClipFetchApp.appContext?.let { ctx ->
                val ck = CookieStore.getCookieHeader(ctx, "youtube.com")
                if (ck.isNotBlank()) conn.setRequestProperty("Cookie", ck)
            }
            val html = if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else ""
            conn.disconnect()
            Regex(""""VISITOR_DATA"\s*:\s*"([^"]+)"""").find(html)?.groupValues?.get(1).orEmpty()
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Ultra-fast native YouTube Innertube API extractor (~0.7s vs ~20s cold Python/yt-dlp!).
     * Tries multiple non-bot clients (ANDROID_VR, TVHTML5_SIMPLY_EMBEDDED_PLAYER, IOS, ANDROID, MWEB)
     * plus optional saved cookies & fresh visitorData to bypass "Sign in to confirm you're not a bot".
     */
    private fun extractYoutubeFast(url: String): LoadedMedia? {
        val videoId = extractYoutubeVideoId(url) ?: return null
        val ytCookie = ClipFetchApp.appContext?.let { CookieStore.getCookieHeader(it, "youtube.com") }.orEmpty()
        val clients = listOf(
            Triple("IOS", "20.10.4", "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"),
            Triple("ANDROID", "20.10.38", "com.google.android.youtube/20.10.38 (Linux; U; Android 14; en_US) gzip"),
            Triple("ANDROID_VR", "1.60.19", "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip"),
            Triple("MWEB", "2.20250214.01.00", "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36")
        )
        var visitorData = ""
        var bestMedia: LoadedMedia? = null
        var bestMaxQ = 0
        for ((idx, triple) in clients.withIndex()) {
            val (cName, cVer, cUa) = triple
            try {
                if (idx == 1 && visitorData.isBlank()) {
                    visitorData = fetchYoutubeVisitorData(videoId)
                }
                val t0 = System.currentTimeMillis()
                val clientJson = JSONObject().apply {
                    put("clientName", cName)
                    put("clientVersion", cVer)
                    put("hl", "en")
                    put("gl", "US")
                    if (visitorData.isNotBlank()) put("visitorData", visitorData)
                }
                val ctxJson = JSONObject().apply {
                    put("client", clientJson)
                    if (cName == "TVHTML5_SIMPLY_EMBEDDED_PLAYER") {
                        put("thirdParty", JSONObject().apply {
                            put("embedUrl", "https://www.youtube.com/")
                        })
                    }
                }
                val payload = JSONObject().apply {
                    put("videoId", videoId)
                    put("context", ctxJson)
                    put("contentCheckOk", true)
                    put("racyCheckOk", true)
                }.toString()

                val conn = URL("https://www.youtube.com/youtubei/v1/player").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.connectTimeout = 7000
                conn.readTimeout = 8000
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("User-Agent", cUa)
                conn.setRequestProperty("Origin", "https://www.youtube.com")
                if (visitorData.isNotBlank()) conn.setRequestProperty("X-Goog-Visitor-Id", visitorData)
                if (ytCookie.isNotBlank()) conn.setRequestProperty("Cookie", ytCookie)
                conn.outputStream.use { it.write(payload.toByteArray()) }

                val code = conn.responseCode
                val body = if (code in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else ""
                conn.disconnect()
                if (body.isBlank()) continue

                val root = JSONObject(body)
                if (root.optJSONObject("playabilityStatus")?.optStr("status") != "OK") continue
                val sd = root.optJSONObject("streamingData") ?: continue
                val vd = root.optJSONObject("videoDetails") ?: continue

                val rawFmts = mutableListOf<JSONObject>()
                sd.optJSONArray("formats")?.let { arr ->
                    for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { rawFmts.add(it) }
                }
                sd.optJSONArray("adaptiveFormats")?.let { arr ->
                    for (i in 0 until arr.length()) arr.optJSONObject(i)?.let { rawFmts.add(it) }
                }

                val formatsList = mutableListOf<FormatInfo>()
                val heights = mutableSetOf<Int>()
                val durSec = vd.optStr("lengthSeconds").toLongOrNull() ?: 0L
                val headers = mapOf("User-Agent" to cUa)

                rawFmts.forEach { f ->
                    val fUrl = f.optStr("url")
                    if (!fUrl.startsWith("http")) return@forEach
                    val mime = f.optStr("mimeType")
                    val ext = mime.substringAfter("/").substringBefore(";").trim().lowercase().let {
                        when (it) {
                            "mp4" -> if (mime.startsWith("audio/")) "m4a" else "mp4"
                            else -> it
                        }
                    }
                    val codecsPart = Regex("""codecs="([^"]+)"""").find(mime)?.groupValues?.get(1).orEmpty()
                    val isVideoMime = mime.startsWith("video/")
                    val isAudioMime = mime.startsWith("audio/")
                    val parts = codecsPart.split(",").map { it.trim() }
                    val kind = when {
                        isVideoMime && parts.size >= 2 -> "video+audio"
                        isVideoMime -> "video"
                        isAudioMime -> "audio"
                        else -> return@forEach
                    }
                    val vc = if (isVideoMime) parts.firstOrNull().orEmpty().ifBlank { "mp4v" } else "none"
                    val ac = when {
                        isAudioMime -> parts.firstOrNull().orEmpty().ifBlank { "mp4a" }
                        parts.size >= 2 -> parts[1]
                        else -> "none"
                    }
                    val w = f.optIntSafe("width", 0)
                    val h = f.optIntSafe("height", 0)
                    val fps = f.optIntSafe("fps", 0)
                    if (isVideoMime && h >= 144) heights.add(h)
                    val cl = f.optStr("contentLength").toLongOrNull() ?: 0L
                    val tbr = f.optLongSafe("bitrate", 0L) / 1000.0
                    val size = if (cl > 0L) cl else if (tbr > 0 && durSec > 0) ((tbr * 1000.0 * durSec) / 8.0).toLong() else 0L
                    formatsList.add(
                        FormatInfo(
                            formatId = f.optIntSafe("itag", 0).toString(),
                            ext = ext,
                            kind = kind,
                            width = w,
                            height = h,
                            fps = fps,
                            vcodec = vc,
                            acodec = ac,
                            protocol = "https",
                            tbr = tbr,
                            filesize = size,
                            exactSize = cl > 0L,
                            url = fUrl,
                            note = f.optStr("qualityLabel"),
                            httpHeaders = headers
                        )
                    )
                }

                if (formatsList.isEmpty()) continue

                val thumbs = vd.optJSONObject("thumbnail")?.optJSONArray("thumbnails")
                val thumbUrl = if (thumbs != null && thumbs.length() > 0) thumbs.getJSONObject(thumbs.length() - 1).optStr("url").ifBlank { null } else null
                val muxedPreview = formatsList
                    .filter { it.kind == "video+audio" && it.ext == "mp4" }
                    .sortedWith(compareByDescending<FormatInfo> { if (it.height in 360..720) 2 else 1 }.thenByDescending { it.height })
                    .firstOrNull()
                    ?: formatsList.firstOrNull { it.kind == "video+audio" }

                // On long YouTube videos where muxed format 18 is absent, merge adaptive H.264 video + m4a audio in ExoPlayer!
                val adapVideoPreview = if (muxedPreview == null) {
                    formatsList
                        .filter { it.kind == "video" && it.ext == "mp4" && it.vcodec.startsWith("avc") }
                        .sortedWith(
                            compareByDescending<FormatInfo> {
                                when (it.height) {
                                    in 360..480 -> 3
                                    720 -> 2
                                    else -> 1
                                }
                            }.thenBy { kotlin.math.abs(it.height - 480) }
                        ).firstOrNull()
                        ?: formatsList.firstOrNull { it.kind == "video" && it.ext == "mp4" }
                } else null
                val adapAudioPreview = if (adapVideoPreview != null) {
                    formatsList
                        .filter { it.kind == "audio" && it.ext == "m4a" }
                        .maxByOrNull { it.tbr }
                        ?: formatsList.firstOrNull { it.kind == "audio" }
                } else null

                val stdHeights = listOf(2160, 1440, 1080, 720, 540, 480, 360, 240, 144)
                val mappedTiers = formatsList.filter { it.kind != "audio" }.map { stdQualityLabel(it.width, it.height) }.filter { it > 0 }.toSet()
                val availQ = stdHeights.filter { it in mappedTiers }.ifEmpty { stdHeights.filter { q -> heights.any { it >= q - 40 } } }
                val rawTitle = vd.optStr("title", "YouTube Video")
                val author = vd.optStr("author", "YouTube")
                val shortDesc = vd.optStr("shortDescription")
                val chapters = parseChaptersFromDescription(shortDesc, durSec)
                val views = vd.optStr("viewCount").toLongOrNull() ?: 0L
                val publishDate = root.optJSONObject("microformat")
                    ?.optJSONObject("playerMicroformatRenderer")
                    ?.optStr("publishDate").orEmpty()
                val year = if (publishDate.length >= 4) publishDate.substring(0, 4) else ""

                Log.i(TAG, "YouTube Innertube ($cName) succeeded in ${System.currentTimeMillis() - t0} ms | formats=${formatsList.size} | maxQ=${availQ.maxOrNull() ?: 0} | previewMuxed=${muxedPreview != null} | previewMerged=${adapVideoPreview != null && adapAudioPreview != null}")
                val candidate = LoadedMedia(
                    platform = "youtube",
                    mediaType = "video",
                    url = url,
                    targetUrl = url,
                    title = cleanDisplayTitle(rawTitle, author),
                    author = author,
                    durationSec = durSec,
                    uploadYear = year,
                    thumbUrl = thumbUrl,
                    hasVideos = true,
                    hasPhotos = false,
                    isAudioOnly = false,
                    availableQualities = availQ,
                    formats = formatsList,
                    photos = emptyList(),
                    chapters = chapters,
                    previewUrl = muxedPreview?.url ?: adapVideoPreview?.url,
                    previewAudioUrl = adapAudioPreview?.url,
                    previewHeaders = headers,
                    viewCount = views
                )
                val maxQ = availQ.maxOrNull() ?: 0
                if (bestMedia == null || maxQ > bestMaxQ || (maxQ == bestMaxQ && candidate.formats.size > (bestMedia?.formats?.size ?: 0))) {
                    bestMedia = candidate
                    bestMaxQ = maxQ
                }
                // Keep checking other clients until we actually see 1440p/2160p so HD/QHD qualities are never hidden!
                if (bestMaxQ >= 1440) return bestMedia
            } catch (e: Exception) {
                Log.w(TAG, "YouTube Innertube ($cName) skipped: ${e.message}")
            }
        }
        // If Innertube capped at <= 720p (e.g. SABR-only HD/QHD), fall through to yt-dlp (visionos) to list 1080p/1440p/4K!
        if (bestMedia != null && bestMaxQ > 720) return bestMedia
        return null
    }

    private fun decodeHtmlEntities(s: String): String {
        return s
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("""&#x([0-9a-fA-F]+);""")) { m ->
                val cp = m.groupValues[1].toIntOrNull(16) ?: return@replace m.value
                try { String(Character.toChars(cp)) } catch (_: Exception) { m.value }
            }
            .replace(Regex("""&#(\d+);""")) { m ->
                val cp = m.groupValues[1].toIntOrNull() ?: return@replace m.value
                try { String(Character.toChars(cp)) } catch (_: Exception) { m.value }
            }
    }

    private fun parseIsoDurationSec(iso: String): Long {
        val m = Regex("""PT(?:(\d+)H)?(?:(\d+)M)?([\d.]+)S""").find(iso) ?: return 0L
        val h = m.groupValues[1].toDoubleOrNull() ?: 0.0
        val min = m.groupValues[2].toDoubleOrNull() ?: 0.0
        val sec = m.groupValues[3].toDoubleOrNull() ?: 0.0
        return (h * 3600.0 + min * 60.0 + sec).toLong()
    }

    private fun stdQualityLabel(w: Int, h: Int): Int {
        if (w <= 0 && h <= 0) return 0
        // For portrait videos (e.g. 720x1280 Reels/Shorts), resolution tier is the short side (720p), not 1280p!
        val shortSide = if (w > 0 && h > 0) minOf(w, h) else maxOf(w, h)
        return listOf(2160, 1440, 1080, 720, 540, 480, 360, 240, 144)
            .firstOrNull { shortSide >= it - 40 } ?: shortSide
    }

    /**
     * Parses Instagram's embedded video_dash_manifest XML (escaped JSON string inside HTML)
     * into real FormatInfo items with exact width, height, codec (avc1/vp09/mp4a), bandwidth & HTTPS BaseURL.
     */
    private fun parseIgDashManifest(
        html: String,
        igHeaders: Map<String, String>,
        durSec: Long,
        idPrefix: String
    ): List<FormatInfo> {
        val m = Regex(""""video_dash_manifest"\s*:\s*"((?:[^"\\]|\\.)*)"""").find(html) ?: return emptyList()
        val xmlStr = try {
            // Safely unescape JSON string via org.json
            JSONObject("{\"x\":\"${m.groupValues[1]}\"}").getString("x")
        } catch (_: Exception) {
            return emptyList()
        }
        if (!xmlStr.contains("<Representation")) return emptyList()

        val out = mutableListOf<FormatInfo>()
        val repRegex = Regex("""<Representation\b([^>]*)>(.*?)</Representation>""", RegexOption.DOT_MATCHES_ALL)
        repRegex.findAll(xmlStr).forEachIndexed { idx, rm ->
            val attrs = rm.groupValues[1]
            val body = rm.groupValues[2]
            val baseUrlRaw = Regex("""<BaseURL[^>]*>(.*?)</BaseURL>""", RegexOption.DOT_MATCHES_ALL)
                .find(body)?.groupValues?.get(1)?.trim().orEmpty()
            val baseUrl = decodeHtmlEntities(baseUrlRaw)
            if (!baseUrl.startsWith("http")) return@forEachIndexed

            val repId = Regex("""id="([^"]+)"""").find(attrs)?.groupValues?.get(1) ?: "$idPrefix-$idx"
            val mime = Regex("""mimeType="([^"]+)"""").find(attrs)?.groupValues?.get(1)?.lowercase().orEmpty()
            val codecs = Regex("""codecs="([^"]+)"""").find(attrs)?.groupValues?.get(1)?.lowercase().orEmpty()
            val w = Regex("""width="(\d+)"""").find(attrs)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val h = Regex("""height="(\d+)"""").find(attrs)?.groupValues?.get(1)?.toIntOrNull() ?: 0
            val bw = Regex("""bandwidth="(\d+)"""").find(attrs)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            val tbr = bw / 1000.0
            val isAudio = mime.startsWith("audio/")
            val ext = if (isAudio) "m4a" else "mp4"
            val estSize = if (bw > 0L && durSec > 0L) ((bw * durSec) / 8.0).toLong() else 0L

            out.add(
                FormatInfo(
                    formatId = "dash-$repId",
                    ext = ext,
                    kind = if (isAudio) "audio" else "video",
                    width = w,
                    height = h,
                    fps = 0,
                    vcodec = if (isAudio) "none" else codecs.ifBlank { "vp09" },
                    acodec = if (isAudio) codecs.ifBlank { "mp4a" } else "none",
                    protocol = "https",
                    tbr = tbr,
                    filesize = estSize,
                    exactSize = false,
                    url = baseUrl,
                    note = if (isAudio) "DASH audio" else "DASH ${if (w > 0 && h > 0) "${w}x${h}" else ""}",
                    httpHeaders = igHeaders
                )
            )
        }
        return out
    }

    private fun extractJsonArrayAt(src: String, key: String): String? {
        val marker = "\"$key\":"
        val idx = src.indexOf(marker)
        if (idx < 0) return null
        val start = src.indexOf('[', idx + marker.length)
        if (start < 0 || start > idx + marker.length + 12) return null
        var depth = 0
        var inStr = false
        var esc = false
        for (i in start until src.length) {
            val c = src[i]
            if (inStr) {
                if (esc) esc = false
                else if (c == '\\') esc = true
                else if (c == '"') inStr = false
            } else {
                when (c) {
                    '"' -> inStr = true
                    '[' -> depth++
                    ']' -> {
                        depth--
                        if (depth == 0) return src.substring(start, i + 1)
                    }
                }
            }
        }
        return null
    }

    private fun unescapeWebString(s: String): String {
        return decodeHtmlEntities(
            s.replace("\\/", "/")
                .replace("\\u0026", "&")
                .replace("\\u0025", "%")
                .replace("\\u003d", "=")
                .replace("\\u003D", "=")
                .replace("\\u002F", "/")
                .replace("\\u002f", "/")
                .replace("\\\\", "\\")
        )
    }

    /**
     * Ultra-fast 3-stage native Kotlin Instagram Reel/Video extractor (zero Python startup!).
     * 1) Public /reel/<code>/ page (Googlebot UA) -> balanced video_versions / video_url / contentUrl / og:video
     * 2) Public /p/<code>/embed/captioned/ page -> reliable fallback without login wall (~0.8-2s)
     * 3) Public /reel/<code>/embed/captioned/ page
     * Falls back seamlessly to yt-dlp only for carousels or strictly login-gated posts.
     */
    private fun extractInstagramFast(rawUrl: String): LoadedMedia? {
        return try {
            val t0 = System.currentTimeMillis()
            val googlebotUa = "Mozilla/5.0 (compatible; Googlebot/2.1; +http://www.google.com/bot.html)"
            val chromeHdrUa = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
            var target = rawUrl
            var prefetchedHtml = ""
            if ("/share/" in rawUrl.lowercase()) {
                // If logged into Instagram, follow /share/ WITH session cookies & Mobile UA first
                // so story share links redirect straight to /stories/<user>/<id>/ instead of /<user>/!
                val igCk = ClipFetchApp.appContext?.let { CookieStore.getCookieHeader(it, "instagram.com") }.orEmpty()
                if (igCk.isNotBlank()) {
                    try {
                        val aConn = URL(rawUrl).openConnection() as HttpURLConnection
                        aConn.requestMethod = "GET"
                        aConn.instanceFollowRedirects = true
                        aConn.connectTimeout = 5000
                        aConn.readTimeout = 6000
                        aConn.setRequestProperty("User-Agent", MOBILE_UA)
                        aConn.setRequestProperty("Cookie", igCk)
                        aConn.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        val code = aConn.responseCode
                        val loc = aConn.url.toString()
                        if (code in 200..299 && loc != rawUrl && "/share/" !in loc && "accounts/login" !in loc) {
                            target = loc
                            ClipFetchApp.appendLog("IGShare", "Auth redirect -> $target")
                        }
                        aConn.disconnect()
                    } catch (_: Exception) {
                    }
                }
                if (target == rawUrl || "/share/" in target) {
                    try {
                        // MUST use Googlebot UA when unauthenticated: IG /share/ returns JS page (no redirect) for Chrome UA!
                        val rConn = URL(rawUrl).openConnection() as HttpURLConnection
                        rConn.requestMethod = "GET"
                        rConn.instanceFollowRedirects = true
                        rConn.connectTimeout = 5000
                        rConn.readTimeout = 6000
                        rConn.setRequestProperty("User-Agent", googlebotUa)
                        rConn.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                        if (rConn.responseCode in 200..299) {
                            target = rConn.url.toString()
                            prefetchedHtml = rConn.inputStream.bufferedReader().use { it.readText() }
                            ClipFetchApp.appendLog("IGShare", "Googlebot redirect -> $target")
                        }
                        rConn.disconnect()
                    } catch (_: Exception) {
                    }
                }
            }
            val igCookie = ClipFetchApp.appContext?.let { CookieStore.getCookieHeader(it, "instagram.com") }.orEmpty()
            val igHeaders = buildMap<String, String> {
                put("User-Agent", UA)
                put("Referer", "https://www.instagram.com/")
                if (igCookie.isNotBlank()) put("Cookie", igCookie)
            }

            // Detect direct Story URLs (instagram.com/stories/<username>/[<story_id>])
            val storyMatch = Regex("""instagram\.com/stories/([A-Za-z0-9._-]+)(?:/(\d+))?""", RegexOption.IGNORE_CASE).find(target)
            if (storyMatch != null) {
                val uName = storyMatch.groupValues[1]
                if (!uName.equals("highlights", ignoreCase = true)) {
                    return extractInstagramStories(uName, storyMatch.groupValues[2].ifBlank { null }, rawUrl, target)
                }
            }

            val codeMatch = Regex("""/(?:reel|reels|p|tv)/([A-Za-z0-9_-]+)""").find(target)
            if (codeMatch == null) {
                // /share/... or direct profile URL (e.g. instagram.com/roshann_.30/) -> offer Story download!
                val profileMatch = Regex("""instagram\.com/([A-Za-z0-9._]{2,40})/?(?:\?.*)?$""", RegexOption.IGNORE_CASE).find(target)
                val uName = profileMatch?.groupValues?.get(1).orEmpty()
                val reserved = setOf("reel", "reels", "p", "tv", "stories", "explore", "accounts", "direct", "share", "about", "developer")
                if (uName.isNotBlank() && uName.lowercase() !in reserved) {
                    return extractInstagramStories(uName, null, rawUrl, target)
                }
                return null
            }
            val shortcode = codeMatch.groupValues[1]

            // Fetch Googlebot HTML (H.264 muxed + avc1 DASH) AND Desktop Chrome HTML (ALL 1080p/720p/540p/288p VP9 DASH!)
            // in parallel -> ~2.0-3.2s total with ALL qualities & BOTH codecs!
            fun fetchHtml(pageUrl: String, uaStr: String, extraFetchHeaders: Boolean = false): String {
                return try {
                    val conn = URL(pageUrl).openConnection() as HttpURLConnection
                    conn.requestMethod = "GET"
                    conn.instanceFollowRedirects = true
                    conn.connectTimeout = 4500
                    conn.readTimeout = 6000
                    conn.setRequestProperty("User-Agent", uaStr)
                    conn.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    conn.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                    if (extraFetchHeaders) {
                        conn.setRequestProperty("Sec-Fetch-Mode", "navigate")
                        conn.setRequestProperty("Sec-Fetch-Site", "none")
                        if (igCookie.isNotBlank()) conn.setRequestProperty("Cookie", igCookie)
                    }
                    val text = if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else ""
                    conn.disconnect()
                    text
                } catch (_: Exception) {
                    ""
                }
            }

            val pool = Executors.newFixedThreadPool(2)
            val isPostPath = Regex("""/(?:p|tv)/""").containsMatchIn(target.lowercase(java.util.Locale.US))
            val igPageUrl = if (isPostPath) "https://www.instagram.com/p/$shortcode/" else "https://www.instagram.com/reel/$shortcode/"
            val botFuture = if (prefetchedHtml.length >= 2500) {
                null
            } else {
                pool.submit(Callable { fetchHtml(igPageUrl, googlebotUa, false) })
            }
            val chromeFuture = pool.submit(Callable { fetchHtml(igPageUrl, chromeHdrUa, true) })

            val botHtml = prefetchedHtml.ifBlank {
                try { botFuture?.get(6500, TimeUnit.MILLISECONDS).orEmpty() } catch (_: Exception) { "" }
            }
            val chromeHtml = try { chromeFuture.get(6500, TimeUnit.MILLISECONDS).orEmpty() } catch (_: Exception) { "" }
            pool.shutdownNow()

            val htmlSources = mutableListOf<String>()
            if (botHtml.length >= 2500) htmlSources.add(botHtml)
            if (chromeHtml.length >= 2500) htmlSources.add(chromeHtml)
            if (htmlSources.isEmpty()) {
                val emb = fetchHtml("https://www.instagram.com/p/$shortcode/embed/captioned/", "Mozilla/5.0 (Linux; Android 13; SM-A127F) AppleWebKit/537.36 Chrome/131.0.0.0 Mobile Safari/537.36", false)
                if (emb.length >= 2500) htmlSources.add(emb)
            }
            if (htmlSources.isEmpty()) return null

            // Mixed Photo + Video carousel posts (/p/...) must NEVER be truncated to 1 single video!
            // Delegate straight to yt-dlp (returns ALL photos & ALL videos in exact carousel order).
            val isCarouselPost = htmlSources.any { src ->
                val u = unescapeWebString(src)
                "\"edge_sidecar_to_children\"" in u ||
                    "\"GraphSidecar\"" in u ||
                    "\"carousel_media\"" in u ||
                    Regex(""""carousel_media_count"\s*:\s*([2-9]|\d{2,})""").containsMatchIn(u)
            }
            if (isCarouselPost) {
                ClipFetchApp.appendLog("IG", "Detected carousel post ($shortcode) — delegating to full multi-item extractor")
                return null
            }

            val rawFmts = mutableListOf<FormatInfo>()
            val seenUrls = mutableSetOf<String>()
            var durSec = 0L
            var author = "Instagram"
            var caption = ""
            var ogImage: String? = null
            var defaultW = 0
            var defaultH = 0

            for ((srcIdx, html) in htmlSources.withIndex()) {
                val unesc = unescapeWebString(html)
                if (durSec <= 0L) {
                    durSec = Regex(""""video_duration"\s*:\s*([0-9.]+)""").find(unesc)?.groupValues?.get(1)?.toDoubleOrNull()?.toLong() ?: 0L
                }
                if (durSec <= 0L) {
                    val mpdDur = Regex("""mediaPresentationDuration\\?["']?\s*=\s*\\?["']?(PT[^"'\\]+)""").find(html)?.groupValues?.get(1)
                        ?: Regex("""mediaPresentationDuration="(PT[^"]+)"""").find(unesc)?.groupValues?.get(1)
                    if (!mpdDur.isNullOrBlank()) durSec = parseIsoDurationSec(mpdDur)
                }
                if (defaultW <= 0) {
                    defaultW = Regex(""""original_width"\s*:\s*(\d+)""").find(unesc)?.groupValues?.get(1)?.toIntOrNull()
                        ?: Regex("""property="og:video:width"[^>]*content="(\d+)"""").find(html)?.groupValues?.get(1)?.toIntOrNull()
                        ?: 0
                }
                if (defaultH <= 0) {
                    defaultH = Regex(""""original_height"\s*:\s*(\d+)""").find(unesc)?.groupValues?.get(1)?.toIntOrNull()
                        ?: Regex("""property="og:video:height"[^>]*content="(\d+)"""").find(html)?.groupValues?.get(1)?.toIntOrNull()
                        ?: 0
                }
                if (caption.isBlank()) {
                    val ogTitleRaw = Regex("""property="og:title"[^>]*content="([^"]+)"""").find(html)?.groupValues?.get(1).orEmpty()
                    if (ogTitleRaw.isNotBlank()) {
                        val decodedTitle = decodeHtmlEntities(ogTitleRaw)
                        author = Regex("""^(.+?)\s+on\s+Instagram:""").find(decodedTitle)?.groupValues?.get(1)?.trim() ?: author
                        caption = Regex("""on\s+Instagram:\s*"?(.*?)"?\s*$""").find(decodedTitle)?.groupValues?.get(1)?.trim() ?: decodedTitle
                    } else {
                        val embAuthor = Regex("""class="UsernameText"[^>]*>([^<]+)<""").find(html)?.groupValues?.get(1)?.trim()
                        if (!embAuthor.isNullOrBlank()) author = decodeHtmlEntities(embAuthor)
                    }
                }
                if (ogImage.isNullOrBlank()) {
                    ogImage = Regex("""property="og:image"[^>]*content="([^"]+)"""").find(html)?.groupValues?.get(1)?.let { decodeHtmlEntities(it) }
                        ?: Regex("""class="EmbeddedMediaImage"[^>]*src="([^"]+)"""").find(html)?.groupValues?.get(1)?.let { decodeHtmlEntities(it) }
                }

                // 1) Parse ALL DASH representations (1080p/720p/540p/360p/288p vp09 + avc1 + mp4a audio!)
                parseIgDashManifest(html, igHeaders, durSec, if (srcIdx == 0) "gb" else "ch").forEach { df ->
                    if (seenUrls.add(df.url)) rawFmts.add(df)
                }

                // 2) Parse muxed video_versions (instant H.264 playable MP4!)
                extractJsonArrayAt(unesc, "video_versions")?.let { arrStr ->
                    try {
                        val vvArr = JSONArray(arrStr)
                        for (i in 0 until vvArr.length()) {
                            val item = vvArr.optJSONObject(i) ?: continue
                            val vu = item.optStr("url")
                            if (!vu.startsWith("http") || !seenUrls.add(vu)) continue
                            val typeId = item.optIntSafe("type", 100 + i)
                            val w = item.optIntSafe("width", defaultW)
                            val h = item.optIntSafe("height", defaultH)
                            rawFmts.add(
                                FormatInfo(
                                    formatId = typeId.toString(),
                                    ext = "mp4",
                                    kind = "video+audio",
                                    width = w,
                                    height = h,
                                    fps = 0,
                                    vcodec = "avc1",
                                    acodec = "mp4a",
                                    protocol = "https",
                                    tbr = 0.0,
                                    filesize = 0L,
                                    exactSize = false,
                                    url = vu,
                                    note = "Muxed MP4",
                                    httpHeaders = igHeaders
                                )
                            )
                        }
                    } catch (_: Exception) {
                    }
                }

                // 3) Fallback video_url / contentUrl / og:video if still empty
                if (rawFmts.isEmpty()) {
                    val candidates = mutableListOf<String>()
                    Regex(""""video_url"\s*:\s*"(https?:[^"]+)"""").findAll(unesc).forEach { candidates.add(it.groupValues[1]) }
                    Regex(""""contentUrl"\s*:\s*"(https?:[^"]+\.mp4[^"]*)"""").findAll(unesc).forEach { candidates.add(it.groupValues[1]) }
                    Regex("""property="og:video(?::secure_url)?"[^>]*content="(https?:[^"]+)"""").findAll(html).forEach {
                        candidates.add(decodeHtmlEntities(it.groupValues[1]))
                    }
                    candidates.forEachIndexed { idx, vu ->
                        if (vu.startsWith("http") && seenUrls.add(vu)) {
                            rawFmts.add(
                                FormatInfo(
                                    formatId = "ig-$idx",
                                    ext = "mp4",
                                    kind = "video+audio",
                                    width = defaultW,
                                    height = defaultH,
                                    fps = 0,
                                    vcodec = "avc1",
                                    acodec = "mp4a",
                                    protocol = "https",
                                    tbr = 0.0,
                                    filesize = 0L,
                                    exactSize = false,
                                    url = vu,
                                    httpHeaders = igHeaders
                                )
                            )
                        }
                    }
                }
            }
            if (rawFmts.isEmpty()) return null

            // Parallel exact HEAD/Range sizes for ALL formats (up to 16!)
            val probeList = rawFmts.take(16)
            val sizes = parallelHeadSizes(probeList.map { it.url to igHeaders })
            val formats = rawFmts.mapIndexed { idx, f ->
                val sz = sizes.getOrElse(idx) { 0L }
                val calcTbr = if (sz > 0L && durSec > 0L) (sz * 8.0) / (durSec * 1000.0) else f.tbr
                if (sz > 0L) f.copy(filesize = sz, exactSize = true, tbr = calcTbr) else f
            }.sortedWith(
                compareByDescending<FormatInfo> { stdQualityLabel(it.width, it.height) }
                    .thenByDescending { if (it.kind == "video+audio") 2 else if (it.kind == "video") 1 else 0 }
                    .thenByDescending { if (it.vcodec.startsWith("avc")) 1 else 0 }
                    .thenByDescending { it.filesize }
            )

            val stdHeights = listOf(2160, 1440, 1080, 720, 540, 480, 360, 240, 144)
            val mappedTiers = formats.filter { it.kind != "audio" }.map { stdQualityLabel(it.width, it.height) }.filter { it > 0 }.toSet()
            val availQ = stdHeights.filter { it in mappedTiers }

            // Prefer muxed H.264 MP4 for instant ExoPlayer preview; fall back to highest avc1 DASH + audio
            val previewMuxed = formats.firstOrNull { it.kind == "video+audio" && it.ext == "mp4" }
            val previewDashV = if (previewMuxed == null) {
                formats.firstOrNull { it.kind == "video" && it.vcodec.startsWith("avc") }
                    ?: formats.firstOrNull { it.kind == "video" }
            } else null
            val previewDashA = if (previewDashV != null) formats.firstOrNull { it.kind == "audio" } else null

            val bestFmt = previewMuxed ?: previewDashV ?: formats.first()
            Log.i(TAG, "Instagram fast extractor succeeded in ${System.currentTimeMillis() - t0} ms | formats=${formats.size} | qualities=$availQ | topSize=${bestFmt.filesize} | dur=${durSec}s | ${bestFmt.width}x${bestFmt.height}")
            LoadedMedia(
                platform = "instagram",
                mediaType = "video",
                url = rawUrl,
                targetUrl = target,
                title = cleanDisplayTitle(caption.ifBlank { author }, author),
                author = author,
                durationSec = durSec,
                uploadYear = "",
                thumbUrl = ogImage,
                hasVideos = true,
                hasPhotos = false,
                isAudioOnly = false,
                availableQualities = availQ,
                formats = formats,
                photos = emptyList(),
                previewUrl = bestFmt.url,
                previewAudioUrl = previewDashA?.url,
                previewHeaders = igHeaders
            )
        } catch (e: IllegalStateException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Instagram fast extractor skipped: ${e.message}")
            null
        }
    }

    /**
     * Fetches active Instagram Stories for a user (video & photo stories) using the user's
     * private on-device Instagram login cookie (saved via Settings -> Accounts & Cookies).
     */
    private fun extractInstagramStories(
        username: String,
        storyId: String?,
        rawUrl: String,
        targetUrl: String
    ): LoadedMedia {
        val ctx = ClipFetchApp.appContext
        val igCookie = ctx?.let { CookieStore.getCookieHeader(it, "instagram.com") }.orEmpty()
        val csrfToken = ctx?.let { CookieStore.getCookieValue(it, "instagram.com", "csrftoken") }.orEmpty()
        val hasSession = ctx != null && CookieStore.isInstagramLoggedIn(ctx)
        if (!hasSession || igCookie.isBlank()) {
            throw IllegalStateException(
                "Instagram requires login to view @$username's story.\n\nOpen Settings → Accounts & Cookies → Sign in to Instagram, then tap Load Media again."
            )
        }

        val apiHeaders = buildMap<String, String> {
            put("User-Agent", MOBILE_UA)
            put("Referer", "https://www.instagram.com/$username/")
            put("X-IG-App-ID", "936619743392459")
            put("X-ASBD-ID", "129477")
            put("X-IG-WWW-Claim", "0")
            put("X-Requested-With", "XMLHttpRequest")
            put("Sec-Fetch-Dest", "empty")
            put("Sec-Fetch-Mode", "cors")
            put("Sec-Fetch-Site", "same-origin")
            put("Accept", "*/*")
            put("Cookie", igCookie)
            if (csrfToken.isNotBlank()) put("X-CSRFToken", csrfToken)
        }

        var lastCode = 0
        fun igApiGet(apiUrl: String): String {
            return try {
                val conn = URL(apiUrl).openConnection() as HttpURLConnection
                conn.requestMethod = "GET"
                conn.instanceFollowRedirects = true
                conn.connectTimeout = 8000
                conn.readTimeout = 10000
                apiHeaders.forEach { (k, v) -> conn.setRequestProperty(k, v) }
                lastCode = conn.responseCode
                val body = if (lastCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else ""
                conn.disconnect()
                ClipFetchApp.appendLog("IGStory", "GET ${apiUrl.substringAfter("instagram.com")} -> HTTP $lastCode (len=${body.length})")
                body
            } catch (e: Exception) {
                ClipFetchApp.appendLog("IGStory", "GET err ${e.message}")
                ""
            }
        }

        // 1. Resolve username -> numeric user ID (4 fallback strategies!)
        var userId = ""
        val profBody = igApiGet("https://www.instagram.com/api/v1/users/web_profile_info/?username=$username")
        if (profBody.isNotBlank() && profBody.trimStart().startsWith("{")) {
            userId = try {
                JSONObject(profBody).optJSONObject("data")?.optJSONObject("user")?.optStr("id").orEmpty()
            } catch (_: Exception) { "" }
        }

        // Fallback B: topsearch API
        if (userId.isBlank()) {
            val searchBody = igApiGet("https://www.instagram.com/api/v1/web/search/topsearch/?context=blended&query=$username")
            if (searchBody.isNotBlank() && searchBody.trimStart().startsWith("{")) {
                userId = try {
                    val users = JSONObject(searchBody).optJSONArray("users") ?: JSONArray()
                    var match = ""
                    for (i in 0 until users.length()) {
                        val u = users.optJSONObject(i)?.optJSONObject("user") ?: continue
                        if (u.optStr("username").equals(username, ignoreCase = true)) {
                            match = u.optStr("pk").ifBlank { u.optStr("id") }
                            break
                        }
                    }
                    match
                } catch (_: Exception) { "" }
            }
        }

        // Fallback C: profile HTML parse with authenticated cookie
        if (userId.isBlank()) {
            val html = igApiGet("https://www.instagram.com/$username/")
            if (html.isNotBlank()) {
                userId = Regex(""""profilePage_(\d+)"""").find(html)?.groupValues?.get(1)
                    ?: Regex(""""user_id"\s*:\s*"(\d+)"""").find(html)?.groupValues?.get(1)
                    ?: Regex(""""target_id"\s*:\s*"(\d+)"""").find(html)?.groupValues?.get(1)
                    ?: Regex("""instagram://user\?username=${Regex.escape(username)}""").find(html)?.let {
                        Regex(""""id"\s*:\s*"(\d{5,20})"""").find(html)?.groupValues?.get(1)
                    }
                    ?: ""
            }
        }

        // Fallback D: real same-origin Chromium WebView fetch() using live WebView cookies & TLS!
        val browserFetcher = igBrowserJsonFetcher
        if (userId.isBlank() && browserFetcher != null) {
            ClipFetchApp.appendLog("IGStory", "Trying authenticated WebView fetch for @$username")
            val res = browserFetcher(
                listOf(
                    "https://www.instagram.com/api/v1/users/web_profile_info/?username=$username",
                    "https://www.instagram.com/api/v1/web/search/topsearch/?context=blended&query=$username"
                ),
                username
            )
            val bProf = res["https://www.instagram.com/api/v1/users/web_profile_info/?username=$username"].orEmpty()
            if (bProf.trimStart().startsWith("{")) {
                userId = try {
                    JSONObject(bProf).optJSONObject("data")?.optJSONObject("user")?.optStr("id").orEmpty()
                } catch (_: Exception) { "" }
            }
            if (userId.isBlank()) {
                val bSearch = res["https://www.instagram.com/api/v1/web/search/topsearch/?context=blended&query=$username"].orEmpty()
                if (bSearch.trimStart().startsWith("{")) {
                    userId = try {
                        val users = JSONObject(bSearch).optJSONArray("users") ?: JSONArray()
                        var match = ""
                        for (i in 0 until users.length()) {
                            val u = users.optJSONObject(i)?.optJSONObject("user") ?: continue
                            if (u.optStr("username").equals(username, ignoreCase = true)) {
                                match = u.optStr("pk").ifBlank { u.optStr("id") }
                                break
                            }
                        }
                        match
                    } catch (_: Exception) { "" }
                }
            }
        }

        if (userId.isBlank()) {
            val detail = when (lastCode) {
                429 -> "Instagram temporarily rate-limited requests (HTTP 429). Wait a few minutes and try again."
                401, 403 -> "Instagram rejected the session (HTTP $lastCode). Re-sign in via Settings → Accounts & Cookies."
                404 -> "Profile @$username was not found on Instagram."
                else -> "Could not load @$username's profile (HTTP $lastCode). Try opening Settings → Accounts & Cookies → Sign in to Instagram again, or paste the direct /stories/$username/ link."
            }
            throw IllegalStateException(detail)
        }
        ClipFetchApp.appendLog("IGStory", "Resolved @$username -> userId=$userId")

        // 2. Fetch active stories reel using MODERN Instagram GraphQL (PolarisStoriesV3ReelPageStandaloneQuery)
        //    + live /stories/<username>/ WebView interception (permanent, immune to doc_id rotations!)
        // Full recursive walker so deeply nested Relay blobs (require -> __bbox -> result -> data -> ...)
        // always yield ALL story video/photo items regardless of wrapper key names!
        fun extractItemsDeep(obj: Any?, out: MutableList<JSONObject>, depth: Int = 0) {
            if (depth > 28 || obj == null) return
            when (obj) {
                is JSONObject -> {
                    val vv = obj.optJSONArray("video_versions")
                    val imgCands = obj.optJSONObject("image_versions2")?.optJSONArray("candidates")
                    val hasVideo = vv != null && vv.length() > 0
                    val hasImg = imgCands != null && imgCands.length() > 0
                    if (hasVideo || hasImg) {
                        out.add(obj)
                        return
                    }
                    val keys = obj.keys()
                    while (keys.hasNext()) {
                        val k = keys.next()
                        if (k == "extensions" || k == "viewer" || k == "friendship_status") continue
                        extractItemsDeep(obj.opt(k), out, depth + 1)
                    }
                }
                is JSONArray -> {
                    for (i in 0 until obj.length()) extractItemsDeep(obj.opt(i), out, depth + 1)
                }
            }
        }

        fun parseStoryItems(raw: String): JSONArray {
            if (!raw.trimStart().startsWith("{")) return JSONArray()
            return try {
                val rJson = JSONObject(raw)
                val found = mutableListOf<JSONObject>()
                val seenPk = mutableSetOf<String>()
                extractItemsDeep(rJson, found)
                val out = JSONArray()
                for (it in found) {
                    val pk = it.optStr("pk").ifBlank { it.optStr("id") }.ifBlank { it.toString().take(48) }
                    if (seenPk.add(pk)) out.put(it)
                }
                out
            } catch (_: Exception) {
                JSONArray()
            }
        }

        var itemsArr = JSONArray()
        var isHighlightFallback = false

        // A) Primary: Modern Instagram GraphQL POST (doc_id=28449850404637481 - PolarisStoriesV3ReelPageStandaloneQuery)
        val gqlBodyStr = "doc_id=28449850404637481&variables=" + java.net.URLEncoder.encode(
            """{"media_id":null,"reel_ids_arr":["$userId"],"__relay_internal__pv__PolarisCommunityNoteStoriesLabelEnabledrelayprovider":true}""",
            "UTF-8"
        )
        try {
            val gConn = URL("https://www.instagram.com/graphql/query").openConnection() as HttpURLConnection
            gConn.requestMethod = "POST"
            gConn.doOutput = true
            gConn.connectTimeout = 8000
            gConn.readTimeout = 10000
            apiHeaders.forEach { (k, v) -> gConn.setRequestProperty(k, v) }
            gConn.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
            gConn.setRequestProperty("X-FB-Friendly-Name", "PolarisStoriesV3ReelPageStandaloneQuery")
            gConn.outputStream.use { it.write(gqlBodyStr.toByteArray()) }
            val gCode = gConn.responseCode
            val gResp = if (gCode in 200..299) gConn.inputStream.bufferedReader().use { it.readText() } else ""
            gConn.disconnect()
            val gItems = parseStoryItems(gResp)
            ClipFetchApp.appendLog("IGStory", "GQL PolarisStoriesV3 -> HTTP $gCode len=${gResp.length} items=${gItems.length()}")
            if (gItems.length() > 0) itemsArr = gItems
        } catch (e: Exception) {
            ClipFetchApp.appendLog("IGStory", "GQL err ${e.message}")
        }

        // B) Permanent Fallback: Load https://www.instagram.com/stories/<username>/ inside real logged-in WebView!
        //    Instagram's own web player sends its exact live doc_id, fb_dtsg, lsd, cookies & TLS automatically!
        val pageFetcher = igStoriesPageFetcher
        if (itemsArr.length() == 0 && pageFetcher != null) {
            ClipFetchApp.appendLog("IGStory", "Loading live /stories/$username/ in authenticated WebView…")
            val payloads = pageFetcher(username, userId)
            val seenPk = mutableSetOf<String>()
            val merged = JSONArray()
            for (raw in payloads) {
                val parsed = parseStoryItems(raw)
                for (i in 0 until parsed.length()) {
                    val it = parsed.optJSONObject(i) ?: continue
                    val pk = it.optStr("pk").ifBlank { it.optStr("id") }.ifBlank { it.toString().take(48) }
                    if (seenPk.add(pk)) merged.put(it)
                }
            }
            ClipFetchApp.appendLog("IGStory", "Live WebView captured ${payloads.size} JSON blob(s) -> items=${merged.length()}")
            if (merged.length() > 0) itemsArr = merged
        }

        // C) Fallback: check Highlight tray if live 24h stories are genuinely empty
        if (itemsArr.length() == 0) {
            val hlTrayUrl = "https://www.instagram.com/api/v1/highlights/$userId/highlights_tray/"
            val hlBody = igApiGet(hlTrayUrl)
            if (hlBody.trimStart().startsWith("{")) {
                val hlId = try {
                    JSONObject(hlBody).optJSONArray("tray")?.optJSONObject(0)?.optStr("id").orEmpty()
                } catch (_: Exception) { "" }
                if (hlId.isNotBlank()) {
                    val hlGqlBody = "doc_id=28449850404637481&variables=" + java.net.URLEncoder.encode(
                        """{"media_id":null,"reel_ids_arr":["$hlId"],"__relay_internal__pv__PolarisCommunityNoteStoriesLabelEnabledrelayprovider":true}""",
                        "UTF-8"
                    )
                    try {
                        val hc = URL("https://www.instagram.com/graphql/query").openConnection() as HttpURLConnection
                        hc.requestMethod = "POST"
                        hc.doOutput = true
                        hc.connectTimeout = 8000
                        hc.readTimeout = 10000
                        apiHeaders.forEach { (k, v) -> hc.setRequestProperty(k, v) }
                        hc.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
                        hc.outputStream.use { it.write(hlGqlBody.toByteArray()) }
                        val hResp = if (hc.responseCode in 200..299) hc.inputStream.bufferedReader().use { it.readText() } else ""
                        hc.disconnect()
                        val hlItems = parseStoryItems(hResp)
                        if (hlItems.length() > 0) {
                            itemsArr = hlItems
                            isHighlightFallback = true
                            ClipFetchApp.appendLog("IGStory", "Loaded Highlight $hlId (${hlItems.length()} items)")
                        }
                    } catch (_: Exception) {
                    }
                }
            }
        }

        if (itemsArr.length() == 0) {
            throw IllegalStateException(
                "@$username has no active 24h stories or accessible highlights right now (or the account is private and you don't follow them).\n\nTip: Paste the direct /stories/$username/<id>/ link if you are viewing it in Instagram."
            )
        }

        val dlHeaders = mapOf("User-Agent" to MOBILE_UA, "Referer" to "https://www.instagram.com/", "Cookie" to igCookie)
        val pickedItems = mutableListOf<JSONObject>()
        for (i in 0 until itemsArr.length()) {
            val itObj = itemsArr.optJSONObject(i) ?: continue
            val pk = itObj.optStr("pk").ifBlank { itObj.optStr("id").substringBefore("_") }
            if (storyId.isNullOrBlank() || pk == storyId) pickedItems.add(itObj)
        }
        if (pickedItems.isEmpty()) {
            // If specific story expired, fall back to showing active stories
            for (i in 0 until itemsArr.length()) itemsArr.optJSONObject(i)?.let { pickedItems.add(it) }
        }

        // Build ordered StoryItem list so MULTIPLE stories preview & download individually with exact quality & size!
        val rawStoryList = mutableListOf<StoryItem>()
        for ((idx, item) in pickedItems.withIndex()) {
            val imgCands = item.optJSONObject("image_versions2")?.optJSONArray("candidates")
            val bestImg = if (imgCands != null && imgCands.length() > 0) imgCands.optJSONObject(0) else null
            val imgUrl = bestImg?.optStr("url").orEmpty()
            val vv = item.optJSONArray("video_versions")
            if (vv != null && vv.length() > 0) {
                val dur = item.optDouble("video_duration", 0.0).takeIf { !it.isNaN() }?.toLong() ?: 0L
                val bestV = vv.optJSONObject(0)
                val vUrl = bestV?.optStr("url").orEmpty()
                if (vUrl.startsWith("http")) {
                    val w = bestV?.optIntSafe("width", 0) ?: 0
                    val h = bestV?.optIntSafe("height", 0) ?: 0
                    rawStoryList.add(
                        StoryItem(
                            index = rawStoryList.size + 1,
                            isVideo = true,
                            url = vUrl,
                            thumbUrl = imgUrl.ifBlank { null },
                            width = w,
                            height = h,
                            durationSec = dur,
                            filesize = 0L,
                            exactSize = false,
                            vcodec = "avc1",
                            acodec = "mp4a",
                            httpHeaders = dlHeaders
                        )
                    )
                }
            } else if (imgUrl.startsWith("http")) {
                rawStoryList.add(
                    StoryItem(
                        index = rawStoryList.size + 1,
                        isVideo = false,
                        url = imgUrl,
                        thumbUrl = imgUrl,
                        width = bestImg?.optIntSafe("width", 0) ?: 0,
                        height = bestImg?.optIntSafe("height", 0) ?: 0,
                        durationSec = 0L,
                        filesize = 0L,
                        exactSize = false,
                        httpHeaders = dlHeaders
                    )
                )
            }
        }
        if (rawStoryList.isEmpty()) throw IllegalStateException("@$username has no downloadable story media right now.")

        val allSizes = parallelHeadSizes(rawStoryList.map { it.url to dlHeaders }, timeoutMs = 5500)
        val storyItems = rawStoryList.mapIndexed { idx, si ->
            val sz = allSizes.getOrElse(idx) { 0L }
            var w = si.width
            var h = si.height
            var d = si.durationSec
            if (si.isVideo && (w <= 0 || h <= 0)) {
                val (pw, ph, pd) = probeVideoMeta(si.url, dlHeaders)
                if (pw > 0 && ph > 0) { w = pw; h = ph }
                if (d <= 0L && pd > 0L) d = pd
            }
            si.copy(filesize = sz, exactSize = sz > 0L, width = w, height = h, durationSec = d)
        }

        // Seed initial LoadedMedia from Story #1 so single-story & initial UI show exact single quality & size!
        val firstStory = storyItems.first()
        val firstTier = if (firstStory.isVideo) stdQualityLabel(firstStory.width, firstStory.height) else 0
        val firstFormats = if (firstStory.isVideo) {
            listOf(
                FormatInfo(
                    formatId = "story-1",
                    ext = "mp4",
                    kind = "video+audio",
                    width = firstStory.width,
                    height = firstStory.height,
                    fps = 0,
                    vcodec = firstStory.vcodec,
                    acodec = firstStory.acodec,
                    protocol = "https",
                    tbr = if (firstStory.filesize > 0L && firstStory.durationSec > 0L) (firstStory.filesize * 8.0) / (firstStory.durationSec * 1000.0) else 0.0,
                    filesize = firstStory.filesize,
                    exactSize = firstStory.exactSize,
                    url = firstStory.url,
                    note = "Story 1/${storyItems.size}",
                    httpHeaders = dlHeaders
                )
            )
        } else emptyList()
        val firstPhotos = if (!firstStory.isVideo) {
            listOf(PhotoItem(1, firstStory.url, firstStory.width, firstStory.height, "jpg", firstStory.filesize, firstStory.exactSize))
        } else emptyList()
        val totalCount = storyItems.size

        return LoadedMedia(
            platform = "instagram",
            mediaType = if (totalCount > 1) "carousel" else if (firstStory.isVideo) "video" else "photo",
            url = rawUrl,
            targetUrl = targetUrl,
            title = cleanDisplayTitle(
                when {
                    isHighlightFallback -> "$username Highlight ($totalCount items)"
                    totalCount == 1 -> "$username Story"
                    else -> "$username Stories ($totalCount items)"
                },
                username
            ),
            author = "@$username",
            durationSec = firstStory.durationSec,
            uploadYear = "",
            thumbUrl = firstStory.thumbUrl ?: firstStory.url,
            hasVideos = firstStory.isVideo,
            hasPhotos = !firstStory.isVideo,
            isAudioOnly = false,
            availableQualities = if (firstTier > 0) listOf(firstTier) else emptyList(),
            formats = firstFormats,
            photos = firstPhotos,
            previewUrl = if (firstStory.isVideo) firstStory.url else null,
            previewHeaders = dlHeaders,
            storyItems = storyItems
        )
    }

    /**
     * Watermark-free Snapchat Spotlight / Snap / Story extractor.
     * Uses real Chromium WebView FIRST when available (bypasses Snapchat Envoy API Gateway HTTP 400 TLS/HTTP2 checks!),
     * parses __NEXT_DATA__ + intercepted sc-cdn.net MP4/JPG streams, and falls back to HTTP / yt-dlp.
     */
    private fun extractSnapchatFast(rawUrl: String): LoadedMedia? {
        return try {
            val t0 = System.currentTimeMillis()
            // Keep the full Spotlight URL (removing only #fragment) so share_id/locale work when required
            val cleanUrl = rawUrl.trim().substringBefore("#")
            val scHeaders = mapOf("User-Agent" to MOBILE_UA, "Referer" to "https://www.snapchat.com/")
            var finalUrl = cleanUrl
            var html = ""
            var nextJsonStr = ""
            val videoUrls = linkedSetOf<String>()
            val thumbUrlsForClean = linkedSetOf<String>()
            val photoCandidates = mutableListOf<Triple<String, Int, Int>>()
            var title = ""
            var author = "Snapchat"
            var thumb: String? = null
            var durSec = 0L
            var defaultW = 0
            var defaultH = 0

            // For public account snaps (/add/<user>/<snapId> or /@<user>/<snapId>), match the EXACT snapId!
            // Never pick an unrelated Spotlight feed video from the profile page!
            val snapIdFull = Regex("""snapchat\.com/(?:add/|@)[A-Za-z0-9._-]+/([A-Za-z0-9_-]{16,})""", RegexOption.IGNORE_CASE)
                .find(cleanUrl)?.groupValues?.get(1).orEmpty()
            val snapIdPrefix = if (snapIdFull.length >= 18) snapIdFull.take(20) else snapIdFull
            val isPublicAccountSnap = snapIdPrefix.isNotBlank()
            if (isPublicAccountSnap) {
                ClipFetchApp.appendLog("Snapchat", "Matching exact account snap prefix=$snapIdPrefix")
            }

            // 1. Primary: real Chromium WebView (bypasses API Gateway 400 Bad Request completely!)
            var lastWebStatus = 0
            var exactSnapMatched = false
            // Compute UNIQUE snap segment (first ~24 chars of /add/<user>/<id> are the SHARED Story ID!)
            val snapUniqueId = when {
                snapIdFull.isBlank() -> ""
                "ZwAA" in snapIdFull -> snapIdFull.substringAfter("ZwAA").take(14)
                "wAA" in snapIdFull -> snapIdFull.substringAfter("wAA").take(14)
                snapIdFull.length > 26 -> snapIdFull.substring(20).take(14)
                else -> snapIdFull
            }
            val fetcher = webPageFetcher
            if (fetcher != null) {
                var wRes = fetcher(cleanUrl, true, 16000L)
                // If a Spotlight URL returned HTTP 404 or no video, try official /embed endpoints and creator profile (strictly scoped to this Spotlight ID!)
                val spotIdForEmbed = Regex("""snapchat\.com/(?:@[^/]+/)?spotlight/([A-Za-z0-9_-]{12,})""", RegexOption.IGNORE_CASE)
                    .find(cleanUrl)?.groupValues?.get(1).orEmpty()
                val spotUserFromFinal = Regex("""snapchat\.com/@([A-Za-z0-9._-]+)/spotlight/""", RegexOption.IGNORE_CASE)
                    .find(wRes?.finalUrl.orEmpty())?.groupValues?.get(1).orEmpty()
                    .ifBlank {
                        Regex("""snapchat\.com/@([A-Za-z0-9._-]+)/spotlight/""", RegexOption.IGNORE_CASE)
                            .find(cleanUrl)?.groupValues?.get(1).orEmpty()
                    }
                if (spotIdForEmbed.isNotBlank() && (wRes == null || wRes.httpStatus == 404 || wRes.videoUrls.isEmpty())) {
                    val embedCandidates = buildList {
                        add("https://www.snapchat.com/spotlight/$spotIdForEmbed/embed")
                        if (spotUserFromFinal.isNotBlank()) {
                            add("https://www.snapchat.com/@$spotUserFromFinal/spotlight/$spotIdForEmbed/embed")
                        }
                    }
                    var recovered = false
                    var sawUnavailable = false
                    for (embedUrl in embedCandidates) {
                        ClipFetchApp.appendLog("Snapchat", "Trying official /embed fallback -> $embedUrl")
                        val embedRes = fetcher(embedUrl, true, 10000L)
                        if (embedRes != null && embedRes.videoUrls.isNotEmpty()) {
                            wRes = embedRes
                            recovered = true
                            ClipFetchApp.appendLog("Snapchat", "Official /embed recovered ${embedRes.videoUrls.size} video URL(s)!")
                            break
                        }
                        val eh = embedRes?.html.orEmpty().lowercase(java.util.Locale.US)
                        if ("sorry, this content is not available" in eh || "this content is not available" in eh || "content isn't available" in eh) {
                            sawUnavailable = true
                        }
                    }
                    // Final scoped fallback: check creator's public profile ONLY for this exact Spotlight ID!
                    if (!recovered && spotUserFromFinal.isNotBlank()) {
                        val profileUrl = "https://www.snapchat.com/@$spotUserFromFinal"
                        ClipFetchApp.appendLog("Snapchat", "Checking creator profile strictly for $spotIdForEmbed -> $profileUrl")
                        val pRes = fetcher(profileUrl, true, 11000L)
                        if (pRes != null && pRes.html.isNotBlank()) {
                            val unescP = unescapeWebString(pRes.html)
                            val needle = if (unescP.contains(spotIdForEmbed.take(36))) spotIdForEmbed.take(36)
                                else if (spotIdForEmbed.length > 26 && unescP.contains(spotIdForEmbed.substring(20).take(14))) spotIdForEmbed.substring(20).take(14)
                                else ""
                            if (needle.isNotEmpty()) {
                                val mi = unescP.indexOf(needle)
                                val slice = unescP.substring((mi - 1200).coerceAtLeast(0), (mi + 2800).coerceAtMost(unescP.length))
                                val scoped = Regex("""https?://(?:bolt-gcdn|cf-st)\.sc-cdn\.net/[^\s"'<>\\]+""")
                                    .findAll(slice).map { it.value }.toList()
                                if (scoped.any { val lu = unwrapSnapCdnUrl(it).lowercase(java.util.Locale.US); ".1034.irzxsoy" in lu || ".27.irzxsoy" in lu || ".mp4" in lu }) {
                                    wRes = pRes.copy(videoUrls = scoped, httpStatus = 200)
                                    recovered = true
                                    ClipFetchApp.appendLog("Snapchat", "Recovered ${scoped.size} scoped URL(s) from @$spotUserFromFinal profile!")
                                }
                            }
                        }
                    }
                    if (!recovered && sawUnavailable) {
                        throw IllegalStateException(
                            "Snapchat does not expose this Spotlight on the web (\"This content is not available\"). Even if it plays inside the Snapchat app, some Spotlights are app-only and cannot be downloaded via web."
                        )
                    }
                }
                if (wRes != null) {
                    lastWebStatus = wRes.httpStatus
                    finalUrl = wRes.finalUrl.ifBlank { cleanUrl }
                    if (lastWebStatus == 404) {
                        throw IllegalStateException(
                            "Snapchat does not expose this Spotlight/snap on the web (HTTP 404). Even if it plays inside the Snapchat app, some creators restrict playback to the app only."
                        )
                    }
                    html = wRes.html
                    nextJsonStr = wRes.nextData
                    if (wRes.title.isNotBlank()) {
                        title = wRes.title.replace(Regex("""\s*\|\s*Snapchat.*$""", RegexOption.IGNORE_CASE), "").trim()
                    }
                    // If this is a specific /add/<user>/<snapId> link, try the FULL/UNIQUE snap ID FIRST (never shared story prefix!).
                    if (isPublicAccountSnap && html.isNotBlank()) {
                        val unescHtml = unescapeWebString(html)
                        val exactNeedle = when {
                            snapIdFull.length >= 28 && unescHtml.contains(snapIdFull.take(40)) -> snapIdFull.take(40)
                            snapUniqueId.length >= 8 && unescHtml.contains(snapUniqueId) -> snapUniqueId
                            else -> ""
                        }
                        if (exactNeedle.isNotEmpty()) {
                            val matchIdx = unescHtml.indexOf(exactNeedle)
                            val windowStart = (matchIdx - 1200).coerceAtLeast(0)
                            val windowEnd = (matchIdx + 2400).coerceAtMost(unescHtml.length)
                            val slice = unescHtml.substring(windowStart, windowEnd)
                            val scopedUrls = Regex("""https?://(?:bolt-gcdn|cf-st)\.sc-cdn\.net/[^\s"'<>\\]+""")
                                .findAll(slice).map { it.value }.toList()
                            if (scopedUrls.any { val lu = unwrapSnapCdnUrl(it).lowercase(java.util.Locale.US); ".1034.irzxsoy" in lu || ".27.irzxsoy" in lu || ".mp4" in lu }) {
                                scopedUrls.forEach { videoUrls.add(it) }
                                exactSnapMatched = true
                                ClipFetchApp.appendLog("Snapchat", "Matched ${scopedUrls.size} URL(s) strictly scoped to UNIQUE id $exactNeedle!")
                            }
                        }
                    }
                    // Add JS-extracted URLs (exact match when found, or ALL clean story snaps when Snapchat redirected to the profile story!).
                    if (!exactSnapMatched) {
                        wRes.videoUrls.forEach { vu ->
                            if (vu.startsWith("http") && ("sc-cdn.net" in vu || ".mp4" in vu.lowercase())) videoUrls.add(vu)
                        }
                    }
                    wRes.interceptedMedia.forEach { mu ->
                        if (mu.startsWith("http") && (".mp4" in mu.lowercase() || ("sc-cdn.net" in mu && "media" in mu.lowercase()))) {
                            if ("preview" !in mu.lowercase() && ".jpg" !in mu.lowercase() && ".png" !in mu.lowercase() && ".webp" !in mu.lowercase()) {
                                videoUrls.add(mu)
                            }
                        }
                    }
                    wRes.imageUrls.forEach { iu ->
                        if (iu.startsWith("http") && "sc-cdn.net" in iu) {
                            thumbUrlsForClean.add(iu)
                            if (thumb == null) thumb = iu
                        }
                    }
                    ClipFetchApp.appendLog("Snapchat", "WebView got html=${html.length} next=${nextJsonStr.length} vids=${videoUrls.size} intercepted=${wRes.interceptedMedia.size}")
                }
            }

            // 2. Fallback HTTP GET (in case WebView returned nothing or isn't registered)
            if (html.isBlank() && nextJsonStr.isBlank() && videoUrls.isEmpty()) {
                try {
                    val conn = URL(cleanUrl).openConnection() as HttpURLConnection
                    conn.requestMethod = "GET"
                    conn.instanceFollowRedirects = true
                    conn.connectTimeout = 8000
                    conn.readTimeout = 10000
                    conn.setRequestProperty("User-Agent", MOBILE_UA)
                    conn.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                    conn.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                    if (conn.responseCode in 200..299) {
                        finalUrl = conn.url.toString()
                        html = conn.inputStream.bufferedReader().use { it.readText() }
                    } else {
                        ClipFetchApp.appendLog("Snapchat", "HTTP fallback got ${conn.responseCode}")
                    }
                    conn.disconnect()
                } catch (_: Exception) {
                }
            }

            // 3. Parse __NEXT_DATA__ (Spotlight + Stories + Public Profile snaps!)
            // Prioritize CLEAN source URLs (snapUrls.mediaUrl > videoMetadata.contentUrl > intercepted > og:video)
            // and scope width/height strictly to the video object so unrelated banner sizes never pollute "(4K)"!
            val cleanPriorityVideos = linkedSetOf<String>()
            if (nextJsonStr.isBlank() && html.isNotBlank()) {
                nextJsonStr = Regex("""<script[^>]*id="__NEXT_DATA__"[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
                    .find(html)?.groupValues?.get(1).orEmpty()
            }
            if (nextJsonStr.isNotBlank()) {
                try {
                    val root = JSONObject(nextJsonStr)
                    fun extractStrOrValue(obj: JSONObject?, key: String): String {
                        if (obj == null || !obj.has(key) || obj.isNull(key)) return ""
                        val v = obj.opt(key)
                        return when (v) {
                            is String -> v
                            is JSONObject -> v.optStr("value").ifBlank { v.optStr("url") }
                            else -> ""
                        }
                    }
                    fun walkJson(obj: Any?) {
                        when (obj) {
                            is JSONObject -> {
                                // When a specific public account snap ID was pasted (/add/<user>/<snapId>),
                                // IGNORE unrelated Spotlight/profile items whose JSON object doesn't belong to that snapId!
                                val isMatchingSnapObj = if (isPublicAccountSnap) {
                                    val selfRaw = obj.toString()
                                    selfRaw.contains(snapIdPrefix) && selfRaw.length < 12000
                                } else true

                                if (isMatchingSnapObj) {
                                    // Clean Spotlight / Story snap source!
                                    if (obj.has("snapUrls")) {
                                        val su = obj.optJSONObject("snapUrls")
                                        val mu = extractStrOrValue(su, "mediaUrl")
                                        val previewImg = extractStrOrValue(su, "mediaPreviewUrl")
                                        val isVideo = mu.contains(".mp4", ignoreCase = true) ||
                                            obj.optIntSafe("snapMediaType", -1) == 1 ||
                                            obj.optStr("mediaType").equals("VIDEO", ignoreCase = true)
                                        if (mu.startsWith("http")) {
                                            if (isVideo) cleanPriorityVideos.add(mu)
                                            else photoCandidates.add(Triple(mu, defaultW, defaultH))
                                        }
                                        if (thumb == null && previewImg.startsWith("http")) thumb = previewImg
                                        val w = obj.optIntSafe("width", 0)
                                        val h = obj.optIntSafe("height", 0)
                                        if (w in 200..4096 && h in 200..4096) { defaultW = w; defaultH = h }
                                    }
                                    // Scoped videoMetadata block (exact contentUrl + thumbnailUrl + true dims!)
                                    if (obj.has("videoMetadata")) {
                                        val vm = obj.optJSONObject("videoMetadata")
                                        val cu = extractStrOrValue(vm, "contentUrl")
                                        val th = extractStrOrValue(vm, "thumbnailUrl")
                                        if (cu.startsWith("http")) cleanPriorityVideos.add(cu)
                                        if (thumb == null && th.startsWith("http")) thumb = th
                                        val w = vm?.optIntSafe("width", 0) ?: 0
                                        val h = vm?.optIntSafe("height", 0) ?: 0
                                        if (w in 200..4096 && h in 200..4096) { defaultW = w; defaultH = h }
                                    }
                                    if (obj.has("mediaUrl")) {
                                        val mu = extractStrOrValue(obj, "mediaUrl")
                                        if (mu.startsWith("http") && ("sc-cdn.net" in mu || ".mp4" in mu.lowercase())) {
                                            if (mu.contains(".mp4", ignoreCase = true) || obj.optIntSafe("snapMediaType", -1) == 1) {
                                                cleanPriorityVideos.add(mu)
                                            } else if (mu.contains(".jpg", ignoreCase = true) || mu.contains(".jpeg", ignoreCase = true) || mu.contains(".png", ignoreCase = true)) {
                                                photoCandidates.add(Triple(mu, defaultW, defaultH))
                                            }
                                        }
                                    }
                                    if (durSec <= 0L) {
                                        val dMs = obj.optLongSafe("durationMs", 0L)
                                        if (dMs > 0L) durSec = dMs / 1000L
                                    }
                                }
                                if (title.isBlank()) {
                                    val cand = obj.optStr("description").ifBlank { obj.optStr("name") }
                                    if (cand.length in 3..120 && "Snapchat" !in cand) title = cand
                                }
                                if (author == "Snapchat") {
                                    val cr = obj.optStr("displayName").ifBlank { obj.optStr("username") }
                                    if (cr.length in 2..40) author = cr
                                }
                                if (thumb == null && isMatchingSnapObj) {
                                    val th = extractStrOrValue(obj, "thumbnailUrl").ifBlank { extractStrOrValue(obj, "previewUrl") }
                                    if (th.startsWith("http")) thumb = th
                                }
                                val keys = obj.keys()
                                while (keys.hasNext()) walkJson(obj.opt(keys.next()))
                            }
                            is JSONArray -> {
                                for (i in 0 until obj.length()) walkJson(obj.opt(i))
                            }
                        }
                    }
                    walkJson(root)
                } catch (_: Exception) {
                }
            }
            // Step 3b: Extract Snapchat's structured `snapList` items WITH timestamps so 24-hour stories
            // appear in EXACT chronological serial order (oldest -> newest, preserving interleaved photos & videos!).
            data class RawSnapEntry(
                val objId: String,
                val isVideo: Boolean,
                val mediaUrl: String,
                val thumbUrl: String,
                val durationSec: Long,
                val timestampSec: Long,
                val width: Int,
                val height: Int
            )
            val snapListEntries = mutableListOf<RawSnapEntry>()
            val snapListMediaIdRx = Regex("""/([A-Za-z0-9_-]{10,})\.(?:27|1023|1034|256)\.IRZXSOY""", RegexOption.IGNORE_CASE)
            fun parseTimestampSec(obj: JSONObject): Long {
                val rawObj = obj.opt("timestampInSec") ?: obj.opt("timestampMs") ?: obj.opt("uploadTime") ?: return 0L
                val v = when (rawObj) {
                    is JSONObject -> rawObj.optStr("value").toLongOrNull() ?: 0L
                    is Number -> rawObj.toLong()
                    is String -> rawObj.toLongOrNull() ?: 0L
                    else -> 0L
                }
                return if (v > 10_000_000_000L) v / 1000L else v
            }
            fun extractSnapVal(obj: JSONObject?, key: String): String {
                if (obj == null || !obj.has(key) || obj.isNull(key)) return ""
                val v = obj.opt(key)
                return when (v) {
                    is String -> v
                    is JSONObject -> v.optStr("value").ifBlank { v.optStr("url") }
                    else -> ""
                }
            }
            fun collectSnapLists(node: Any?) {
                when (node) {
                    is JSONObject -> {
                        val sl = node.optJSONArray("snapList")
                        if (sl != null && sl.length() > 0) {
                            for (i in 0 until sl.length()) {
                                val sObj = sl.optJSONObject(i) ?: continue
                                val su = sObj.optJSONObject("snapUrls") ?: continue
                                val mu = extractSnapVal(su, "mediaUrl").let { unwrapSnapCdnUrl(it) }
                                if (!mu.startsWith("http")) continue
                                val pv = extractSnapVal(su, "mediaPreviewUrl").let { unwrapSnapCdnUrl(it) }
                                val mLow = mu.lowercase(java.util.Locale.US)
                                val isPhoto = ".1023.irzxsoy" in mLow ||
                                    "popularimagestory" in mLow ||
                                    (sObj.optIntSafe("snapMediaType", -1) == 0 && ".mp4" !in mLow && ".1034." !in mLow && ".27." !in mLow)
                                val objId = snapListMediaIdRx.find(mu)?.groupValues?.get(1)
                                    ?: snapListMediaIdRx.find(pv)?.groupValues?.get(1)
                                    ?: mu.substringBefore("?").substringAfterLast("/")
                                val ts = parseTimestampSec(sObj)
                                val durMs = sObj.optLongSafe("durationMs", 0L)
                                val w = sObj.optIntSafe("width", 0)
                                val h = sObj.optIntSafe("height", 0)
                                snapListEntries.add(
                                    RawSnapEntry(
                                        objId = objId,
                                        isVideo = !isPhoto,
                                        mediaUrl = mu,
                                        thumbUrl = pv,
                                        durationSec = if (durMs > 0L) durMs / 1000L else 0L,
                                        timestampSec = ts,
                                        width = if (w in 200..4096) w else 0,
                                        height = if (h in 200..4096) h else 0
                                    )
                                )
                            }
                        }
                        val keys = node.keys()
                        while (keys.hasNext()) collectSnapLists(node.opt(keys.next()))
                    }
                    is JSONArray -> {
                        for (i in 0 until node.length()) collectSnapLists(node.opt(i))
                    }
                }
            }
            if (nextJsonStr.isNotBlank()) {
                try { collectSnapLists(JSONObject(nextJsonStr)) } catch (_: Exception) {}
            }
            // Fallback scan of embedded <script> tags containing "snapList" when __NEXT_DATA__ wasn't separated
            if (snapListEntries.isEmpty() && html.isNotBlank() && "\"snapList\"" in html) {
                extractJsonArrayAt(unescapeWebString(html), "snapList")?.let { arrStr ->
                    try {
                        collectSnapLists(JSONObject("{\"snapList\":$arrStr}"))
                    } catch (_: Exception) {}
                }
            }

            // Dedupe ordered snapList entries by objId & sort strictly ascending by timestampSec (oldest -> newest)!
            val orderedSnapEntries = if (snapListEntries.isNotEmpty()) {
                val deduped = snapListEntries.distinctBy { it.objId }
                val nowSec = System.currentTimeMillis() / 1000L
                val active24h = deduped.filter { it.timestampSec > 0L && (nowSec - it.timestampSec) in -3600L..90000L }
                // If at least 1 active 24h snap exists, show ONLY active 24h snaps; otherwise keep all (Highlights)!
                val chosen = if (active24h.isNotEmpty()) active24h else deduped
                if (chosen.any { it.timestampSec > 0L }) {
                    chosen.sortedWith(compareBy<RawSnapEntry> { if (it.timestampSec > 0L) it.timestampSec else Long.MAX_VALUE })
                } else chosen
            } else emptyList()

            // Wait — if this is a public story link (not /spotlight/ and not exact single snap), return ALL 24h stories in serial order!
            val isSpotlightLinkEarly = "/spotlight/" in cleanUrl.lowercase(java.util.Locale.US)
            if (!isSpotlightLinkEarly && !exactSnapMatched && orderedSnapEntries.size > 1) {
                val thumbCleanBasesByIdEarly = linkedMapOf<String, MutableList<String>>()
                orderedSnapEntries.forEach { e ->
                    listOf(e.thumbUrl, e.mediaUrl).forEach { raw ->
                        val u = unwrapSnapCdnUrl(raw)
                        val m = Regex("""(https?://(?:bolt-gcdn|cf-st)\.sc-cdn\.net/[^?\s"'<>\\]+?/([A-Za-z0-9_-]{10,}))\.(?:27|1034|256)\.IRZXSOY""", RegexOption.IGNORE_CASE).find(u)
                        if (m != null) {
                            val list = thumbCleanBasesByIdEarly.getOrPut(m.groupValues[2]) { mutableListOf() }
                            if (m.groupValues[1] !in list) list.add(m.groupValues[1])
                        }
                    }
                }
                val perItemCandidates = orderedSnapEntries.take(40).map { e ->
                    if (e.isVideo) {
                        val cands = linkedSetOf<String>()
                        val bm = Regex("""(https?://(?:bolt-gcdn|cf-st)\.sc-cdn\.net/[^?\s"'<>\\]+?/([A-Za-z0-9_-]{10,}))\.(?:27|1034|256)\.IRZXSOY""", RegexOption.IGNORE_CASE).find(e.mediaUrl)
                        val objId = bm?.groupValues?.get(2) ?: e.objId
                        // Universal zero-watermark law: clean .1034 lives on EXACT same host+bucket as .256 thumbnail!
                        thumbCleanBasesByIdEarly[objId].orEmpty().forEach { tb -> cands.add("$tb.1034.IRZXSOY") }
                        if (bm != null) cands.add("${bm.groupValues[1]}.1034.IRZXSOY")
                        if (objId.length >= 10) cands.add("https://cf-st.sc-cdn.net/d/$objId.1034.IRZXSOY")
                        cands.add(e.mediaUrl)
                        cands.toList()
                    } else {
                        listOf(e.mediaUrl.substringBefore("?"))
                    }
                }
                val flatToProbe = perItemCandidates.flatten().distinct()
                val flatSizes = parallelHeadSizes(flatToProbe.map { it to scHeaders }, timeoutMs = 7000)
                val sizeByUrl = flatToProbe.zip(flatSizes).toMap()

                val serialStories = mutableListOf<StoryItem>()
                orderedSnapEntries.take(40).forEachIndexed { idx, e ->
                    val cands = perItemCandidates[idx]
                    val bestUrl = if (e.isVideo) {
                        cands.firstOrNull { (sizeByUrl[it] ?: 0L) > 10_000L } ?: e.mediaUrl
                    } else e.mediaUrl.substringBefore("?")
                    val bestSz = sizeByUrl[bestUrl] ?: 0L
                    if (e.isVideo && bestSz <= 10_000L && ".1034." !in bestUrl.lowercase(java.util.Locale.US)) return@forEachIndexed
                    val th = if (e.isVideo) {
                        val tb = thumbCleanBasesByIdEarly[e.objId]?.firstOrNull()
                        if (tb != null) "$tb.256.IRZXSOY"
                        else if (e.thumbUrl.startsWith("http")) e.thumbUrl
                        else "https://cf-st.sc-cdn.net/d/${e.objId}.256.IRZXSOY"
                    } else bestUrl
                    var w = e.width
                    var h = e.height
                    var d = e.durationSec
                    if (e.isVideo && (w <= 0 || h <= 0)) {
                        val (pw, ph, pd) = probeVideoMeta(bestUrl, scHeaders)
                        if (pw > 0 && ph > 0) { w = pw; h = ph }
                        if (d <= 0L && pd > 0L) d = pd
                    }
                    serialStories.add(
                        StoryItem(
                            index = serialStories.size + 1,
                            isVideo = e.isVideo,
                            url = bestUrl,
                            thumbUrl = th,
                            width = w,
                            height = h,
                            durationSec = d,
                            filesize = bestSz,
                            exactSize = bestSz > 0L,
                            vcodec = if (e.isVideo) "avc1" else "none",
                            acodec = if (e.isVideo) "mp4a" else "none",
                            httpHeaders = scHeaders,
                            timestampSec = e.timestampSec
                        )
                    )
                }
                if (serialStories.size > 1) {
                    val firstS = serialStories.first()
                    val firstTier = if (firstS.isVideo) stdQualityLabel(firstS.width, firstS.height) else 0
                    val firstFormats = if (firstS.isVideo) {
                        listOf(
                            FormatInfo(
                                formatId = "story-1",
                                ext = "mp4",
                                kind = "video+audio",
                                width = firstS.width,
                                height = firstS.height,
                                fps = 0,
                                vcodec = "avc1",
                                acodec = "mp4a",
                                protocol = "https",
                                tbr = if (firstS.filesize > 0L && firstS.durationSec > 0L) (firstS.filesize * 8.0) / (firstS.durationSec * 1000.0) else 0.0,
                                filesize = firstS.filesize,
                                exactSize = firstS.exactSize,
                                url = firstS.url,
                                note = "Story 1/${serialStories.size} · Clean MP4",
                                httpHeaders = scHeaders
                            )
                        )
                    } else emptyList()
                    val firstPhotos = if (!firstS.isVideo) {
                        listOf(PhotoItem(1, firstS.url, firstS.width, firstS.height, "jpg", firstS.filesize, firstS.exactSize))
                    } else emptyList()
                    ClipFetchApp.appendLog("Snapchat", "Serial 24h snapList: ${serialStories.size} items (oldest -> newest)")
                    return LoadedMedia(
                        platform = "snapchat",
                        mediaType = "carousel",
                        url = rawUrl,
                        targetUrl = finalUrl,
                        title = cleanDisplayTitle("${title.ifBlank { "$author Stories" }} (${serialStories.size} items)", author),
                        author = author,
                        durationSec = firstS.durationSec,
                        uploadYear = "",
                        thumbUrl = firstS.thumbUrl ?: firstS.url,
                        hasVideos = firstS.isVideo,
                        hasPhotos = !firstS.isVideo,
                        isAudioOnly = false,
                        availableQualities = if (firstTier > 0) listOf(firstTier) else emptyList(),
                        formats = firstFormats,
                        photos = firstPhotos,
                        previewUrl = if (firstS.isVideo) firstS.url else null,
                        previewHeaders = scHeaders,
                        storyItems = serialStories
                    )
                }
            }

            // Merge clean __NEXT_DATA__ URLs FIRST, then intercepted/non-og videoUrls, and log every distinct URL!
            val mergedVideos = linkedSetOf<String>()
            mergedVideos.addAll(cleanPriorityVideos)
            mergedVideos.addAll(videoUrls)
            videoUrls.clear()
            videoUrls.addAll(mergedVideos)
            videoUrls.take(6).forEachIndexed { i, u ->
                ClipFetchApp.appendLog("SnapchatURL", "#$i: ${u.take(180)}")
            }
            ClipFetchApp.appendLog("Snapchat", "cleanUrls=${cleanPriorityVideos.size} totalUrls=${videoUrls.size} dims=${defaultW}x${defaultH} thumb=${thumb != null}")

            // 4. Fallback regex over rendered HTML (handles hydration blobs & video tags)
            if (html.isNotBlank()) {
                if (videoUrls.isEmpty()) {
                    Regex("""property="og:video(?::secure_url)?"[^>]*content="(https?:[^"]+)"""").findAll(html).forEach {
                        videoUrls.add(decodeHtmlEntities(it.groupValues[1]))
                    }
                    Regex(""""contentUrl"\s*:\s*"(https?:[^"]+(?:\.mp4|sc-cdn\.net)[^"]*)"""").findAll(html).forEach {
                        videoUrls.add(unescapeWebString(it.groupValues[1]))
                    }
                    Regex("""https://(?:cf-st|bolt-gcdn)\.sc-cdn\.net/[^\s"'<>\\]+\.mp4[^\s"'<>\\]*""").findAll(unescapeWebString(html)).forEach {
                        videoUrls.add(it.value)
                    }
                }
                if (title.isBlank()) {
                    title = Regex("""property="og:title"[^>]*content="([^"]+)"""").find(html)?.groupValues?.get(1)
                        ?.let { decodeHtmlEntities(it).replace(Regex("""\s*\|\s*Snapchat.*$""", RegexOption.IGNORE_CASE), "").trim() }
                        .orEmpty()
                }
                if (thumb == null) {
                    thumb = Regex("""property="og:image"[^>]*content="(https?:[^"]+)"""").find(html)?.groupValues?.get(1)
                        ?.let { decodeHtmlEntities(it) }
                }
                if (durSec <= 0L) {
                    Regex(""""duration"\s*:\s*"(PT[^"]+)"""").find(html)?.groupValues?.get(1)?.let {
                        durSec = parseIsoDurationSec(it)
                    }
                }
            }

            // Keep ONLY real video MP4 streams — filter out _FMjpeg / .256 thumbnails!
            // AND ALWAYS derive the CLEAN NO-WATERMARK `.1034.IRZXSOY` master stream from `.27.IRZXSOY` (SpotlightSharing)!
            val derivedClean = linkedSetOf<String>()
            val watermarkedFallback = linkedSetOf<String>()
            val mediaIdRegex = Regex("""(https?://(?:bolt-gcdn|cf-st)\.sc-cdn\.net/[^?\s"'<>\\]+?/([A-Za-z0-9_-]{10,}))\.(?:27|1034|256)\.IRZXSOY""", RegexOption.IGNORE_CASE)
            // UNIVERSAL SNAPCHAT CLEAN-VIDEO LAW:
            // Watermarked .27.IRZXSOY uses a sharing bucket prefix (/u/, /z/, /o/, etc.), while the CLEAN ZERO-WATERMARK
            // .1034.IRZXSOY master MP4 lives on the EXACT SAME host + bucket prefix as the .256.IRZXSOY thumbnail/poster!
            // (Verified live across /bk/, /d/, AND /3/ buckets!)
            val thumbCleanBasesById = linkedMapOf<String, MutableList<String>>()
            fun recordCleanBaseFromThumb(rawUrl: String) {
                val u = unwrapSnapCdnUrl(rawUrl.trimEnd('\\', '"', '\''))
                val m = mediaIdRegex.find(u) ?: return
                val base = m.groupValues[1]
                val objId = m.groupValues[2]
                val list = thumbCleanBasesById.getOrPut(objId) { mutableListOf() }
                if (base !in list) list.add(base)
            }
            thumb?.let { recordCleanBaseFromThumb(it) }
            thumbUrlsForClean.forEach { recordCleanBaseFromThumb(it) }
            videoUrls.forEach { recordCleanBaseFromThumb(it) }
            photoCandidates.forEach { recordCleanBaseFromThumb(it.first) }
            if (html.isNotBlank()) {
                Regex("""https?://(?:bolt-gcdn|cf-st)\.sc-cdn\.net/[^\s"'<>\\]+?\.256\.IRZXSOY""", RegexOption.IGNORE_CASE)
                    .findAll(unescapeWebString(html))
                    .forEach { recordCleanBaseFromThumb(it.value) }
            }

            for (rawCandidate in videoUrls) {
                val unwrapped = unwrapSnapCdnUrl(rawCandidate.trimEnd('\\', '"', '\''))
                val u = unwrapped.trimEnd('\\', '"', '\'')
                val low = u.lowercase(java.util.Locale.US)
                if (!u.startsWith("http")) continue
                // Snapchat Story PHOTO items use `.1023.IRZXSOY` (`PopularImageStory`) — keep as FULL-RES PHOTOS!
                if (".1023.irzxsoy" in low || "popularimagestory" in low) {
                    val cleanPhoto = u.substringBefore("?")
                    if (photoCandidates.none { it.first == cleanPhoto }) {
                        photoCandidates.add(Triple(cleanPhoto, 0, 0))
                    }
                    if (thumb == null) thumb = cleanPhoto
                    continue
                }
                // Skip low-res JPEG / WebP / thumbnail URLs (already indexed into thumbCleanBasesById above!)
                if ("_fmjpeg" in low || "_fmwebp" in low || ".jpg" in low || ".jpeg" in low || ".png" in low || ".webp" in low || ".256.irzxsoy" in low) {
                    if (thumb == null && (".256.irzxsoy" in low || "_fmjpeg" in low)) thumb = u
                    continue
                }
                val idMatch = mediaIdRegex.find(u)
                if (idMatch != null) {
                    val basePrefix = idMatch.groupValues[1]
                    val snapObjId = idMatch.groupValues[2]
                    val thumbBases = thumbCleanBasesById[snapObjId].orEmpty()
                    val cleanCfD = "https://cf-st.sc-cdn.net/d/$snapObjId.1034.IRZXSOY"
                    val cleanSameHost = "$basePrefix.1034.IRZXSOY"
                    val thumbUrlCand = thumbBases.firstOrNull()?.let { "$it.256.IRZXSOY" } ?: "https://cf-st.sc-cdn.net/d/$snapObjId.256.IRZXSOY"
                    val shareUrl = "$basePrefix.27.IRZXSOY"
                    if (thumb == null) thumb = thumbUrlCand
                    // Priority #1: EXACT thumbnail/poster host+bucket prefix (covers /3/, /bk/, /d/, & ALL future buckets!)
                    thumbBases.forEach { tb -> derivedClean.add("$tb.1034.IRZXSOY") }
                    // Priority #2: Same host+bucket prefix as .27
                    derivedClean.add(cleanSameHost)
                    // Priority #3: cf-st.sc-cdn.net/d/<ID>.1034.IRZXSOY
                    derivedClean.add(cleanCfD)
                    watermarkedFallback.add(shareUrl)
                } else if (".m3u8" !in low) {
                    watermarkedFallback.add(u)
                }
            }

            // Strip query strings on dedupe and keep ALL distinct photo items (full-res .1023.IRZXSOY JPEG)
            val distinctPhotoList = photoCandidates.distinctBy { it.first.substringBefore("?") }.take(20)
            // Multi-snap Snapchat Story detection:
            // Count DISTINCT snap object IDs (not duplicate host candidates!) so 2 host URLs for 1 snap never fake a 2-story carousel!
            val isSpotlightLink = "/spotlight/" in cleanUrl.lowercase(java.util.Locale.US)
            val distinctSnapIds = derivedClean.mapNotNull { mediaIdRegex.find(it)?.groupValues?.get(2) }.distinct()
            val isLikelySnapStory = !isSpotlightLink && !exactSnapMatched &&
                (distinctSnapIds.size > 1 || (distinctSnapIds.size + distinctPhotoList.size > 1))

            if (isLikelySnapStory) {
                // Fallback document-order scan: keep interleaved videos & photos in EXACT appearance order
                // (never dump all videos before all photos!), up to 40 unique snaps!
                data class DocItem(val objId: String, val isVideo: Boolean, val videoCands: List<String> = emptyList(), val photoUrl: String = "")
                val orderedDocItems = linkedMapOf<String, DocItem>()
                val videoCandsById = linkedMapOf<String, MutableList<String>>()
                derivedClean.forEach { cu ->
                    val objId = mediaIdRegex.find(cu)?.groupValues?.get(2).orEmpty()
                    if (objId.isNotBlank()) {
                        val list = videoCandsById.getOrPut(objId) { mutableListOf() }
                        if (cu !in list) list.add(cu)
                    }
                }
                val photoById = linkedMapOf<String, String>()
                distinctPhotoList.forEach { (pu, _, _) ->
                    val pid = Regex("""/([A-Za-z0-9_-]{10,})\.1023\.IRZXSOY""", RegexOption.IGNORE_CASE).find(pu)?.groupValues?.get(1)
                        ?: pu.substringBefore("?").substringAfterLast("/")
                    photoById.putIfAbsent(pid, pu)
                }
                // Walk videoUrls in exact original appearance order so photo+video stay interleaved!
                videoUrls.forEach { rawC ->
                    val u = unwrapSnapCdnUrl(rawC.trimEnd('\\', '"', '\''))
                    val low = u.lowercase(java.util.Locale.US)
                    if (".1023.irzxsoy" in low || "popularimagestory" in low) {
                        val cleanP = u.substringBefore("?")
                        val pid = Regex("""/([A-Za-z0-9_-]{10,})\.1023\.IRZXSOY""", RegexOption.IGNORE_CASE).find(cleanP)?.groupValues?.get(1)
                            ?: cleanP.substringAfterLast("/")
                        if (pid !in orderedDocItems) orderedDocItems[pid] = DocItem(pid, false, photoUrl = cleanP)
                    } else {
                        val m = mediaIdRegex.find(u) ?: return@forEach
                        val objId = m.groupValues[2]
                        if (objId !in orderedDocItems && videoCandsById.containsKey(objId)) {
                            orderedDocItems[objId] = DocItem(objId, true, videoCands = videoCandsById[objId].orEmpty())
                        }
                    }
                }
                // Append any photo that only appeared outside videoUrls
                photoById.forEach { (pid, pu) ->
                    if (pid !in orderedDocItems) orderedDocItems[pid] = DocItem(pid, false, photoUrl = pu)
                }

                val cappedItems = orderedDocItems.values.take(40)
                val flatProbes = cappedItems.flatMap { it -> if (it.isVideo) it.videoCands else listOf(it.photoUrl) }.distinct()
                val flatSizes = if (flatProbes.isNotEmpty()) parallelHeadSizes(flatProbes.map { it to scHeaders }, timeoutMs = 7000) else emptyList()
                val szMap = flatProbes.zip(flatSizes).toMap()

                val rawSnapStories = mutableListOf<StoryItem>()
                cappedItems.forEach { di ->
                    if (di.isVideo) {
                        val bestV = di.videoCands.firstOrNull { (szMap[it] ?: 0L) > 10_000L } ?: return@forEach
                        val sz = szMap[bestV] ?: 0L
                        val th = thumbCleanBasesById[di.objId]?.firstOrNull()?.let { "$it.256.IRZXSOY" }
                            ?: "https://cf-st.sc-cdn.net/d/${di.objId}.256.IRZXSOY"
                        val (pw, ph, pd) = probeVideoMeta(bestV, scHeaders)
                        rawSnapStories.add(
                            StoryItem(
                                index = rawSnapStories.size + 1,
                                isVideo = true,
                                url = bestV,
                                thumbUrl = th,
                                width = pw,
                                height = ph,
                                durationSec = pd,
                                filesize = sz,
                                exactSize = true,
                                vcodec = "avc1",
                                acodec = "mp4a",
                                httpHeaders = scHeaders
                            )
                        )
                    } else {
                        val sz = szMap[di.photoUrl] ?: 0L
                        if (sz > 1_000L || ".1023.irzxsoy" in di.photoUrl.lowercase(java.util.Locale.US)) {
                            rawSnapStories.add(
                                StoryItem(
                                    index = rawSnapStories.size + 1,
                                    isVideo = false,
                                    url = di.photoUrl,
                                    thumbUrl = di.photoUrl,
                                    width = 0,
                                    height = 0,
                                    durationSec = 0L,
                                    filesize = sz,
                                    exactSize = sz > 0L,
                                    httpHeaders = scHeaders
                                )
                            )
                        }
                    }
                }
                if (rawSnapStories.size > 1) {
                    val firstS = rawSnapStories.first()
                    val firstTier = if (firstS.isVideo) stdQualityLabel(firstS.width, firstS.height) else 0
                    val firstFormats = if (firstS.isVideo) {
                        listOf(
                            FormatInfo(
                                formatId = "story-1",
                                ext = "mp4",
                                kind = "video+audio",
                                width = firstS.width,
                                height = firstS.height,
                                fps = 0,
                                vcodec = "avc1",
                                acodec = "mp4a",
                                protocol = "https",
                                tbr = if (firstS.filesize > 0L && firstS.durationSec > 0L) (firstS.filesize * 8.0) / (firstS.durationSec * 1000.0) else 0.0,
                                filesize = firstS.filesize,
                                exactSize = firstS.exactSize,
                                url = firstS.url,
                                note = "Clean · Story 1/${rawSnapStories.size}",
                                httpHeaders = scHeaders
                            )
                        )
                    } else emptyList()
                    val firstPhotos = if (!firstS.isVideo) {
                        listOf(PhotoItem(1, firstS.url, firstS.width, firstS.height, "jpg", firstS.filesize, firstS.exactSize))
                    } else emptyList()
                    Log.i(TAG, "Snapchat multi-story succeeded in ${System.currentTimeMillis() - t0} ms | items=${rawSnapStories.size}")
                    return LoadedMedia(
                        platform = "snapchat",
                        mediaType = "carousel",
                        url = rawUrl,
                        targetUrl = finalUrl,
                        title = cleanDisplayTitle(
                            "${title.ifBlank { "$author Stories" }} (${rawSnapStories.size} items)",
                            author
                        ),
                        author = author,
                        durationSec = firstS.durationSec,
                        uploadYear = "",
                        thumbUrl = firstS.thumbUrl ?: firstS.url,
                        hasVideos = firstS.isVideo,
                        hasPhotos = !firstS.isVideo,
                        isAudioOnly = false,
                        availableQualities = if (firstTier > 0) listOf(firstTier) else emptyList(),
                        formats = firstFormats,
                        photos = firstPhotos,
                        previewUrl = if (firstS.isVideo) firstS.url else null,
                        previewHeaders = scHeaders,
                        storyItems = rawSnapStories
                    )
                }
            }

            // Probe ALL derived .1034.IRZXSOY URLs (thumbnail-bucket prefix, original prefix, & cf-st/d/) in parallel!
            // Pick ONLY the FIRST valid clean stream (exact pasted video — NEVER a related/recommended video!).
            val cleanCandidates = derivedClean.toList().distinct().take(6)
            val cleanSizes = if (cleanCandidates.isNotEmpty()) parallelHeadSizes(cleanCandidates.map { it to scHeaders }, timeoutMs = 7500) else emptyList()
            val firstValidClean = cleanCandidates.mapIndexedNotNull { idx, cu ->
                val sz = cleanSizes.getOrElse(idx) { 0L }
                if (sz > 10_000L) cu to sz else null
            }.firstOrNull()
            ClipFetchApp.appendLog("Snapchat", "derivedClean=${cleanCandidates.size} pickedClean=${firstValidClean != null} size=${firstValidClean?.second ?: 0} thumb=${thumb != null}")

            // Reject public-account wrong-Spotlight fallback cleanly instead of silently downloading someone else's watermarked clip!
            if (isPublicAccountSnap && firstValidClean == null) {
                val hasWatermarkFeed = watermarkedFallback.any { "SpotlightSharing" in it || "/o/" in it }
                if (videoUrls.isEmpty() || (hasWatermarkFeed && !html.contains(snapIdPrefix))) {
                    throw IllegalStateException("Snapchat did not return that specific public snap (only unrelated profile Spotlight videos were exposed). Try sharing it as a Spotlight link.")
                }
            }

            // Match thumbnail strictly to the picked video's base prefix!
            if (firstValidClean != null) {
                val baseMatch = mediaIdRegex.find(firstValidClean.first)
                if (baseMatch != null) {
                    thumb = "${baseMatch.groupValues[1]}.256.IRZXSOY"
                }
            }

            val rawFormats = if (firstValidClean != null) {
                val (vu, sz) = firstValidClean
                val (pw, ph, pd) = probeVideoMeta(vu, scHeaders)
                val useW = if (pw > 0) pw else 0
                val useH = if (ph > 0) ph else 0
                if (durSec <= 0L && pd > 0L) durSec = pd
                val calcTbr = if (durSec > 0L) (sz * 8.0) / (durSec * 1000.0) else 0.0
                ClipFetchApp.appendLog("Snapchat", "Clean meta: ${useW}x${useH} dur=${durSec}s size=$sz")
                listOf(
                    FormatInfo(
                        formatId = "snap-clean-1",
                        ext = "mp4",
                        kind = "video+audio",
                        width = useW,
                        height = useH,
                        fps = 0,
                        vcodec = "avc1",
                        acodec = "mp4a",
                        protocol = "https",
                        tbr = calcTbr,
                        filesize = sz,
                        exactSize = true,
                        url = vu,
                        note = "Clean · No Watermark",
                        httpHeaders = scHeaders
                    )
                )
            } else {
                val fb = watermarkedFallback.toList().take(1)
                val fbSizes = parallelHeadSizes(fb.map { it to scHeaders }, timeoutMs = 6500)
                fb.mapIndexedNotNull { idx, vu ->
                    val sz = fbSizes.getOrElse(idx) { 0L }
                    if (sz <= 0L && ".mp4" !in vu.lowercase() && "irzxsoy" !in vu.lowercase()) return@mapIndexedNotNull null
                    val (pw, ph, pd) = probeVideoMeta(vu, scHeaders)
                    val useW = if (pw > 0) pw else if (defaultW in 200..2160) defaultW else 0
                    val useH = if (ph > 0) ph else if (defaultH in 200..3840) defaultH else 0
                    if (durSec <= 0L && pd > 0L) durSec = pd
                    FormatInfo(
                        formatId = "snap-1",
                        ext = "mp4",
                        kind = "video+audio",
                        width = useW,
                        height = useH,
                        fps = 0,
                        vcodec = "avc1",
                        acodec = "mp4a",
                        protocol = if (".m3u8" in vu.lowercase()) "m3u8" else "https",
                        tbr = if (sz > 0L && durSec > 0L) (sz * 8.0) / (durSec * 1000.0) else 0.0,
                        filesize = sz,
                        exactSize = sz > 0L,
                        url = vu,
                        note = "Spotlight MP4",
                        httpHeaders = scHeaders
                    )
                }
            }
            if (rawFormats.isEmpty() && photoCandidates.isEmpty()) {
                if (lastWebStatus == 404) {
                    val isLoggedIn = ClipFetchApp.appContext?.let { CookieStore.isSnapchatLoggedIn(it) } == true
                    val hint = if (isLoggedIn) {
                        "This Snapchat snap/story returned HTTP 404 — it has expired, was deleted, or is restricted to the official Snapchat app."
                    } else {
                        "This Snapchat snap/story returned HTTP 404 (expired, deleted, or not public on the web). If it's from an account you follow, try Settings → Accounts & Cookies → Sign in to Snapchat."
                    }
                    throw IllegalStateException(hint)
                }
                if (lastWebStatus == 400 || lastWebStatus == 403 || lastWebStatus == 429 || lastWebStatus == 0) {
                    val reason = if (lastWebStatus > 0) "HTTP $lastWebStatus" else "blocked / timed out"
                    throw IllegalStateException(
                        "Snapchat could not be reached on this network ($reason).\n\nPlease connect a VPN (tap the VPN button beside Settings) or add a proxy in Custom Proxy Profiles, then tap Load Media again."
                    )
                }
                return null
            }
            val finalFormats = rawFormats
            val topF = finalFormats.firstOrNull()
            val saneW = if (topF != null && topF.width > 0) topF.width else if (defaultW in 200..2160 && defaultH in 200..3840) defaultW else 0
            val saneH = if (topF != null && topF.height > 0) topF.height else if (defaultW in 200..2160 && defaultH in 200..3840) defaultH else 0

            val pSizes = parallelHeadSizes(photoCandidates.take(20).map { it.first to scHeaders })
            val finalPhotos = photoCandidates.take(20).mapIndexed { idx, (u, w, h) ->
                val sz = pSizes.getOrElse(idx) { 0L }
                PhotoItem(idx + 1, u, w, h, "jpg", sz, sz > 0L)
            }

            val tier = stdQualityLabel(saneW, saneH)
            val availQ = if (tier > 0 && finalFormats.isNotEmpty()) listOf(tier) else emptyList()
            Log.i(TAG, "Snapchat fast extractor succeeded in ${System.currentTimeMillis() - t0} ms | videos=${finalFormats.size} photos=${finalPhotos.size}")
            LoadedMedia(
                platform = "snapchat",
                mediaType = if (finalFormats.size + finalPhotos.size > 1) "carousel" else if (finalFormats.isNotEmpty()) "video" else "photo",
                url = rawUrl,
                targetUrl = finalUrl,
                title = cleanDisplayTitle(title.ifBlank { "Snapchat Snap" }, author),
                author = author,
                durationSec = durSec,
                uploadYear = "",
                thumbUrl = thumb ?: finalPhotos.firstOrNull()?.url,
                hasVideos = finalFormats.isNotEmpty(),
                hasPhotos = finalPhotos.isNotEmpty(),
                isAudioOnly = false,
                availableQualities = availQ,
                formats = finalFormats,
                photos = finalPhotos,
                previewUrl = finalFormats.firstOrNull()?.url,
                previewHeaders = scHeaders
            )
        } catch (e: IllegalStateException) {
            // Surface explicit snap-mismatch / story errors directly instead of falling back to wrong yt-dlp clip
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Snapchat fast extractor skipped: ${e.message}")
            null
        }
    }

    /**
     * Watermark-free TikTok video & photo slideshow (post) extractor via tikwm API,
     * with automatic fallback to yt-dlp if tikwm is unavailable.
     */
    private fun extractTikTokFast(rawUrl: String): LoadedMedia? {
        return try {
            val t0 = System.currentTimeMillis()
            // Resolve short links (vm.tiktok.com / vt.tiktok.com / tiktok.com/t/...) first for reliability
            var targetUrl = rawUrl.trim()
            if (Regex("""/(?:t/|[^/]+$)""").containsMatchIn(targetUrl) && ("vm.tiktok.com" in targetUrl || "vt.tiktok.com" in targetUrl || "/t/" in targetUrl)) {
                try {
                    val rc = openMaybeProxiedConnection(targetUrl, true)
                    rc.requestMethod = "GET"
                    rc.instanceFollowRedirects = true
                    rc.connectTimeout = 5000
                    rc.readTimeout = 5000
                    rc.setRequestProperty("User-Agent", MOBILE_UA)
                    rc.responseCode
                    targetUrl = rc.url.toString().substringBefore("?")
                    rc.disconnect()
                } catch (_: Exception) {
                }
            }
            val encoded = java.net.URLEncoder.encode(targetUrl, "UTF-8")
            var body = httpGet("https://www.tikwm.com/api/?url=$encoded&hd=1", timeoutMs = 10000)
            var root = if (body.trimStart().startsWith("{")) try { JSONObject(body) } catch (_: Exception) { null } else null
            // Retry once if tikwm hit its 1 req/sec free-tier rate limit
            if (root == null || root.optIntSafe("code", -1) != 0) {
                try { Thread.sleep(1100L) } catch (_: InterruptedException) {}
                body = httpGet("https://www.tikwm.com/api/?url=$encoded&hd=1", timeoutMs = 10000)
                root = if (body.trimStart().startsWith("{")) try { JSONObject(body) } catch (_: Exception) { null } else null
            }
            if (root == null || root.optIntSafe("code", -1) != 0) {
                ClipFetchApp.appendLog("TikTok", "tikwm API unavailable (${root?.optStr("msg") ?: "empty"}), trying WebView fallback")
                return extractTikTokViaWebView(rawUrl, targetUrl)
            }
            val data = root.optJSONObject("data") ?: return extractTikTokViaWebView(rawUrl, targetUrl)

            fun absUrl(u: String): String = when {
                u.isBlank() -> ""
                u.startsWith("http") -> u
                u.startsWith("//") -> "https:$u"
                u.startsWith("/") -> "https://www.tikwm.com$u"
                else -> u
            }

            val ttHeaders = mapOf("User-Agent" to UA, "Referer" to "https://www.tiktok.com/")
            val authorObj = data.optJSONObject("author")
            val author = authorObj?.optStr("nickname").orEmpty()
                .ifBlank { authorObj?.optStr("unique_id").orEmpty() }
                .ifBlank { "TikTok" }
            val title = data.optStr("title").ifBlank { "TikTok by $author" }
            val durSec = data.optLongSafe("duration", 0L)
            val cover = absUrl(data.optStr("origin_cover").ifBlank { data.optStr("cover") }).ifBlank { null }
            val viewCount = data.optLongSafe("play_count", 0L)

            // Photo slideshow post (images[])
            val imagesArr = data.optJSONArray("images")
            val rawPhotos = mutableListOf<String>()
            if (imagesArr != null && imagesArr.length() > 0) {
                for (i in 0 until imagesArr.length()) {
                    val iu = absUrl(imagesArr.optString(i, ""))
                    if (iu.startsWith("http")) rawPhotos.add(iu)
                }
            }

            val formatsList = mutableListOf<FormatInfo>()
            val hdUrl = absUrl(data.optStr("hdplay"))
            val hdSize = data.optLongSafe("hd_size", 0L)
            val sdUrl = absUrl(data.optStr("play"))
            val sdSize = data.optLongSafe("size", 0L)
            val musicUrl = absUrl(data.optStr("music"))

            // Only attach video streams if it's NOT purely a photo slideshow (or include music cleanly!)
            if (rawPhotos.isEmpty()) {
                if (hdUrl.startsWith("http")) {
                    formatsList.add(
                        FormatInfo(
                            formatId = "tt-hd",
                            ext = "mp4",
                            kind = "video+audio",
                            width = 1080,
                            height = 1920,
                            fps = 30,
                            vcodec = "avc1",
                            acodec = "mp4a",
                            protocol = "https",
                            tbr = if (hdSize > 0 && durSec > 0) (hdSize * 8.0) / (durSec * 1000.0) else 0.0,
                            filesize = hdSize,
                            exactSize = hdSize > 0L,
                            url = hdUrl,
                            note = "HD · No Watermark",
                            httpHeaders = ttHeaders
                        )
                    )
                }
                if (sdUrl.startsWith("http") && sdUrl != hdUrl) {
                    formatsList.add(
                        FormatInfo(
                            formatId = "tt-sd",
                            ext = "mp4",
                            kind = "video+audio",
                            width = 576,
                            height = 1024,
                            fps = 30,
                            vcodec = "avc1",
                            acodec = "mp4a",
                            protocol = "https",
                            tbr = if (sdSize > 0 && durSec > 0) (sdSize * 8.0) / (durSec * 1000.0) else 0.0,
                            filesize = sdSize,
                            exactSize = sdSize > 0L,
                            url = sdUrl,
                            note = "Standard · No Watermark",
                            httpHeaders = ttHeaders
                        )
                    )
                }
            }
            if (musicUrl.startsWith("http")) {
                formatsList.add(
                    FormatInfo(
                        formatId = "tt-audio",
                        ext = "mp3",
                        kind = "audio",
                        width = 0,
                        height = 0,
                        fps = 0,
                        vcodec = "none",
                        acodec = "mp3",
                        protocol = "https",
                        tbr = 128.0,
                        filesize = 0L,
                        exactSize = false,
                        url = musicUrl,
                        note = "Original Sound",
                        httpHeaders = ttHeaders
                    )
                )
            }

            if (formatsList.isEmpty() && rawPhotos.isEmpty()) return null

            // Probe missing exact sizes in parallel
            val needSizeIdx = formatsList.indices.filter { formatsList[it].filesize <= 0L }
            val finalizedFormats = if (needSizeIdx.isNotEmpty()) {
                val probed = parallelHeadSizes(needSizeIdx.map { formatsList[it].url to ttHeaders })
                val mut = formatsList.toMutableList()
                needSizeIdx.forEachIndexed { pos, fi ->
                    val sz = probed.getOrElse(pos) { 0L }
                    if (sz > 0L) mut[fi] = mut[fi].copy(filesize = sz, exactSize = true)
                }
                mut
            } else formatsList

            val pSizes = parallelHeadSizes(rawPhotos.map { it to ttHeaders })
            val finalPhotos = rawPhotos.mapIndexed { idx, u ->
                val sz = pSizes.getOrElse(idx) { 0L }
                PhotoItem(idx + 1, u, 0, 0, "jpg", sz, sz > 0L)
            }

            val hasVid = finalizedFormats.any { it.kind != "audio" }
            val availQ = buildList {
                if (finalizedFormats.any { it.formatId == "tt-hd" }) add(1080)
                if (finalizedFormats.any { it.formatId == "tt-sd" }) add(540)
            }
            val previewUrl = finalizedFormats.firstOrNull { it.kind == "video+audio" }?.url
            Log.i(TAG, "TikTok fast extractor succeeded in ${System.currentTimeMillis() - t0} ms | videos=${hasVid} photos=${finalPhotos.size}")
            LoadedMedia(
                platform = "tiktok",
                mediaType = if (finalPhotos.size > 1) "carousel" else if (finalPhotos.isNotEmpty()) "photo" else "video",
                url = rawUrl,
                targetUrl = rawUrl,
                title = cleanDisplayTitle(title, author),
                author = author,
                durationSec = durSec,
                uploadYear = "",
                thumbUrl = cover ?: finalPhotos.firstOrNull()?.url,
                hasVideos = hasVid,
                hasPhotos = finalPhotos.isNotEmpty(),
                isAudioOnly = !hasVid && finalPhotos.isEmpty(),
                availableQualities = availQ,
                formats = finalizedFormats,
                photos = finalPhotos,
                previewUrl = previewUrl,
                previewHeaders = ttHeaders,
                viewCount = viewCount
            )
        } catch (e: Exception) {
            Log.w(TAG, "TikTok fast extractor skipped: ${e.message}")
            null
        }
    }

    private fun extractTikTokViaWebView(rawUrl: String, targetUrl: String): LoadedMedia? {
        val fetcher = webPageFetcher ?: return null
        val wRes = fetcher(targetUrl, true, 14000L) ?: return null
        val ttHeaders = mapOf("User-Agent" to MOBILE_UA, "Referer" to "https://www.tiktok.com/")
        val videoUrls = linkedSetOf<String>()
        val photoUrls = linkedSetOf<String>()
        var title = wRes.title.replace(Regex("""\s*\|\s*TikTok.*$""", RegexOption.IGNORE_CASE), "").trim()
        var author = "TikTok"
        var thumb: String? = null
        var durSec = 0L

        if (wRes.universalData.isNotBlank()) {
            try {
                val uJson = JSONObject(wRes.universalData)
                val itemStruct = findJsonObject(uJson, "itemStruct")
                if (itemStruct != null) {
                    if (title.isBlank()) title = itemStruct.optStr("desc")
                    itemStruct.optJSONObject("author")?.optStr("nickname")?.takeIf { it.isNotBlank() }?.let { author = it }
                    itemStruct.optJSONObject("video")?.let { v ->
                        durSec = v.optLongSafe("duration", 0L)
                        thumb = v.optStr("originCover").ifBlank { v.optStr("cover") }.ifBlank { null }
                        v.optStr("playAddr").takeIf { it.startsWith("http") }?.let { videoUrls.add(it) }
                        v.optStr("downloadAddr").takeIf { it.startsWith("http") }?.let { videoUrls.add(it) }
                    }
                    itemStruct.optJSONObject("imagePost")?.optJSONArray("images")?.let { imgs ->
                        for (i in 0 until imgs.length()) {
                            val list = imgs.optJSONObject(i)?.optJSONObject("imageURL")?.optJSONArray("urlList")
                            val iu = list?.optString(0, "").orEmpty()
                            if (iu.startsWith("http")) photoUrls.add(iu)
                        }
                    }
                }
            } catch (_: Exception) {
            }
        }
        wRes.videoUrls.forEach { if (it.startsWith("http")) videoUrls.add(it) }
        wRes.interceptedMedia.forEach {
            if (it.startsWith("http") && (".mp4" in it.lowercase() || "mime_type=video" in it.lowercase())) videoUrls.add(it)
        }
        if (videoUrls.isEmpty() && photoUrls.isEmpty()) return null

        val rawFmts = if (photoUrls.isEmpty()) {
            videoUrls.take(5).mapIndexed { idx, vu ->
                FormatInfo("ttw-${idx + 1}", "mp4", "video+audio", 0, 0, 30, "avc1", "mp4a", "https", 0.0, 0L, false, vu, "No Watermark", ttHeaders)
            }
        } else emptyList()
        val vSizes = parallelHeadSizes(rawFmts.map { it.url to ttHeaders })
        val finalFmts = rawFmts.mapIndexed { idx, f ->
            val sz = vSizes.getOrElse(idx) { 0L }
            if (sz > 0L) f.copy(filesize = sz, exactSize = true) else f
        }
        val pList = photoUrls.toList().take(35)
        val pSizes = parallelHeadSizes(pList.map { it to ttHeaders })
        val finalPhotos = pList.mapIndexed { idx, u ->
            val sz = pSizes.getOrElse(idx) { 0L }
            PhotoItem(idx + 1, u, 0, 0, "jpg", sz, sz > 0L)
        }
        return LoadedMedia(
            platform = "tiktok",
            mediaType = if (finalPhotos.size > 1) "carousel" else if (finalPhotos.isNotEmpty()) "photo" else "video",
            url = rawUrl,
            targetUrl = wRes.finalUrl.ifBlank { targetUrl },
            title = cleanDisplayTitle(title.ifBlank { "TikTok by $author" }, author),
            author = author,
            durationSec = durSec,
            uploadYear = "",
            thumbUrl = thumb ?: finalPhotos.firstOrNull()?.url,
            hasVideos = finalFmts.isNotEmpty(),
            hasPhotos = finalPhotos.isNotEmpty(),
            isAudioOnly = false,
            availableQualities = emptyList(),
            formats = finalFmts,
            photos = finalPhotos,
            previewUrl = finalFmts.firstOrNull()?.url,
            previewHeaders = ttHeaders
        )
    }

    private fun extractFacebookStories(rawUrl: String): LoadedMedia {
        val t0 = System.currentTimeMillis()
        var targetUrl = rawUrl.trim().substringBefore("#")
        // Resolve facebook.com/share/s/... redirects if needed
        if ("/share/" in targetUrl.lowercase(java.util.Locale.US)) {
            try {
                val rc = URL(targetUrl).openConnection() as HttpURLConnection
                rc.requestMethod = "GET"
                rc.instanceFollowRedirects = true
                rc.connectTimeout = 6000
                rc.readTimeout = 6000
                rc.setRequestProperty("User-Agent", MOBILE_UA)
                rc.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                rc.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                val ctx = ClipFetchApp.appContext
                val fbCookie = if (ctx != null) CookieStore.getCookieHeader(ctx, "facebook.com") else ""
                if (fbCookie.isNotBlank()) rc.setRequestProperty("Cookie", fbCookie)
                rc.responseCode
                val resolved = rc.url.toString()
                rc.disconnect()
                if (resolved.startsWith("http")) targetUrl = resolved
            } catch (_: Exception) {
            }
        }
        val mobileUrl = targetUrl
            .replace("://www.facebook.com/", "://m.facebook.com/")
            .replace("://web.facebook.com/", "://m.facebook.com/")
        val fbHeaders = buildMap {
            put("User-Agent", MOBILE_UA)
            put("Referer", "https://www.facebook.com/")
            val ctx = ClipFetchApp.appContext
            val ck = if (ctx != null) CookieStore.getCookieHeader(ctx, "facebook.com") else ""
            if (ck.isNotBlank()) put("Cookie", ck)
        }
        val loggedIn = ClipFetchApp.appContext?.let { CookieStore.isFacebookLoggedIn(it) } == true

        val fetcher = fbStoriesPageFetcher
        val blobs = if (fetcher != null) fetcher(mobileUrl) else emptyList()
        val videoByKey = linkedMapOf<String, Pair<Int, String>>() // assetKey -> (priority: 2=HD, 1=SD, url)
        val photoUrls = linkedSetOf<String>()
        var author = "Facebook"

        fun cleanFbUrl(s: String): String =
            s.replace("\\/", "/").replace("\\u0026", "&").replace("&amp;", "&").replace("\\u0025", "%").trim()

        fun addFbVideo(raw: String, priority: Int) {
            val u = cleanFbUrl(raw)
            if (!u.startsWith("http")) return
            val low = u.lowercase(java.util.Locale.US)
            if (".mp4" !in low && "video" !in low && "fbcdn" !in low) return
            if (".jpg" in low || ".png" in low || ".webp" in low || ".m3u8" in low || "audio" in low && "video" !in low) return
            val key = u.substringBefore("?").substringAfterLast("/").take(64).ifBlank { u }
            val existing = videoByKey[key]
            if (existing == null || priority > existing.first) {
                videoByKey[key] = priority to u
            }
        }

        fun addFbPhoto(raw: String) {
            val u = cleanFbUrl(raw)
            if (!u.startsWith("http")) return
            val low = u.lowercase(java.util.Locale.US)
            if ("fbcdn.net" !in low && "fbsbx.com" !in low) return
            if (".mp4" in low || "emoji" in low || "/rsrc.php" in low || "static.xx.fbcdn" in low) return
            if (Regex("""[sp](?:32|36|40|48|50|60|64|72|80|96|100|120)x(?:32|36|40|48|50|60|64|72|80|96|100|120)""").containsMatchIn(low)) return
            photoUrls.add(u)
        }

        blobs.forEach { raw ->
            if (raw.startsWith("VID:")) {
                addFbVideo(raw.removePrefix("VID:"), 1)
                return@forEach
            }
            if (raw.startsWith("IMG:")) {
                addFbPhoto(raw.removePrefix("IMG:"))
                return@forEach
            }
            if (raw.startsWith("TITLE:")) {
                val t = raw.removePrefix("TITLE:").replace(Regex("""\s*\|\s*Facebook.*$""", RegexOption.IGNORE_CASE), "").trim()
                if (t.length in 2..60 && "facebook" !in t.lowercase(java.util.Locale.US) && "log in" !in t.lowercase(java.util.Locale.US)) {
                    author = t.replace(Regex("""'s\s+stor(?:y|ies).*$""", RegexOption.IGNORE_CASE), "").trim().ifBlank { author }
                }
                return@forEach
            }
            val text = raw
            // HD video URLs first
            Regex(""""(?:browser_native_hd_url|playable_url_quality_hd|hd_src(?:_no_ratelimit)?)"\s*:\s*"(https?:[^"]+)"""")
                .findAll(text).forEach { addFbVideo(it.groupValues[1], 2) }
            // SD video URLs
            Regex(""""(?:browser_native_sd_url|playable_url|sd_src(?:_no_ratelimit)?)"\s*:\s*"(https?:[^"]+)"""")
                .findAll(text).forEach { addFbVideo(it.groupValues[1], 1) }
            // High-res story images (skip thumbnails/avatars via filter)
            Regex(""""(?:uri|url)"\s*:\s*"(https?:\\?/\\?/scontent[^"]+)"""")
                .findAll(text).forEach { addFbPhoto(it.groupValues[1]) }
        }

        val finalVidUrls = videoByKey.values.map { it.second }.take(25)
        // Only keep photo URLs if we didn't get a video, OR limit to distinct story photos (dedupe by path!)
        val seenPhotoKeys = mutableSetOf<String>()
        val finalPhotoUrls = photoUrls.filter { u ->
            val pk = u.substringBefore("?").substringAfterLast("/").take(64)
            seenPhotoKeys.add(pk)
        }.take(25)

        if (finalVidUrls.isEmpty() && finalPhotoUrls.isEmpty()) {
            if (!loggedIn) {
                throw IllegalStateException(
                    "Facebook Stories require login.\n\nOpen Settings → Accounts & Cookies → Sign in to Facebook (Stories), then tap Load Media again."
                )
            }
            throw IllegalStateException(
                "No active Facebook Stories found for this link. The story may have expired (24h limit), be private, or not be exposed on mobile web."
            )
        }

        val vSizes = parallelHeadSizes(finalVidUrls.map { it to fbHeaders }, timeoutMs = 6500)
        val pSizes = parallelHeadSizes(finalPhotoUrls.map { it to fbHeaders }, timeoutMs = 6500)
        val storyItems = mutableListOf<StoryItem>()
        finalVidUrls.forEachIndexed { idx, vu ->
            val sz = vSizes.getOrElse(idx) { 0L }
            val (pw, ph, pd) = probeVideoMeta(vu, fbHeaders)
            storyItems.add(
                StoryItem(
                    index = storyItems.size + 1,
                    isVideo = true,
                    url = vu,
                    thumbUrl = finalPhotoUrls.getOrNull(idx) ?: finalPhotoUrls.firstOrNull(),
                    width = pw,
                    height = ph,
                    durationSec = pd,
                    filesize = sz,
                    exactSize = sz > 0L,
                    vcodec = "avc1",
                    acodec = "mp4a",
                    httpHeaders = fbHeaders
                )
            )
        }
        // Only append photo items when there are no videos, OR when photo URLs look like full-size story photos (> 40KB)
        val includePhotos = finalPhotoUrls.mapIndexedNotNull { idx, pu ->
            val sz = pSizes.getOrElse(idx) { 0L }
            if (finalVidUrls.isEmpty() || sz >= 40_000L) pu to sz else null
        }
        includePhotos.forEach { (pu, sz) ->
            storyItems.add(
                StoryItem(
                    index = storyItems.size + 1,
                    isVideo = false,
                    url = pu,
                    thumbUrl = pu,
                    width = 0,
                    height = 0,
                    durationSec = 0L,
                    filesize = sz,
                    exactSize = sz > 0L,
                    httpHeaders = fbHeaders
                )
            )
        }

        if (storyItems.isEmpty()) {
            throw IllegalStateException("Could not load media from this Facebook Story link.")
        }

        val first = storyItems.first()
        val formatsList = if (first.isVideo) {
            listOf(
                FormatInfo(
                    formatId = "story-1",
                    ext = "mp4",
                    kind = "video+audio",
                    width = first.width,
                    height = first.height,
                    fps = 0,
                    vcodec = first.vcodec,
                    acodec = first.acodec,
                    protocol = "https",
                    tbr = if (first.filesize > 0L && first.durationSec > 0L) (first.filesize * 8.0) / (first.durationSec * 1000.0) else 0.0,
                    filesize = first.filesize,
                    exactSize = first.exactSize,
                    url = first.url,
                    note = "Facebook Story 1/${storyItems.size}",
                    httpHeaders = fbHeaders
                )
            )
        } else emptyList()
        val photosList = if (!first.isVideo) {
            listOf(PhotoItem(1, first.url, first.width, first.height, "jpg", first.filesize, first.exactSize))
        } else emptyList()
        val tier = if (first.isVideo) stdQualityLabel(first.width, first.height) else 0
        Log.i(TAG, "Facebook Stories extracted in ${System.currentTimeMillis() - t0} ms | items=${storyItems.size}")
        return LoadedMedia(
            platform = "facebook",
            mediaType = if (storyItems.size > 1) "carousel" else if (first.isVideo) "video" else "photo",
            url = rawUrl,
            targetUrl = targetUrl,
            title = if (storyItems.size > 1) "$author Story (${storyItems.size} items)" else "$author Story",
            author = author,
            durationSec = first.durationSec,
            uploadYear = "",
            thumbUrl = first.thumbUrl ?: first.url,
            hasVideos = first.isVideo,
            hasPhotos = !first.isVideo,
            isAudioOnly = false,
            availableQualities = if (tier > 0) listOf(tier) else emptyList(),
            formats = formatsList,
            photos = photosList,
            previewUrl = if (first.isVideo) first.url else null,
            previewHeaders = fbHeaders,
            storyItems = storyItems
        )
    }

    fun extract(rawUrl: String, forceRefresh: Boolean = false): LoadedMedia {
        val key = rawUrl.trim()
        if (!forceRefresh) {
            synchronized(mediaCache) { mediaCache[key]?.let { return it } }
        }
        val t0 = System.currentTimeMillis()
        val plat = detectPlatform(rawUrl)
        val result = when {
            plat == "spotify" -> extractSpotify(rawUrl)
            plat == "snapchat" -> extractSnapchatFast(rawUrl) ?: extractViaYtDlp(rawUrl, plat, null)
            plat == "tiktok" -> extractTikTokFast(rawUrl) ?: extractViaYtDlp(rawUrl, plat, null)
            plat == "facebook" && ("/stories/" in rawUrl.lowercase(java.util.Locale.US) || "/share/s/" in rawUrl.lowercase(java.util.Locale.US)) ->
                extractFacebookStories(rawUrl)
            plat == "youtube" && ("/post/" in rawUrl.lowercase() || "lb=" in rawUrl.lowercase()) -> extractYoutubePost(rawUrl)
            plat == "youtube" -> extractYoutubeFast(rawUrl) ?: extractViaYtDlp(rawUrl, plat, null)
            plat == "instagram" -> extractInstagramFast(rawUrl) ?: extractViaYtDlp(rawUrl, plat, null)
            plat == "twitter" -> {
                val fx = extractFxTwitter(rawUrl)
                if (fx != null && (fx.hasPhotos || fx.formats.isNotEmpty())) fx else extractViaYtDlp(rawUrl, plat, fx)
            }
            else -> extractViaYtDlp(rawUrl, plat, null)
        }
        synchronized(mediaCache) { mediaCache[key] = result }
        Log.i(TAG, "extract($plat) took ${System.currentTimeMillis() - t0} ms | formats=${result.formats.size} photos=${result.photos.size} dur=${result.durationSec}s preview=${result.previewUrl != null}")
        return result
    }

    private fun extractSpotify(rawUrl: String): LoadedMedia {
        var resolved = rawUrl
        if ("spotify.link" in rawUrl.lowercase()) {
            try {
                val conn = URL(rawUrl).openConnection() as HttpURLConnection
                conn.requestMethod = "HEAD"
                conn.instanceFollowRedirects = true
                conn.connectTimeout = 6000
                conn.setRequestProperty("User-Agent", UA)
                conn.responseCode
                resolved = conn.url.toString()
                conn.disconnect()
            } catch (_: Exception) {
            }
        }
        val trackId = Regex("""track/([A-Za-z0-9]+)""").find(resolved)?.groupValues?.get(1)
            ?: throw IllegalArgumentException("Single Spotify /track/ links are supported right now.")

        val html = httpGet("https://open.spotify.com/embed/track/$trackId", timeoutMs = 8000)
        val jsonStr = Regex("""__NEXT_DATA__[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)
            ?: throw IllegalStateException("Could not load Spotify track metadata.")

        val entity = JSONObject(jsonStr)
            .getJSONObject("props")
            .getJSONObject("pageProps")
            .getJSONObject("state")
            .getJSONObject("data")
            .getJSONObject("entity")

        val title = entity.optStr("name", "Spotify Track")
        val artistsArr = entity.optJSONArray("artists")
        val artist = if (artistsArr != null && artistsArr.length() > 0) {
            (0 until artistsArr.length()).joinToString(", ") { artistsArr.getJSONObject(it).optStr("name") }
        } else entity.optStr("subtitle", "Spotify")
        val durSec = entity.optLongSafe("duration", 0L) / 1000L
        val iso = entity.optJSONObject("releaseDate")?.optStr("isoString", "") ?: ""
        val year = if (iso.length >= 4) iso.substring(0, 4) else ""
        val imgs = entity.optJSONObject("visualIdentity")?.optJSONArray("image")
        val cover = if (imgs != null && imgs.length() > 0) {
            var best = imgs.getJSONObject(0)
            for (i in 1 until imgs.length()) {
                val cur = imgs.getJSONObject(i)
                if (cur.optIntSafe("maxWidth", cur.optIntSafe("width", 0)) >
                    best.optIntSafe("maxWidth", best.optIntSafe("width", 0))
                ) {
                    best = cur
                }
            }
            best.optStr("url").ifBlank { null }
        } else null
        val previewUrl = entity.optJSONObject("audioPreview")?.optStr("url", "")?.ifBlank { null }

        return LoadedMedia(
            platform = "spotify",
            mediaType = "audio",
            url = "https://open.spotify.com/track/$trackId",
            targetUrl = "ytsearch1:$artist - $title audio",
            title = cleanTitle("$artist - $title", title),
            author = artist,
            durationSec = durSec,
            uploadYear = year,
            thumbUrl = cover,
            hasVideos = false,
            hasPhotos = false,
            isAudioOnly = true,
            availableQualities = emptyList(),
            formats = emptyList(),
            photos = emptyList(),
            spotifyPreviewUrl = previewUrl,
            spotifyTitle = title,
            spotifyArtist = artist
        )
    }

    private fun extractYoutubePost(url: String): LoadedMedia {
        val html = httpGet(url)
        val m = Regex("""var ytInitialData = (\{.*?\});</script>""", RegexOption.DOT_MATCHES_ALL).find(html)
            ?: throw IllegalStateException("Could not parse YouTube post data.")
        val post = findJsonObject(JSONObject(m.groupValues[1]), "backstagePostRenderer")
            ?: throw IllegalStateException("Post not found (may be deleted or members-only).")

        val authorRuns = post.optJSONObject("authorText")?.optJSONArray("runs")
        val author = if (authorRuns != null) {
            (0 until authorRuns.length()).joinToString("") { authorRuns.getJSONObject(it).optStr("text") }.trim()
        } else "YouTube"

        val textRuns = post.optJSONObject("contentText")?.optJSONArray("runs")
        val text = if (textRuns != null) {
            (0 until textRuns.length()).joinToString("") { textRuns.getJSONObject(it).optStr("text") }.trim()
        } else ""

        val att = post.optJSONObject("backstageAttachment") ?: JSONObject()
        val videoAtt = att.optJSONObject("videoRenderer")
        if (videoAtt != null && videoAtt.optStr("videoId").isNotBlank()) {
            return extractViaYtDlp("https://www.youtube.com/watch?v=${videoAtt.optStr("videoId")}", "youtube", null)
        }

        val rawPhotos = mutableListOf<String>()
        val multi = att.optJSONObject("postMultiImageRenderer")?.optJSONArray("images")
        if (multi != null) {
            for (i in 0 until multi.length()) {
                val thumbs = multi.getJSONObject(i)
                    .optJSONObject("backstageImageRenderer")
                    ?.optJSONObject("image")
                    ?.optJSONArray("thumbnails") ?: continue
                if (thumbs.length() > 0) {
                    rawPhotos.add(upgradeYtImage(thumbs.getJSONObject(thumbs.length() - 1).optStr("url")))
                }
            }
        } else {
            val thumbs = att.optJSONObject("backstageImageRenderer")
                ?.optJSONObject("image")
                ?.optJSONArray("thumbnails")
            if (thumbs != null && thumbs.length() > 0) {
                rawPhotos.add(upgradeYtImage(thumbs.getJSONObject(thumbs.length() - 1).optStr("url")))
            }
        }

        if (rawPhotos.isEmpty()) {
            throw IllegalStateException("This YouTube post has no downloadable photos or video.")
        }

        val sizes = parallelHeadSizes(rawPhotos.map { it to emptyMap() })
        val photos = rawPhotos.mapIndexed { idx, u ->
            val sz = sizes.getOrElse(idx) { 0L }
            PhotoItem(idx + 1, u, ext = "jpg", filesize = sz, exactSize = sz > 0)
        }

        val title = cleanTitle(text.ifBlank { "Post by $author" }, author)
        return LoadedMedia(
            platform = "youtube",
            mediaType = if (photos.size > 1) "carousel" else "photo",
            url = url,
            targetUrl = url,
            title = title,
            author = author,
            durationSec = 0L,
            uploadYear = "",
            thumbUrl = photos.first().url,
            hasVideos = false,
            hasPhotos = true,
            isAudioOnly = false,
            availableQualities = emptyList(),
            formats = emptyList(),
            photos = photos
        )
    }

    private fun extractFxTwitter(url: String): LoadedMedia? {
        val tid = Regex("""/status(?:es)?/(\d+)""").find(url)?.groupValues?.get(1) ?: return null
        return try {
            val body = httpGet("https://api.fxtwitter.com/status/$tid", timeoutMs = 8000)
            if (body.isBlank()) return null
            val tweet = JSONObject(body).optJSONObject("tweet") ?: return null
            val allMedia = tweet.optJSONObject("media")?.optJSONArray("all") ?: JSONArray()
            val rawPhotoMeta = mutableListOf<Triple<String, Int, Int>>()
            var hasVid = false
            var vidThumb: String? = null
            var vidDur = 0L
            var vidPreviewUrl: String? = null
            val fxFormats = mutableListOf<FormatInfo>()

            for (i in 0 until allMedia.length()) {
                val m = allMedia.getJSONObject(i)
                when (m.optStr("type")) {
                    "photo" -> {
                        var u = m.optStr("url")
                        if ("pbs.twimg.com" in u && "name=" !in u) {
                            u += (if ("?" in u) "&" else "?") + "name=orig"
                        }
                        if (u.isNotBlank()) rawPhotoMeta.add(Triple(u, m.optIntSafe("width", 0), m.optIntSafe("height", 0)))
                    }
                    "video", "gif" -> {
                        hasVid = true
                        if (vidThumb == null) vidThumb = m.optStr("thumbnail_url").ifBlank { null }
                        if (vidDur == 0L) vidDur = m.optDouble("duration", 0.0).toLong()
                        val directUrl = m.optStr("url").ifBlank { null }
                        if (vidPreviewUrl == null && directUrl != null) vidPreviewUrl = directUrl
                        val variants = m.optJSONArray("variants")
                        if (variants != null) {
                            for (vi in 0 until variants.length()) {
                                val v = variants.optJSONObject(vi) ?: continue
                                val vu = v.optStr("url")
                                if (vu.isBlank() || ".m3u8" in vu) continue
                                // Parse true resolution from X MP4 URL (e.g. /vid/avc1/720x1280/...) instead of top tweet dims!
                                val resMatch = Regex("""/(\d{2,4})x(\d{2,4})/""").find(vu)
                                val vw = resMatch?.groupValues?.get(1)?.toIntOrNull() ?: m.optIntSafe("width", 0)
                                val vh = resMatch?.groupValues?.get(2)?.toIntOrNull() ?: m.optIntSafe("height", 0)
                                val codecTag = Regex("""/vid/([a-z0-9]+)/""", RegexOption.IGNORE_CASE).find(vu)?.groupValues?.get(1)?.lowercase() ?: "avc1"
                                fxFormats.add(
                                    FormatInfo(
                                        formatId = "fx-$vi",
                                        ext = "mp4",
                                        kind = "video+audio",
                                        width = vw,
                                        height = vh,
                                        fps = 0,
                                        vcodec = codecTag,
                                        acodec = "mp4a",
                                        protocol = "https",
                                        tbr = v.optLongSafe("bitrate", 0L) / 1000.0,
                                        filesize = 0L,
                                        exactSize = false,
                                        url = vu,
                                        httpHeaders = mapOf("User-Agent" to UA, "Referer" to "https://x.com/")
                                    )
                                )
                            }
                        }
                    }
                }
            }
            if (rawPhotoMeta.isEmpty() && !hasVid) return null

            val sizes = parallelHeadSizes(rawPhotoMeta.map { it.first to mapOf("Referer" to "https://x.com/") })
            val photos = rawPhotoMeta.mapIndexed { idx, (u, w, h) ->
                val sz = sizes.getOrElse(idx) { 0L }
                PhotoItem(idx + 1, u, w, h, "jpg", sz, sz > 0)
            }
            val finalizedFxFormats = if (fxFormats.isNotEmpty()) {
                val fSizes = parallelHeadSizes(fxFormats.map { it.url to it.httpHeaders })
                fxFormats.mapIndexed { idx, f ->
                    val sz = if (idx < fSizes.size) fSizes[idx] else 0L
                    val calcTbr = if (sz > 0L && vidDur > 0L) (sz * 8.0) / (vidDur * 1000.0) else f.tbr
                    if (sz > 0L) f.copy(filesize = sz, exactSize = true, tbr = calcTbr) else f
                }.sortedWith(compareByDescending<FormatInfo> { stdQualityLabel(it.width, it.height) }.thenByDescending { it.filesize }.thenByDescending { it.tbr })
            } else fxFormats

            val authorObj = tweet.optJSONObject("author")
            val author = authorObj?.optStr("name", "X") ?: "X"
            val text = tweet.optStr("text", "").replace(Regex("""\s+"""), " ").trim().take(85)
            val stdHeights = listOf(2160, 1440, 1080, 720, 540, 480, 360, 240, 144)
            val mappedTiers = finalizedFxFormats.map { stdQualityLabel(it.width, it.height) }.filter { it > 0 }.toSet()
            val availQ = stdHeights.filter { it in mappedTiers }
            val bestFxPreview = finalizedFxFormats
                .sortedWith(compareByDescending<FormatInfo> { if (stdQualityLabel(it.width, it.height) in 360..720) 2 else 1 }.thenByDescending { it.filesize })
                .firstOrNull()?.url ?: vidPreviewUrl
            LoadedMedia(
                platform = "twitter",
                mediaType = if (photos.size > 1) "carousel" else if (photos.isNotEmpty()) "photo" else "video",
                url = url,
                targetUrl = url,
                title = cleanDisplayTitle(text.ifBlank { "Post by $author" }, author),
                author = author,
                durationSec = vidDur,
                uploadYear = "",
                thumbUrl = photos.firstOrNull()?.url ?: vidThumb,
                hasVideos = hasVid,
                hasPhotos = photos.isNotEmpty(),
                isAudioOnly = false,
                availableQualities = availQ,
                formats = finalizedFxFormats,
                photos = photos,
                previewUrl = bestFxPreview,
                previewHeaders = mapOf("User-Agent" to UA, "Referer" to "https://x.com/")
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun parseChaptersFromDescription(description: String, totalDurSec: Long): List<ChapterItem> {
        if (description.isBlank()) return emptyList()
        val lineRegex = Regex("""^\s*(?:[-•*]\s*)?(?:(\d{1,2}):)?([0-5]?\d):([0-5]\d)\s*(?:[-–—•:|]\s*|\s+)(.{2,90}?)\s*$""")
        val raw = mutableListOf<Pair<Long, String>>()
        for (line in description.lineSequence()) {
            val m = lineRegex.find(line) ?: continue
            val hh = m.groupValues[1].toLongOrNull() ?: 0L
            val mm = m.groupValues[2].toLongOrNull() ?: 0L
            val ss = m.groupValues[3].toLongOrNull() ?: 0L
            val sec = hh * 3600L + mm * 60L + ss
            val title = m.groupValues[4].trim().trimEnd('-', '–', '—', '|', ':').trim()
            if (title.isBlank()) continue
            if (totalDurSec > 0L && sec >= totalDurSec) continue
            if (raw.isEmpty() || sec > raw.last().first) {
                raw.add(sec to title)
            }
        }
        if (raw.size < 2) return emptyList()
        return raw.mapIndexed { idx, (start, title) ->
            val end = when {
                idx + 1 < raw.size -> raw[idx + 1].first
                totalDurSec > start -> totalDurSec
                else -> start + 60L
            }
            ChapterItem(title = title, startSec = start, endSec = end)
        }.filter { it.endSec > it.startSec }
    }

    private fun extractHeaders(obj: JSONObject?): Map<String, String> {
        val h = obj?.optJSONObject("http_headers") ?: return emptyMap()
        val out = linkedMapOf<String, String>()
        val keys = h.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            val v = h.optStr(k)
            if (v.isNotBlank()) out[k] = v
        }
        return out
    }

    private fun runYtDlpJson(url: String, platform: String, useAndroidClient: Boolean): JSONObject? {
        val t0 = System.currentTimeMillis()
        val cookieFile = ClipFetchApp.appContext?.let {
            if (CookieStore.hasCookiesFile(it)) CookieStore.getFile(it) else null
        }
        val resp = ClipFetchApp.executeYtDlpFast(
            requestBuilder = {
                YoutubeDLRequest(url).apply {
                    addOption("--dump-single-json")
                    addOption("--no-warnings")
                    addOption("--no-check-certificates")
                    addOption("--socket-timeout", "10")
                    addOption("--skip-download")
                    if (cookieFile != null) {
                        addOption("--cookies", cookieFile.absolutePath)
                    }
                    if (platform == "snapchat" || platform == "tiktok") {
                        val regionProxy = ClipFetchApp.appContext
                            ?.getSharedPreferences(ClipFetchApp.PREFS_NAME, android.content.Context.MODE_PRIVATE)
                            ?.getString("snapchat_proxy", "")?.trim().orEmpty()
                        if (regionProxy.isNotBlank()) {
                            addOption("--proxy", regionProxy)
                        }
                    }
                    if (platform != "youtube" || "/post/" in url) {
                        addOption("--ignore-no-formats-error")
                    }
                    if (platform == "youtube") {
                        addOption("--no-playlist")
                        if (useAndroidClient) {
                            // Default yt-dlp client (visionos) exposes full 1080p/1440p/4K without PO-token/SABR capping!
                            addOption("--extractor-args", "youtube:skip=hls,dash,translated_subs")
                        } else {
                            addOption("--extractor-args", "youtube:player_client=mweb,tv,web_embedded;skip=translated_subs")
                        }
                    }
                }
            },
            allowQuickJsFallback = !useAndroidClient
        )
        Log.i(TAG, "yt-dlp JSON ($platform) finished in ${System.currentTimeMillis() - t0} ms")
        val rawJson = resp.out.trim().lineSequence().lastOrNull { it.startsWith("{") } ?: return null
        return JSONObject(rawJson)
    }

    private fun extractViaYtDlp(url: String, platform: String, fallback: LoadedMedia?): LoadedMedia {
        val root = try {
            // Fast path: android_vr / ios / android skips slow JS signature solver & bot gate!
            runYtDlpJson(url, platform, useAndroidClient = platform == "youtube")
                ?: (if (platform == "youtube") runYtDlpJson(url, platform, useAndroidClient = false) else null)
        } catch (e: Exception) {
            if (platform == "youtube") {
                try {
                    runYtDlpJson(url, platform, useAndroidClient = false)
                } catch (e2: Exception) {
                    if (fallback != null) return fallback
                    val msg = e2.message.orEmpty()
                    if ("confirm you" in msg.lowercase() || "sign in to confirm" in msg.lowercase()) {
                        throw IllegalStateException(
                            "YouTube requested bot verification for this network/video.\n\nOpen Settings → Accounts & Cookies → Sign in to YouTube, then tap Load Media again."
                        )
                    }
                    throw e2
                }
            } else {
                if (fallback != null) return fallback
                val msg = e.message.orEmpty()
                if (platform == "instagram" && "instagram:user" in msg.lowercase()) {
                    throw IllegalStateException(
                        "Instagram requires login to download stories or profile media.\n\nOpen Settings → Accounts & Cookies → Sign in to Instagram, then reload."
                    )
                }
                if (platform == "snapchat" && ("400" in msg || "403" in msg || "429" in msg || "bad request" in msg.lowercase() || "timed out" in msg.lowercase() || "unable to resolve" in msg.lowercase() || "connection" in msg.lowercase() || "failed to connect" in msg.lowercase())) {
                    throw IllegalStateException(
                        "Snapchat could not be reached on this network. Please connect a VPN (tap the VPN button beside Settings) or add a proxy in Custom Proxy Profiles, then tap Load Media again."
                    )
                }
                if (platform == "snapchat" && "404" in msg) {
                    throw IllegalStateException(
                        "This Snapchat snap/story returned HTTP 404 (expired, deleted, or not available on Snapchat Web). If it's from an account you follow, try Settings → Accounts & Cookies → Sign in to Snapchat."
                    )
                }
                if (platform == "tiktok") {
                    throw IllegalStateException(
                        "TikTok is blocked or unreachable on this network. Please connect a VPN to a TikTok-allowed country (tap the VPN button beside Settings) or add a proxy in Custom Proxy Profiles, then tap Load Media again."
                    )
                }
                if (platform == "facebook" && ("login" in msg.lowercase() || "private" in msg.lowercase() || "403" in msg || "cookies" in msg.lowercase())) {
                    throw IllegalStateException(
                        "Facebook requires login for this story/video.\n\nOpen Settings → Accounts & Cookies → Sign in to Facebook (Stories), then tap Load Media again."
                    )
                }
                throw e
            }
        } ?: return fallback ?: throw IllegalStateException("Could not extract media info.")

        val entries = root.optJSONArray("entries")
        val rawPhotos = mutableListOf<Triple<String, Int, Int>>()
        val formatsList = mutableListOf<FormatInfo>()
        var mainObj = root
        var durationSec = root.optDouble("duration", 0.0).takeIf { !it.isNaN() }?.toLong() ?: 0L
        var thumbUrl = root.optStr("thumbnail").ifBlank { null }

        // Multi-item carousel posts (Instagram / Facebook photo + video posts):
        // Keep EVERY photo AND EVERY video in exact carousel order, guaranteeing video+audio on every video!
        if (entries != null && entries.length() > 1 && platform != "youtube") {
            val carouselItems = mutableListOf<StoryItem>()
            for (i in 0 until entries.length()) {
                val e = entries.optJSONObject(i) ?: continue
                val eHeaders = extractHeaders(e).ifEmpty { extractHeaders(root) }
                val eFmtsArr = e.optJSONArray("formats")
                val eDur = e.optDouble("duration", 0.0).takeIf { !it.isNaN() && it > 0 }?.toLong() ?: 0L
                val eThumb = e.optStr("thumbnail").ifBlank { pickBestThumb(e) }
                val parsedFmts = mutableListOf<FormatInfo>()
                if (eFmtsArr != null) {
                    for (j in 0 until eFmtsArr.length()) {
                        val f = eFmtsArr.optJSONObject(j) ?: continue
                        val fid = f.optStr("format_id")
                        val ext = f.optStr("ext").lowercase()
                        if (fid.isBlank() || ext in setOf("mhtml", "jpg", "jpeg", "png", "webp", "srt", "vtt")) continue
                        val hasVcKey = f.has("vcodec") && !f.isNull("vcodec")
                        val hasAcKey = f.has("acodec") && !f.isNull("acodec")
                        val vc = f.optStr("vcodec", if (!hasVcKey && (!hasAcKey || ext in setOf("mp4", "webm", "mov"))) "unknown" else "none")
                        val ac = f.optStr("acodec", if (!hasVcKey && !hasAcKey) "unknown" else "none")
                        if (vc == "none" && ac == "none") continue
                        val kind = when {
                            !hasVcKey && !hasAcKey -> "video+audio"
                            vc != "none" && ac != "none" -> "video+audio"
                            vc != "none" -> "video"
                            else -> "audio"
                        }
                        val exact = f.optLongSafe("filesize", 0L)
                        val approx = f.optLongSafe("filesize_approx", 0L)
                        val tbr = f.optDouble("tbr", 0.0).let { if (it.isNaN()) 0.0 else it }
                        val sz = when {
                            exact > 0L -> exact
                            approx > 0L -> approx
                            tbr > 0.0 && eDur > 0L -> ((tbr * 1000.0 * eDur) / 8.0).toLong()
                            else -> 0L
                        }
                        parsedFmts.add(
                            FormatInfo(
                                formatId = fid,
                                ext = ext,
                                kind = kind,
                                width = f.optIntSafe("width", 0),
                                height = f.optIntSafe("height", 0),
                                fps = f.optIntSafe("fps", 0),
                                vcodec = if (vc == "unknown") "avc1" else vc,
                                acodec = if (ac == "unknown") "mp4a" else ac,
                                protocol = f.optStr("protocol", "").lowercase(),
                                tbr = tbr,
                                filesize = sz,
                                exactSize = exact > 0L,
                                url = f.optStr("url"),
                                note = f.optStr("format_note"),
                                httpHeaders = extractHeaders(f).ifEmpty { eHeaders }
                            )
                        )
                    }
                }
                if (parsedFmts.isNotEmpty()) {
                    // Probe real byte sizes for non-m3u8 HTTPS formats
                    val probeIdx = parsedFmts.indices
                        .filter { !parsedFmts[it].exactSize && parsedFmts[it].url.startsWith("https") && "m3u8" !in parsedFmts[it].protocol }
                        .take(12)
                    if (probeIdx.isNotEmpty()) {
                        val szList = parallelHeadSizes(probeIdx.map { parsedFmts[it].url to parsedFmts[it].httpHeaders }, timeoutMs = 5500)
                        probeIdx.forEachIndexed { pos, fi ->
                            val sz = szList.getOrElse(pos) { 0L }
                            if (sz > 0L) parsedFmts[fi] = parsedFmts[fi].copy(filesize = sz, exactSize = true)
                        }
                    }
                    // Guarantee VIDEO + AUDIO: prefer muxed video+audio MP4; otherwise attach best audio stream!
                    val muxedBest = parsedFmts
                        .filter { it.url.startsWith("http") && it.kind == "video+audio" && it.ext == "mp4" && "m3u8" !in it.protocol }
                        .sortedWith(compareByDescending<FormatInfo> { stdQualityLabel(it.width, it.height) }.thenByDescending { it.filesize }.thenByDescending { it.tbr })
                        .firstOrNull()
                        ?: parsedFmts.firstOrNull { it.url.startsWith("http") && it.kind == "video+audio" }
                    val videoOnlyBest = if (muxedBest == null) {
                        parsedFmts.filter { it.url.startsWith("http") && it.kind == "video" }
                            .sortedWith(compareByDescending<FormatInfo> { if (it.vcodec.startsWith("avc")) 1 else 0 }.thenByDescending { stdQualityLabel(it.width, it.height) }.thenByDescending { it.filesize })
                            .firstOrNull()
                    } else null
                    val audioBest = parsedFmts.filter { it.url.startsWith("http") && it.kind == "audio" }.maxByOrNull { it.tbr }
                    val pickedV = muxedBest ?: videoOnlyBest ?: parsedFmts.first()
                    val pairAudioUrl = if (pickedV.kind == "video") audioBest?.url else null
                    val totalSize = pickedV.filesize + (if (pairAudioUrl != null) audioBest?.filesize ?: 0L else 0L)
                    carouselItems.add(
                        StoryItem(
                            index = carouselItems.size + 1,
                            isVideo = true,
                            url = pickedV.url,
                            thumbUrl = eThumb,
                            width = pickedV.width.takeIf { it > 0 } ?: e.optIntSafe("width", 0),
                            height = pickedV.height.takeIf { it > 0 } ?: e.optIntSafe("height", 0),
                            durationSec = eDur,
                            filesize = totalSize,
                            exactSize = pickedV.exactSize && (pairAudioUrl == null || audioBest?.exactSize == true),
                            vcodec = pickedV.vcodec,
                            acodec = if (pairAudioUrl != null) (audioBest?.acodec ?: "mp4a") else pickedV.acodec,
                            httpHeaders = pickedV.httpHeaders,
                            audioUrl = pairAudioUrl,
                            extraFormats = parsedFmts
                        )
                    )
                } else {
                    val bestPhoto = pickBestThumb(e)
                    if (!bestPhoto.isNullOrBlank()) {
                        carouselItems.add(
                            StoryItem(
                                index = carouselItems.size + 1,
                                isVideo = false,
                                url = bestPhoto,
                                thumbUrl = bestPhoto,
                                width = e.optIntSafe("width", 0),
                                height = e.optIntSafe("height", 0),
                                durationSec = 0L,
                                filesize = 0L,
                                exactSize = false,
                                httpHeaders = eHeaders
                            )
                        )
                    }
                }
            }
            // Probe photo sizes in parallel
            val photoIdxs = carouselItems.indices.filter { !carouselItems[it].isVideo }
            if (photoIdxs.isNotEmpty()) {
                val pSizes = parallelHeadSizes(photoIdxs.map { carouselItems[it].url to carouselItems[it].httpHeaders }, timeoutMs = 5500)
                photoIdxs.forEachIndexed { pos, ci ->
                    val sz = pSizes.getOrElse(pos) { 0L }
                    if (sz > 0L) carouselItems[ci] = carouselItems[ci].copy(filesize = sz, exactSize = true)
                }
            }
            if (carouselItems.size > 1) {
                val first = carouselItems.first()
                val firstFormats = if (first.isVideo) {
                    first.extraFormats.ifEmpty {
                        listOf(
                            FormatInfo(
                                formatId = "story-1", ext = "mp4",
                                kind = if (first.audioUrl == null) "video+audio" else "video",
                                width = first.width, height = first.height, fps = 0,
                                vcodec = first.vcodec, acodec = first.acodec, protocol = "https",
                                tbr = 0.0, filesize = first.filesize, exactSize = first.exactSize,
                                url = first.url, note = "Item 1/${carouselItems.size}", httpHeaders = first.httpHeaders
                            )
                        )
                    }
                } else emptyList()
                val firstPhotos = if (!first.isVideo) {
                    listOf(PhotoItem(1, first.url, first.width, first.height, "jpg", first.filesize, first.exactSize))
                } else emptyList()
                val authorC = root.optStr("uploader", root.optStr("channel", platform.replaceFirstChar { it.uppercase() }))
                val descC = root.optStr("description", "")
                val rawTitleC = root.optStr("title", authorC)
                val stdHeightsC = listOf(2160, 1440, 1080, 720, 540, 480, 360, 240, 144)
                val firstTiers = firstFormats.filter { it.kind != "audio" }.map { stdQualityLabel(it.width, it.height) }.filter { it > 0 }.toSet()
                val uploadDateC = root.optStr("upload_date")
                return LoadedMedia(
                    platform = platform,
                    mediaType = "carousel",
                    url = url,
                    targetUrl = root.optStr("webpage_url").ifBlank { url },
                    title = cleanDisplayTitle("$rawTitleC (${carouselItems.size} items)", authorC, descC),
                    author = authorC,
                    durationSec = first.durationSec,
                    uploadYear = if (uploadDateC.length >= 4) uploadDateC.substring(0, 4) else "",
                    thumbUrl = first.thumbUrl ?: first.url,
                    hasVideos = first.isVideo,
                    hasPhotos = !first.isVideo,
                    isAudioOnly = false,
                    availableQualities = stdHeightsC.filter { it in firstTiers },
                    formats = firstFormats,
                    photos = firstPhotos,
                    previewUrl = if (first.isVideo) first.url else null,
                    previewAudioUrl = first.audioUrl,
                    previewHeaders = first.httpHeaders,
                    storyItems = carouselItems,
                    viewCount = root.optLongSafe("view_count", 0L)
                )
            }
        }
        if (entries != null && entries.length() > 0 && platform != "youtube") {
            var firstVideo: JSONObject? = null
            for (i in 0 until entries.length()) {
                val e = entries.optJSONObject(i) ?: continue
                val fmts = e.optJSONArray("formats")
                val hasFmt = fmts != null && fmts.length() > 0
                if (hasFmt && firstVideo == null) firstVideo = e
                if (!hasFmt) {
                    val bestPhoto = pickBestThumb(e)
                    if (!bestPhoto.isNullOrBlank()) {
                        rawPhotos.add(Triple(bestPhoto, e.optIntSafe("width", 0), e.optIntSafe("height", 0)))
                    }
                }
            }
            if (firstVideo != null) {
                mainObj = firstVideo
                val entryDur = firstVideo.optDouble("duration", 0.0)
                if (!entryDur.isNaN() && entryDur > 0) durationSec = entryDur.toLong()
                if (thumbUrl == null) thumbUrl = firstVideo.optStr("thumbnail").ifBlank { null }
            }
        }

        val rootHeaders = extractHeaders(mainObj).ifEmpty { extractHeaders(root) }
        val fmtsArr = mainObj.optJSONArray("formats")
        val heights = mutableSetOf<Int>()

        if (fmtsArr != null) {
            for (i in 0 until fmtsArr.length()) {
                val f = fmtsArr.optJSONObject(i) ?: continue
                val fid = f.optStr("format_id")
                val ext = f.optStr("ext").lowercase()
                if (fid.isBlank() || ext in setOf("mhtml", "jpg", "jpeg", "png", "webp", "srt", "vtt")) continue

                val hasVcKey = f.has("vcodec") && !f.isNull("vcodec")
                val hasAcKey = f.has("acodec") && !f.isNull("acodec")
                val vc = f.optStr("vcodec", if (!hasVcKey && (!hasAcKey || ext in setOf("mp4", "webm", "mov"))) "unknown" else "none")
                val ac = f.optStr("acodec", if (!hasVcKey && !hasAcKey) "unknown" else "none")
                if (vc == "none" && ac == "none") continue

                val w = f.optIntSafe("width", 0)
                val h = f.optIntSafe("height", 0)
                val fps = f.optIntSafe("fps", 0)
                if (vc != "none" && h >= 144) heights.add(h)

                // Instagram/Facebook progressive MP4s have vcodec=null, acodec=null -> treat as muxed video+audio!
                val kind = when {
                    !hasVcKey && !hasAcKey -> "video+audio"
                    vc != "none" && ac != "none" -> "video+audio"
                    vc != "none" -> "video"
                    else -> "audio"
                }

                val exact = f.optLongSafe("filesize", 0L)
                val approx = f.optLongSafe("filesize_approx", 0L)
                val proto = f.optStr("protocol", "").lowercase()
                val tbr = f.optDouble("tbr", 0.0).let { if (it.isNaN()) 0.0 else it }
                val fUrl = f.optStr("url")
                val fHeaders = extractHeaders(f).ifEmpty { rootHeaders }
                val note = f.optStr("format_note")

                val size = when {
                    exact > 0 -> exact
                    approx > 0 -> approx
                    tbr > 0 && durationSec > 0 -> {
                        val factor = if ("m3u8" in proto) 0.48 else 1.0
                        ((tbr * factor * 1000.0 * durationSec) / 8.0).toLong()
                    }
                    else -> 0L
                }

                formatsList.add(
                    FormatInfo(
                        formatId = fid,
                        ext = ext,
                        kind = kind,
                        width = w,
                        height = h,
                        fps = fps,
                        vcodec = if (vc == "unknown") "h264?" else vc,
                        acodec = if (ac == "unknown") "aac?" else ac,
                        protocol = proto,
                        tbr = tbr,
                        filesize = size,
                        exactSize = exact > 0,
                        url = fUrl,
                        note = note,
                        httpHeaders = fHeaders
                    )
                )
            }
        }

        // Single photo-only Instagram/Facebook post (NEVER treat a YouTube video as a photo post!)
        if (platform != "youtube" && formatsList.isEmpty() && rawPhotos.isEmpty()) {
            val single = pickBestThumb(mainObj)
            if (!single.isNullOrBlank()) {
                rawPhotos.add(Triple(single, mainObj.optIntSafe("width", 0), mainObj.optIntSafe("height", 0)))
            }
        }

        // Parallel HEAD Content-Length for exact byte sizes on non-YouTube https streams
        // Probes ALL top-priority streams whose exactSize is false (even if yt-dlp gave a wild approx estimate!)
        val finalizedFormats = if (platform != "youtube") {
            val unknownIdx = formatsList.indices
                .filter { idx ->
                    val f = formatsList[idx]
                    !f.exactSize && f.url.startsWith("https") && "m3u8" !in f.protocol && "dash" !in f.protocol
                }
                .sortedWith(
                    compareByDescending<Int> { if (formatsList[it].kind == "video+audio") 2 else if (formatsList[it].kind == "video") 1 else 0 }
                        .thenByDescending { stdQualityLabel(formatsList[it].width, formatsList[it].height) }
                        .thenByDescending { formatsList[it].tbr }
                )
                .take(16)
            if (unknownIdx.isNotEmpty()) {
                val headSizes = parallelHeadSizes(unknownIdx.map { formatsList[it].url to formatsList[it].httpHeaders })
                val mutable = formatsList.toMutableList()
                unknownIdx.forEachIndexed { pos, fi ->
                    val sz = headSizes.getOrElse(pos) { 0L }
                    if (sz > 0L) {
                        val old = mutable[fi]
                        val calcTbr = if (durationSec > 0L) (sz * 8.0) / (durationSec * 1000.0) else old.tbr
                        mutable[fi] = old.copy(filesize = sz, exactSize = true, tbr = calcTbr)
                    }
                }
                mutable
            } else formatsList
        } else formatsList

        val photoSizes = parallelHeadSizes(rawPhotos.map { it.first to rootHeaders })
        val photos = rawPhotos.mapIndexed { idx, (u, w, h) ->
            val sz = photoSizes.getOrElse(idx) { 0L }
            PhotoItem(idx + 1, u, w, h, "jpg", sz, sz > 0)
        }

        // Pick best direct muxed video+audio URL for instant in-app ExoPlayer preview!
        val previewFmt = finalizedFormats
            .filter { it.url.startsWith("http") && it.kind == "video+audio" && it.ext == "mp4" && "m3u8" !in it.protocol }
            .sortedWith(
                compareByDescending<FormatInfo> { if (it.height in 360..720) 2 else if (it.height > 0) 1 else 0 }
                    .thenByDescending { it.formatId.toIntOrNull() ?: 0 }
                    .thenByDescending { it.filesize }
                    .thenByDescending { it.tbr }
            ).firstOrNull()
            ?: finalizedFormats.firstOrNull { it.url.startsWith("http") && it.kind == "video+audio" }
            ?: finalizedFormats.firstOrNull { it.url.startsWith("http") && "m3u8" in it.protocol && it.kind != "audio" }
            ?: finalizedFormats.firstOrNull { it.url.startsWith("http") && it.kind == "video" && it.ext == "mp4" }

        // Extract YouTube Chapters (prefer yt-dlp chapters, fall back to description timestamps!)
        val chapters = mutableListOf<ChapterItem>()
        val chArr = root.optJSONArray("chapters")
        if (chArr != null) {
            for (i in 0 until chArr.length()) {
                val c = chArr.optJSONObject(i) ?: continue
                val start = c.optLongSafe("start_time", 0L)
                val end = c.optLongSafe("end_time", 0L)
                val ct = c.optStr("title", "Chapter ${i + 1}")
                if (end > start) chapters.add(ChapterItem(ct, start, end))
            }
        }
        val desc = root.optStr("description", "")
        if (chapters.isEmpty() && desc.isNotBlank()) {
            chapters.addAll(parseChaptersFromDescription(desc, durationSec))
        }

        val stdHeights = listOf(2160, 1440, 1080, 720, 540, 480, 360, 240, 144)
        val mappedTiers = finalizedFormats.filter { it.kind != "audio" }.map { stdQualityLabel(it.width, it.height) }.filter { it > 0 }.toSet()
        val availQ = stdHeights.filter { it in mappedTiers }.ifEmpty { stdHeights.filter { q -> heights.any { it >= q - 40 } } }
        val author = root.optStr("uploader", root.optStr("channel", platform.replaceFirstChar { it.uppercase() }))
        val rawTitle = root.optStr("title", author)
        val uploadDate = root.optStr("upload_date")
        val year = if (uploadDate.length >= 4) uploadDate.substring(0, 4) else ""
        val viewCount = root.optLongSafe("view_count", 0L)

        val previewAudioFmt = if (previewFmt?.kind == "video") {
            finalizedFormats.filter { it.url.startsWith("http") && it.kind == "audio" }.maxByOrNull { it.tbr }
        } else null

        return LoadedMedia(
            platform = platform,
            mediaType = if (photos.size > 1) "carousel" else if (photos.isNotEmpty() && finalizedFormats.isEmpty()) "photo" else "video",
            url = url,
            targetUrl = url,
            title = cleanDisplayTitle(rawTitle, author, desc),
            author = author,
            durationSec = durationSec,
            uploadYear = year,
            thumbUrl = thumbUrl ?: photos.firstOrNull()?.url,
            hasVideos = finalizedFormats.isNotEmpty(),
            hasPhotos = photos.isNotEmpty(),
            isAudioOnly = false,
            availableQualities = availQ,
            formats = finalizedFormats,
            photos = photos,
            chapters = chapters,
            previewUrl = previewFmt?.url?.ifBlank { null },
            previewAudioUrl = previewAudioFmt?.url?.ifBlank { null },
            previewHeaders = previewFmt?.httpHeaders ?: rootHeaders,
            viewCount = viewCount
        )
    }

    private fun pickBestThumb(obj: JSONObject): String? {
        val thumbs = obj.optJSONArray("thumbnails")
        var bestUrl: String? = null
        var bestScore = -1
        if (thumbs != null) {
            for (i in 0 until thumbs.length()) {
                val t = thumbs.optJSONObject(i) ?: continue
                val u = t.optStr("url")
                if (u.isBlank()) continue
                val score = t.optIntSafe("width", 0) * t.optIntSafe("height", 0)
                if (score > bestScore || (score == 0 && bestScore <= 0)) {
                    bestScore = maxOf(bestScore, score)
                    bestUrl = u
                }
            }
        }
        return bestUrl ?: obj.optStr("thumbnail").ifBlank { null }
    }
}
