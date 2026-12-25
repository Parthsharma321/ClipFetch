package com.parthsharma.clipfetch

import android.Manifest
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import coil.load
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.switchmaterial.SwitchMaterial
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private lateinit var txtEngineStatus: TextView
    private lateinit var urlInput: EditText
    private lateinit var btnLoad: MaterialButton
    private lateinit var txtError: TextView
    private lateinit var previewCard: LinearLayout
    private lateinit var imgThumb: ImageView
    private lateinit var badgePlatform: TextView
    private lateinit var badgeDuration: TextView
    private lateinit var txtTitle: TextView
    private lateinit var txtMeta: TextView
    private lateinit var trimCard: LinearLayout
    private lateinit var inputStart: EditText
    private lateinit var inputEnd: EditText
    private lateinit var switchAccurate: SwitchMaterial
    private lateinit var formatCard: LinearLayout
    private lateinit var modeGroup: ChipGroup
    private lateinit var chipVideo: Chip
    private lateinit var chipAudio: Chip
    private lateinit var labelFormat: TextView
    private lateinit var labelQuality: TextView
    private lateinit var formatGroup: ChipGroup
    private lateinit var qualityGroup: ChipGroup
    private lateinit var btnDownload: MaterialButton
    private lateinit var progressCard: LinearLayout
    private lateinit var txtProgressStage: TextView
    private lateinit var btnCancel: TextView
    private lateinit var dlProgressBar: ProgressBar
    private lateinit var txtProgressDetail: TextView

    private var currentUrl: String = ""
    private var currentTargetUrl: String = ""
    private var currentPlatform: String = "youtube"
    private var currentTitle: String = ""
    private var currentDuration: Long = 0L
    private var isAudioOnly: Boolean = false
    private var selectedMode: String = "video"
    private var selectedFormat: String = "mp4"
    private var selectedQuality: String = "1080"
    private var selectedBitrate: String = "192"
    private var activeProcessId: String? = null
    private var pendingSharedUrl: String? = null

    private val videoFormats = listOf("mp4", "mkv", "webm", "mov")
    private val videoQualities = listOf("best", "2160", "1440", "1080", "720", "480", "360")
    private val audioFormats = listOf("mp3", "m4a", "opus", "wav", "flac")
    private val audioBitrates = listOf("source", "320", "256", "192", "128", "96", "48")

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        bindViews()
        requestNeededPermissions()
        setupListeners()
        rebuildFormatChips()
        watchEngineReady()
        handleShareIntent(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    private fun bindViews() {
        txtEngineStatus = findViewById(R.id.txtEngineStatus)
        urlInput = findViewById(R.id.urlInput)
        btnLoad = findViewById(R.id.btnLoad)
        txtError = findViewById(R.id.txtError)
        previewCard = findViewById(R.id.previewCard)
        imgThumb = findViewById(R.id.imgThumb)
        badgePlatform = findViewById(R.id.badgePlatform)
        badgeDuration = findViewById(R.id.badgeDuration)
        txtTitle = findViewById(R.id.txtTitle)
        txtMeta = findViewById(R.id.txtMeta)
        trimCard = findViewById(R.id.trimCard)
        inputStart = findViewById(R.id.inputStart)
        inputEnd = findViewById(R.id.inputEnd)
        switchAccurate = findViewById(R.id.switchAccurate)
        formatCard = findViewById(R.id.formatCard)
        modeGroup = findViewById(R.id.modeGroup)
        chipVideo = findViewById(R.id.chipVideo)
        chipAudio = findViewById(R.id.chipAudio)
        labelFormat = findViewById(R.id.labelFormat)
        labelQuality = findViewById(R.id.labelQuality)
        formatGroup = findViewById(R.id.formatGroup)
        qualityGroup = findViewById(R.id.qualityGroup)
        btnDownload = findViewById(R.id.btnDownload)
        progressCard = findViewById(R.id.progressCard)
        txtProgressStage = findViewById(R.id.txtProgressStage)
        btnCancel = findViewById(R.id.btnCancel)
        dlProgressBar = findViewById(R.id.dlProgressBar)
        txtProgressDetail = findViewById(R.id.txtProgressDetail)
    }

    private fun requestNeededPermissions() {
        val perms = mutableListOf<String>()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.Q) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED) {
                perms.add(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
        if (perms.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, perms.toTypedArray(), 101)
        }
    }

    private fun watchEngineReady() {
        lifecycleScope.launch {
            while (!ClipFetchApp.isEngineReady && ClipFetchApp.initError == null) {
                delay(250)
            }
            if (ClipFetchApp.isEngineReady) {
                txtEngineStatus.text = "Offline engine ready · no PC needed"
                txtEngineStatus.setTextColor(Color.parseColor("#22C55E"))
                pendingSharedUrl?.let {
                    pendingSharedUrl = null
                    urlInput.setText(it)
                    loadMedia(it)
                }
            } else {
                txtEngineStatus.text = "Engine error: ${ClipFetchApp.initError}"
                txtEngineStatus.setTextColor(Color.parseColor("#EF4444"))
            }
        }
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
            val extracted = extractUrl(shared) ?: return
            urlInput.setText(extracted)
            if (ClipFetchApp.isEngineReady) loadMedia(extracted) else pendingSharedUrl = extracted
        }
    }

    private fun setupListeners() {
        findViewById<TextView>(R.id.btnAbout).setOnClickListener { showAboutDialog() }
        findViewById<TextView>(R.id.btnUpdate).setOnClickListener { updateYtDlp() }
        findViewById<MaterialButton>(R.id.btnPaste).setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val text = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
            val url = extractUrl(text) ?: text.trim()
            if (url.isNotBlank()) {
                urlInput.setText(url)
                if (extractUrl(url) != null && ClipFetchApp.isEngineReady) loadMedia(url)
            } else {
                Toast.makeText(this, "Clipboard is empty", Toast.LENGTH_SHORT).show()
            }
        }
        btnLoad.setOnClickListener { loadMedia(urlInput.text.toString().trim()) }
        urlInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_GO) {
                loadMedia(urlInput.text.toString().trim())
                true
            } else false
        }
        findViewById<TextView>(R.id.btnResetTrim).setOnClickListener {
            inputStart.setText("")
            inputEnd.setText("")
        }
        modeGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val id = checkedIds.firstOrNull() ?: return@setOnCheckedStateChangeListener
            selectedMode = if (id == R.id.chipAudio) "audio" else "video"
            rebuildFormatChips()
        }
        btnDownload.setOnClickListener { startDownload() }
        btnCancel.setOnClickListener {
            activeProcessId?.let { pid ->
                YoutubeDL.getInstance().destroyProcessById(pid)
                activeProcessId = null
                txtProgressStage.text = "Cancelled"
                dlProgressBar.isIndeterminate = false
                dlProgressBar.progress = 0
                btnDownload.isEnabled = true
            }
        }
    }

    private fun makeStyledChip(label: String, checked: Boolean): Chip {
        return Chip(this).apply {
            text = label
            isCheckable = true
            isChecked = checked
            setTextColor(Color.parseColor("#F3F5F8"))
            chipBackgroundColor = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(Color.parseColor("#33FF4747"), Color.parseColor("#1B2029"))
            )
            chipStrokeWidth = 2f
            chipStrokeColor = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(Color.parseColor("#FF4747"), Color.parseColor("#2C3442"))
            )
        }
    }

    private fun rebuildFormatChips() {
        formatGroup.removeAllViews()
        qualityGroup.removeAllViews()
        if (selectedMode == "video") {
            labelFormat.text = "VIDEO FORMAT"
            labelQuality.text = "RESOLUTION"
            if (selectedFormat !in videoFormats) selectedFormat = "mp4"
            videoFormats.forEach { fmt ->
                val chip = makeStyledChip(fmt.uppercase(), fmt == selectedFormat)
                chip.setOnClickListener { selectedFormat = fmt }
                formatGroup.addView(chip)
            }
            if (selectedQuality !in videoQualities) selectedQuality = "1080"
            videoQualities.forEach { q ->
                val lbl = when (q) {
                    "best" -> "Best"
                    "2160" -> "4K"
                    else -> "${q}p"
                }
                val chip = makeStyledChip(lbl, q == selectedQuality)
                chip.setOnClickListener { selectedQuality = q }
                qualityGroup.addView(chip)
            }
        } else {
            labelFormat.text = "AUDIO FORMAT"
            labelQuality.text = "BITRATE"
            if (selectedFormat !in audioFormats) selectedFormat = "mp3"
            audioFormats.forEach { fmt ->
                val chip = makeStyledChip(fmt.uppercase(), fmt == selectedFormat)
                chip.setOnClickListener { selectedFormat = fmt }
                formatGroup.addView(chip)
            }
            audioBitrates.forEach { br ->
                val lbl = if (br == "source") "Direct" else "${br}k"
                val chip = makeStyledChip(lbl, br == selectedBitrate)
                chip.setOnClickListener { selectedBitrate = br }
                qualityGroup.addView(chip)
            }
        }
    }

    private fun detectPlatform(url: String): String {
        val low = url.lowercase()
        return when {
            "spotify.com" in low || "spotify.link" in low -> "spotify"
            "instagram.com" in low -> "instagram"
            "facebook.com" in low || "fb.watch" in low -> "facebook"
            "x.com" in low || "twitter.com" in low -> "twitter"
            else -> "youtube"
        }
    }

    private fun extractUrl(text: String): String? {
        val regex = Regex("""https?://(?:www\.|m\.|music\.|mobile\.|open\.)?(?:youtube\.com|youtu\.be|instagram\.com|facebook\.com|fb\.watch|twitter\.com|x\.com|spotify\.com|spotify\.link)/\S+""", RegexOption.IGNORE_CASE)
        return regex.find(text)?.value?.trimEnd(')', ',', '.', ';', '!', '?')
    }

    private fun cleanTitle(raw: String): String {
        val stripped = raw.replace(Regex("""^(?:video|reel|photo|post|clip)\s+by\s+[^:\-|\n]{1,60}(?:\s*[:\-|]\s*|\s*$)""", RegexOption.IGNORE_CASE), "").trim()
        val base = stripped.ifBlank { raw.trim().ifBlank { "media" } }
        return base.replace(Regex("""[<>:"/\\|?*\x00-\x1f]"""), "_").take(80).trim()
    }

    private fun formatTime(sec: Long): String {
        if (sec <= 0) return ""
        val h = sec / 3600
        val m = (sec % 3600) / 60
        val s = sec % 60
        return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    private fun parseTimestamp(raw: String): Long? {
        val t = raw.trim()
        if (t.isEmpty()) return null
        val parts = t.split(":")
        return try {
            when (parts.size) {
                1 -> parts[0].toLong()
                2 -> parts[0].toLong() * 60 + parts[1].toLong()
                3 -> parts[0].toLong() * 3600 + parts[1].toLong() * 60 + parts[2].toLong()
                else -> null
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun showError(msg: String?) {
        if (msg.isNullOrBlank()) {
            txtError.visibility = View.GONE
        } else {
            txtError.text = msg
            txtError.visibility = View.VISIBLE
        }
    }

    private fun loadMedia(rawInput: String) {
        if (!ClipFetchApp.isEngineReady) {
            showError("Engine is still initializing — please wait a second.")
            return
        }
        val url = extractUrl(rawInput) ?: rawInput.trim()
        if (url.isBlank()) {
            showError("Paste a valid link first.")
            return
        }
        showError(null)
        btnLoad.isEnabled = false
        btnLoad.text = "Loading…"

        lifecycleScope.launch {
            try {
                val plat = detectPlatform(url)
                currentPlatform = plat
                currentUrl = url

                val meta = withContext(Dispatchers.IO) {
                    if (plat == "spotify") fetchSpotifyMeta(url) else fetchYtDlpMeta(url)
                }

                currentTargetUrl = meta.targetUrl
                currentTitle = cleanTitle(meta.title)
                currentDuration = meta.durationSec
                isAudioOnly = meta.audioOnly

                imgThumb.load(meta.thumbUrl) { crossfade(true) }
                badgePlatform.text = plat.uppercase()
                badgePlatform.backgroundTintList = ColorStateList.valueOf(
                    when (plat) {
                        "spotify" -> Color.parseColor("#1DB954")
                        "instagram" -> Color.parseColor("#E1306C")
                        "facebook" -> Color.parseColor("#1877F2")
                        "twitter" -> Color.parseColor("#1F2937")
                        else -> Color.parseColor("#FF4747")
                    }
                )
                badgeDuration.text = if (meta.durationSec > 0) formatTime(meta.durationSec) else ""
                badgeDuration.visibility = if (meta.durationSec > 0) View.VISIBLE else View.GONE
                txtTitle.text = currentTitle
                txtMeta.text = meta.author

                chipVideo.visibility = if (isAudioOnly) View.GONE else View.VISIBLE
                if (isAudioOnly) {
                    selectedMode = "audio"
                    chipAudio.isChecked = true
                    rebuildFormatChips()
                } else {
                    selectedMode = "video"
                    chipVideo.isChecked = true
                    rebuildFormatChips()
                }

                previewCard.visibility = View.VISIBLE
                trimCard.visibility = View.VISIBLE
                formatCard.visibility = View.VISIBLE
                inputStart.setText("")
                inputEnd.setText("")
            } catch (e: Exception) {
                showError(e.message ?: "Could not load media.")
            } finally {
                btnLoad.isEnabled = true
                btnLoad.text = "Load Media"
            }
        }
    }

    private data class MediaMeta(
        val title: String,
        val author: String,
        val durationSec: Long,
        val thumbUrl: String?,
        val targetUrl: String,
        val audioOnly: Boolean
    )

    private fun fetchYtDlpMeta(url: String): MediaMeta {
        val info = YoutubeDL.getInstance().getInfo(url)
        return MediaMeta(
            title = info.title ?: "media",
            author = info.uploader ?: info.extractor ?: "",
            durationSec = info.duration.toLong(),
            thumbUrl = info.thumbnail,
            targetUrl = url,
            audioOnly = false
        )
    }

    private fun fetchSpotifyMeta(url: String): MediaMeta {
        val trackId = Regex("""track/([A-Za-z0-9]+)""").find(url)?.groupValues?.get(1)
            ?: throw IllegalArgumentException("Please paste a Spotify /track/ link.")
        val conn = URL("https://open.spotify.com/embed/track/$trackId").openConnection() as HttpURLConnection
        conn.setRequestProperty("User-Agent", "Mozilla/5.0")
        conn.connectTimeout = 10000
        conn.readTimeout = 10000
        val html = conn.inputStream.bufferedReader().use { it.readText() }
        val jsonStr = Regex("""__NEXT_DATA__[^>]*>(.*?)</script>""", RegexOption.DOT_MATCHES_ALL)
            .find(html)?.groupValues?.get(1)
            ?: throw IllegalStateException("Could not read Spotify track metadata.")
        val entity = JSONObject(jsonStr)
            .getJSONObject("props")
            .getJSONObject("pageProps")
            .getJSONObject("state")
            .getJSONObject("data")
            .getJSONObject("entity")

        val title = entity.optString("name", "Spotify Track")
        val artistsArr = entity.optJSONArray("artists")
        val artist = if (artistsArr != null && artistsArr.length() > 0) {
            (0 until artistsArr.length()).joinToString(", ") { artistsArr.getJSONObject(it).optString("name") }
        } else entity.optString("subtitle", "Spotify")
        val durSec = entity.optLong("duration", 0L) / 1000L
        val images = entity.optJSONObject("visualIdentity")?.optJSONArray("image")
        val cover = if (images != null && images.length() > 0) {
            images.getJSONObject(images.length() - 1).optString("url")
        } else null

        val query = "ytsearch1:$artist - $title audio"
        return MediaMeta(
            title = "$artist - $title",
            author = artist,
            durationSec = durSec,
            thumbUrl = cover,
            targetUrl = query,
            audioOnly = true
        )
    }

    private fun startDownload() {
        if (currentTargetUrl.isBlank()) return
        val startSec = parseTimestamp(inputStart.text.toString())
        val endSec = parseTimestamp(inputEnd.text.toString())
        if (startSec != null && endSec != null && endSec <= startSec) {
            showError("End time must be greater than start time.")
            return
        }
        showError(null)
        btnDownload.isEnabled = false
        progressCard.visibility = View.VISIBLE
        dlProgressBar.isIndeterminate = true
        dlProgressBar.progress = 0
        txtProgressStage.text = "Preparing download…"
        txtProgressDetail.text = ""

        val outDir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "ClipFetch"
        ).apply { mkdirs() }

        val safeStem = currentTitle.ifBlank { "media" }
        val trimTag = if (startSec != null || endSec != null) {
            " [${startSec ?: 0}-${endSec ?: "end"}]"
        } else ""
        val outTemplate = "${outDir.absolutePath}/$safeStem$trimTag By ClipFetch.%(ext)s"

        val pid = UUID.randomUUID().toString()
        activeProcessId = pid

        lifecycleScope.launch {
            try {
                withContext(Dispatchers.IO) {
                    val req = YoutubeDLRequest(currentTargetUrl).apply {
                        addOption("--no-mtime")
                        addOption("--no-playlist")
                        addOption("--concurrent-fragments", "8")
                        addOption("-o", outTemplate)

                        if (selectedMode == "audio") {
                            addOption("-f", "bestaudio[vcodec=none]/bestaudio/best")
                            if (!(selectedBitrate == "source" && selectedFormat in listOf("m4a", "opus"))) {
                                addOption("-x")
                                addOption("--audio-format", selectedFormat)
                                if (selectedFormat !in listOf("wav", "flac") && selectedBitrate != "source") {
                                    addOption("--audio-quality", "${selectedBitrate}K")
                                }
                            }
                        } else {
                            val hf = if (selectedQuality == "best") "" else "[height<=$selectedQuality]"
                            addOption("-f", "bestvideo[ext=mp4][protocol=https]$hf+bestaudio[ext=m4a][protocol=https]/bestvideo$hf+bestaudio/best$hf/best")
                            addOption("--merge-output-format", selectedFormat)
                        }

                        if (startSec != null || endSec != null) {
                            val s = startSec?.toString() ?: "0"
                            val e = endSec?.toString() ?: "inf"
                            addOption("--download-sections", "*$s-$e")
                            if (switchAccurate.isChecked) addOption("--force-keyframes-at-cuts")
                        }
                    }

                    YoutubeDL.getInstance().execute(req, pid) { progress, eta, line ->
                        runOnUiThread {
                            if (progress >= 0f) {
                                dlProgressBar.isIndeterminate = false
                                dlProgressBar.progress = progress.toInt().coerceIn(0, 100)
                                txtProgressStage.text = "Downloading… ${progress.toInt()}%"
                            }
                            val etaStr = if (eta > 0) "ETA ${eta}s · " else ""
                            txtProgressDetail.text = "$etaStr${line.take(120)}"
                        }
                    }
                }

                // Trigger MediaScanner so downloaded videos/songs appear immediately in Gallery / Music app
                val files = outDir.listFiles()?.map { it.absolutePath }?.toTypedArray()
                if (!files.isNullOrEmpty()) {
                    MediaScannerConnection.scanFile(this@MainActivity, files, null, null)
                }

                dlProgressBar.isIndeterminate = false
                dlProgressBar.progress = 100
                txtProgressStage.text = "Saved to Downloads/ClipFetch!"
                txtProgressDetail.text = "$safeStem$trimTag By ClipFetch"
                Toast.makeText(this@MainActivity, "Saved to Downloads/ClipFetch!", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                if (activeProcessId != null) {
                    dlProgressBar.isIndeterminate = false
                    dlProgressBar.progress = 0
                    txtProgressStage.text = "Download failed"
                    txtProgressDetail.text = e.message ?: "Unknown error"
                }
            } finally {
                activeProcessId = null
                btnDownload.isEnabled = true
            }
        }
    }

    private fun updateYtDlp() {
        Toast.makeText(this, "Updating yt-dlp…", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            try {
                val status = withContext(Dispatchers.IO) {
                    YoutubeDL.getInstance().updateYoutubeDL(this@MainActivity, YoutubeDL.UpdateChannel._STABLE)
                }
                Toast.makeText(this@MainActivity, "yt-dlp: $status", Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                Toast.makeText(this@MainActivity, "Update failed: ${e.message}", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showAboutDialog() {
        val licenseText = try {
            assets.open("LICENSE").bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            "MIT License\n\nCopyright (c) 2026 ${BuildConfig.APP_AUTHOR}"
        }
        AlertDialog.Builder(this)
            .setTitle("ClipFetch v${BuildConfig.VERSION_NAME} (Standalone)")
            .setMessage("Developer: ${BuildConfig.APP_AUTHOR}\nEngine: Embedded yt-dlp + FFmpeg (100% offline — no PC needed!)\nSaves to: Downloads/ClipFetch/\n\n$licenseText")
            .setPositiveButton("Close", null)
            .show()
    }
}
