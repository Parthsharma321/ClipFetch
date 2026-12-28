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
    val spotifyArtist: String? = null
)

object MediaExtractors {

    private const val TAG = "ClipFetchPerf"
    const val UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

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

    private fun httpGet(url: String, referer: String = "", timeoutMs: Int = 10000): String {
        val conn = URL(url).openConnection() as HttpURLConnection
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

    fun headContentLength(url: String, headers: Map<String, String> = emptyMap(), timeoutMs: Int = 3500): Long {
        if (!url.startsWith("http")) return 0L
        // 1. Try HEAD first (fastest, zero body bytes)
        try {
            val conn = URL(url).openConnection() as HttpURLConnection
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
            val conn = URL(url).openConnection() as HttpURLConnection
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

    private fun parallelHeadSizes(tasks: List<Pair<String, Map<String, String>>>): List<Long> {
        if (tasks.isEmpty()) return emptyList()
        val pool = Executors.newFixedThreadPool(minOf(6, tasks.size))
        return try {
            val futures = tasks.map { (u, h) ->
                pool.submit(Callable { headContentLength(u, h, timeoutMs = 3200) })
            }
            futures.map {
                try {
                    it.get(4800, TimeUnit.MILLISECONDS)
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

    /**
     * Ultra-fast native YouTube Innertube API extractor (~0.7s vs ~20s cold Python/yt-dlp!).
     * Returns direct HTTPS URLs + exact contentLength byte sizes for almost all public videos.
     */
    private fun extractYoutubeFast(url: String): LoadedMedia? {
        val videoId = extractYoutubeVideoId(url) ?: return null
        val clients = listOf(
            Triple("IOS", "20.10.4", "com.google.ios.youtube/20.10.4 (iPhone16,2; U; CPU iOS 18_3_2 like Mac OS X;)"),
            Triple("ANDROID", "20.10.38", "com.google.android.youtube/20.10.38 (Linux; U; Android 14; en_US) gzip"),
            Triple("ANDROID_VR", "1.60.19", "com.google.android.apps.youtube.vr.oculus/1.60.19 (Linux; U; Android 12L; eureka-user Build/SQ3A.220605.009.A1) gzip")
        )
        for ((cName, cVer, cUa) in clients) {
            try {
                val t0 = System.currentTimeMillis()
                val payload = JSONObject().apply {
                    put("videoId", videoId)
                    put("context", JSONObject().apply {
                        put("client", JSONObject().apply {
                            put("clientName", cName)
                            put("clientVersion", cVer)
                            put("hl", "en")
                            put("gl", "US")
                        })
                    })
                }.toString()

                val conn = URL("https://www.youtube.com/youtubei/v1/player").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.connectTimeout = 7000
                conn.readTimeout = 8000
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("User-Agent", cUa)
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

                Log.i(TAG, "YouTube Innertube ($cName) succeeded in ${System.currentTimeMillis() - t0} ms | formats=${formatsList.size} | previewMuxed=${muxedPreview != null} | previewMerged=${adapVideoPreview != null && adapAudioPreview != null}")
                return LoadedMedia(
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
            } catch (e: Exception) {
                Log.w(TAG, "YouTube Innertube ($cName) skipped: ${e.message}")
            }
        }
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
                try {
                    // MUST use Googlebot UA: Instagram /share/ returns JS page (no redirect) for Chrome UA!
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
                    }
                    rConn.disconnect()
                } catch (_: Exception) {
                }
            }
            val codeMatch = Regex("""/(?:reel|reels|p|tv)/([A-Za-z0-9_-]+)""").find(target) ?: return null
            val shortcode = codeMatch.groupValues[1]
            val igHeaders = mapOf("User-Agent" to UA, "Referer" to "https://www.instagram.com/")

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
                    }
                    val text = if (conn.responseCode in 200..299) conn.inputStream.bufferedReader().use { it.readText() } else ""
                    conn.disconnect()
                    text
                } catch (_: Exception) {
                    ""
                }
            }

            val pool = Executors.newFixedThreadPool(2)
            val reelPageUrl = "https://www.instagram.com/reel/$shortcode/"
            val botFuture = if (prefetchedHtml.length >= 2500) {
                null
            } else {
                pool.submit(Callable { fetchHtml(reelPageUrl, googlebotUa, false) })
            }
            val chromeFuture = pool.submit(Callable { fetchHtml(reelPageUrl, chromeHdrUa, true) })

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
        } catch (e: Exception) {
            Log.w(TAG, "Instagram fast extractor skipped: ${e.message}")
            null
        }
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
        val resp = ClipFetchApp.executeYtDlpFast(
            requestBuilder = {
                YoutubeDLRequest(url).apply {
                    addOption("--dump-single-json")
                    addOption("--no-warnings")
                    addOption("--no-check-certificates")
                    addOption("--socket-timeout", "10")
                    addOption("--skip-download")
                    if (platform != "youtube" || "/post/" in url) {
                        addOption("--ignore-no-formats-error")
                    }
                    if (platform == "youtube") {
                        addOption("--no-playlist")
                        addOption("--extractor-args", "youtube:skip=hls,dash,translated_subs")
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
            // Fast path: android/web_safari player client skips slow JS signature solver on YouTube!
            runYtDlpJson(url, platform, useAndroidClient = platform == "youtube")
                ?: (if (platform == "youtube") runYtDlpJson(url, platform, useAndroidClient = false) else null)
        } catch (e: Exception) {
            if (platform == "youtube") {
                try {
                    runYtDlpJson(url, platform, useAndroidClient = false)
                } catch (e2: Exception) {
                    if (fallback != null) return fallback
                    throw e2
                }
            } else {
                if (fallback != null) return fallback
                throw e
            }
        } ?: return fallback ?: throw IllegalStateException("Could not extract media info.")

        val entries = root.optJSONArray("entries")
        val rawPhotos = mutableListOf<Triple<String, Int, Int>>()
        val formatsList = mutableListOf<FormatInfo>()
        var mainObj = root
        var durationSec = root.optDouble("duration", 0.0).takeIf { !it.isNaN() }?.toLong() ?: 0L
        var thumbUrl = root.optStr("thumbnail").ifBlank { null }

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
                val vc = f.optStr("vcodec", if (!hasVcKey && !hasAcKey) "unknown" else "none")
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
