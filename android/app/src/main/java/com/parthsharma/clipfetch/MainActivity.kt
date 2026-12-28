package com.parthsharma.clipfetch

import android.Manifest
import android.app.Dialog
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.Spannable
import android.text.SpannableString
import android.text.TextUtils
import android.text.TextWatcher
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.annotation.SuppressLint
import android.content.pm.ActivityInfo
import android.webkit.JavascriptInterface
import android.webkit.MimeTypeMap
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import java.io.ByteArrayInputStream
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.NumberPicker
import android.widget.ProgressBar
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.OptIn
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.ui.PlayerView
import coil.load
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.slider.RangeSlider
import com.google.android.material.switchmaterial.SwitchMaterial
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.roundToLong

class MainActivity : AppCompatActivity() {

    // Top bar & URL input
    private lateinit var txtEngineStatus: TextView
    private lateinit var btnUpdate: TextView
    private lateinit var btnRefresh: TextView
    private lateinit var btnSettings: ImageButton
    private lateinit var urlInput: EditText
    private lateinit var btnClearUrl: TextView
    private lateinit var btnPaste: MaterialButton
    private lateinit var btnLoad: MaterialButton
    private lateinit var txtError: TextView

    // Animated Launch Splash Overlay
    private lateinit var splashOverlay: FrameLayout
    private lateinit var splashGlow: View
    private lateinit var splashLogo: ImageView
    private lateinit var splashTitle: TextView
    private lateinit var splashTag: TextView
    private lateinit var splashFooter: LinearLayout
    private lateinit var splashVersion: TextView
    private lateinit var splashBar: ProgressBar

    // Spotify mini-player
    private lateinit var spotifyCard: LinearLayout
    private lateinit var spCover: ImageView
    private lateinit var spPreviewBadge: TextView
    private lateinit var spTitle: TextView
    private lateinit var spArtist: TextView
    private lateinit var spMeta: TextView
    private lateinit var spControls: LinearLayout
    private lateinit var spPlayBtn: ImageButton
    private lateinit var spSeek: SeekBar
    private lateinit var spCurTime: TextView
    private lateinit var spDurTime: TextView

    // Video / Photo preview card
    private lateinit var previewCard: LinearLayout
    private lateinit var imgThumb: ImageView
    private lateinit var videoPreview: PlayerView
    private lateinit var ytWebWrap: FrameLayout
    private lateinit var ytWebPreview: WebView
    private lateinit var btnLoadPreview: TextView
    private lateinit var badgePlatform: TextView
    private lateinit var btnFullscreen: ImageButton
    private lateinit var btnPhotoPrev: ImageButton
    private lateinit var btnPhotoNext: ImageButton
    private lateinit var badgePhotoCounter: TextView
    private lateinit var badgeDuration: TextView
    private lateinit var txtTitle: TextView
    private lateinit var txtMeta: TextView
    private lateinit var playerCaptureRow: LinearLayout
    private lateinit var btnSetStartCurrent: MaterialButton
    private lateinit var btnSetEndCurrent: MaterialButton

    // Timestamp trim card
    private lateinit var trimCard: LinearLayout
    private lateinit var badgeClipLen: TextView
    private lateinit var btnResetTrim: TextView
    private lateinit var rangeSlider: RangeSlider
    private lateinit var btnStartMinus: TextView
    private lateinit var btnPickStart: TextView
    private lateinit var inputStart: EditText
    private lateinit var btnStartPlus: TextView
    private lateinit var btnEndMinus: TextView
    private lateinit var btnPickEnd: TextView
    private lateinit var inputEnd: EditText
    private lateinit var btnEndPlus: TextView
    private lateinit var chaptersWrap: LinearLayout
    private lateinit var chaptersList: LinearLayout
    private lateinit var switchAccurate: SwitchMaterial

    // Format & quality card
    private lateinit var formatCard: LinearLayout
    private lateinit var tabVideo: TextView
    private lateinit var tabAudio: TextView
    private lateinit var tabPhoto: TextView
    private lateinit var tabRaw: TextView
    private lateinit var panelStandard: LinearLayout
    private lateinit var labelFormat: TextView
    private lateinit var formatGroup: ChipGroup
    private lateinit var labelQuality: TextView
    private lateinit var qualityGroup: ChipGroup
    private lateinit var switchCompatMp4: SwitchMaterial
    private lateinit var gifOptions: LinearLayout
    private lateinit var txtGifFps: TextView
    private lateinit var seekGifFps: SeekBar
    private lateinit var txtGifWidth: TextView
    private lateinit var seekGifWidth: SeekBar

    // Photo grid section
    private lateinit var photoSection: LinearLayout
    private lateinit var photoQualityRow: LinearLayout
    private lateinit var txtPhotoQuality: TextView
    private lateinit var seekPhotoQuality: SeekBar
    private lateinit var txtPhotoCount: TextView
    private lateinit var btnSelectAllPhotos: TextView
    private lateinit var btnClearPhotos: TextView
    private lateinit var photoGrid: GridLayout
    private lateinit var switchZipPhotos: SwitchMaterial

    // Raw formats panel
    private lateinit var panelRaw: LinearLayout
    private lateinit var rawFilterGroup: ChipGroup
    private lateinit var inputRawId: EditText
    private lateinit var rawListContainer: LinearLayout

    // Summary & download
    private lateinit var txtSummary: TextView
    private lateinit var txtSizeBadge: TextView
    private lateinit var btnDownload: MaterialButton

    // Progress & Sequential Download Queue card
    private lateinit var progressCard: LinearLayout
    private lateinit var txtQueueTitle: TextView
    private lateinit var btnClearQueueDone: TextView
    private lateinit var txtProgressStage: TextView
    private lateinit var txtProgressSpeed: TextView
    private lateinit var dlProgressBar: ProgressBar
    private lateinit var txtProgressStats: TextView
    private lateinit var txtProgressEta: TextView
    private lateinit var txtProgressDetail: TextView
    private lateinit var progressActionsRow: LinearLayout
    private lateinit var btnPauseResume: MaterialButton
    private lateinit var btnCancel: MaterialButton
    private lateinit var queueListContainer: LinearLayout
    private lateinit var txtFooterVersion: TextView

    // Recent Downloads card
    private lateinit var btnSelectHistory: TextView
    private lateinit var btnDeleteAllHistory: TextView
    private lateinit var historySelectBar: LinearLayout
    private lateinit var txtHistorySelCount: TextView
    private lateinit var btnHistorySelAll: TextView
    private lateinit var btnHistoryDeleteSel: TextView
    private lateinit var btnHistorySelDone: TextView
    private lateinit var txtHistoryEmpty: TextView
    private lateinit var historyList: LinearLayout
    private var isHistorySelectMode: Boolean = false
    private val selectedHistoryPaths = linkedSetOf<String>()

    // State
    private var currentMedia: LoadedMedia? = null
    private var selectedMode: String = "video" // "video" | "audio" | "photo" | "raw"
    private var selectedVideoFormat: String = "mp4"
    private var selectedVideoQuality: String = "1080"
    private var selectedAudioFormat: String = "mp3"
    private var selectedAudioBitrate: String = "192"
    private var selectedPhotoFormat: String = "original"
    private var selectedRawFilter: String = "all"
    private var gifFps: Int = 12
    private var gifWidth: Int = 480
    private var photoQuality: Int = 92
    private var currentPhotoIndex: Int = 0
    private var selectedChapterIndex: Int = -1
    private val selectedPhotoIndices = linkedSetOf<Int>()

    // Live download notification bar state
    private val notifChannelId = "clipfetch_downloads"
    private val notifIdProgress = 4201
    private val notifIdDone = 4202
    private var lastNotifPct: Int = -2
    private var lastNotifMs: Long = 0L
    private var lastNotifTitle: String = ""

    private enum class QueueStatus { QUEUED, DOWNLOADING, PAUSED, COMPLETED, FAILED, CANCELLED }

    private data class PreviewQualityOption(
        val label: String,
        val videoUrl: String,
        val audioUrl: String? = null,
        val width: Int = 0,
        val height: Int = 0,
        val headers: Map<String, String> = emptyMap()
    )

    private data class DownloadTask(
        val id: String = UUID.randomUUID().toString(),
        val media: LoadedMedia,
        val mode: String,
        val videoFormat: String,
        val videoQuality: String,
        val audioFormat: String,
        val audioBitrate: String,
        val photoFormat: String,
        val photoQuality: Int,
        val photoIndices: List<Int>,
        val zipPhotos: Boolean,
        val compatH264: Boolean,
        val accurateReencode: Boolean,
        val gifFps: Int,
        val gifWidth: Int,
        val rawId: String,
        val startSec: Long?,
        val endSec: Long?,
        val summaryLabel: String,
        var status: QueueStatus = QueueStatus.QUEUED,
        var detail: String = "",
        var savedName: String = "",
        var activeStem: String = ""
    )

    private val downloadQueue = mutableListOf<DownloadTask>()
    private var activeTask: DownloadTask? = null
    private var isQueueRunning: Boolean = false
    private var pausedResumeTask: DownloadTask? = null

    @Volatile private var cancelFlag: Boolean = false
    @Volatile private var pauseFlag: Boolean = false
    @Volatile private var ytDlpPausedForResume: Boolean = false
    private var pausedResumeMedia: LoadedMedia? = null
    private var activeDownloadFile: File? = null
    private var activeFfmpegProcess: Process? = null
    private var activeProcessId: String? = null
    private var activeJob: Job? = null
    private var autoHideProgressJob: Job? = null
    private var pendingSharedUrl: String? = null
    private var isSyncingTrim: Boolean = false
    private var isProgrammaticUrlSet: Boolean = false
    private var isFetching: Boolean = false
    private var activeFetchUrl: String = ""
    private var lastAutoLoadedUrl: String = ""
    private var autoLoadJob: Job? = null

    // Video preview ExoPlayer + seamless YouTube WebView fallback (never 403!)
    private var exoPlayer: ExoPlayer? = null
    private var isVideoPreviewActive: Boolean = false
    private var isWebPreviewActive: Boolean = false
    @Volatile private var ytWebCurSec: Long = 0L
    private var isPlayerMuted: Boolean = false
    private var currentVideoWidth: Int = 0
    private var currentVideoHeight: Int = 0
    private var currentVideoRotation: Int = 0
    private var previewQualityOptions: List<PreviewQualityOption> = emptyList()
    private var activePreviewQualityLabel: String = "Auto"
    private var fullscreenVideoDialog: Dialog? = null
    private var ytCustomViewDialog: Dialog? = null
    private var ytCustomViewCallback: WebChromeClient.CustomViewCallback? = null
    private var sizeProbeJob: Job? = null
    private val probedUrls = mutableSetOf<String>()

    // Spotify MediaPlayer state
    private var mediaPlayer: MediaPlayer? = null
    private var isSpPrepared: Boolean = false
    private var isSpPreparing: Boolean = false
    private var isUserSeekingSp: Boolean = false
    private val spHandler = Handler(Looper.getMainLooper())
    private val spTickRunnable = object : Runnable {
        override fun run() {
            val mp = mediaPlayer
            if (mp != null && isSpPrepared && !isUserSeekingSp) {
                try {
                    val pos = mp.currentPosition
                    spSeek.progress = pos
                    spCurTime.text = formatClock((pos / 1000L))
                    if (mp.isPlaying) spHandler.postDelayed(this, 200L)
                } catch (_: IllegalStateException) {
                }
            }
        }
    }

    private val videoFormats = listOf("mp4", "mkv", "webm", "mov", "avi", "gif")
    private val allVideoQualities = listOf("best", "2160", "1440", "1080", "720", "540", "480", "360", "240", "144")
    private val audioFormats = listOf("mp3", "m4a", "wav", "flac", "ogg", "opus", "aac")
    private val audioBitrates = listOf("source", "320", "256", "192", "128", "96", "48")
    private val photoFormats = listOf("original", "jpg", "png", "webp")
    private val rawFilters = listOf("all" to "All", "video+audio" to "Video+Audio", "video" to "Video", "audio" to "Audio")

    override fun onCreate(savedInstanceState: Bundle?) {
        ClipFetchApp.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Instant 0ms handoff from OS launch icon to ClipFetch's animated splash overlay!
            splashScreen.setOnExitAnimationListener { splashView -> splashView.remove() }
        }
        setContentView(R.layout.activity_main)
        bindViews()
        ensureNotifChannel()
        applyUserPreferences()
        // Always apply saved theme colors explicitly so Light theme never shows Dark on cold start!
        applyThemeInPlace(isDarkThemeEnabled(), animateFade = false)
        requestNeededPermissions()
        setupListeners()
        rebuildFormatChips()
        rebuildRawFilterChips()
        refreshHistory()
        watchEngineReady()
        handleShareIntent(intent)
        if (savedInstanceState == null) {
            playSplashAnimation()
        } else {
            splashOverlay.visibility = View.GONE
        }
        showPreviousCrashIfAny()
    }

    private fun getPrefs() = getSharedPreferences(ClipFetchApp.PREFS_NAME, Context.MODE_PRIVATE)

    private fun isAutoLoadEnabled(): Boolean = getPrefs().getBoolean("auto_load", true)

    private fun isAutoCleanTempEnabled(): Boolean = getPrefs().getBoolean("auto_clean_temp", true)

    private fun applyUserPreferences() {
        switchCompatMp4.isChecked = getPrefs().getBoolean("default_h264", false)
    }

    private val smoothEaseOut by lazy {
        android.view.animation.PathInterpolator(0.22f, 1f, 0.36f, 1f)
    }

    private fun playSplashAnimation() {
        splashVersion.text = "MIT License · v${BuildConfig.VERSION_NAME}"
        splashOverlay.visibility = View.VISIBLE
        splashOverlay.alpha = 1f
        splashOverlay.scaleX = 1f
        splashOverlay.scaleY = 1f

        var dismissed = false
        fun dismissSplash() {
            if (dismissed) return
            dismissed = true
            splashOverlay.animate()
                .alpha(0f)
                .setDuration(460L)
                .setInterpolator(smoothEaseOut)
                .withEndAction { splashOverlay.visibility = View.GONE }
                .start()
        }
        splashOverlay.setOnClickListener { dismissSplash() }

        val dm = resources.displayMetrics
        // Start logo visible immediately so there is NEVER a blank black frame before animation!
        splashLogo.scaleX = 0.88f
        splashLogo.scaleY = 0.88f
        splashLogo.alpha = 1f
        splashGlow.alpha = 0.35f
        splashTitle.alpha = 0.9f
        splashTitle.translationY = 6f * dm.density
        splashTag.alpha = 0.8f
        splashTag.translationY = 4f * dm.density
        splashFooter.alpha = 0.85f
        splashFooter.translationY = 6f * dm.density

        splashGlow.animate()
            .alpha(0.85f)
            .scaleX(1.18f)
            .scaleY(1.18f)
            .setDuration(680L)
            .setInterpolator(smoothEaseOut)
            .start()
        splashLogo.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(520L)
            .setInterpolator(smoothEaseOut)
            .start()
        splashTitle.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(420L)
            .setInterpolator(smoothEaseOut)
            .start()
        splashTag.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(80L)
            .setDuration(420L)
            .setInterpolator(smoothEaseOut)
            .start()
        splashFooter.animate()
            .alpha(1f)
            .translationY(0f)
            .setStartDelay(120L)
            .setDuration(420L)
            .setInterpolator(smoothEaseOut)
            .start()
        android.animation.ObjectAnimator.ofInt(splashBar, "progress", 0, 100).apply {
            duration = 900L
            interpolator = smoothEaseOut
            start()
        }
        splashOverlay.postDelayed({ dismissSplash() }, 1080L)
    }

    private fun smoothShowCard(view: View) {
        if (view.visibility == View.VISIBLE) return
        val dm = resources.displayMetrics
        view.alpha = 0f
        view.translationY = 10f * dm.density
        view.visibility = View.VISIBLE
        view.animate()
            .alpha(1f)
            .translationY(0f)
            .setDuration(380L)
            .setInterpolator(smoothEaseOut)
            .start()
    }

    private fun smoothProgressTo(pct: Int) {
        val target = pct.coerceIn(0, 100)
        if (dlProgressBar.isIndeterminate) {
            dlProgressBar.isIndeterminate = false
            dlProgressBar.progress = target
            return
        }
        val cur = dlProgressBar.progress
        if (target == cur) return
        if (target < cur) {
            dlProgressBar.progress = target
            return
        }
        android.animation.ObjectAnimator.ofInt(dlProgressBar, "progress", cur, target).apply {
            duration = 400L
            interpolator = smoothEaseOut
            start()
        }
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachPressSpring(view: View) {
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN ->
                    v.animate().scaleX(0.975f).scaleY(0.975f).alpha(0.90f)
                        .setDuration(120L).setInterpolator(smoothEaseOut).start()
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).alpha(1f)
                        .setDuration(240L).setInterpolator(smoothEaseOut).start()
            }
            false
        }
    }

    private fun cleanTempPartFiles(stemFilter: String? = null): Pair<Int, Long> {
        val outDir = getOutputDir()
        var count = 0
        var bytes = 0L
        val fragRegex = Regex("""\.f\d{2,4}(?:-\d+)?\.[A-Za-z0-9]{2,5}$""")
        outDir.listFiles()?.forEach { f ->
            if (!f.isFile) return@forEach
            val n = f.name
            val isTemp = n.endsWith(".part") || n.endsWith(".ytdl") || n.endsWith(".temp") || fragRegex.containsMatchIn(n)
            val matchesStem = stemFilter.isNullOrBlank() || n.startsWith(stemFilter)
            if (isTemp && matchesStem) {
                val sz = f.length()
                if (try { f.delete() } catch (_: Exception) { false }) {
                    count++
                    bytes += sz
                }
            }
        }
        return count to bytes
    }

    private data class ThemeColors(
        val isDark: Boolean,
        val bg: Int,
        val surface: Int,
        val border: Int,
        val inputBg: Int,
        val inputBorder: Int,
        val tabBar: Int,
        val accent: Int,
        val text: Int,
        val textSoft: Int,
        val textMuted: Int,
        val iconBg: Int,
        val iconTint: Int,
        val chipActiveBg: Int,
        val badgeLenBg: Int,
        val badgeLenText: Int
    )

    private fun isDarkThemeEnabled(): Boolean = getPrefs().getBoolean("dark_theme", true)

    private fun themePalette(isDark: Boolean = isDarkThemeEnabled()): ThemeColors {
        return if (isDark) {
            ThemeColors(
                isDark = true,
                bg = Color.parseColor("#0C0E12"),
                surface = Color.parseColor("#14171D"),
                border = Color.parseColor("#252B36"),
                inputBg = Color.parseColor("#1B2029"),
                inputBorder = Color.parseColor("#2C3442"),
                tabBar = Color.parseColor("#0E1116"),
                accent = Color.parseColor("#FF4747"),
                text = Color.parseColor("#F3F5F8"),
                textSoft = Color.parseColor("#9AA3B2"),
                textMuted = Color.parseColor("#6F7888"),
                iconBg = Color.parseColor("#252B36"),
                iconTint = Color.parseColor("#D1D5DB"),
                chipActiveBg = Color.parseColor("#33FF4747"),
                badgeLenBg = Color.parseColor("#26FF4747"),
                badgeLenText = Color.parseColor("#FF6B6B")
            )
        } else {
            // Classic crisp light theme
            ThemeColors(
                isDark = false,
                bg = Color.parseColor("#F4F5F7"),
                surface = Color.parseColor("#FFFFFF"),
                border = Color.parseColor("#E2E6EC"),
                inputBg = Color.parseColor("#F1F3F6"),
                inputBorder = Color.parseColor("#D5DBE4"),
                tabBar = Color.parseColor("#EAECEF"),
                accent = Color.parseColor("#E53935"),
                text = Color.parseColor("#16191F"),
                textSoft = Color.parseColor("#4E5664"),
                textMuted = Color.parseColor("#76808F"),
                iconBg = Color.parseColor("#EAECEF"),
                iconTint = Color.parseColor("#343B46"),
                chipActiveBg = Color.parseColor("#1CE53935"),
                badgeLenBg = Color.parseColor("#1AE53935"),
                badgeLenText = Color.parseColor("#C62828")
            )
        }
    }

    private fun makeRoundedBg(fill: Int, stroke: Int? = null, radiusDp: Float = 14f, strokeDp: Float = 1f): GradientDrawable {
        val d = resources.displayMetrics.density
        return GradientDrawable().apply {
            cornerRadius = radiusDp * d
            setColor(fill)
            if (stroke != null) setStroke((strokeDp * d).toInt().coerceAtLeast(1), stroke)
        }
    }

    private fun applySystemBars(p: ThemeColors) {
        window.statusBarColor = p.surface
        window.navigationBarColor = p.bg
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).apply {
            isAppearanceLightStatusBars = !p.isDark
            isAppearanceLightNavigationBars = !p.isDark
        }
    }

    /**
     * Re-skins the entire live view tree IN PLACE without recreating MainActivity!
     * Preserves loaded video, WebView/ExoPlayer playback, trim range, scroll position & downloads.
     */
    private fun ensureNotifChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            if (nm.getNotificationChannel(notifChannelId) == null) {
                val ch = NotificationChannel(
                    notifChannelId,
                    "Downloads",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Shows live download progress and percentage"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(ch)
            }
        }
    }

    private fun notifOpenIntent(): PendingIntent {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        return PendingIntent.getActivity(this, 0, intent, flags)
    }

    private fun canPostNotifications(): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
    }

    private fun updateDownloadNotif(
        title: String,
        statusText: String,
        percent: Int,
        indeterminate: Boolean = false,
        force: Boolean = false
    ) {
        if (!canPostNotifications()) return
        val now = System.currentTimeMillis()
        if (!force && percent == lastNotifPct && (now - lastNotifMs) < 550L) return
        if (!force && (now - lastNotifMs) < 350L && percent in 1..99) return
        lastNotifPct = percent
        lastNotifMs = now
        lastNotifTitle = title
        ensureNotifChannel()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val pctLabel = if (!indeterminate && percent in 0..100) "$percent%" else ""
        val builder = NotificationCompat.Builder(this, notifChannelId)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle(title.ifBlank { "ClipFetch Download" })
            .setContentText(statusText)
            .setSubText(pctLabel)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(notifOpenIntent())
            .setPriority(NotificationCompat.PRIORITY_LOW)
        if (indeterminate) builder.setProgress(0, 0, true)
        else builder.setProgress(100, percent.coerceIn(0, 100), false)
        try { nm.notify(notifIdProgress, builder.build()) } catch (_: SecurityException) {}
    }

    private fun cancelDownloadNotif() {
        lastNotifPct = -2
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(notifIdProgress)
    }

    private fun finishDownloadNotif(title: String, message: String, isSuccess: Boolean) {
        cancelDownloadNotif()
        if (!canPostNotifications()) return
        ensureNotifChannel()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val builder = NotificationCompat.Builder(this, notifChannelId)
            .setSmallIcon(if (isSuccess) android.R.drawable.stat_sys_download_done else android.R.drawable.stat_notify_error)
            .setContentTitle(if (isSuccess) "Downloaded · ${title.ifBlank { "ClipFetch" }}" else "Download failed")
            .setContentText(message)
            .setAutoCancel(true)
            .setOngoing(false)
            .setSilent(true)
            .setContentIntent(notifOpenIntent())
            .setPriority(NotificationCompat.PRIORITY_LOW)
        try { nm.notify(notifIdDone, builder.build()) } catch (_: SecurityException) {}
    }

    private fun applyThemeInPlace(isDark: Boolean, dialogRoot: View? = null, animateFade: Boolean = true) {
        val p = themePalette(isDark)
        applySystemBars(p)
        // Update resource night mode silently (android:configChanges="uiMode" prevents Activity recreation)
        androidx.appcompat.app.AppCompatDelegate.setDefaultNightMode(
            if (isDark) androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_YES
            else androidx.appcompat.app.AppCompatDelegate.MODE_NIGHT_NO
        )

        val root = findViewById<View>(R.id.rootContainer)
        root?.setBackgroundColor(p.bg)
        findViewById<View>(R.id.mainColumn)?.setBackgroundColor(p.bg)
        findViewById<View>(R.id.topBar)?.setBackgroundColor(p.surface)
        splashOverlay.setBackgroundColor(p.bg)
        splashTitle.setTextColor(p.text)
        splashVersion.setTextColor(p.textMuted)
        splashBar.progressTintList = ColorStateList.valueOf(p.accent)

        // Header buttons
        btnRefresh.setTextColor(p.text)
        btnSettings.imageTintList = ColorStateList.valueOf(p.textSoft)

        // Outlined buttons
        val outlinedStroke = ColorStateList.valueOf(p.inputBorder)
        listOf(btnPaste, btnSetStartCurrent, btnSetEndCurrent, btnPauseResume).forEach { b ->
            b.setTextColor(p.text)
            b.strokeColor = outlinedStroke
        }
        btnCancel.setTextColor(p.accent)
        btnCancel.strokeColor = ColorStateList.valueOf(Color.parseColor(if (isDark) "#59FF4747" else "#66E53935"))
        btnLoad.backgroundTintList = ColorStateList.valueOf(p.accent)
        btnDownload.backgroundTintList = ColorStateList.valueOf(p.accent)
        txtError.setTextColor(if (isDark) Color.parseColor("#FCA5A5") else Color.parseColor("#C62828"))

        // Key cards & input boxes
        val cardBg = { makeRoundedBg(p.surface, p.border, 14f) }
        val inputBg = { makeRoundedBg(p.inputBg, p.inputBorder, 10f) }
        listOf(previewCard, trimCard, formatCard, progressCard).forEach { it.background = cardBg() }
        (urlInput.parent as? View)?.background = inputBg()
        (inputStart.parent as? View)?.background = inputBg()
        (inputEnd.parent as? View)?.background = inputBg()
        (inputRawId.parent as? View)?.background = inputBg()
        // Explicitly recolor preview title/meta so they NEVER stay white-on-white when WebView is playing!
        txtTitle.setTextColor(p.text)
        txtMeta.setTextColor(p.textSoft)
        txtSummary.background = inputBg()
        txtSummary.setTextColor(p.textSoft)
        historySelectBar.background = inputBg()
        txtHistorySelCount.setTextColor(p.text)
        btnHistorySelAll.setTextColor(p.text)
        btnHistorySelDone.setTextColor(p.textSoft)
        (findViewById<View>(R.id.badgeAutoCut)?.parent as? View)?.background = inputBg()
        (tabVideo.parent as? View)?.background = makeRoundedBg(p.tabBar, p.border, 11f)
        // Also update the Auto Cut green badge & Size badge for crisp contrast on Light Theme
        findViewById<TextView>(R.id.badgeAutoCut)?.apply {
            background = makeRoundedBg(Color.parseColor(if (isDark) "#1A22C55E" else "#1416A34A"), Color.parseColor(if (isDark) "#5922C55E" else "#4D16A34A"), 8f)
            setTextColor(Color.parseColor(if (isDark) "#22C55E" else "#15803D"))
        }
        txtSizeBadge.background = makeRoundedBg(Color.parseColor(if (isDark) "#1A22C55E" else "#1416A34A"), Color.parseColor(if (isDark) "#5922C55E" else "#4D16A34A"), 8f)
        txtSizeBadge.setTextColor(Color.parseColor(if (isDark) "#22C55E" else "#15803D"))
        // URL input card & History card (direct children of ScrollView inner LinearLayout)
        val scrollInner = findViewById<android.widget.ScrollView>(R.id.mainScroll)?.getChildAt(0) as? ViewGroup
        if (scrollInner != null) {
            for (i in 0 until scrollInner.childCount) {
                val c = scrollInner.getChildAt(i)
                if (c === spotifyCard) continue
                if (c is LinearLayout && c.background != null && c !== previewCard && c !== trimCard && c !== formatCard && c !== progressCard) {
                    c.background = cardBg()
                }
            }
            recolorTextRecursive(scrollInner, p)
        }
        recolorTextRecursive(findViewById(R.id.topBar), p)

        // Trim badge & controls
        badgeClipLen.background = makeRoundedBg(p.badgeLenBg, null, 6f)
        badgeClipLen.setTextColor(p.badgeLenText)
        btnPickStart.setTextColor(p.accent)
        btnPickEnd.setTextColor(p.accent)
        rangeSlider.trackActiveTintList = ColorStateList.valueOf(p.accent)
        rangeSlider.trackInactiveTintList = ColorStateList.valueOf(p.inputBorder)
        rangeSlider.thumbStrokeColor = ColorStateList.valueOf(p.accent)
        rangeSlider.haloTintList = ColorStateList.valueOf(p.chipActiveBg)

        // Tabs, chips, raw formats, chapters, queue & history
        updateTabStyles()
        if (selectedMode == "raw") rebuildRawList() else rebuildFormatChips()
        currentMedia?.chapters?.let { if (it.isNotEmpty()) rebuildChapters(it) }
        renderQueueUi()
        refreshHistory()
        updateSummaryAndSize()

        // Smooth crossfade pulse so switch feels silky
        if (animateFade) {
            root?.animate()?.cancel()
            root?.alpha = 0.88f
            root?.animate()?.alpha(1f)?.setDuration(220L)?.setInterpolator(smoothEaseOut)?.start()
        }

        // Also re-skin Settings dialog live if open!
        if (dialogRoot != null) {
            dialogRoot.setBackgroundColor(p.bg)
            if (dialogRoot is ViewGroup && dialogRoot.childCount > 0) {
                dialogRoot.getChildAt(0).setBackgroundColor(p.surface)
            }
            recolorDialogRecursive(dialogRoot, p)
        }
    }

    private fun recolorTextRecursive(view: View, p: ThemeColors) {
        if (view === spotifyCard) return
        when (view) {
            is TextView -> {
                val id = view.id
                if (id in listOf(
                        R.id.btnUpdate, R.id.badgePlatform, R.id.badgeDuration, R.id.badgePhotoCounter,
                        R.id.btnLoadPreview, R.id.btnLoad, R.id.btnDownload, R.id.badgeAutoCut,
                        R.id.txtSizeBadge, R.id.badgeClipLen, R.id.btnPickStart, R.id.btnPickEnd,
                        R.id.btnCancel, R.id.txtError, R.id.btnDeleteAllHistory, R.id.txtProgressSpeed,
                        R.id.txtEngineStatus, R.id.tabVideo, R.id.tabAudio, R.id.tabPhoto, R.id.tabRaw
                    )
                ) return
                if (view.textSize / resources.displayMetrics.scaledDensity >= 13.5f || view.typeface?.isBold == true && view.id != R.id.btnResetTrim) {
                    val cur = view.currentTextColor
                    // Preserve semantic green/red colors
                    if (cur != Color.parseColor("#22C55E") && cur != Color.parseColor("#1DB954") && cur != Color.parseColor("#F87171") && cur != Color.parseColor("#FF4747") && cur != Color.parseColor("#E53935") && cur != Color.WHITE) {
                        view.setTextColor(p.text)
                    } else if (cur == Color.WHITE && view !is MaterialButton) {
                        view.setTextColor(p.text)
                    }
                } else {
                    val cur = view.currentTextColor
                    if (cur != Color.parseColor("#22C55E") && cur != Color.parseColor("#1DB954") && cur != Color.parseColor("#F87171") && cur != Color.parseColor("#FF4747") && cur != Color.parseColor("#E53935") && cur != Color.WHITE) {
                        view.setTextColor(if (view is EditText) p.text else p.textSoft)
                    }
                }
                if (view is EditText) {
                    view.setTextColor(p.text)
                    view.setHintTextColor(p.textMuted)
                }
            }
            is ImageButton -> {
                if (view.id == R.id.btnSettings || view.id == R.id.btnCloseSettings || view.id == R.id.btnCloseLogs) {
                    view.imageTintList = ColorStateList.valueOf(p.textSoft)
                }
            }
            is ViewGroup -> {
                for (i in 0 until view.childCount) {
                    val child = view.getChildAt(i)
                    if (child === spotifyCard || child === ytWebWrap || child === videoPreview || child === badgePlatform) continue
                    recolorTextRecursive(child, p)
                }
            }
        }
    }

    private fun recolorDialogRecursive(view: View, p: ThemeColors) {
        when (view) {
            is MaterialButton -> {
                if (view.id == R.id.setBtnUpdateEngine || view.id == R.id.tpBtnApply) return
                view.setTextColor(p.text)
                view.strokeColor = ColorStateList.valueOf(p.border)
            }
            is SwitchMaterial -> {
                view.setTextColor(p.text)
            }
            is ImageButton -> {
                view.imageTintList = ColorStateList.valueOf(p.textSoft)
            }
            is TextView -> {
                if (view.id == R.id.setThemeLight || view.id == R.id.setThemeDark) return
                val cur = view.currentTextColor
                if (cur == Color.parseColor("#22C55E") || cur == Color.parseColor("#F87171")) return
                view.setTextColor(if (view.typeface?.isBold == true || view.textSize / resources.displayMetrics.scaledDensity >= 14f) p.text else p.textSoft)
            }
            is LinearLayout -> {
                if (view.id == R.id.setThemeBar) {
                    view.background = makeRoundedBg(p.tabBar, p.border, 10f)
                } else if (view.background is GradientDrawable) {
                    view.background = makeRoundedBg(p.surface, p.border, 14f)
                }
                for (i in 0 until view.childCount) recolorDialogRecursive(view.getChildAt(i), p)
            }
            is ViewGroup -> {
                for (i in 0 until view.childCount) recolorDialogRecursive(view.getChildAt(i), p)
            }
            else -> {
                // Soften 1dp divider bars to match current theme cleanly
                val lp = view.layoutParams
                if (lp != null && lp.height in 1..4 && view.background != null) {
                    view.setBackgroundColor(p.border)
                }
            }
        }
    }

    private fun showPreviousCrashIfAny() {
        val trace = ClipFetchApp.lastCrashTrace ?: return
        ClipFetchApp.lastCrashTrace = null
        AlertDialog.Builder(this)
            .setTitle("Previous crash details")
            .setMessage(trace)
            .setPositiveButton("OK", null)
            .show()
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShareIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        refreshHistory()
        if (isVideoPreviewActive) {
            try { videoPreview.onResume() } catch (_: Exception) {}
        }
        if (isWebPreviewActive) {
            try {
                // Re-render current paused frame cleanly so WebView never goes blank or shows default poster
                ytWebPreview.evaluateJavascript(
                    "try{if(player&&player.getPlayerState&&player.getPlayerState()!==1&&player.getCurrentTime){var t=player.getCurrentTime();if(t>0)player.seekTo(t,true);}}catch(e){}",
                    null
                )
            } catch (_: Exception) {}
        }
    }

    override fun onPause() {
        super.onPause()
        pauseSpotifyPreview()
        exoPlayer?.pause()
        if (isWebPreviewActive) {
            // Do NOT call ytWebPreview.onPause() — Samsung One UI drops the video surface & draws gray play icon!
            try {
                ytWebPreview.evaluateJavascript("try{if(player&&player.pauseVideo)player.pauseVideo();}catch(e){}", null)
            } catch (_: Exception) {}
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        releaseSpotifyPlayer()
        releaseVideoPreview()
        cancelFlag = true
        activeJob?.cancel()
        autoLoadJob?.cancel()
    }

    private fun bindViews() {
        txtEngineStatus = findViewById(R.id.txtEngineStatus)
        btnUpdate = findViewById(R.id.btnUpdate)
        btnRefresh = findViewById(R.id.btnRefresh)
        btnSettings = findViewById(R.id.btnSettings)
        splashOverlay = findViewById(R.id.splashOverlay)
        splashGlow = findViewById(R.id.splashGlow)
        splashLogo = findViewById(R.id.splashLogo)
        splashTitle = findViewById(R.id.splashTitle)
        splashTag = findViewById(R.id.splashTag)
        splashFooter = findViewById(R.id.splashFooter)
        splashVersion = findViewById(R.id.splashVersion)
        splashBar = findViewById(R.id.splashBar)
        urlInput = findViewById(R.id.urlInput)
        btnClearUrl = findViewById(R.id.btnClearUrl)
        btnPaste = findViewById(R.id.btnPaste)
        btnLoad = findViewById(R.id.btnLoad)
        txtError = findViewById(R.id.txtError)

        spotifyCard = findViewById(R.id.spotifyCard)
        spCover = findViewById(R.id.spCover)
        spPreviewBadge = findViewById(R.id.spPreviewBadge)
        spTitle = findViewById(R.id.spTitle)
        spArtist = findViewById(R.id.spArtist)
        spMeta = findViewById(R.id.spMeta)
        spControls = findViewById(R.id.spControls)
        spPlayBtn = findViewById(R.id.spPlayBtn)
        spSeek = findViewById(R.id.spSeek)
        spCurTime = findViewById(R.id.spCurTime)
        spDurTime = findViewById(R.id.spDurTime)

        previewCard = findViewById(R.id.previewCard)
        imgThumb = findViewById(R.id.imgThumb)
        videoPreview = findViewById(R.id.videoPreview)
        ytWebWrap = findViewById(R.id.ytWebWrap)
        ytWebPreview = findViewById(R.id.ytWebPreview)
        btnLoadPreview = findViewById(R.id.btnLoadPreview)
        badgePlatform = findViewById(R.id.badgePlatform)
        btnFullscreen = findViewById(R.id.btnFullscreen)
        btnPhotoPrev = findViewById(R.id.btnPhotoPrev)
        btnPhotoNext = findViewById(R.id.btnPhotoNext)
        badgePhotoCounter = findViewById(R.id.badgePhotoCounter)
        badgeDuration = findViewById(R.id.badgeDuration)
        txtTitle = findViewById(R.id.txtTitle)
        txtMeta = findViewById(R.id.txtMeta)
        playerCaptureRow = findViewById(R.id.playerCaptureRow)
        btnSetStartCurrent = findViewById(R.id.btnSetStartCurrent)
        btnSetEndCurrent = findViewById(R.id.btnSetEndCurrent)

        trimCard = findViewById(R.id.trimCard)
        badgeClipLen = findViewById(R.id.badgeClipLen)
        btnResetTrim = findViewById(R.id.btnResetTrim)
        rangeSlider = findViewById(R.id.rangeSlider)
        btnStartMinus = findViewById(R.id.btnStartMinus)
        btnPickStart = findViewById(R.id.btnPickStart)
        inputStart = findViewById(R.id.inputStart)
        btnStartPlus = findViewById(R.id.btnStartPlus)
        btnEndMinus = findViewById(R.id.btnEndMinus)
        btnPickEnd = findViewById(R.id.btnPickEnd)
        inputEnd = findViewById(R.id.inputEnd)
        btnEndPlus = findViewById(R.id.btnEndPlus)
        chaptersWrap = findViewById(R.id.chaptersWrap)
        chaptersList = findViewById(R.id.chaptersList)
        switchAccurate = findViewById(R.id.switchAccurate)

        formatCard = findViewById(R.id.formatCard)
        tabVideo = findViewById(R.id.tabVideo)
        tabAudio = findViewById(R.id.tabAudio)
        tabPhoto = findViewById(R.id.tabPhoto)
        tabRaw = findViewById(R.id.tabRaw)
        panelStandard = findViewById(R.id.panelStandard)
        labelFormat = findViewById(R.id.labelFormat)
        formatGroup = findViewById(R.id.formatGroup)
        labelQuality = findViewById(R.id.labelQuality)
        qualityGroup = findViewById(R.id.qualityGroup)
        switchCompatMp4 = findViewById(R.id.switchCompatMp4)
        gifOptions = findViewById(R.id.gifOptions)
        txtGifFps = findViewById(R.id.txtGifFps)
        seekGifFps = findViewById(R.id.seekGifFps)
        txtGifWidth = findViewById(R.id.txtGifWidth)
        seekGifWidth = findViewById(R.id.seekGifWidth)

        photoSection = findViewById(R.id.photoSection)
        photoQualityRow = findViewById(R.id.photoQualityRow)
        txtPhotoQuality = findViewById(R.id.txtPhotoQuality)
        seekPhotoQuality = findViewById(R.id.seekPhotoQuality)
        txtPhotoCount = findViewById(R.id.txtPhotoCount)
        btnSelectAllPhotos = findViewById(R.id.btnSelectAllPhotos)
        btnClearPhotos = findViewById(R.id.btnClearPhotos)
        photoGrid = findViewById(R.id.photoGrid)
        switchZipPhotos = findViewById(R.id.switchZipPhotos)

        panelRaw = findViewById(R.id.panelRaw)
        rawFilterGroup = findViewById(R.id.rawFilterGroup)
        inputRawId = findViewById(R.id.inputRawId)
        rawListContainer = findViewById(R.id.rawListContainer)

        txtSummary = findViewById(R.id.txtSummary)
        txtSizeBadge = findViewById(R.id.txtSizeBadge)
        btnDownload = findViewById(R.id.btnDownload)

        progressCard = findViewById(R.id.progressCard)
        txtQueueTitle = findViewById(R.id.txtQueueTitle)
        btnClearQueueDone = findViewById(R.id.btnClearQueueDone)
        txtProgressStage = findViewById(R.id.txtProgressStage)
        txtProgressSpeed = findViewById(R.id.txtProgressSpeed)
        dlProgressBar = findViewById(R.id.dlProgressBar)
        txtProgressStats = findViewById(R.id.txtProgressStats)
        txtProgressEta = findViewById(R.id.txtProgressEta)
        txtProgressDetail = findViewById(R.id.txtProgressDetail)
        progressActionsRow = findViewById(R.id.progressActionsRow)
        btnPauseResume = findViewById(R.id.btnPauseResume)
        btnCancel = findViewById(R.id.btnCancel)
        queueListContainer = findViewById(R.id.queueListContainer)
        txtFooterVersion = findViewById(R.id.txtFooterVersion)
        txtFooterVersion.text = "ClipFetch v${BuildConfig.VERSION_NAME} · 100% Standalone Android\nDeveloped by ${BuildConfig.APP_AUTHOR} · MIT License"

        btnSelectHistory = findViewById(R.id.btnSelectHistory)
        btnDeleteAllHistory = findViewById(R.id.btnDeleteAllHistory)
        historySelectBar = findViewById(R.id.historySelectBar)
        txtHistorySelCount = findViewById(R.id.txtHistorySelCount)
        btnHistorySelAll = findViewById(R.id.btnHistorySelAll)
        btnHistoryDeleteSel = findViewById(R.id.btnHistoryDeleteSel)
        btnHistorySelDone = findViewById(R.id.btnHistorySelDone)
        txtHistoryEmpty = findViewById(R.id.txtHistoryEmpty)
        historyList = findViewById(R.id.historyList)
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
                txtEngineStatus.text = "Offline engine ready"
                txtEngineStatus.setTextColor(Color.parseColor("#22C55E"))
                pendingSharedUrl?.let {
                    pendingSharedUrl = null
                    lastAutoLoadedUrl = it
                    setUrlTextSafely(it)
                    loadMedia(it)
                }
            } else {
                txtEngineStatus.text = "Engine error: ${ClipFetchApp.initError}"
                txtEngineStatus.setTextColor(Color.parseColor("#EF4444"))
            }
        }
    }

    private fun setUrlTextSafely(value: String) {
        isProgrammaticUrlSet = true
        urlInput.setText(value)
        urlInput.setSelection(value.length)
        isProgrammaticUrlSet = false
    }

    private fun handleShareIntent(intent: Intent?) {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            val shared = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
            val extracted = extractUrl(shared) ?: return
            lastAutoLoadedUrl = extracted
            setUrlTextSafely(extracted)
            if (ClipFetchApp.isEngineReady) loadMedia(extracted) else pendingSharedUrl = extracted
        }
    }

    private fun setupListeners() {
        btnUpdate.setOnClickListener { updateYtDlp() }
        btnRefresh.setOnClickListener {
            val currentText = urlInput.text.toString().trim()
            if (currentText.isNotBlank() && extractUrl(currentText) != null) {
                loadMedia(currentText, forceRefresh = true)
            } else {
                resetUi()
            }
        }
        btnSettings.setOnClickListener { showSettingsDialog() }
        listOf(btnLoad, btnPaste, btnDownload, btnPauseResume, btnCancel).forEach { attachPressSpring(it) }

        btnClearUrl.setOnClickListener {
            urlInput.setText("")
            lastAutoLoadedUrl = ""
            showError(null)
        }

        btnPaste.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val text = cm.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString().orEmpty()
            val url = extractUrl(text) ?: text.trim()
            if (url.isNotBlank()) {
                setUrlTextSafely(url)
                if (extractUrl(url) != null && ClipFetchApp.isEngineReady) {
                    lastAutoLoadedUrl = url
                    loadMedia(url)
                }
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

        urlInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val raw = s?.toString()?.trim().orEmpty()
                btnClearUrl.visibility = if (raw.isNotEmpty()) View.VISIBLE else View.GONE
                if (isProgrammaticUrlSet || !isAutoLoadEnabled()) return
                val extracted = extractUrl(raw) ?: return
                if (extracted == lastAutoLoadedUrl || extracted == activeFetchUrl || !ClipFetchApp.isEngineReady) return
                autoLoadJob?.cancel()
                autoLoadJob = lifecycleScope.launch {
                    delay(450)
                    if (isActiveUrlMatch(extracted) && !isFetching) {
                        lastAutoLoadedUrl = extracted
                        loadMedia(extracted)
                    }
                }
            }
        })

        // Video Preview Player
        btnLoadPreview.setOnClickListener { startVideoPreview() }
        btnSetStartCurrent.setOnClickListener { captureCurrentPlayerTime(isStart = true) }
        btnSetEndCurrent.setOnClickListener { captureCurrentPlayerTime(isStart = false) }

        // Spotify mini-player controls
        spPlayBtn.setOnClickListener { toggleSpotifyPreview() }
        spSeek.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) spCurTime.text = formatClock((progress / 1000L))
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) { isUserSeekingSp = true }
            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                isUserSeekingSp = false
                val mp = mediaPlayer
                if (mp != null && isSpPrepared) {
                    try {
                        mp.seekTo(seekBar?.progress ?: 0)
                        if (mp.isPlaying) {
                            spHandler.removeCallbacks(spTickRunnable)
                            spHandler.post(spTickRunnable)
                        }
                    } catch (_: IllegalStateException) {}
                }
            }
        })

        // Photo carousel & fullscreen lightbox
        btnPhotoPrev.setOnClickListener { shiftPhotoPreview(-1) }
        btnPhotoNext.setOnClickListener { shiftPhotoPreview(1) }
        btnFullscreen.setOnClickListener { openLightbox() }
        imgThumb.setOnClickListener {
            val media = currentMedia ?: return@setOnClickListener
            when {
                selectedMode == "photo" && media.hasPhotos -> openLightbox()
                media.hasVideos && !media.previewUrl.isNullOrBlank() -> startVideoPreview()
            }
        }

        // Photo selection buttons
        btnSelectAllPhotos.setOnClickListener {
            val count = currentMedia?.photos?.size ?: 0
            selectedPhotoIndices.clear()
            for (i in 0 until count) selectedPhotoIndices.add(i)
            rebuildPhotoGrid()
            updateSummaryAndSize()
        }
        btnClearPhotos.setOnClickListener {
            selectedPhotoIndices.clear()
            rebuildPhotoGrid()
            updateSummaryAndSize()
        }
        switchZipPhotos.setOnCheckedChangeListener { _, _ -> updateSummaryAndSize() }
        seekPhotoQuality.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                photoQuality = 50 + progress
                txtPhotoQuality.text = "$photoQuality%"
            }
            override fun onStartTrackingTouch(sb: SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: SeekBar?) = Unit
        })

        // GIF sliders
        seekGifFps.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                gifFps = 5 + progress
                txtGifFps.text = "$gifFps fps"
                updateSummaryAndSize()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: SeekBar?) = Unit
        })
        seekGifWidth.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                gifWidth = 240 + (progress * 80)
                txtGifWidth.text = "$gifWidth px"
                updateSummaryAndSize()
            }
            override fun onStartTrackingTouch(sb: SeekBar?) = Unit
            override fun onStopTrackingTouch(sb: SeekBar?) = Unit
        })

        // Timestamp trim controls
        btnResetTrim.setOnClickListener { resetTrim() }
        btnStartMinus.setOnClickListener { nudgeTrim(isStart = true, deltaSec = -1L) }
        btnStartPlus.setOnClickListener { nudgeTrim(isStart = true, deltaSec = 1L) }
        btnEndMinus.setOnClickListener { nudgeTrim(isStart = false, deltaSec = -1L) }
        btnEndPlus.setOnClickListener { nudgeTrim(isStart = false, deltaSec = 1L) }
        btnPickStart.setOnClickListener { showExactTimestampPicker(isStart = true) }
        btnPickEnd.setOnClickListener { showExactTimestampPicker(isStart = false) }

        // Format floating slider tooltip as crisp MM:SS / H:MM:SS instead of raw seconds (e.g. 1321.91)!
        rangeSlider.setLabelFormatter { value -> formatClock(value.roundToLong()) }

        rangeSlider.addOnChangeListener { slider, _, fromUser ->
            if (!fromUser || isSyncingTrim) return@addOnChangeListener
            val vals = slider.values
            if (vals.size < 2) return@addOnChangeListener
            val dur = currentMedia?.durationSec ?: 0L
            val s = vals[0].roundToLong().coerceIn(0L, dur)
            val e = vals[1].roundToLong().coerceIn(0L, dur)
            isSyncingTrim = true
            inputStart.setText(formatClock(s))
            inputEnd.setText(if (dur > 0) formatClock(e) else "")
            isSyncingTrim = false
            updateClipBadgeAndSummary()
        }

        val trimWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (isSyncingTrim) return
                syncSliderFromInputs()
                updateClipBadgeAndSummary()
            }
        }
        inputStart.addTextChangedListener(trimWatcher)
        inputEnd.addTextChangedListener(trimWatcher)

        // Segmented Mode Tabs
        tabVideo.setOnClickListener { selectMode("video") }
        tabAudio.setOnClickListener { selectMode("audio") }
        tabPhoto.setOnClickListener { selectMode("photo") }
        tabRaw.setOnClickListener { selectMode("raw") }

        switchCompatMp4.setOnCheckedChangeListener { _, _ ->
            if (selectedMode == "video") rebuildFormatChips()
            updateSummaryAndSize()
        }
        switchAccurate.setOnCheckedChangeListener { _, _ -> updateSummaryAndSize() }

        inputRawId.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                if (selectedMode == "raw") updateSummaryAndSize()
            }
        })

        // Download Queue, Pause/Resume & Cancel
        btnDownload.setOnClickListener { startDownload() }
        btnPauseResume.setOnClickListener { togglePauseResume() }
        btnCancel.setOnClickListener { cancelActiveDownload() }
        btnClearQueueDone.setOnClickListener {
            downloadQueue.removeAll { it.status in listOf(QueueStatus.COMPLETED, QueueStatus.FAILED, QueueStatus.CANCELLED) }
            renderQueueUi()
        }
        btnSelectHistory.setOnClickListener {
            isHistorySelectMode = !isHistorySelectMode
            if (!isHistorySelectMode) selectedHistoryPaths.clear()
            refreshHistory()
        }
        btnDeleteAllHistory.setOnClickListener { confirmDeleteAllHistory() }
        btnHistorySelAll.setOnClickListener {
            val allFiles = getHistoryFiles()
            if (selectedHistoryPaths.size == allFiles.size) selectedHistoryPaths.clear()
            else selectedHistoryPaths.addAll(allFiles.map { it.absolutePath })
            refreshHistory()
        }
        btnHistoryDeleteSel.setOnClickListener { confirmDeleteSelectedHistory() }
        btnHistorySelDone.setOnClickListener {
            isHistorySelectMode = false
            selectedHistoryPaths.clear()
            refreshHistory()
        }
    }

    private fun selectMode(mode: String) {
        if (selectedMode == mode) return
        selectedMode = mode
        updateTabStyles()
        applyModeVisibility()
        if (mode == "raw") {
            rebuildRawList()
        } else {
            rebuildFormatChips()
        }
        val targetPanel = if (mode == "raw") panelRaw else panelStandard
        targetPanel.alpha = 0.35f
        targetPanel.animate().alpha(1f).setDuration(260L).setInterpolator(smoothEaseOut).start()
        updateSummaryAndSize()
    }

    private fun updateTabStyles() {
        val p = themePalette()
        val pairs = listOf(tabVideo to "video", tabAudio to "audio", tabPhoto to "photo", tabRaw to "raw")
        pairs.forEach { (tv, m) ->
            val active = (m == selectedMode)
            tv.background = if (active) makeRoundedBg(p.accent, null, 8f) else null
            tv.setTextColor(if (active) Color.WHITE else p.textSoft)
        }
    }

    private fun isActiveUrlMatch(extracted: String): Boolean {
        return extractUrl(urlInput.text.toString().trim()) == extracted
    }

    private fun resetUi() {
        cancelActiveDownload()
        releaseSpotifyPlayer()
        releaseVideoPreview()
        currentMedia = null
        lastAutoLoadedUrl = ""
        urlInput.setText("")
        showError(null)
        spotifyCard.visibility = View.GONE
        previewCard.visibility = View.GONE
        trimCard.visibility = View.GONE
        formatCard.visibility = View.GONE
        progressCard.visibility = View.GONE
        txtSizeBadge.visibility = View.GONE
    }

    private fun togglePauseResume() {
        val pTask = pausedResumeTask
        if (ytDlpPausedForResume && pTask != null) {
            ytDlpPausedForResume = false
            pauseFlag = false
            pTask.status = QueueStatus.DOWNLOADING
            btnPauseResume.text = "Pause"
            pausedResumeTask = null
            pausedResumeMedia = null
            executeTask(pTask, isResume = true)
            return
        }
        if (activeJob == null) return

        val pid = activeProcessId
        if (pid != null && !pauseFlag) {
            // Active yt-dlp process: stop cleanly preserving .part file so Resume picks up where it left off!
            pauseFlag = true
            ytDlpPausedForResume = true
            pausedResumeTask = activeTask
            pausedResumeMedia = activeTask?.media ?: currentMedia
            activeTask?.status = QueueStatus.PAUSED
            activeProcessId = null
            try { YoutubeDL.getInstance().destroyProcessById(pid) } catch (_: Exception) {}
            txtProgressStage.text = "Paused"
            txtProgressSpeed.visibility = View.GONE
            txtProgressEta.text = ""
            dlProgressBar.isIndeterminate = false
            btnPauseResume.text = "Resume"
            updateDownloadNotif(
                title = activeTask?.media?.title ?: lastNotifTitle,
                statusText = "Paused",
                percent = dlProgressBar.progress.coerceIn(0, 100),
                indeterminate = false,
                force = true
            )
            renderQueueUi()
            return
        }

        // FastDownloader / Photo download: instant true byte-level pause & resume!
        pauseFlag = !pauseFlag
        if (pauseFlag) {
            activeTask?.status = QueueStatus.PAUSED
            txtProgressStage.text = "Paused"
            txtProgressSpeed.visibility = View.GONE
            txtProgressEta.text = ""
            btnPauseResume.text = "Resume"
            updateDownloadNotif(
                title = activeTask?.media?.title ?: lastNotifTitle,
                statusText = "Paused",
                percent = dlProgressBar.progress.coerceIn(0, 100),
                indeterminate = false,
                force = true
            )
        } else {
            activeTask?.status = QueueStatus.DOWNLOADING
            txtProgressStage.text = "Resuming…"
            btnPauseResume.text = "Pause"
            updateDownloadNotif(
                title = activeTask?.media?.title ?: lastNotifTitle,
                statusText = "Resuming…",
                percent = dlProgressBar.progress.coerceIn(0, 100),
                indeterminate = false,
                force = true
            )
        }
        renderQueueUi()
    }

    private fun scheduleHideCancelledCard() {
        autoHideProgressJob?.cancel()
        autoHideProgressJob = lifecycleScope.launch {
            delay(2500L)
            if (activeJob == null && !ytDlpPausedForResume && downloadQueue.isEmpty()) {
                progressCard.visibility = View.GONE
            }
        }
    }

    private fun cancelActiveDownload() {
        autoHideProgressJob?.cancel()
        cancelFlag = true
        pauseFlag = false
        ytDlpPausedForResume = false
        pausedResumeTask?.let { it.status = QueueStatus.CANCELLED }
        pausedResumeTask = null
        pausedResumeMedia = null
        val cancelledStem = activeTask?.activeStem.orEmpty().ifBlank { pausedResumeTask?.activeStem.orEmpty() }
        activeTask?.let { it.status = QueueStatus.CANCELLED }
        activeTask = null
        activeJob?.cancel()
        activeJob = null
        val pid = activeProcessId
        if (pid != null) {
            activeProcessId = null
            try { YoutubeDL.getInstance().destroyProcessById(pid) } catch (_: Exception) {}
        }
        activeFfmpegProcess?.let { p ->
            try { p.destroyForcibly() } catch (_: Exception) {}
        }
        activeFfmpegProcess = null
        // Clean up incomplete file + any .part/.ytdl/.temp files created by this cancelled task!
        activeDownloadFile?.let { f ->
            try { if (f.exists()) f.delete() } catch (_: Exception) {}
        }
        activeDownloadFile = null
        if (isAutoCleanTempEnabled() && cancelledStem.isNotBlank()) {
            lifecycleScope.launch(Dispatchers.IO) {
                delay(350L)
                cleanTempPartFiles(cancelledStem)
            }
        }
        ClipFetchApp.appendLog("Queue", "Cancelled active download${if (cancelledStem.isNotBlank()) " ($cancelledStem)" else ""}")
        cancelDownloadNotif()
        isQueueRunning = false

        val hasNextQueued = downloadQueue.any { it.status == QueueStatus.QUEUED }
        if (hasNextQueued) {
            renderQueueUi()
            processNextInQueue()
        } else {
            progressActionsRow.visibility = View.GONE
            txtProgressSpeed.visibility = View.GONE
            txtProgressStage.text = "Cancelled"
            txtProgressStats.text = ""
            txtProgressEta.text = ""
            txtProgressDetail.text = if (downloadQueue.isEmpty()) "Removed shortly…" else "Queue stopped"
            dlProgressBar.isIndeterminate = false
            dlProgressBar.progress = 0
            updateSummaryAndSize()
            renderQueueUi()
            scheduleHideCancelledCard()
        }
    }

    private fun applyModeVisibility() {
        val media = currentMedia
        if (selectedMode == "raw") {
            panelStandard.visibility = View.GONE
            panelRaw.visibility = View.VISIBLE
            trimCard.visibility = if (media != null && media.durationSec > 0) View.VISIBLE else View.GONE
            restoreVideoPreviewHeader()
        } else if (selectedMode == "photo") {
            panelStandard.visibility = View.VISIBLE
            panelRaw.visibility = View.GONE
            trimCard.visibility = View.GONE
            photoSection.visibility = View.VISIBLE
            switchCompatMp4.visibility = View.GONE
            gifOptions.visibility = View.GONE
            releaseVideoPreview()
            updatePhotoPreviewUi()
        } else {
            panelStandard.visibility = View.VISIBLE
            panelRaw.visibility = View.GONE
            trimCard.visibility = if (media != null && media.durationSec > 0) View.VISIBLE else View.GONE
            photoSection.visibility = View.GONE
            switchCompatMp4.visibility = if (selectedMode == "video" && selectedVideoFormat == "mp4") View.VISIBLE else View.GONE
            gifOptions.visibility = if (selectedMode == "video" && selectedVideoFormat == "gif") View.VISIBLE else View.GONE
            restoreVideoPreviewHeader()
        }
    }

    private fun restoreVideoPreviewHeader() {
        val media = currentMedia ?: return
        btnFullscreen.visibility = View.GONE
        btnPhotoPrev.visibility = View.GONE
        btnPhotoNext.visibility = View.GONE
        badgePhotoCounter.visibility = View.GONE
        if (!media.isAudioOnly) {
            if (!isVideoPreviewActive && !isWebPreviewActive) {
                badgePlatform.visibility = View.VISIBLE
                badgeDuration.visibility = if (media.durationSec > 0) View.VISIBLE else View.GONE
                imgThumb.visibility = View.VISIBLE
                videoPreview.visibility = View.GONE
                ytWebWrap.visibility = View.GONE
                imgThumb.load(media.thumbUrl) { crossfade(true) }
                btnLoadPreview.visibility = if (!media.previewUrl.isNullOrBlank() || media.platform == "youtube") View.VISIBLE else View.GONE
                playerCaptureRow.visibility = View.GONE
            } else {
                badgePlatform.visibility = if (isWebPreviewActive) View.GONE else View.VISIBLE
                badgeDuration.visibility = View.GONE
                imgThumb.visibility = View.GONE
                btnLoadPreview.visibility = View.GONE
                videoPreview.visibility = if (isVideoPreviewActive) View.VISIBLE else View.GONE
                ytWebWrap.visibility = if (isWebPreviewActive) View.VISIBLE else View.GONE
                playerCaptureRow.visibility = View.VISIBLE
            }
        }
    }

    // --- Real Hardware-Decoded Video+Audio Preview (Media3 ExoPlayer) ---

    private fun extractYtIdForEmbed(url: String): String? {
        return Regex("""youtu\.be/([A-Za-z0-9_-]{11})""").find(url)?.groupValues?.get(1)
            ?: Regex("""[?&]v=([A-Za-z0-9_-]{11})""").find(url)?.groupValues?.get(1)
            ?: Regex("""/(?:shorts|embed|live)/([A-Za-z0-9_-]{11})""").find(url)?.groupValues?.get(1)
    }

    private fun effectiveVideoDims(w: Int, h: Int, rotation: Int): Pair<Int, Int> {
        return if (rotation == 90 || rotation == 270) h to w else w to h
    }

    private fun detectMediaAspectDims(media: LoadedMedia?): Pair<Int, Int>? {
        if (currentVideoWidth > 0 && currentVideoHeight > 0) {
            return effectiveVideoDims(currentVideoWidth, currentVideoHeight, currentVideoRotation)
        }
        val f = media?.formats?.firstOrNull { it.width > 0 && it.height > 0 && it.kind != "audio" }
        if (f != null) return f.width to f.height
        val d = imgThumb.drawable
        if (d != null && d.intrinsicWidth > 0 && d.intrinsicHeight > 0) {
            return d.intrinsicWidth to d.intrinsicHeight
        }
        return null
    }

    private fun applyPreviewAspectRatio(targetView: View, w: Int, h: Int, rotation: Int = 0) {
        if (w <= 0 || h <= 0) return
        val (effW, effH) = effectiveVideoDims(w, h, rotation)
        val dm = resources.displayMetrics
        val containerW = (targetView.width.takeIf { it > 0 }
            ?: (targetView.parent as? View)?.width?.takeIf { it > 0 }
            ?: (dm.widthPixels - (44 * dm.density).toInt())).toFloat()
        val ratio = effH.toFloat() / effW.toFloat()
        val minH = (180 * dm.density).toInt()
        val maxH = (dm.heightPixels * 0.60f).toInt().coerceAtLeast((420 * dm.density).toInt())
        val desiredH = (containerW * ratio).toInt().coerceIn(minH, maxH)
        val lp = targetView.layoutParams
        if (lp.height != desiredH) {
            lp.height = desiredH
            targetView.layoutParams = lp
        }
    }

    private fun isCurrentVideoPortrait(): Boolean {
        val dims = detectMediaAspectDims(currentMedia)
        if (dims != null && dims.first > 0 && dims.second > 0) {
            // Keep BOTH portrait (9:16, 4:5) AND square (1:1 Reels/posts) upright in portrait fullscreen!
            return dims.second >= dims.first
        }
        val media = currentMedia
        if (media != null) {
            val low = media.url.lowercase(Locale.US)
            if ("/shorts/" in low || "/reel/" in low || "/reels/" in low || media.platform == "instagram") return true
        }
        // Default safely to portrait when unknown so phone videos don't unexpectedly flip sideways
        return true
    }

    private fun applyFullscreenOrientation() {
        // Explicit PORTRAIT lock prevents portrait Shorts/Reels/X clips from flipping landscape!
        requestedOrientation = if (isCurrentVideoPortrait()) {
            ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        }
    }

    private fun restoreOrientation() {
        requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
    }

    private fun isBlockedAdHost(url: String): Boolean {
        val low = url.lowercase(Locale.US)
        return "doubleclick.net" in low ||
            "googlesyndication.com" in low ||
            "googleadservices.com" in low ||
            "adservice.google." in low ||
            "/api/stats/ads" in low ||
            "/pagead/" in low ||
            "youtube.com/ptracking" in low
    }

    /**
     * Automatic smart frame-accurate cut rule (replaces manual toggle):
     *  - Short native H.264 / <=1080p clips (<= 45s): frame-accurate re-encode (crisp exact edges, ~4-10s!)
     *  - Long (>45s), 1440p/4K, or AV1/VP9 clips: instant stream-copy (-c copy, ~10-15s instead of 3 mins!)
     */
    private fun shouldAutoReencodeTrim(media: LoadedMedia, clipDurSec: Long, videoFmt: FormatInfo?, videoFormat: String): Boolean {
        if (videoFormat != "mp4") return false
        if (clipDurSec !in 1L..45L) return false
        if (videoFmt == null) return false
        val tier = shortQualityTier(videoFmt.width, videoFmt.height)
        if (tier > 1080) return false
        return isH264Codec(videoFmt.vcodec) || !isKnownNonH264Codec(videoFmt.vcodec)
    }

    private fun startYoutubeWebFallback(videoId: String, startSec: Long = 0L) {
        releaseVideoPreview(clearWebView = false)
        isWebPreviewActive = true
        imgThumb.visibility = View.GONE
        btnLoadPreview.visibility = View.GONE
        badgeDuration.visibility = View.GONE
        badgePlatform.visibility = View.GONE
        videoPreview.visibility = View.GONE

        // Size ytWebWrap to EXACT 16:9 (or 9:16 for Shorts) using mediaFrame's exact inner width —
        // NEVER use 4:3 hqdefault.jpg thumbnail dimensions (which created the thin bottom black strip!).
        val dm = resources.displayMetrics
        val mediaFrameView = ytWebWrap.parent as? View
        val exactW = (mediaFrameView?.width?.takeIf { it > 0 }
            ?: (dm.widthPixels - (44 * dm.density).toInt())).toFloat()
        val isShort = currentMedia?.url?.lowercase(Locale.US)?.contains("/shorts/") == true
        val videoFmt = currentMedia?.formats?.firstOrNull { it.width > 0 && it.height > 0 && it.kind != "audio" }
        val ratio = when {
            isShort -> 16f / 9f
            videoFmt != null -> (videoFmt.height.toFloat() / videoFmt.width.toFloat()).coerceIn(0.45f, 1.85f)
            else -> 9f / 16f
        }
        val minH = (160 * dm.density).toInt()
        val maxH = (dm.heightPixels * 0.60f).toInt().coerceAtLeast((420 * dm.density).toInt())
        val exactH = kotlin.math.floor((exactW * ratio).toDouble()).toInt().coerceIn(minH, maxH)
        val wrapLp = ytWebWrap.layoutParams
        wrapLp.height = exactH
        ytWebWrap.layoutParams = wrapLp

        // Load YouTube embed DIRECTLY in the single WebView (ZERO nested <iframe>, ZERO loadDataWithBaseURL,
        // ZERO double GPU layer, ZERO destroy() race on Exynos 850!).
        ytWebWrap.setBackgroundColor(Color.BLACK)
        ytWebWrap.visibility = View.VISIBLE
        ytWebPreview.visibility = View.VISIBLE
        ytWebPreview.setBackgroundColor(Color.BLACK)
        ytWebPreview.setLayerType(View.LAYER_TYPE_NONE, null)
        playerCaptureRow.visibility = View.VISIBLE
        ytWebCurSec = startSec.coerceAtLeast(0L)

        ytWebPreview.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            mediaPlaybackRequiresUserGesture = false
            loadWithOverviewMode = true
            useWideViewPort = true
            mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            // Use authentic mobile Chrome UA matching Android 13 so YouTube serves its lightweight mobile HTML5 player!
            userAgentString = "Mozilla/5.0 (Linux; Android 13; SM-A127F) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try { ytWebPreview.setRendererPriorityPolicy(WebView.RENDERER_PRIORITY_IMPORTANT, true) } catch (_: Exception) {}
        }
        ytWebPreview.webChromeClient = object : WebChromeClient() {
            override fun getDefaultVideoPoster(): Bitmap {
                return Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view == null) return
                ytCustomViewCallback?.onCustomViewHidden()
                ytCustomViewCallback = callback
                val dlg = Dialog(this@MainActivity, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
                dlg.setContentView(view)
                dlg.window?.setBackgroundDrawable(ColorDrawable(Color.BLACK))
                dlg.setOnDismissListener {
                    ytCustomViewCallback?.onCustomViewHidden()
                    ytCustomViewCallback = null
                    ytCustomViewDialog = null
                    restoreOrientation()
                }
                ytCustomViewDialog = dlg
                applyFullscreenOrientation()
                dlg.show()
            }

            override fun onHideCustomView() {
                ytCustomViewDialog?.dismiss()
                ytCustomViewDialog = null
                restoreOrientation()
            }
        }
        ytWebPreview.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val u = request?.url?.toString().orEmpty()
                // Allow only the embedded player itself; block browsing away to YouTube or external apps!
                val allowed = u.startsWith("https://www.youtube-nocookie.com/embed/") ||
                    u.startsWith("https://www.youtube.com/embed/")
                return !allowed
            }

            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? {
                val u = request?.url?.toString().orEmpty()
                if (isBlockedAdHost(u)) {
                    return WebResourceResponse("text/plain", "utf-8", ByteArrayInputStream(ByteArray(0)))
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                val js = """
                    (function(){
                      if (window.__cfHooked) return;
                      window.__cfHooked = true;
                      setInterval(function(){
                        try {
                          var v = document.querySelector('video');
                          if (v && !isNaN(v.currentTime)) {
                            ClipFetchYT.onTimeUpdate(v.currentTime);
                            if (!v.__cfEndedHook) {
                              v.__cfEndedHook = true;
                              v.addEventListener('ended', function(){
                                try { v.currentTime = 0; v.pause(); } catch(e){}
                              });
                            }
                          }
                        } catch(e){}
                      }, 500);
                    })();
                """.trimIndent()
                try { view?.evaluateJavascript(js, null) } catch (_: Exception) {}
            }
        }
        try { ytWebPreview.removeJavascriptInterface("ClipFetchYT") } catch (_: Exception) {}
        ytWebPreview.addJavascriptInterface(object : Any() {
            @JavascriptInterface
            fun onTimeUpdate(sec: Double) {
                ytWebCurSec = sec.toLong().coerceAtLeast(0L)
            }
        }, "ClipFetchYT")

        val startParam = if (startSec > 0L) "&start=$startSec" else ""
        val embedUrl = "https://www.youtube-nocookie.com/embed/$videoId?playsinline=1&autoplay=1&rel=0&modestbranding=1&iv_load_policy=3&controls=1&fs=1$startParam"
        val headers = mapOf("Referer" to "https://www.youtube-nocookie.com/")
        ytWebPreview.onResume()
        ytWebPreview.resumeTimers()
        ytWebPreview.loadUrl(embedUrl, headers)
        ClipFetchApp.appendLog("Preview", "Loaded direct YT embed: $videoId (start=${startSec}s)")
    }

    private fun shortQualityTier(w: Int, h: Int): Int {
        if (w <= 0 && h <= 0) return 0
        val shortSide = if (w > 0 && h > 0) minOf(w, h) else maxOf(w, h)
        return listOf(2160, 1440, 1080, 720, 540, 480, 360, 240, 144)
            .firstOrNull { shortSide >= it - 40 } ?: shortSide
    }

    private fun buildPreviewQualityOptions(media: LoadedMedia): List<PreviewQualityOption> {
        val opts = mutableListOf<PreviewQualityOption>()
        val muxed = media.formats.filter {
            it.kind == "video+audio" && it.url.startsWith("https") && "m3u8" !in it.protocol && it.ext == "mp4"
        }
        val adapAudio = media.formats
            .filter { it.kind == "audio" && it.url.startsWith("https") && it.ext == "m4a" && "m3u8" !in it.protocol }
            .sortedWith(
                compareByDescending<FormatInfo> {
                    val n = it.note.lowercase(Locale.US)
                    if ("original" in n || "default" in n) 2 else if ("dubbed" in n) -1 else 0
                }.thenByDescending { it.tbr }
            ).firstOrNull()
        val adapVideos = if (adapAudio != null) {
            media.formats.filter {
                it.kind == "video" && it.url.startsWith("https") && it.ext == "mp4" &&
                    it.vcodec.startsWith("avc") && "m3u8" !in it.protocol
            }
        } else emptyList()

        val seenLabels = mutableSetOf<String>()
        val combined = (muxed.map { it to null as String? } + adapVideos.map { it to adapAudio?.url })
            .sortedWith(
                compareByDescending<Pair<FormatInfo, String?>> { shortQualityTier(it.first.width, it.first.height) }
                    .thenByDescending { it.first.filesize }
                    .thenByDescending { it.first.tbr }
            )
        combined.forEachIndexed { idx, (vf, aUrl) ->
            val tier = shortQualityTier(vf.width, vf.height)
            val lbl = when {
                tier >= 2160 -> "4K"
                tier > 0 -> "${tier}p"
                vf.note.isNotBlank() -> vf.note.take(8)
                else -> "SD ${idx + 1}"
            }
            if (seenLabels.add(lbl)) {
                opts.add(
                    PreviewQualityOption(
                        label = lbl,
                        videoUrl = vf.url,
                        audioUrl = aUrl,
                        width = vf.width,
                        height = vf.height,
                        headers = vf.httpHeaders.ifEmpty { media.previewHeaders }
                    )
                )
            }
        }
        return opts
    }

    @OptIn(UnstableApi::class)
    private fun makeMediaSourceFactory(headers: Map<String, String>): DefaultMediaSourceFactory {
        val dsFactory = DefaultHttpDataSource.Factory()
            .setUserAgent(headers["User-Agent"] ?: MediaExtractors.UA)
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(10000)
            .setReadTimeoutMs(15000)
        val cleanHeaders = headers.filterKeys {
            !it.equals("User-Agent", ignoreCase = true) && !it.equals("Accept-Encoding", ignoreCase = true)
        }
        if (cleanHeaders.isNotEmpty()) dsFactory.setDefaultRequestProperties(cleanHeaders)
        return DefaultMediaSourceFactory(dsFactory)
    }

    @OptIn(UnstableApi::class)
    private fun loadStreamIntoPlayer(player: ExoPlayer, opt: PreviewQualityOption, seekPosMs: Long, keepPlaying: Boolean) {
        val msf = makeMediaSourceFactory(opt.headers)
        if (!opt.audioUrl.isNullOrBlank()) {
            val vSource = msf.createMediaSource(MediaItem.fromUri(Uri.parse(opt.videoUrl)))
            val aSource = msf.createMediaSource(MediaItem.fromUri(Uri.parse(opt.audioUrl)))
            player.setMediaSource(MergingMediaSource(vSource, aSource))
        } else {
            player.setMediaItem(MediaItem.fromUri(Uri.parse(opt.videoUrl)))
        }
        if (opt.width > 0 && opt.height > 0) {
            applyPreviewAspectRatio(videoPreview, opt.width, opt.height, currentVideoRotation)
        }
        if (seekPosMs > 0L) player.seekTo(seekPosMs)
        player.prepare()
        player.playWhenReady = keepPlaying
        activePreviewQualityLabel = opt.label
        updateQualityButtonLabels()
    }

    private fun updateQualityButtonLabels() {
        val show = previewQualityOptions.size > 1
        videoPreview.findViewById<TextView>(R.id.btnPlayerQuality)?.let { btn ->
            btn.text = activePreviewQualityLabel
            btn.visibility = if (show) View.VISIBLE else View.GONE
        }
        fullscreenVideoDialog?.findViewById<PlayerView>(R.id.fsPlayerView)
            ?.findViewById<TextView>(R.id.btnPlayerQuality)?.let { btn ->
                btn.text = activePreviewQualityLabel
                btn.visibility = if (show) View.VISIBLE else View.GONE
            }
    }

    private fun showPreviewQualityPicker(player: ExoPlayer) {
        val opts = previewQualityOptions
        if (opts.size <= 1) return
        val labels = opts.map { if (it.label == activePreviewQualityLabel) "${it.label}  ✓" else it.label }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Preview Quality")
            .setItems(labels) { _, which ->
                val chosen = opts.getOrNull(which) ?: return@setItems
                val pos = player.currentPosition.coerceAtLeast(0L)
                val playing = player.isPlaying
                loadStreamIntoPlayer(player, chosen, pos, playing)
                Toast.makeText(this, "Preview: ${chosen.label}", Toast.LENGTH_SHORT).show()
            }
            .show()
    }

    @OptIn(UnstableApi::class)
    private fun startVideoPreview() {
        val media = currentMedia ?: return
        previewQualityOptions = buildPreviewQualityOptions(media)
        val pUrl = media.previewUrl
        if (pUrl.isNullOrBlank() && previewQualityOptions.isEmpty()) {
            val ytId = if (media.platform == "youtube") extractYtIdForEmbed(media.url) else null
            if (ytId != null) {
                startYoutubeWebFallback(ytId)
                return
            }
            Toast.makeText(this, "No playable preview stream for this link.", Toast.LENGTH_SHORT).show()
            return
        }
        releaseVideoPreview()
        isVideoPreviewActive = true
        imgThumb.visibility = View.GONE
        btnLoadPreview.visibility = View.GONE
        badgeDuration.visibility = View.GONE
        ytWebWrap.visibility = View.GONE
        videoPreview.visibility = View.VISIBLE
        playerCaptureRow.visibility = View.VISIBLE

        // Immediately size preview box to match video's true aspect ratio before first frame renders!
        detectMediaAspectDims(media)?.let { (w, h) -> applyPreviewAspectRatio(videoPreview, w, h) }

        val msf = makeMediaSourceFactory(media.previewHeaders)
        val loadControl = androidx.media3.exoplayer.DefaultLoadControl.Builder()
            .setBufferDurationsMs(15000, 60000, 1200, 2500)
            .build()
        val player = ExoPlayer.Builder(this)
            .setLoadControl(loadControl)
            .setSeekBackIncrementMs(5000L)
            .setSeekForwardIncrementMs(5000L)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setMediaSourceFactory(msf)
            .build()
        videoPreview.player = player
        wirePlayerControls(videoPreview, player, isFullscreen = false)

        val matchedOpt = previewQualityOptions.firstOrNull { it.videoUrl == pUrl }
            ?: previewQualityOptions.firstOrNull { it.label in listOf("480p", "720p", "360p") }
            ?: previewQualityOptions.firstOrNull()

        if (matchedOpt != null) {
            loadStreamIntoPlayer(player, matchedOpt, 0L, keepPlaying = true)
        } else {
            activePreviewQualityLabel = "Auto"
            val audioUrl = media.previewAudioUrl
            if (!audioUrl.isNullOrBlank() && !pUrl.isNullOrBlank()) {
                val vSource = msf.createMediaSource(MediaItem.fromUri(Uri.parse(pUrl)))
                val aSource = msf.createMediaSource(MediaItem.fromUri(Uri.parse(audioUrl)))
                player.setMediaSource(MergingMediaSource(vSource, aSource))
            } else if (!pUrl.isNullOrBlank()) {
                player.setMediaItem(MediaItem.fromUri(Uri.parse(pUrl)))
            }
            player.prepare()
            player.playWhenReady = true
            updateQualityButtonLabels()
        }

        player.addListener(object : Player.Listener {
            override fun onVideoSizeChanged(videoSize: VideoSize) {
                if (videoSize.width > 0 && videoSize.height > 0) {
                    currentVideoWidth = videoSize.width
                    currentVideoHeight = videoSize.height
                    currentVideoRotation = videoSize.unappliedRotationDegrees
                    applyPreviewAspectRatio(videoPreview, videoSize.width, videoSize.height, videoSize.unappliedRotationDegrees)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                videoPreview.keepScreenOn = isPlaying
                updatePlayPauseIcons(videoPreview, isPlaying)
                fullscreenVideoDialog?.findViewById<PlayerView>(R.id.fsPlayerView)?.let {
                    updatePlayPauseIcons(it, isPlaying)
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    val durMs = player.duration
                    if (durMs > 0 && (currentMedia?.durationSec ?: 0L) <= 0L) {
                        val realDurSec = (durMs / 1000L).coerceAtLeast(1L)
                        currentMedia = currentMedia?.copy(durationSec = realDurSec)
                        currentMedia?.let { m ->
                            badgeDuration.text = formatClock(realDurSec)
                            if (!isVideoPreviewActive) badgeDuration.visibility = View.VISIBLE
                            setupTrimForMedia(m)
                            if (selectedMode != "photo") trimCard.visibility = View.VISIBLE
                            updateClipBadgeAndSummary()
                        }
                    }
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                // On HTTP 403 or codec error during load/seek for YouTube, seamlessly continue in embed player at exact position!
                val lastPosSec = (player.currentPosition / 1000L).coerceAtLeast(0L)
                val ytId = if (media.platform == "youtube") extractYtIdForEmbed(media.url) else null
                if (ytId != null) {
                    startYoutubeWebFallback(ytId, startSec = lastPosSec)
                    return
                }
                Toast.makeText(this@MainActivity, "Preview error: ${error.errorCodeName}", Toast.LENGTH_SHORT).show()
                releaseVideoPreview()
                restoreVideoPreviewHeader()
            }
        })
        player.volume = if (isPlayerMuted) 0f else 1f
        exoPlayer = player
    }

    private fun updatePlayPauseIcons(pv: PlayerView, isPlaying: Boolean) {
        pv.findViewById<ImageButton>(androidx.media3.ui.R.id.exo_play_pause)
            ?.setImageResource(if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play)
    }

    private fun wirePlayerControls(pv: PlayerView, player: ExoPlayer, isFullscreen: Boolean) {
        val qualityBtn = pv.findViewById<TextView>(R.id.btnPlayerQuality)
        val muteBtn = pv.findViewById<ImageButton>(R.id.btnPlayerMute)
        val fsBtn = pv.findViewById<ImageButton>(R.id.btnPlayerFullscreen)
        val rewBtn = pv.findViewById<ImageButton>(androidx.media3.ui.R.id.exo_rew)
        val ffwdBtn = pv.findViewById<ImageButton>(androidx.media3.ui.R.id.exo_ffwd)
        val ppBtn = pv.findViewById<ImageButton>(androidx.media3.ui.R.id.exo_play_pause)

        qualityBtn?.text = activePreviewQualityLabel
        qualityBtn?.visibility = if (previewQualityOptions.size > 1) View.VISIBLE else View.GONE
        qualityBtn?.setOnClickListener { showPreviewQualityPicker(player) }

        muteBtn?.setImageResource(if (isPlayerMuted) R.drawable.ic_volume_off else R.drawable.ic_volume_on)
        muteBtn?.setOnClickListener {
            isPlayerMuted = !isPlayerMuted
            player.volume = if (isPlayerMuted) 0f else 1f
            val icon = if (isPlayerMuted) R.drawable.ic_volume_off else R.drawable.ic_volume_on
            videoPreview.findViewById<ImageButton>(R.id.btnPlayerMute)?.setImageResource(icon)
            fullscreenVideoDialog?.findViewById<PlayerView>(R.id.fsPlayerView)
                ?.findViewById<ImageButton>(R.id.btnPlayerMute)?.setImageResource(icon)
        }

        fsBtn?.setImageResource(if (isFullscreen) R.drawable.ic_fullscreen_exit else R.drawable.ic_fullscreen)
        fsBtn?.setOnClickListener {
            if (isFullscreen) fullscreenVideoDialog?.dismiss() else openFullscreenVideo()
        }

        rewBtn?.setOnClickListener {
            player.seekTo((player.currentPosition - 5000L).coerceAtLeast(0L))
        }
        ffwdBtn?.setOnClickListener {
            val dur = player.duration.takeIf { it > 0 } ?: Long.MAX_VALUE
            player.seekTo((player.currentPosition + 5000L).coerceAtMost(dur))
        }
        ppBtn?.setOnClickListener {
            if (player.isPlaying) {
                player.pause()
            } else {
                if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
                player.play()
            }
        }
        updatePlayPauseIcons(pv, player.isPlaying)
    }

    private fun openFullscreenVideo() {
        val player = exoPlayer ?: return
        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.setContentView(R.layout.dialog_video_fullscreen)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.BLACK))

        val fsPv = dialog.findViewById<PlayerView>(R.id.fsPlayerView)
        videoPreview.player = null
        fsPv.player = player
        wirePlayerControls(fsPv, player, isFullscreen = true)

        dialog.setOnDismissListener {
            fsPv.player = null
            if (exoPlayer === player) {
                videoPreview.player = player
                wirePlayerControls(videoPreview, player, isFullscreen = false)
            }
            restoreOrientation()
            fullscreenVideoDialog = null
        }
        fullscreenVideoDialog = dialog
        // Auto-match fullscreen orientation: Portrait video -> Portrait, Landscape video -> Landscape!
        applyFullscreenOrientation()
        dialog.show()
    }

    private fun releaseVideoPreview(clearWebView: Boolean = true) {
        fullscreenVideoDialog?.dismiss()
        fullscreenVideoDialog = null
        ytCustomViewDialog?.dismiss()
        ytCustomViewDialog = null
        ytCustomViewCallback = null
        restoreOrientation()
        isVideoPreviewActive = false
        isWebPreviewActive = false
        currentVideoWidth = 0
        currentVideoHeight = 0
        currentVideoRotation = 0
        ytWebCurSec = 0L
        exoPlayer?.let { p ->
            try { p.release() } catch (_: Exception) {}
        }
        exoPlayer = null
        if (::videoPreview.isInitialized) {
            videoPreview.player = null
            videoPreview.visibility = View.GONE
        }
        if (::ytWebWrap.isInitialized) {
            if (clearWebView) {
                try {
                    ytWebPreview.stopLoading()
                    ytWebPreview.loadUrl("about:blank")
                } catch (_: Exception) {}
            }
            ytWebWrap.visibility = View.GONE
        }
        if (::playerCaptureRow.isInitialized) playerCaptureRow.visibility = View.GONE
    }

    private fun captureCurrentPlayerTime(isStart: Boolean) {
        val curSec = when {
            exoPlayer != null -> (exoPlayer!!.currentPosition / 1000L).coerceAtLeast(0L)
            isWebPreviewActive -> ytWebCurSec
            else -> return
        }
        val dur = currentMedia?.durationSec ?: 0L
        var s = parseTimestamp(inputStart.text.toString()) ?: 0L
        var e = parseTimestamp(inputEnd.text.toString()) ?: dur
        if (isStart) {
            s = curSec.coerceIn(0L, if (dur > 0) (e - 1L).coerceAtLeast(0L) else curSec)
        } else {
            e = curSec.coerceIn((s + 1L), if (dur > 0) dur else curSec + 1L)
        }
        isSyncingTrim = true
        inputStart.setText(formatClock(s))
        inputEnd.setText(formatClock(e))
        if (dur > 0) {
            rangeSlider.values = listOf(s.toFloat().coerceIn(0f, dur.toFloat()), e.toFloat().coerceIn(0f, dur.toFloat()))
        }
        isSyncingTrim = false
        updateClipBadgeAndSummary()
        Toast.makeText(this, "${if (isStart) "Start" else "End"} set to ${formatClock(curSec)}", Toast.LENGTH_SHORT).show()
    }

    // --- Styled Chips & Raw Formats ---

    private fun makeStyledChip(label: String, checked: Boolean): Chip {
        val p = themePalette()
        return Chip(this).apply {
            text = label
            isCheckable = true
            isChecked = checked
            setTextColor(p.text)
            chipBackgroundColor = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(p.chipActiveBg, p.inputBg)
            )
            chipStrokeWidth = 2f
            chipStrokeColor = ColorStateList(
                arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
                intArrayOf(p.accent, p.inputBorder)
            )
        }
    }

    private fun rebuildFormatChips() {
        formatGroup.removeAllViews()
        qualityGroup.removeAllViews()

        when (selectedMode) {
            "video" -> {
                labelFormat.text = "CONTAINER / FORMAT"
                labelFormat.visibility = View.VISIBLE
                formatGroup.visibility = View.VISIBLE
                labelQuality.text = "RESOLUTION"
                labelQuality.visibility = View.VISIBLE
                qualityGroup.visibility = View.VISIBLE

                videoFormats.forEach { fmt ->
                    val chip = makeStyledChip(fmt.uppercase(Locale.US), fmt == selectedVideoFormat)
                    chip.setOnClickListener {
                        selectedVideoFormat = fmt
                        switchCompatMp4.visibility = if (fmt == "mp4") View.VISIBLE else View.GONE
                        gifOptions.visibility = if (fmt == "gif") View.VISIBLE else View.GONE
                        updateSummaryAndSize()
                    }
                    formatGroup.addView(chip)
                }

                val avail = currentMedia?.availableQualities.orEmpty()
                val qualities = if (avail.isNotEmpty()) listOf("best") + avail.map { it.toString() } else allVideoQualities
                if (selectedVideoQuality !in qualities) {
                    selectedVideoQuality = qualities.firstOrNull { it == "1080" } ?: qualities.first()
                }
                qualities.forEach { q ->
                    val lbl = when (q) { "best" -> "Best"; "2160" -> "4K"; else -> "${q}p" }
                    val chip = makeStyledChip(lbl, q == selectedVideoQuality)
                    chip.setOnClickListener {
                        selectedVideoQuality = q
                        updateSummaryAndSize()
                    }
                    qualityGroup.addView(chip)
                }
                switchCompatMp4.visibility = if (selectedVideoFormat == "mp4") View.VISIBLE else View.GONE
                gifOptions.visibility = if (selectedVideoFormat == "gif") View.VISIBLE else View.GONE
            }

            "audio" -> {
                labelFormat.text = "AUDIO FORMAT"
                labelFormat.visibility = View.VISIBLE
                formatGroup.visibility = View.VISIBLE
                switchCompatMp4.visibility = View.GONE
                gifOptions.visibility = View.GONE

                audioFormats.forEach { fmt ->
                    val chip = makeStyledChip(fmt.uppercase(Locale.US), fmt == selectedAudioFormat)
                    chip.setOnClickListener {
                        selectedAudioFormat = fmt
                        if (selectedAudioFormat !in listOf("m4a", "opus") && selectedAudioBitrate == "source") {
                            selectedAudioBitrate = "192"
                        }
                        rebuildFormatChips()
                        updateSummaryAndSize()
                    }
                    formatGroup.addView(chip)
                }

                val isLossless = selectedAudioFormat in listOf("wav", "flac")
                if (isLossless) {
                    labelQuality.visibility = View.GONE
                    qualityGroup.visibility = View.GONE
                } else {
                    labelQuality.text = "AUDIO BITRATE"
                    labelQuality.visibility = View.VISIBLE
                    qualityGroup.visibility = View.VISIBLE
                    val allowedBitrates = if (selectedAudioFormat in listOf("m4a", "opus")) audioBitrates
                    else audioBitrates.filter { it != "source" }
                    if (selectedAudioBitrate !in allowedBitrates) selectedAudioBitrate = "192"
                    allowedBitrates.forEach { br ->
                        val lbl = if (br == "source") "Direct" else "${br} kbps"
                        val chip = makeStyledChip(lbl, br == selectedAudioBitrate)
                        chip.setOnClickListener {
                            selectedAudioBitrate = br
                            updateSummaryAndSize()
                        }
                        qualityGroup.addView(chip)
                    }
                }
            }

            "photo" -> {
                labelFormat.text = "IMAGE FORMAT"
                labelFormat.visibility = View.VISIBLE
                formatGroup.visibility = View.VISIBLE
                labelQuality.visibility = View.GONE
                qualityGroup.visibility = View.GONE
                switchCompatMp4.visibility = View.GONE
                gifOptions.visibility = View.GONE

                photoFormats.forEach { fmt ->
                    val lbl = if (fmt == "original") "Original" else fmt.uppercase(Locale.US)
                    val chip = makeStyledChip(lbl, fmt == selectedPhotoFormat)
                    chip.setOnClickListener {
                        selectedPhotoFormat = fmt
                        photoQualityRow.visibility = if (fmt in listOf("jpg", "webp")) View.VISIBLE else View.GONE
                        updateSummaryAndSize()
                    }
                    formatGroup.addView(chip)
                }
                photoQualityRow.visibility = if (selectedPhotoFormat in listOf("jpg", "webp")) View.VISIBLE else View.GONE
            }
        }
    }

    private fun rebuildRawFilterChips() {
        rawFilterGroup.removeAllViews()
        rawFilters.forEach { (key, lbl) ->
            val chip = makeStyledChip(lbl, key == selectedRawFilter)
            chip.setOnClickListener {
                selectedRawFilter = key
                rebuildRawList()
            }
            rawFilterGroup.addView(chip)
        }
    }

    private fun rebuildRawList() {
        rawListContainer.removeAllViews()
        val formats = currentMedia?.formats.orEmpty()
            .filter { selectedRawFilter == "all" || it.kind == selectedRawFilter }
            .sortedWith(
                compareByDescending<FormatInfo> { if (it.kind == "video+audio") 2 else if (it.kind == "video") 1 else 0 }
                    .thenByDescending { it.height }
                    .thenByDescending { it.tbr }
                    .thenByDescending { it.filesize }
            )

        if (formats.isEmpty()) {
            rawListContainer.addView(TextView(this).apply {
                text = "No matching streams found for this filter."
                setTextColor(Color.parseColor("#6F7888"))
                textSize = 12f
                setPadding(8, 16, 8, 16)
            })
            return
        }

        val p = themePalette()
        val dm = resources.displayMetrics
        val curId = inputRawId.text.toString().trim()

        formats.forEach { f ->
            val isSel = curId == f.formatId
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (6 * dm.density).toInt() }
                setPadding((10 * dm.density).toInt(), (9 * dm.density).toInt(), (10 * dm.density).toInt(), (9 * dm.density).toInt())
                background = GradientDrawable().apply {
                    cornerRadius = 9 * dm.density
                    setColor(if (isSel) p.chipActiveBg else p.inputBg)
                    setStroke(
                        ((if (isSel) 1.5f else 1f) * dm.density).toInt(),
                        if (isSel) p.accent else p.inputBorder
                    )
                }
                setOnClickListener {
                    inputRawId.setText(f.formatId)
                    rebuildRawList()
                    updateSummaryAndSize()
                }
            }

            val leftCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val topLine = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            topLine.addView(TextView(this).apply {
                text = f.formatId
                textSize = 12f
                setTextColor(p.text)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            val typeColor = when (f.kind) {
                "video+audio" -> if (p.isDark) "#22C55E" else "#15803D"
                "video" -> if (p.isDark) "#60A5FA" else "#1D4ED8"
                else -> if (p.isDark) "#F59E0B" else "#B45309"
            }
            val typeLabel = when (f.kind) {
                "video+audio" -> "V+A"
                "video" -> "VID"
                else -> "AUD"
            }
            topLine.addView(TextView(this).apply {
                text = "  $typeLabel · ${f.ext.uppercase(Locale.US)}"
                textSize = 10f
                setTextColor(Color.parseColor(typeColor))
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            if (f.height > 0) {
                topLine.addView(TextView(this).apply {
                    text = " · ${f.height}p${if (f.fps > 30) "${f.fps}" else ""}"
                    textSize = 11f
                    setTextColor(p.textSoft)
                })
            }
            leftCol.addView(topLine)

            val subParts = mutableListOf<String>()
            if (f.vcodec != "none") subParts.add(f.vcodec.substringBefore("."))
            if (f.acodec != "none") subParts.add(f.acodec.substringBefore("."))
            if (f.tbr > 0) subParts.add("${f.tbr.toInt()}k")
            if (f.protocol.isNotBlank()) subParts.add(f.protocol)
            if (subParts.isNotEmpty()) {
                leftCol.addView(TextView(this).apply {
                    text = subParts.joinToString(" · ")
                    textSize = 10f
                    setTextColor(p.textMuted)
                })
            }
            row.addView(leftCol)

            row.addView(TextView(this).apply {
                text = if (f.filesize > 0) (if (f.exactSize) "" else "~") + formatBytes(f.filesize) else "—"
                textSize = 12f
                setTextColor(if (f.filesize > 0) Color.parseColor(if (p.isDark) "#22C55E" else "#15803D") else p.textMuted)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })

            rawListContainer.addView(row)
        }
    }

    // --- Chapters Strip ---

    private fun rebuildChapters(chapters: List<ChapterItem>) {
        chaptersList.removeAllViews()
        if (chapters.isEmpty()) {
            selectedChapterIndex = -1
            chaptersWrap.visibility = View.GONE
            return
        }
        chaptersWrap.visibility = View.VISIBLE
        val p = themePalette()
        val dm = resources.displayMetrics
        chapters.forEachIndexed { idx, ch ->
            val isActive = idx == selectedChapterIndex
            val tsText = formatClock(ch.startSec)
            val fullText = "$tsText  ${ch.title}"
            val spannable = SpannableString(fullText).apply {
                setSpan(ForegroundColorSpan(p.accent), 0, tsText.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(StyleSpan(android.graphics.Typeface.BOLD), 0, tsText.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
                setSpan(ForegroundColorSpan(p.text), tsText.length, fullText.length, Spannable.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
            val tv = TextView(this).apply {
                text = spannable
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                maxWidth = (240 * dm.density).toInt()
                textSize = 11.5f
                setPadding((11 * dm.density).toInt(), (7 * dm.density).toInt(), (11 * dm.density).toInt(), (7 * dm.density).toInt())
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = (7 * dm.density).toInt() }
                background = GradientDrawable().apply {
                    cornerRadius = 8 * dm.density
                    setColor(if (isActive) p.chipActiveBg else p.inputBg)
                    setStroke(((if (isActive) 1.5f else 1f) * dm.density).toInt(), if (isActive) p.accent else p.inputBorder)
                }
                setOnClickListener {
                    selectedChapterIndex = idx
                    val dur = currentMedia?.durationSec ?: ch.endSec
                    isSyncingTrim = true
                    inputStart.setText(formatClock(ch.startSec))
                    inputEnd.setText(formatClock(ch.endSec))
                    if (dur > 0) {
                        rangeSlider.values = listOf(
                            ch.startSec.toFloat().coerceIn(0f, dur.toFloat()),
                            ch.endSec.toFloat().coerceIn(0f, dur.toFloat())
                        )
                    }
                    isSyncingTrim = false
                    if (exoPlayer != null) {
                        exoPlayer?.seekTo(ch.startSec * 1000L)
                    } else if (isWebPreviewActive) {
                        try {
                            ytWebPreview.evaluateJavascript("var v=document.querySelector('video');if(v){v.currentTime=${ch.startSec};}", null)
                        } catch (_: Exception) {}
                    }
                    rebuildChapters(chapters)
                    updateClipBadgeAndSummary()
                }
            }
            chaptersList.addView(tv)
        }
    }

    // --- Recent Downloads History (Downloads/ClipFetch/) ---

    private fun getHistoryFiles(): List<File> {
        val fragRegex = Regex("""\.f\d{2,4}(?:-\d+)?\.[A-Za-z0-9]{2,5}$""")
        return getOutputDir().listFiles()
            ?.filter {
                it.isFile && it.length() > 0 &&
                    !it.name.endsWith(".part") &&
                    !it.name.endsWith(".ytdl") &&
                    !it.name.endsWith(".temp") &&
                    !fragRegex.containsMatchIn(it.name)
            }
            ?.sortedByDescending { it.lastModified() }
            ?.take(30)
            .orEmpty()
    }

    private fun confirmDeleteAllHistory() {
        val allFiles = getHistoryFiles()
        if (allFiles.isEmpty()) {
            Toast.makeText(this, "No downloads to delete.", Toast.LENGTH_SHORT).show()
            return
        }
        val totalBytes = allFiles.sumOf { it.length() }
        AlertDialog.Builder(this)
            .setTitle("Delete all ${allFiles.size} files?")
            .setMessage("This will free ${formatBytes(totalBytes)} from Downloads/ClipFetch/.")
            .setPositiveButton("Delete All") { _, _ ->
                allFiles.forEach { try { it.delete() } catch (_: Exception) {} }
                isHistorySelectMode = false
                selectedHistoryPaths.clear()
                refreshHistory()
                Toast.makeText(this, "Deleted ${allFiles.size} files", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun confirmDeleteSelectedHistory() {
        val toDelete = getHistoryFiles().filter { it.absolutePath in selectedHistoryPaths }
        if (toDelete.isEmpty()) return
        val totalBytes = toDelete.sumOf { it.length() }
        AlertDialog.Builder(this)
            .setTitle("Delete ${toDelete.size} selected ${if (toDelete.size == 1) "file" else "files"}?")
            .setMessage("Frees ${formatBytes(totalBytes)} from Downloads/ClipFetch/.")
            .setPositiveButton("Delete") { _, _ ->
                toDelete.forEach { try { it.delete() } catch (_: Exception) {} }
                isHistorySelectMode = false
                selectedHistoryPaths.clear()
                refreshHistory()
                Toast.makeText(this, "Deleted ${toDelete.size} ${if (toDelete.size == 1) "file" else "files"}", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun refreshHistory() {
        historyList.removeAllViews()
        val files = getHistoryFiles()
        val validPaths = files.map { it.absolutePath }.toSet()
        selectedHistoryPaths.retainAll(validPaths)

        btnSelectHistory.visibility = if (files.isNotEmpty()) View.VISIBLE else View.GONE
        btnDeleteAllHistory.visibility = if (files.isNotEmpty() && !isHistorySelectMode) View.VISIBLE else View.GONE
        btnSelectHistory.text = if (isHistorySelectMode) "Cancel" else "Select"
        val pBar = themePalette()
        historySelectBar.background = makeRoundedBg(pBar.inputBg, pBar.inputBorder, 10f)
        txtHistorySelCount.setTextColor(pBar.text)
        btnHistorySelAll.setTextColor(pBar.text)
        btnHistorySelDone.setTextColor(pBar.textSoft)
        historySelectBar.visibility = if (isHistorySelectMode && files.isNotEmpty()) View.VISIBLE else View.GONE
        txtHistorySelCount.text = "${selectedHistoryPaths.size} selected"
        btnHistorySelAll.text = if (selectedHistoryPaths.size == files.size && files.isNotEmpty()) "None" else "All"
        btnHistoryDeleteSel.alpha = if (selectedHistoryPaths.isNotEmpty()) 1f else 0.45f
        btnHistoryDeleteSel.isEnabled = selectedHistoryPaths.isNotEmpty()

        if (files.isEmpty()) {
            isHistorySelectMode = false
            selectedHistoryPaths.clear()
            txtHistoryEmpty.visibility = View.VISIBLE
            return
        }
        txtHistoryEmpty.visibility = View.GONE
        val dm = resources.displayMetrics

        files.forEach { file ->
            val p = themePalette()
            val isSel = file.absolutePath in selectedHistoryPaths
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (6 * dm.density).toInt() }
                setPadding((10 * dm.density).toInt(), (8 * dm.density).toInt(), (6 * dm.density).toInt(), (8 * dm.density).toInt())
                background = GradientDrawable().apply {
                    cornerRadius = 10 * dm.density
                    setColor(if (isSel) p.chipActiveBg else p.inputBg)
                    setStroke(
                        ((if (isSel) 1.5f else 1f) * dm.density).toInt(),
                        if (isSel) p.accent else p.inputBorder
                    )
                }
                setOnClickListener {
                    if (isHistorySelectMode) {
                        if (isSel) selectedHistoryPaths.remove(file.absolutePath)
                        else selectedHistoryPaths.add(file.absolutePath)
                        refreshHistory()
                    } else {
                        openSavedFile(file)
                    }
                }
                setOnLongClickListener {
                    if (!isHistorySelectMode) {
                        isHistorySelectMode = true
                        selectedHistoryPaths.add(file.absolutePath)
                        refreshHistory()
                    }
                    true
                }
            }

            if (isHistorySelectMode) {
                card.addView(TextView(this).apply {
                    text = if (isSel) "✓" else ""
                    textSize = 12f
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                    layoutParams = LinearLayout.LayoutParams((24 * dm.density).toInt(), (24 * dm.density).toInt()).apply {
                        rightMargin = (8 * dm.density).toInt()
                    }
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(if (isSel) p.accent else p.surface)
                        setStroke(
                            (1.5f * dm.density).toInt(),
                            if (isSel) p.accent else if (p.isDark) Color.parseColor("#6F7888") else Color.parseColor("#B8C2D1")
                        )
                    }
                })
            }

            val ext = file.extension.uppercase(Locale.US).ifBlank { "FILE" }
            card.addView(TextView(this).apply {
                text = ext.take(4)
                textSize = 10f
                setTextColor(Color.WHITE)
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams((42 * dm.density).toInt(), (32 * dm.density).toInt())
                background = GradientDrawable().apply {
                    cornerRadius = 7 * dm.density
                    setColor(
                        Color.parseColor(
                            when (ext) {
                                "MP3", "M4A", "WAV", "FLAC", "OPUS", "OGG", "AAC" -> "#1DB954"
                                "JPG", "JPEG", "PNG", "WEBP", "ZIP" -> "#3B82F6"
                                else -> "#FF4747"
                            }
                        )
                    )
                }
            })

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = (10 * dm.density).toInt()
                    rightMargin = (4 * dm.density).toInt()
                }
            }
            infoCol.addView(TextView(this).apply {
                text = file.name
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.MIDDLE
                textSize = 12f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.cf_text))
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            infoCol.addView(TextView(this).apply {
                text = formatBytes(file.length())
                textSize = 10f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.cf_text_soft))
            })
            card.addView(infoCol)

            if (!isHistorySelectMode) {
                val iconPad = (7 * dm.density).toInt()
                card.addView(ImageView(this).apply {
                    setImageResource(R.drawable.ic_share)
                    setColorFilter(ContextCompat.getColor(this@MainActivity, R.color.cf_icon_tint))
                    setPadding(iconPad, iconPad, iconPad, iconPad)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = "Share"
                    layoutParams = LinearLayout.LayoutParams((36 * dm.density).toInt(), (36 * dm.density).toInt()).apply {
                        rightMargin = (2 * dm.density).toInt()
                    }
                    background = GradientDrawable().apply {
                        cornerRadius = 8 * dm.density
                        setColor(ContextCompat.getColor(this@MainActivity, R.color.cf_icon_bg))
                    }
                    setOnClickListener { shareSavedFile(file) }
                })
                card.addView(ImageView(this).apply {
                    setImageResource(R.drawable.ic_delete)
                    setColorFilter(Color.parseColor("#F87171"))
                    setPadding(iconPad, iconPad, iconPad, iconPad)
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    contentDescription = "Delete"
                    layoutParams = LinearLayout.LayoutParams((36 * dm.density).toInt(), (36 * dm.density).toInt()).apply {
                        leftMargin = (4 * dm.density).toInt()
                    }
                    background = GradientDrawable().apply {
                        cornerRadius = 8 * dm.density
                        setColor(Color.parseColor("#26EF4444"))
                    }
                    setOnClickListener {
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle("Delete file?")
                            .setMessage(file.name)
                            .setPositiveButton("Delete") { _, _ ->
                                file.delete()
                                refreshHistory()
                            }
                            .setNegativeButton("Cancel", null)
                            .show()
                    }
                })
            }
            historyList.addView(card)
        }
    }

    private fun getFileUriAndMime(file: File): Pair<Uri, String> {
        val uri = FileProvider.getUriForFile(this, "${BuildConfig.APPLICATION_ID}.fileprovider", file)
        val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(file.extension.lowercase(Locale.US)) ?: "*/*"
        return uri to mime
    }

    private fun resolveMediaStoreUri(file: File, mime: String): Uri? {
        return try {
            val collection = when {
                mime.startsWith("video/") -> android.provider.MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                mime.startsWith("audio/") -> android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
                mime.startsWith("image/") -> android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                else -> return null
            }
            val projection = arrayOf(android.provider.MediaStore.MediaColumns._ID)
            val sel = "${android.provider.MediaStore.MediaColumns.DATA}=?"
            contentResolver.query(collection, projection, sel, arrayOf(file.absolutePath), null)?.use { c ->
                if (c.moveToFirst()) {
                    val id = c.getLong(0)
                    return android.content.ContentUris.withAppendedId(collection, id)
                }
            }
            // Fallback match by exact display name + size for Android 11+ scoped storage
            val sel2 = "${android.provider.MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${android.provider.MediaStore.MediaColumns.SIZE}=?"
            contentResolver.query(collection, projection, sel2, arrayOf(file.name, file.length().toString()), null)?.use { c ->
                if (c.moveToFirst()) {
                    val id = c.getLong(0)
                    return android.content.ContentUris.withAppendedId(collection, id)
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun openSavedFile(file: File) {
        try {
            val (fpUri, mime) = getFileUriAndMime(file)
            // Prefer MediaStore URI so VLC/players display the exact filename instead of "unknown"!
            val uri = resolveMediaStoreUri(file, mime) ?: fpUri
            val displayTitle = file.nameWithoutExtension
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                putExtra(Intent.EXTRA_TITLE, displayTitle)
                putExtra("title", displayTitle)
                putExtra("android.intent.extra.TITLE", displayTitle)
            }
            // Launch directly (no Intent.createChooser) so Android shows "Just once" and "Always"!
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "No app found to open this file.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun shareSavedFile(file: File) {
        try {
            val (uri, mime) = getFileUriAndMime(file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            startActivity(Intent.createChooser(intent, "Share file"))
        } catch (e: Exception) {
            Toast.makeText(this, "Share failed: ${e.message}", Toast.LENGTH_SHORT).show()
        }
    }

    // --- URL / Time / Byte Helpers ---

    private fun extractUrl(text: String): String? {
        val regex = Regex(
            """https?://(?:www\.|m\.|music\.|mobile\.|open\.)?(?:youtube\.com|youtu\.be|instagram\.com|facebook\.com|fb\.watch|twitter\.com|x\.com|fxtwitter\.com|vxtwitter\.com|spotify\.com|spotify\.link)/\S+""",
            RegexOption.IGNORE_CASE
        )
        return regex.find(text)?.value?.trimEnd(')', ',', '.', ';', '!', '?')
    }

    private fun formatClock(sec: Long): String {
        val safe = sec.coerceAtLeast(0L)
        val h = safe / 3600
        val m = (safe % 3600) / 60
        val s = safe % 60
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%d:%02d", m, s)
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

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return ""
        val mb = bytes / (1024.0 * 1024.0)
        return when {
            mb >= 1024.0 -> String.format(Locale.US, "%.2f GB", mb / 1024.0)
            mb >= 10.0 -> String.format(Locale.US, "%.1f MB", mb)
            mb >= 1.0 -> String.format(Locale.US, "%.2f MB", mb)
            else -> String.format(Locale.US, "%d KB", (bytes / 1024.0).roundToLong().coerceAtLeast(1L))
        }
    }

    private fun formatViews(v: Long): String {
        return when {
            v >= 1_000_000_000L -> String.format(Locale.US, "%.1fB views", v / 1_000_000_000.0)
            v >= 1_000_000L -> String.format(Locale.US, "%.1fM views", v / 1_000_000.0)
            v >= 1_000L -> String.format(Locale.US, "%.1fK views", v / 1_000.0)
            v > 0L -> "$v views"
            else -> ""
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

    // --- Load Media ---

    private fun loadMedia(rawInput: String, forceRefresh: Boolean = false) {
        if (!ClipFetchApp.isEngineReady) {
            showError("Engine is still initializing — please wait a second.")
            return
        }
        val url = extractUrl(rawInput) ?: rawInput.trim()
        if (url.isBlank()) {
            showError("Paste a valid link first.")
            return
        }
        // Prevent duplicate concurrent Python/yt-dlp spawns (which double CPU time on mobile!)
        if (isFetching && activeFetchUrl == url) return
        autoLoadJob?.cancel()
        sizeProbeJob?.cancel()
        probedUrls.clear()
        isFetching = true
        activeFetchUrl = url
        lastAutoLoadedUrl = url
        showError(null)
        releaseSpotifyPlayer()
        releaseVideoPreview()
        btnLoad.isEnabled = false
        btnLoad.text = "Loading…"

        lifecycleScope.launch {
            try {
                val media = withContext(Dispatchers.IO) { MediaExtractors.extract(url, forceRefresh = forceRefresh) }
                if (activeFetchUrl != url) return@launch
                currentMedia = media
                lastAutoLoadedUrl = url
                currentPhotoIndex = 0
                selectedPhotoIndices.clear()
                for (i in media.photos.indices) selectedPhotoIndices.add(i)
                inputRawId.setText("")

                if (media.platform == "spotify") {
                    previewCard.visibility = View.GONE
                    smoothShowCard(spotifyCard)
                    spCover.load(media.thumbUrl) { crossfade(true) }
                    spTitle.text = media.spotifyTitle ?: media.title
                    spArtist.text = media.spotifyArtist ?: media.author
                    val metaParts = mutableListOf<String>()
                    if (media.uploadYear.isNotBlank()) metaParts.add(media.uploadYear)
                    if (media.durationSec > 0) metaParts.add("Full length ${formatClock(media.durationSec)}")
                    spMeta.text = metaParts.joinToString(" · ")
                    prepareSpotifyPreview(media.spotifyPreviewUrl)
                } else {
                    spotifyCard.visibility = View.GONE
                    smoothShowCard(previewCard)
                    imgThumb.visibility = View.VISIBLE
                    videoPreview.visibility = View.GONE
                    previewQualityOptions = buildPreviewQualityOptions(media)
                    activePreviewQualityLabel = "Auto"
                    imgThumb.load(media.thumbUrl) {
                        crossfade(true)
                        listener(onSuccess = { _, result ->
                            val d = result.drawable
                            if (currentVideoWidth <= 0 && d.intrinsicWidth > 0 && d.intrinsicHeight > 0 && !media.hasPhotos) {
                                applyPreviewAspectRatio(videoPreview, d.intrinsicWidth, d.intrinsicHeight)
                            }
                        })
                    }
                    detectMediaAspectDims(media)?.let { (w, h) -> applyPreviewAspectRatio(videoPreview, w, h) }
                    badgePlatform.text = if (media.platform == "twitter") "X / TWITTER" else media.platform.uppercase(Locale.US)
                    badgePlatform.backgroundTintList = ColorStateList.valueOf(
                        when (media.platform) {
                            "instagram" -> Color.parseColor("#E1306C")
                            "facebook" -> Color.parseColor("#1877F2")
                            "twitter" -> Color.parseColor("#1F2937")
                            else -> Color.parseColor("#FF4747")
                        }
                    )
                    badgeDuration.text = if (media.durationSec > 0) formatClock(media.durationSec) else ""
                    badgeDuration.visibility = if (media.durationSec > 0 && media.hasVideos) View.VISIBLE else View.GONE
                    txtTitle.text = media.title
                    txtMeta.text = buildString {
                        append(media.author)
                        val vs = formatViews(media.viewCount)
                        if (vs.isNotBlank()) append(" · $vs")
                        if (media.uploadYear.isNotBlank()) append(" · ${media.uploadYear}")
                        if (media.hasPhotos) append(" · ${media.photos.size} ${if (media.photos.size == 1) "photo" else "photos"}")
                    }
                }

                setupTrimForMedia(media)
                rebuildChapters(media.chapters)

                tabVideo.visibility = if (media.hasVideos) View.VISIBLE else View.GONE
                tabAudio.visibility = if (media.hasVideos || media.isAudioOnly) View.VISIBLE else View.GONE
                tabPhoto.visibility = if (media.hasPhotos) View.VISIBLE else View.GONE
                tabRaw.visibility = if (media.formats.isNotEmpty()) View.VISIBLE else View.GONE

                selectedMode = when {
                    media.isAudioOnly -> "audio"
                    media.hasPhotos && !media.hasVideos -> "photo"
                    media.hasVideos -> "video"
                    else -> "photo"
                }

                if (media.availableQualities.isNotEmpty() && selectedVideoQuality != "best") {
                    val qInt = selectedVideoQuality.toIntOrNull()
                    if (qInt != null && qInt !in media.availableQualities) {
                        selectedVideoQuality = media.availableQualities.first().toString()
                    }
                }

                smoothShowCard(formatCard)
                updateTabStyles()
                applyModeVisibility()
                rebuildFormatChips()
                if (media.hasPhotos) {
                    rebuildPhotoGrid()
                    updatePhotoPreviewUi()
                }
                if (media.formats.isNotEmpty()) rebuildRawList()
                updateClipBadgeAndSummary()
            } catch (e: Exception) {
                showError(e.message ?: "Could not load media.")
            } finally {
                isFetching = false
                activeFetchUrl = ""
                btnLoad.isEnabled = true
                btnLoad.text = "Load Media"
            }
        }
    }

    // --- Spotify Mini-Player ---

    private fun setSpotifyPlayIcon(playing: Boolean) {
        val d = resources.displayMetrics.density
        spPlayBtn.setImageResource(if (playing) R.drawable.ic_pause else R.drawable.ic_play)
        val pStart = ((if (playing) 11f else 13f) * d).toInt()
        val pRest = (11f * d).toInt()
        spPlayBtn.setPadding(pStart, pRest, pRest, pRest)
    }

    private fun prepareSpotifyPreview(previewUrl: String?) {
        releaseSpotifyPlayer()
        spCurTime.text = "0:00"
        spDurTime.text = "0:30"
        spSeek.progress = 0
        spSeek.max = 30000
        setSpotifyPlayIcon(false)

        if (previewUrl.isNullOrBlank()) {
            spControls.visibility = View.GONE
            spPreviewBadge.text = "NO PREVIEW"
            return
        }
        spControls.visibility = View.VISIBLE
        spPreviewBadge.text = "30S PREVIEW"
        isSpPreparing = true
        spPlayBtn.alpha = 0.6f

        try {
            val mp = MediaPlayer().apply {
                setAudioAttributes(
                    AudioAttributes.Builder()
                        .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .build()
                )
                setDataSource(previewUrl)
                setOnPreparedListener { prepared ->
                    isSpPreparing = false
                    isSpPrepared = true
                    spPlayBtn.alpha = 1f
                    val durMs = prepared.duration.coerceAtLeast(1000)
                    spSeek.max = durMs
                    spDurTime.text = formatClock((durMs / 1000L))
                }
                setOnCompletionListener {
                    setSpotifyPlayIcon(false)
                    spHandler.removeCallbacks(spTickRunnable)
                    spSeek.progress = 0
                    spCurTime.text = "0:00"
                }
                setOnErrorListener { _, _, _ ->
                    isSpPreparing = false
                    isSpPrepared = false
                    spPlayBtn.alpha = 1f
                    spControls.visibility = View.GONE
                    spPreviewBadge.text = "NO PREVIEW"
                    true
                }
                prepareAsync()
            }
            mediaPlayer = mp
        } catch (_: Exception) {
            isSpPreparing = false
            spControls.visibility = View.GONE
            spPreviewBadge.text = "NO PREVIEW"
        }
    }

    private fun toggleSpotifyPreview() {
        val mp = mediaPlayer ?: return
        if (isSpPreparing) {
            Toast.makeText(this, "Buffering preview…", Toast.LENGTH_SHORT).show()
            return
        }
        if (!isSpPrepared) return
        try {
            if (mp.isPlaying) pauseSpotifyPreview()
            else {
                mp.start()
                setSpotifyPlayIcon(true)
                spHandler.removeCallbacks(spTickRunnable)
                spHandler.post(spTickRunnable)
            }
        } catch (_: IllegalStateException) {}
    }

    private fun pauseSpotifyPreview() {
        spHandler.removeCallbacks(spTickRunnable)
        val mp = mediaPlayer ?: return
        if (isSpPrepared) {
            try { if (mp.isPlaying) mp.pause() } catch (_: IllegalStateException) {}
        }
        setSpotifyPlayIcon(false)
    }

    private fun releaseSpotifyPlayer() {
        spHandler.removeCallbacks(spTickRunnable)
        isSpPrepared = false
        isSpPreparing = false
        mediaPlayer?.let { mp ->
            try { mp.stop() } catch (_: Exception) {}
            try { mp.reset(); mp.release() } catch (_: Exception) {}
        }
        mediaPlayer = null
    }

    // --- Timestamp RangeSlider & Inputs ---

    private fun setupTrimForMedia(media: LoadedMedia) {
        val dur = media.durationSec
        isSyncingTrim = true
        if (dur > 0) {
            rangeSlider.visibility = View.VISIBLE
            rangeSlider.stepSize = 0f
            rangeSlider.valueFrom = 0f
            rangeSlider.values = listOf(0f, 0f)
            rangeSlider.valueTo = dur.toFloat()
            rangeSlider.values = listOf(0f, dur.toFloat())
            inputStart.setText("0:00")
            inputEnd.setText(formatClock(dur))
        } else {
            rangeSlider.visibility = View.GONE
            inputStart.setText("")
            inputEnd.setText("")
        }
        isSyncingTrim = false
    }

    private fun resetTrim() {
        val media = currentMedia ?: return
        setupTrimForMedia(media)
        updateClipBadgeAndSummary()
    }

    private fun showExactTimestampPicker(isStart: Boolean) {
        val media = currentMedia ?: return
        val dur = media.durationSec.coerceAtLeast(0L)
        if (dur <= 0L) {
            Toast.makeText(this, "Duration unavailable for this media", Toast.LENGTH_SHORT).show()
            return
        }
        val curS = (parseTimestamp(inputStart.text.toString()) ?: 0L).coerceIn(0L, dur)
        val curE = (parseTimestamp(inputEnd.text.toString()) ?: dur).coerceIn(0L, dur)
        val initial = if (isStart) curS else curE

        val p = themePalette()
        val dlg = Dialog(this)
        dlg.setContentView(R.layout.dialog_time_picker)
        dlg.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        dlg.window?.setWindowAnimations(R.style.ClipFetchDialogAnim)

        val root = dlg.findViewById<LinearLayout>(R.id.tpTitle).parent as ViewGroup
        root.background = makeRoundedBg(p.surface, p.border, 16f)
        recolorDialogRecursive(root, p)

        val title = dlg.findViewById<TextView>(R.id.tpTitle)
        val sub = dlg.findViewById<TextView>(R.id.tpSubtitle)
        val hourCol = dlg.findViewById<LinearLayout>(R.id.tpHourCol)
        val npH = dlg.findViewById<NumberPicker>(R.id.tpHour)
        val npM = dlg.findViewById<NumberPicker>(R.id.tpMin)
        val npS = dlg.findViewById<NumberPicker>(R.id.tpSec)
        val btnZero = dlg.findViewById<MaterialButton>(R.id.tpBtnZero)
        val btnCur = dlg.findViewById<MaterialButton>(R.id.tpBtnCurrent)
        val btnEnd = dlg.findViewById<MaterialButton>(R.id.tpBtnEnd)
        val btnCancel = dlg.findViewById<MaterialButton>(R.id.tpBtnCancel)
        val btnApply = dlg.findViewById<MaterialButton>(R.id.tpBtnApply)

        title.text = if (isStart) "Pick Start Time" else "Pick End Time"
        sub.text = "Range: 0:00 – ${formatClock(dur)}"
        btnApply.backgroundTintList = ColorStateList.valueOf(p.accent)

        val maxH = (dur / 3600L).toInt()
        hourCol.visibility = if (maxH > 0) View.VISIBLE else View.GONE
        npH.minValue = 0; npH.maxValue = maxH.coerceAtLeast(0)
        npM.minValue = 0; npM.maxValue = if (maxH > 0) 59 else (dur / 60L).toInt().coerceIn(0, 59)
        npS.minValue = 0; npS.maxValue = 59
        listOf(npH, npM, npS).forEach { np ->
            np.wrapSelectorWheel = true
            np.setFormatter { v -> String.format(Locale.US, "%02d", v) }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                np.textColor = p.text
            }
        }

        fun setWheels(sec: Long) {
            val c = sec.coerceIn(0L, dur)
            npH.value = (c / 3600L).toInt().coerceIn(npH.minValue, npH.maxValue)
            npM.value = ((c % 3600L) / 60L).toInt().coerceIn(npM.minValue, npM.maxValue)
            npS.value = (c % 60L).toInt().coerceIn(npS.minValue, npS.maxValue)
        }
        setWheels(initial)

        btnZero.setOnClickListener { setWheels(0L) }
        btnCur.setOnClickListener {
            val curPos = when {
                exoPlayer != null -> (exoPlayer!!.currentPosition / 1000L).coerceAtLeast(0L)
                isWebPreviewActive -> ytWebCurSec
                else -> initial
            }
            setWheels(curPos)
        }
        btnEnd.setOnClickListener { setWheels(dur) }
        btnCancel.setOnClickListener { dlg.dismiss() }
        btnApply.setOnClickListener {
            val chosen = (npH.value * 3600L + npM.value * 60L + npS.value).coerceIn(0L, dur)
            var s = curS
            var e = curE
            if (isStart) {
                s = chosen.coerceIn(0L, (dur - 1L).coerceAtLeast(0L))
                if (e <= s) e = dur
            } else {
                e = chosen.coerceIn((s + 1L).coerceAtMost(dur), dur)
                if (s >= e) s = (e - 1L).coerceAtLeast(0L)
            }
            isSyncingTrim = true
            inputStart.setText(formatClock(s))
            inputEnd.setText(formatClock(e))
            rangeSlider.values = listOf(s.toFloat(), e.toFloat())
            isSyncingTrim = false
            updateClipBadgeAndSummary()
            if (exoPlayer != null) {
                exoPlayer?.seekTo(chosen * 1000L)
            } else if (isWebPreviewActive) {
                try {
                    ytWebPreview.evaluateJavascript("var v=document.querySelector('video');if(v){v.currentTime=$chosen;}", null)
                } catch (_: Exception) {}
            }
            dlg.dismiss()
        }
        dlg.show()
        val w = (resources.displayMetrics.widthPixels * 0.90f).toInt()
        dlg.window?.setLayout(w, ViewGroup.LayoutParams.WRAP_CONTENT)
    }

    private fun nudgeTrim(isStart: Boolean, deltaSec: Long) {
        val dur = currentMedia?.durationSec ?: 0L
        var s = parseTimestamp(inputStart.text.toString()) ?: 0L
        var e = parseTimestamp(inputEnd.text.toString()) ?: dur
        if (isStart) {
            s = (s + deltaSec).coerceIn(0L, if (dur > 0) (e - 1L).coerceAtLeast(0L) else Long.MAX_VALUE)
        } else {
            e = (e + deltaSec).coerceIn((s + 1L), if (dur > 0) dur else Long.MAX_VALUE)
        }
        isSyncingTrim = true
        inputStart.setText(formatClock(s))
        inputEnd.setText(if (e > 0 || dur > 0) formatClock(e) else "")
        if (dur > 0) {
            rangeSlider.values = listOf(s.toFloat().coerceIn(0f, dur.toFloat()), e.toFloat().coerceIn(0f, dur.toFloat()))
        }
        isSyncingTrim = false
        updateClipBadgeAndSummary()
    }

    private fun syncSliderFromInputs() {
        val dur = currentMedia?.durationSec ?: 0L
        if (dur <= 0) return
        val s = (parseTimestamp(inputStart.text.toString()) ?: 0L).coerceIn(0L, dur)
        val e = (parseTimestamp(inputEnd.text.toString()) ?: dur).coerceIn(s, dur)
        isSyncingTrim = true
        rangeSlider.values = listOf(s.toFloat(), e.toFloat())
        isSyncingTrim = false
    }

    private fun getActiveTrimRange(): Pair<Long?, Long?> {
        val dur = currentMedia?.durationSec ?: 0L
        val rawS = parseTimestamp(inputStart.text.toString())
        val rawE = parseTimestamp(inputEnd.text.toString())
        val s = if (rawS != null && rawS > 0L) rawS else null
        val e = if (rawE != null && (dur <= 0L || rawE < dur)) rawE else null
        return s to e
    }

    private fun getEffectiveClipDuration(): Long {
        val dur = currentMedia?.durationSec ?: 0L
        val (s, e) = getActiveTrimRange()
        val start = s ?: 0L
        val end = e ?: dur
        return if (end > start) end - start else dur
    }

    private fun updateClipBadgeAndSummary() {
        val media = currentMedia
        if (media != null && media.durationSec > 0) {
            val (s, e) = getActiveTrimRange()
            val clipDur = getEffectiveClipDuration()
            badgeClipLen.text = when {
                s != null || e != null -> "Clip: ${formatClock(clipDur)}"
                media.isAudioOnly -> "Full song (${formatClock(media.durationSec)})"
                else -> "Full video (${formatClock(media.durationSec)})"
            }
        } else {
            badgeClipLen.text = "Full media"
        }
        updateSummaryAndSize()
    }

    // --- Photo Carousel, Uniform Square Grid & Fullscreen Lightbox ---

    private fun shiftPhotoPreview(delta: Int) {
        val photos = currentMedia?.photos.orEmpty()
        if (photos.isEmpty()) return
        currentPhotoIndex = (currentPhotoIndex + delta + photos.size) % photos.size
        updatePhotoPreviewUi()
    }

    private fun updatePhotoPreviewUi() {
        val media = currentMedia ?: return
        val photos = media.photos
        if (photos.isEmpty() || selectedMode != "photo") return
        val idx = currentPhotoIndex.coerceIn(0, photos.size - 1)
        currentPhotoIndex = idx
        imgThumb.visibility = View.VISIBLE
        videoPreview.visibility = View.GONE
        btnLoadPreview.visibility = View.GONE
        playerCaptureRow.visibility = View.GONE
        imgThumb.load(photos[idx].url) { crossfade(true) }
        btnFullscreen.visibility = View.VISIBLE
        badgeDuration.visibility = View.GONE
        val multi = photos.size > 1
        btnPhotoPrev.visibility = if (multi) View.VISIBLE else View.GONE
        btnPhotoNext.visibility = if (multi) View.VISIBLE else View.GONE
        badgePhotoCounter.visibility = if (multi) View.VISIBLE else View.GONE
        badgePhotoCounter.text = "${idx + 1} / ${photos.size}"
    }

    private fun rebuildPhotoGrid() {
        val photos = currentMedia?.photos.orEmpty()
        photoGrid.removeAllViews()
        txtPhotoCount.text = "SELECT PHOTOS (${selectedPhotoIndices.size}/${photos.size})"
        switchZipPhotos.visibility = if (photos.size > 1) View.VISIBLE else View.GONE

        val dm = resources.displayMetrics
        val gapPx = (6 * dm.density).toInt()
        val cardSidePadPx = (52 * dm.density).toInt()
        val tileSize = ((dm.widthPixels - cardSidePadPx - gapPx * 4) / 3).coerceAtLeast(120)

        photos.forEachIndexed { idx, item ->
            val isSelected = idx in selectedPhotoIndices
            val frame = FrameLayout(this).apply {
                layoutParams = GridLayout.LayoutParams().apply {
                    width = tileSize
                    height = tileSize
                    setMargins(gapPx / 2, gapPx / 2, gapPx / 2, gapPx / 2)
                }
                background = GradientDrawable().apply {
                    cornerRadius = 10 * dm.density
                    setColor(Color.parseColor("#0D1015"))
                    setStroke(
                        ((if (isSelected) 2.5f else 1f) * dm.density).toInt(),
                        Color.parseColor(if (isSelected) "#FF4747" else "#2C3442")
                    )
                }
                clipToOutline = true
                setOnClickListener {
                    if (idx in selectedPhotoIndices) selectedPhotoIndices.remove(idx)
                    else selectedPhotoIndices.add(idx)
                    currentPhotoIndex = idx
                    updatePhotoPreviewUi()
                    rebuildPhotoGrid()
                    updateSummaryAndSize()
                }
            }

            frame.addView(ImageView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                scaleType = ImageView.ScaleType.CENTER_CROP
                alpha = if (isSelected) 1f else 0.45f
                load(item.url) { crossfade(true) }
            })

            frame.addView(TextView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    (22 * dm.density).toInt(),
                    (22 * dm.density).toInt(),
                    Gravity.TOP or Gravity.END
                ).apply {
                    setMargins((6 * dm.density).toInt(), (6 * dm.density).toInt(), (6 * dm.density).toInt(), (6 * dm.density).toInt())
                }
                gravity = Gravity.CENTER
                text = if (isSelected) "✓" else ""
                textSize = 11f
                setTextColor(Color.WHITE)
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor(if (isSelected) "#FF4747" else "#990C0E12"))
                    setStroke((1.5f * dm.density).toInt(), Color.WHITE)
                }
            })

            frame.addView(TextView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.BOTTOM or Gravity.START
                ).apply {
                    setMargins((5 * dm.density).toInt(), (5 * dm.density).toInt(), (5 * dm.density).toInt(), (5 * dm.density).toInt())
                }
                text = "${idx + 1}"
                textSize = 10f
                setTextColor(Color.WHITE)
                setPadding((6 * dm.density).toInt(), (2 * dm.density).toInt(), (6 * dm.density).toInt(), (2 * dm.density).toInt())
                setBackgroundColor(Color.parseColor("#B3000000"))
            })

            photoGrid.addView(frame)
        }
    }

    private fun openLightbox() {
        val photos = currentMedia?.photos.orEmpty()
        if (photos.isEmpty()) return

        val dialog = Dialog(this, android.R.style.Theme_Black_NoTitleBar_Fullscreen)
        dialog.setContentView(R.layout.dialog_lightbox)
        dialog.window?.setBackgroundDrawable(ColorDrawable(Color.parseColor("#06070A")))

        val lbCounter = dialog.findViewById<TextView>(R.id.lbCounter)
        val lbSelectBtn = dialog.findViewById<TextView>(R.id.lbSelectBtn)
        val lbCloseBtn = dialog.findViewById<ImageButton>(R.id.lbCloseBtn)
        val lbImage = dialog.findViewById<ImageView>(R.id.lbImage)
        val lbPrev = dialog.findViewById<ImageButton>(R.id.lbPrev)
        val lbNext = dialog.findViewById<ImageButton>(R.id.lbNext)
        val lbDetails = dialog.findViewById<TextView>(R.id.lbDetails)

        var idx = currentPhotoIndex.coerceIn(0, photos.size - 1)

        fun render() {
            val item = photos[idx]
            val isSel = idx in selectedPhotoIndices
            lbCounter.text = "${idx + 1} / ${photos.size}"
            lbImage.load(item.url) { crossfade(true) }
            lbSelectBtn.text = if (isSel) "Selected ✓" else "Select"
            lbSelectBtn.alpha = if (isSel) 1f else 0.65f
            lbPrev.visibility = if (photos.size > 1) View.VISIBLE else View.GONE
            lbNext.visibility = if (photos.size > 1) View.VISIBLE else View.GONE

            val parts = mutableListOf<String>()
            if (item.width > 0 && item.height > 0) parts.add("${item.width} × ${item.height}")
            if (item.filesize > 0) parts.add((if (item.exactSize) "" else "~") + formatBytes(item.filesize))
            parts.add(item.ext.uppercase(Locale.US))
            lbDetails.text = parts.joinToString(" · ")
        }

        lbSelectBtn.setOnClickListener {
            if (idx in selectedPhotoIndices) selectedPhotoIndices.remove(idx)
            else selectedPhotoIndices.add(idx)
            render()
            rebuildPhotoGrid()
            updateSummaryAndSize()
        }
        lbPrev.setOnClickListener {
            idx = (idx - 1 + photos.size) % photos.size
            currentPhotoIndex = idx
            render()
            updatePhotoPreviewUi()
        }
        lbNext.setOnClickListener {
            idx = (idx + 1) % photos.size
            currentPhotoIndex = idx
            render()
            updatePhotoPreviewUi()
        }
        lbCloseBtn.setOnClickListener { dialog.dismiss() }

        render()
        dialog.show()
    }

    // --- Live Summary & File Size Badge ---

    private fun updateSummaryAndSize() {
        val media = currentMedia
        val (s, e) = getActiveTrimRange()
        val isTrimmed = s != null || e != null
        val clipDur = getEffectiveClipDuration()
        val totalDur = media?.durationSec ?: 0L
        val trimText = when {
            isTrimmed -> "Trimmed (${formatClock(clipDur)})"
            media?.isAudioOnly == true -> "Full song"
            else -> "Full video"
        }

        when (selectedMode) {
            "raw" -> {
                val rawId = inputRawId.text.toString().trim()
                txtSummary.text = if (rawId.isNotBlank()) "Raw · ID $rawId · $trimText" else "Raw · Pick a stream ID"
                btnDownload.isEnabled = media != null && rawId.isNotBlank()
                btnDownload.text = when {
                    rawId.isBlank() -> "Select a Format ID"
                    activeTask != null || isQueueRunning -> "Add Stream $rawId to Queue"
                    else -> "Download Stream $rawId"
                }

                if (media != null && rawId.isNotBlank()) {
                    val parts = rawId.split("+").map { it.trim() }
                    var sum = 0L
                    var exact = true
                    var any = false
                    parts.forEach { pid ->
                        val f = media.formats.firstOrNull { it.formatId == pid }
                        if (f != null && f.filesize > 0) {
                            any = true
                            sum += f.filesize
                            if (!f.exactSize) exact = false
                        }
                    }
                    if (any) {
                        val ratio = if (isTrimmed && totalDur > 0) clipDur.toDouble() / totalDur.toDouble() else 1.0
                        txtSizeBadge.text = (if (exact && !isTrimmed) "" else "~") + formatBytes((sum * ratio).roundToLong())
                        txtSizeBadge.visibility = View.VISIBLE
                    } else {
                        txtSizeBadge.visibility = View.GONE
                    }
                } else {
                    txtSizeBadge.visibility = View.GONE
                }
            }

            "photo" -> {
                val count = selectedPhotoIndices.size
                val fmtLabel = if (selectedPhotoFormat == "original") "Original" else selectedPhotoFormat.uppercase(Locale.US)
                val zipLabel = if (count > 1 && switchZipPhotos.isChecked) " · ZIP" else ""
                txtSummary.text = "$fmtLabel · $count ${if (count == 1) "photo" else "photos"}$zipLabel"
                btnDownload.isEnabled = count > 0
                val busy = activeTask != null || isQueueRunning
                btnDownload.text = when {
                    count == 0 -> "Select at least 1 photo"
                    busy -> "Add $count ${if (count == 1) "Photo" else "Photos"} to Queue"
                    count == 1 -> "Download Photo"
                    switchZipPhotos.isChecked -> "Download $count Photos (.ZIP)"
                    else -> "Download $count Photos"
                }

                if (media != null && count > 0) {
                    var sum = 0L
                    var anyKnown = false
                    var allExact = true
                    selectedPhotoIndices.forEach { i ->
                        val p = media.photos.getOrNull(i) ?: return@forEach
                        if (p.filesize > 0) {
                            anyKnown = true
                            if (!p.exactSize) allExact = false
                            sum += p.filesize
                        }
                    }
                    if (anyKnown) {
                        val mult = when (selectedPhotoFormat) {
                            "png" -> { allExact = false; 1.8 }
                            "webp" -> { allExact = false; 0.72 }
                            else -> 1.0
                        }
                        txtSizeBadge.text = (if (allExact) "" else "~") + formatBytes((sum * mult).roundToLong())
                        txtSizeBadge.visibility = View.VISIBLE
                    } else txtSizeBadge.visibility = View.GONE
                } else txtSizeBadge.visibility = View.GONE
            }

            "audio" -> {
                val brLabel = when {
                    selectedAudioFormat in listOf("wav", "flac") -> "Lossless"
                    selectedAudioBitrate == "source" -> "Direct"
                    else -> "${selectedAudioBitrate} kbps"
                }
                txtSummary.text = "${selectedAudioFormat.uppercase(Locale.US)} · $brLabel · $trimText"
                btnDownload.isEnabled = media != null
                btnDownload.text = if (activeTask != null || isQueueRunning) "Add Audio to Queue" else "Download Audio"

                val (bytes, exact) = estimateAudioSize(media, clipDur, totalDur, isTrimmed)
                if (bytes > 0L) {
                    txtSizeBadge.text = (if (exact) "" else "~") + formatBytes(bytes)
                    txtSizeBadge.visibility = View.VISIBLE
                } else txtSizeBadge.visibility = View.GONE
            }

            else -> {
                val qLabel = when (selectedVideoQuality) { "best" -> "Best"; "2160" -> "4K"; else -> "${selectedVideoQuality}p" }
                val codecTag = when {
                    selectedVideoFormat == "gif" -> " · ${gifFps}fps/${gifWidth}px"
                    media != null -> {
                        val sel = resolveSelectedVideo(media, isTrimmed)
                        val vc = sel.videoFmt?.vcodec?.lowercase(Locale.US).orEmpty()
                        val wantH264 = selectedVideoFormat == "mp4" && switchCompatMp4.isChecked
                        val igAutoTranscode = media.platform == "instagram" && selectedVideoFormat == "mp4" &&
                            isKnownNonH264Codec(vc) && (media.durationSec in 1L..120L)
                        val clipDurNow = getEffectiveClipDuration()
                        val autoExact = isTrimmed && shouldAutoReencodeTrim(media, clipDurNow, sel.videoFmt, selectedVideoFormat)
                        val willTranscode = isKnownNonH264Codec(vc) &&
                            (autoExact || (!isTrimmed && (wantH264 || igAutoTranscode)))
                        when {
                            willTranscode -> " · H.264*"
                            vc.startsWith("vp9") || vc.startsWith("vp09") -> " · VP9"
                            vc.startsWith("av01") || vc.startsWith("av1") -> " · AV1"
                            vc.startsWith("hevc") || vc.startsWith("hev1") || vc.startsWith("hvc1") -> " · HEVC"
                            isH264Codec(vc) || wantH264 -> " · H.264"
                            else -> ""
                        }
                    }
                    selectedVideoFormat == "mp4" && switchCompatMp4.isChecked -> " · H.264"
                    else -> ""
                }
                txtSummary.text = "${selectedVideoFormat.uppercase(Locale.US)} · $qLabel$codecTag · $trimText"
                btnDownload.isEnabled = media != null
                btnDownload.text = when {
                    activeTask != null || isQueueRunning -> "Add Video to Queue"
                    selectedVideoFormat == "gif" -> "Create & Download GIF"
                    else -> "Download Video"
                }

                val (bytes, exact) = estimateVideoSize(media, clipDur, totalDur, isTrimmed)
                if (bytes > 0L) {
                    txtSizeBadge.text = (if (exact) "" else "~") + formatBytes(bytes)
                    txtSizeBadge.visibility = View.VISIBLE
                } else txtSizeBadge.visibility = View.GONE
            }
        }
    }

    private fun estimateAudioSize(media: LoadedMedia?, clipDur: Long, totalDur: Long, isTrimmed: Boolean): Pair<Long, Boolean> {
        if (media == null) return 0L to false
        if (selectedAudioBitrate == "source" && selectedAudioFormat in listOf("m4a", "opus")) {
            val best = media.formats
                .filter { it.kind == "audio" && it.filesize > 0 && (it.ext == selectedAudioFormat || (selectedAudioFormat == "opus" && it.ext == "webm")) }
                .maxByOrNull { it.tbr }
                ?: media.formats.filter { it.kind == "audio" && it.filesize > 0 }.maxByOrNull { it.tbr }
            if (best != null) {
                val ratio = if (isTrimmed && totalDur > 0) clipDur.toDouble() / totalDur.toDouble() else 1.0
                return (best.filesize * ratio).roundToLong() to (!isTrimmed && best.exactSize)
            }
        }
        if (clipDur <= 0L) return 0L to false
        val bytesPerSec = when (selectedAudioFormat) {
            "wav" -> 176400.0
            "flac" -> 112500.0
            else -> ((selectedAudioBitrate.toDoubleOrNull() ?: 192.0) * 1000.0) / 8.0
        }
        return (bytesPerSec * clipDur).roundToLong() to false
    }

    private data class ResolvedSelection(
        val videoFmt: FormatInfo?,
        val audioFmt: FormatInfo?,
        val ytDlpExpr: String,
        val totalBytes: Long,
        val isExact: Boolean
    )

    private fun isH264Codec(vcodec: String): Boolean {
        val v = vcodec.lowercase(Locale.US)
        return v.startsWith("avc") || v.startsWith("h264")
    }

    private fun isKnownNonH264Codec(vcodec: String): Boolean {
        val v = vcodec.lowercase(Locale.US)
        return v.startsWith("av01") || v.startsWith("av1") ||
            v.startsWith("vp9") || v.startsWith("vp09") || v.startsWith("vp8") ||
            v.startsWith("hevc") || v.startsWith("hev1") || v.startsWith("hvc1") || v.startsWith("h265")
    }

    /**
     * Single source of truth used by BOTH the green file-size badge AND the actual downloader.
     * Supports portrait short-side matching (e.g. 720x1280 -> 720p), Universal H.264/AAC toggle
     * across ALL platforms (YT, IG, FB, X), and original-audio priority!
     */
    private fun resolveSelectedVideo(
        media: LoadedMedia,
        isTrimmed: Boolean,
        videoFormat: String = selectedVideoFormat,
        videoQuality: String = selectedVideoQuality,
        compatH264: Boolean = switchCompatMp4.isChecked,
        accurateReencode: Boolean = switchAccurate.isChecked,
        clipDurOverride: Long? = null
    ): ResolvedSelection {
        val targetH = videoQuality.toIntOrNull()
        // Prefer native H.264 on Instagram (Galaxy A12s / Exynos 850 only hardware-decodes H.264/HEVC, NOT VP9/AV1!)
        val preferH264 = videoFormat == "mp4" && (compatH264 || media.platform == "instagram")
        val hf = if (targetH == null) "" else "[height<=${(targetH * 1.8).toInt()}]"

        // Match short side for portrait videos (720x1280 Reel/Short == 720p!) and height for landscape
        val candidates = media.formats.filter { f ->
            if (f.kind != "video" && f.kind != "video+audio") return@filter false
            if (targetH == null) return@filter true
            val tier = shortQualityTier(f.width, f.height)
            tier == 0 || tier <= targetH + 40
        }

        val videoFmt = if (videoQuality == "best" && preferH264 && compatH264) {
            // When user picks "Best" + Universal H.264 ON, pick the highest native H.264 (e.g. 1080p 137)
            // instead of 4K AV1 (401) so downloads are instant, smooth on mobile, and never stall the CPU!
            candidates.sortedWith(
                compareByDescending<FormatInfo> {
                    when {
                        isH264Codec(it.vcodec) -> 3
                        !isKnownNonH264Codec(it.vcodec) -> 1
                        else -> 0
                    }
                }
                    .thenByDescending { shortQualityTier(it.width, it.height) }
                    .thenByDescending { if (it.ext == videoFormat) 1 else 0 }
                    .thenByDescending { if (it.protocol == "https") 1 else 0 }
                    .thenByDescending { if (it.kind == "video+audio") 1 else 0 }
                    .thenByDescending { it.fps }
                    .thenByDescending { it.tbr }
            ).firstOrNull()
        } else {
            candidates.sortedWith(
                compareByDescending<FormatInfo> { shortQualityTier(it.width, it.height) }
                    .thenByDescending {
                        if (preferH264) {
                            when {
                                isH264Codec(it.vcodec) -> 3
                                !isKnownNonH264Codec(it.vcodec) -> 1
                                else -> 0
                            }
                        } else {
                            // When Universal H.264 / AAC is OFF, pick modern compact codecs FIRST (av01 > vp9 > avc1 for MP4)
                            // so toggling ON vs OFF visibly switches between H.264 and compact AV1/VP9 sizes across ALL qualities!
                            when {
                                (it.vcodec.startsWith("av01") || it.vcodec.startsWith("av1")) && videoFormat != "webm" -> 3
                                it.vcodec.startsWith("vp9") || it.vcodec.startsWith("vp09") -> if (videoFormat == "webm") 3 else 2
                                isH264Codec(it.vcodec) -> 1
                                else -> 0
                            }
                        }
                    }
                    .thenByDescending { if (it.ext == videoFormat) 1 else 0 }
                    .thenByDescending { if (it.protocol == "https") 1 else 0 }
                    .thenByDescending { if (it.kind == "video+audio") 1 else 0 }
                    .thenByDescending { it.fps }
                    .thenByDescending { it.tbr }
            ).firstOrNull()
        }

        val audioFmt = if (videoFmt != null && videoFmt.kind == "video") {
            media.formats
                .filter { it.kind == "audio" }
                .sortedWith(
                    compareByDescending<FormatInfo> {
                        val n = it.note.lowercase(Locale.US)
                        when {
                            "original" in n || "default" in n -> 3
                            "dubbed" in n -> -2
                            "-" !in it.formatId -> 1
                            else -> 0
                        }
                    }
                        .thenByDescending {
                            if (videoFormat == "webm") {
                                if (it.ext == "webm" || it.acodec.startsWith("opus")) 2 else 0
                            } else {
                                if (it.ext == "m4a" || it.acodec.startsWith("mp4a")) 2 else 0
                            }
                        }
                        .thenByDescending { if (it.protocol == "https") 1 else 0 }
                        .thenByDescending { it.tbr }
                ).firstOrNull()
        } else null

        var totalBytes = 0L
        var isExact = false
        if (videoFmt != null && videoFmt.filesize > 0L) {
            totalBytes = videoFmt.filesize
            isExact = videoFmt.exactSize
            if (audioFmt != null && audioFmt.filesize > 0L) {
                totalBytes += audioFmt.filesize
                isExact = isExact && audioFmt.exactSize
            } else if (videoFmt.kind == "video") {
                isExact = false
            }
        }

        val dur = media.durationSec
        val clipDur = clipDurOverride ?: getEffectiveClipDuration()
        val autoExact = isTrimmed && shouldAutoReencodeTrim(media, clipDur, videoFmt, videoFormat)
        val igAutoTranscode = media.platform == "instagram" && videoFormat == "mp4" &&
            videoFmt != null && isKnownNonH264Codec(videoFmt.vcodec) && (dur in 1L..120L)
        val cappedH264Bytes = { dSec: Long -> (((2600.0 + 128.0) * 1000.0) / 8.0) * dSec }
        if (totalBytes > 0L && isTrimmed && dur > 0L && clipDur > 0L) {
            val baseClipBytes = (totalBytes.toDouble() * clipDur.toDouble()) / dur.toDouble()
            // Auto Cut: frame-accurate only for short <=45s H.264 clips; instant -c copy for long/4K/AV1/VP9!
            totalBytes = if ((autoExact || igAutoTranscode) && videoFmt != null) {
                minOf(baseClipBytes * 1.12, cappedH264Bytes(clipDur)).roundToLong()
            } else {
                baseClipBytes.roundToLong()
            }
            isExact = false
        } else if (totalBytes > 0L && !isTrimmed && videoFmt != null && (preferH264 || igAutoTranscode) && isKnownNonH264Codec(videoFmt.vcodec) && dur > 0L) {
            totalBytes = minOf(totalBytes * 1.12, cappedH264Bytes(dur)).roundToLong()
            isExact = false
        }

        val expr = when {
            videoFmt != null && audioFmt != null ->
                "${videoFmt.formatId}+${audioFmt.formatId}/${videoFmt.formatId}+bestaudio[ext=m4a]/${videoFmt.formatId}+bestaudio/bestvideo$hf+bestaudio/best"
            videoFmt != null && videoFmt.kind == "video+audio" ->
                "${videoFmt.formatId}/bestvideo$hf+bestaudio/best$hf/best"
            preferH264 ->
                "bestvideo[vcodec^=avc][protocol=https]$hf+bestaudio[ext=m4a][protocol=https]/bestvideo[vcodec^=avc]$hf+bestaudio[ext=m4a]/bestvideo[ext=mp4]$hf+bestaudio[ext=m4a]/best$hf/best"
            else ->
                "bestvideo$hf+bestaudio/best$hf/best"
        }

        return ResolvedSelection(videoFmt, audioFmt, expr, totalBytes, isExact)
    }

    private fun pickBestVideoFormat(media: LoadedMedia): FormatInfo? = resolveSelectedVideo(media, isTrimmed = false).videoFmt

    private fun probeFormatExactSizeAsync(media: LoadedMedia, fmt: FormatInfo, extraAudioFmt: FormatInfo? = null) {
        val toProbe = listOfNotNull(fmt, extraAudioFmt).filter {
            !it.exactSize && it.url.startsWith("https") && "m3u8" !in it.protocol && it.url !in probedUrls
        }
        if (toProbe.isEmpty()) return
        toProbe.forEach { probedUrls.add(it.url) }
        sizeProbeJob?.cancel()
        sizeProbeJob = lifecycleScope.launch {
            val found = withContext(Dispatchers.IO) {
                toProbe.mapNotNull { f ->
                    val sz = MediaExtractors.headContentLength(f.url, f.httpHeaders, timeoutMs = 4500)
                    if (sz > 0L) f.formatId to sz else null
                }.toMap()
            }
            if (found.isNotEmpty() && currentMedia?.url == media.url) {
                val dur = currentMedia!!.durationSec
                val updated = currentMedia!!.formats.map { f ->
                    val sz = found[f.formatId]
                    if (sz != null) {
                        val calcTbr = if (dur > 0L) (sz * 8.0) / (dur * 1000.0) else f.tbr
                        f.copy(filesize = sz, exactSize = true, tbr = calcTbr)
                    } else f
                }
                currentMedia = currentMedia!!.copy(formats = updated)
                if (selectedMode == "raw") rebuildRawList()
                updateSummaryAndSize()
            }
        }
    }

    private fun estimateVideoSize(media: LoadedMedia?, clipDur: Long, totalDur: Long, isTrimmed: Boolean): Pair<Long, Boolean> {
        if (media == null) return 0L to false
        if (selectedVideoFormat == "gif") {
            return if (clipDur > 0L) (clipDur * gifFps * gifWidth * 65L) to false else 0L to false
        }
        val sel = resolveSelectedVideo(media, isTrimmed)
        if (sel.videoFmt != null && (!sel.videoFmt.exactSize || (sel.audioFmt != null && !sel.audioFmt.exactSize))) {
            probeFormatExactSizeAsync(media, sel.videoFmt, sel.audioFmt)
        }
        if (sel.totalBytes > 0L) {
            return sel.totalBytes to sel.isExact
        }
        if (clipDur <= 0L) return 0L to false
        val estKbps = if (media.platform in listOf("instagram", "facebook", "twitter")) {
            when (selectedVideoQuality.toIntOrNull() ?: 720) {
                1080 -> 1500.0; 720 -> 1100.0; 480 -> 700.0; else -> 500.0
            }
        } else {
            when (selectedVideoQuality.toIntOrNull() ?: 1080) {
                2160 -> 14000.0; 1440 -> 8000.0; 1080 -> 3800.0
                720 -> 2000.0; 480 -> 1000.0; 360 -> 600.0; else -> 350.0
            }
        }
        return (((estKbps * 1000.0) / 8.0) * clipDur).roundToLong() to false
    }

    // --- Fast Hybrid Download Engine ---

    private fun getOutputDir(): File {
        return File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "ClipFetch"
        ).apply { mkdirs() }
    }

    private fun scanSavedFiles(files: List<File>) {
        if (files.isEmpty()) return
        MediaScannerConnection.scanFile(
            this@MainActivity,
            files.map { it.absolutePath }.toTypedArray(),
            null,
            null
        )
    }

    private fun showDownloadProgress(dp: DownloadProgress, labelPrefix: String) {
        if (pauseFlag) return
        if (dp.percent >= 0) {
            dlProgressBar.isIndeterminate = false
            dlProgressBar.progress = dp.percent.coerceIn(0, 100)
            txtProgressStage.text = "$labelPrefix ${dp.percent}%"
        } else {
            dlProgressBar.isIndeterminate = true
            txtProgressStage.text = labelPrefix
        }
        if (dp.speedBps > 0) {
            txtProgressSpeed.text = "${formatBytes(dp.speedBps)}/s"
            txtProgressSpeed.visibility = View.VISIBLE
        } else {
            txtProgressSpeed.visibility = View.GONE
        }
        val bytesStr = when {
            dp.totalBytes > 0 -> "${formatBytes(dp.bytesDone)} / ${formatBytes(dp.totalBytes)}"
            dp.bytesDone > 0 -> formatBytes(dp.bytesDone)
            else -> ""
        }
        txtProgressStats.text = bytesStr
        txtProgressEta.text = if (dp.etaSec > 0) "ETA ${dp.etaSec}s" else ""
        val notifSpeed = if (dp.speedBps > 0) " · ${formatBytes(dp.speedBps)}/s" else ""
        updateDownloadNotif(
            title = activeTask?.media?.title ?: lastNotifTitle,
            statusText = "$labelPrefix${if (dp.percent >= 0) " ${dp.percent}%" else ""}$notifSpeed",
            percent = dp.percent,
            indeterminate = dp.percent < 0
        )
    }

    private fun startDownload() {
        val media = currentMedia ?: return
        val (startSec, endSec) = getActiveTrimRange()
        if (selectedMode != "photo" && startSec != null && endSec != null && endSec <= startSec) {
            showError("End time must be greater than start time.")
            return
        }
        val rawId = inputRawId.text.toString().trim()
        if (selectedMode == "raw" && rawId.isBlank()) {
            showError("Select a Format ID first.")
            return
        }
        if (selectedMode == "photo" && selectedPhotoIndices.isEmpty()) {
            showError("Select at least one photo to download.")
            return
        }
        showError(null)
        autoHideProgressJob?.cancel()

        val summaryLbl = txtSummary.text.toString()
        val task = DownloadTask(
            media = media,
            mode = selectedMode,
            videoFormat = selectedVideoFormat,
            videoQuality = selectedVideoQuality,
            audioFormat = selectedAudioFormat,
            audioBitrate = selectedAudioBitrate,
            photoFormat = selectedPhotoFormat,
            photoQuality = photoQuality,
            photoIndices = selectedPhotoIndices.sorted(),
            zipPhotos = switchZipPhotos.isChecked,
            compatH264 = switchCompatMp4.isChecked,
            accurateReencode = run {
                val clipD = if (startSec != null || endSec != null) {
                    val s0 = startSec ?: 0L
                    val e0 = endSec ?: media.durationSec
                    if (e0 > s0) e0 - s0 else media.durationSec
                } else 0L
                val sel0 = resolveSelectedVideo(media, isTrimmed = (startSec != null || endSec != null))
                shouldAutoReencodeTrim(media, clipD, sel0.videoFmt, selectedVideoFormat)
            },
            gifFps = gifFps,
            gifWidth = gifWidth,
            rawId = rawId,
            startSec = startSec,
            endSec = endSec,
            summaryLabel = summaryLbl
        )
        downloadQueue.add(task)
        progressCard.visibility = View.VISIBLE

        if (isQueueRunning || activeTask != null || ytDlpPausedForResume) {
            val pos = downloadQueue.count { it.status == QueueStatus.QUEUED }
            Toast.makeText(this, "Added to queue (#$pos)", Toast.LENGTH_SHORT).show()
            renderQueueUi()
            updateSummaryAndSize()
        } else {
            processNextInQueue()
        }
    }

    private fun processNextInQueue() {
        val next = downloadQueue.firstOrNull { it.status == QueueStatus.QUEUED }
        if (next == null) {
            isQueueRunning = false
            activeTask = null
            progressActionsRow.visibility = View.GONE
            renderQueueUi()
            updateSummaryAndSize()
            return
        }
        isQueueRunning = true
        executeTask(next, isResume = false)
    }

    private fun executeTask(task: DownloadTask, isResume: Boolean) {
        activeTask = task
        task.status = QueueStatus.DOWNLOADING
        progressCard.visibility = View.VISIBLE
        progressActionsRow.visibility = View.VISIBLE
        btnPauseResume.isEnabled = true
        btnCancel.isEnabled = true
        btnPauseResume.text = "Pause"
        renderQueueUi()
        updateSummaryAndSize()
        if (task.mode == "photo") executePhotoTask(task) else executeMediaTask(task, isResume)
    }

    private fun renderQueueUi() {
        val queuedCount = downloadQueue.count { it.status == QueueStatus.QUEUED }
        val doneCount = downloadQueue.count { it.status in listOf(QueueStatus.COMPLETED, QueueStatus.FAILED, QueueStatus.CANCELLED) }
        val activeCount = if (activeTask != null) 1 else 0
        // Keep Pause & Cancel buttons GUARANTEED visible whenever a task is active or paused!
        progressActionsRow.visibility = if (activeTask != null || ytDlpPausedForResume) View.VISIBLE else View.GONE
        txtQueueTitle.text = when {
            activeCount > 0 && queuedCount > 0 -> "Downloading · $queuedCount waiting"
            queuedCount > 0 -> "Downloads ($queuedCount waiting)"
            activeCount > 0 -> "Downloading…"
            doneCount > 0 -> "Downloads ($doneCount done)"
            else -> "Downloads"
        }
        btnClearQueueDone.visibility = if (doneCount > 0) View.VISIBLE else View.GONE

        // Render every queue item EXCEPT the currently active one (which uses the main progress bar above)
        val listItems = downloadQueue.filter { it.id != activeTask?.id }
        queueListContainer.removeAllViews()
        if (listItems.isEmpty()) {
            queueListContainer.visibility = View.GONE
            return
        }
        queueListContainer.visibility = View.VISIBLE
        val dm = resources.displayMetrics

        listItems.forEachIndexed { idx, item ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (6 * dm.density).toInt() }
                setPadding((10 * dm.density).toInt(), (8 * dm.density).toInt(), (8 * dm.density).toInt(), (8 * dm.density).toInt())
                background = GradientDrawable().apply {
                    cornerRadius = 9 * dm.density
                    setColor(ContextCompat.getColor(this@MainActivity, R.color.cf_input_bg))
                    setStroke((1 * dm.density).toInt(), ContextCompat.getColor(this@MainActivity, R.color.cf_input_border))
                }
            }

            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    rightMargin = (6 * dm.density).toInt()
                }
            }
            col.addView(TextView(this).apply {
                text = "${idx + 1}. ${item.media.title}"
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                textSize = 11.5f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.cf_text))
                setTypeface(typeface, android.graphics.Typeface.BOLD)
            })
            val sub = if (item.detail.isNotBlank()) "${item.summaryLabel} · ${item.detail}" else item.summaryLabel
            col.addView(TextView(this).apply {
                text = sub
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                textSize = 10f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.cf_text_soft))
            })
            row.addView(col)

            val (badgeTxt, badgeColor) = when (item.status) {
                QueueStatus.QUEUED -> "QUEUED" to "#F59E0B"
                QueueStatus.DOWNLOADING -> "ACTIVE" to "#3B82F6"
                QueueStatus.PAUSED -> "PAUSED" to "#F59E0B"
                QueueStatus.COMPLETED -> "SAVED" to "#22C55E"
                QueueStatus.FAILED -> "FAILED" to "#EF4444"
                QueueStatus.CANCELLED -> "CANCELLED" to "#9AA3B2"
            }
            row.addView(TextView(this).apply {
                text = badgeTxt
                textSize = 9.5f
                setTextColor(Color.parseColor(badgeColor))
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setPadding((7 * dm.density).toInt(), (3 * dm.density).toInt(), (7 * dm.density).toInt(), (3 * dm.density).toInt())
                background = GradientDrawable().apply {
                    cornerRadius = 6 * dm.density
                    setColor(Color.parseColor("#24FFFFFF"))
                }
            })

            if (item.status == QueueStatus.QUEUED) {
                row.addView(TextView(this).apply {
                    text = "✕"
                    textSize = 12f
                    setTextColor(Color.parseColor("#F87171"))
                    setPadding((8 * dm.density).toInt(), (4 * dm.density).toInt(), (4 * dm.density).toInt(), (4 * dm.density).toInt())
                    setOnClickListener {
                        downloadQueue.remove(item)
                        renderQueueUi()
                    }
                })
            }

            queueListContainer.addView(row)
        }
    }

    private fun executePhotoTask(task: DownloadTask) {
        val media = task.media
        val chosen = task.photoIndices.mapNotNull { media.photos.getOrNull(it) }
        if (chosen.isEmpty()) {
            task.status = QueueStatus.FAILED
            task.detail = "No photos selected"
            processNextInQueue()
            return
        }
        cancelFlag = false
        pauseFlag = false
        ytDlpPausedForResume = false
        pausedResumeMedia = null
        activeDownloadFile = null
        progressCard.visibility = View.VISIBLE
        progressActionsRow.visibility = View.VISIBLE
        btnPauseResume.text = "Pause"
        txtProgressSpeed.visibility = View.GONE
        dlProgressBar.isIndeterminate = false
        dlProgressBar.progress = 0
        txtProgressStage.text = "Downloading photos… 0/${chosen.size}"
        txtProgressStats.text = media.title
        txtProgressEta.text = ""
        txtProgressDetail.text = ""

        val outDir = getOutputDir()
        val safeStem = MediaExtractors.cleanTitle(media.title, media.author)
        val zipMultiple = chosen.size > 1 && task.zipPhotos
        val savedFiles = mutableListOf<File>()

        activeJob = lifecycleScope.launch {
            try {
                val resultText = withContext(Dispatchers.IO) {
                    val zipFile = if (zipMultiple) File(outDir, "$safeStem (${chosen.size} photos) By ClipFetch.zip") else null
                    val zos = zipFile?.let { ZipOutputStream(FileOutputStream(it)) }
                    try {
                        chosen.forEachIndexed { idx, item ->
                            while (pauseFlag && !cancelFlag) Thread.sleep(120L)
                            if (cancelFlag) throw InterruptedException("Cancelled")
                            val rawBytes = downloadBytes(item.url)
                            val (finalBytes, ext) = convertImageBytes(rawBytes, item.ext, task.photoFormat, task.photoQuality)
                            val entryName = if (chosen.size == 1) "$safeStem By ClipFetch.$ext"
                            else String.format(Locale.US, "%s - %02d By ClipFetch.%s", safeStem, idx + 1, ext)
                            if (zos != null) {
                                zos.putNextEntry(ZipEntry(entryName))
                                zos.write(finalBytes)
                                zos.closeEntry()
                            } else {
                                val outFile = File(outDir, entryName)
                                FileOutputStream(outFile).use { it.write(finalBytes) }
                                savedFiles.add(outFile)
                            }
                            val pct = (((idx + 1).toFloat() / chosen.size.toFloat()) * 100f).toInt()
                            withContext(Dispatchers.Main) {
                                dlProgressBar.progress = pct
                                txtProgressStage.text = "Downloading photos… ${idx + 1}/${chosen.size}"
                                txtProgressDetail.text = entryName
                            }
                        }
                    } finally {
                        zos?.close()
                    }
                    if (zipFile != null) {
                        savedFiles.add(zipFile)
                        zipFile.name
                    } else "${savedFiles.size} photo(s) saved"
                }

                scanSavedFiles(savedFiles)
                refreshHistory()
                task.status = QueueStatus.COMPLETED
                task.savedName = resultText
                task.detail = resultText
                dlProgressBar.progress = 100
                txtProgressStage.text = "Saved to Downloads/ClipFetch!"
                txtProgressSpeed.visibility = View.GONE
                txtProgressStats.text = "100% Complete"
                txtProgressEta.text = ""
                txtProgressDetail.text = resultText
                finishDownloadNotif(task.media.title, resultText, isSuccess = true)
                Toast.makeText(this@MainActivity, "Saved: $resultText", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                val isStillMine = (activeTask?.id == task.id)
                if (isStillMine && !cancelFlag) {
                    task.status = QueueStatus.FAILED
                    task.detail = e.message ?: "Unknown error"
                    txtProgressStage.text = "Photo download failed"
                    txtProgressSpeed.visibility = View.GONE
                    txtProgressDetail.text = task.detail
                    dlProgressBar.progress = 0
                    finishDownloadNotif(task.media.title, task.detail, isSuccess = false)
                } else if (task.status == QueueStatus.DOWNLOADING) {
                    task.status = QueueStatus.CANCELLED
                }
            } finally {
                // CRITICAL: Never let a cancelled old task clear the NEW active queued task's buttons or state!
                if (activeTask?.id == task.id) {
                    val wasCancelled = cancelFlag
                    activeJob = null
                    activeTask = null
                    if (!wasCancelled) processNextInQueue()
                    else renderQueueUi()
                }
            }
        }
    }

    private fun downloadBytes(url: String): ByteArray {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.requestMethod = "GET"
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 12000
        conn.readTimeout = 20000
        conn.setRequestProperty("User-Agent", MediaExtractors.UA)
        return try {
            val code = conn.responseCode
            if (code !in 200..299) throw IllegalStateException("HTTP $code downloading photo")
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
    }

    private fun convertImageBytes(raw: ByteArray, origExt: String, targetFmt: String, q: Int = photoQuality): Pair<ByteArray, String> {
        if (targetFmt == "original") return raw to origExt.ifBlank { "jpg" }
        val bmp = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return raw to origExt.ifBlank { "jpg" }
        val baos = ByteArrayOutputStream()
        val (fmt, ext) = when (targetFmt) {
            "png" -> Bitmap.CompressFormat.PNG to "png"
            "webp" -> {
                val webpFmt = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY
                else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
                webpFmt to "webp"
            }
            else -> Bitmap.CompressFormat.JPEG to "jpg"
        }
        bmp.compress(fmt, q.coerceIn(50, 100), baos)
        bmp.recycle()
        return baos.toByteArray() to ext
    }

    private fun findDirectFastCandidate(task: DownloadTask, isTrimmed: Boolean): FormatInfo? {
        val media = task.media
        if (isTrimmed || media.platform == "spotify") return null
        return when (task.mode) {
            "raw" -> {
                if ("+" in task.rawId) null
                else media.formats.firstOrNull {
                    it.formatId == task.rawId && it.url.startsWith("https") && "m3u8" !in it.protocol && "dash" !in it.protocol
                }
            }
            "audio" -> {
                if (task.audioBitrate == "source" && task.audioFormat in listOf("m4a", "opus")) {
                    media.formats.firstOrNull {
                        it.kind == "audio" && it.ext == task.audioFormat && it.url.startsWith("https") && "m3u8" !in it.protocol
                    }
                } else null
            }
            "video" -> {
                if (task.videoFormat != "mp4") return null
                val sel = resolveSelectedVideo(
                    media = media,
                    isTrimmed = false,
                    videoFormat = task.videoFormat,
                    videoQuality = task.videoQuality,
                    compatH264 = task.compatH264,
                    accurateReencode = task.accurateReencode
                )
                val best = sel.videoFmt ?: return null
                if (best.kind == "video+audio" &&
                    best.ext == "mp4" &&
                    best.url.startsWith("https") &&
                    "m3u8" !in best.protocol &&
                    "dash" !in best.protocol
                ) best else null
            }
            else -> null
        }
    }

    private fun executeMediaTask(task: DownloadTask, isResume: Boolean = false) {
        val media = task.media
        val startSec = task.startSec
        val endSec = task.endSec
        val isTrimmed = startSec != null || endSec != null
        val clipDur = run {
            val s = startSec ?: 0L
            val e = endSec ?: media.durationSec
            if (e > s) e - s else media.durationSec
        }
        val rawId = task.rawId

        cancelFlag = false
        pauseFlag = false
        ytDlpPausedForResume = false
        pausedResumeMedia = null
        activeDownloadFile = null
        progressCard.visibility = View.VISIBLE
        progressActionsRow.visibility = View.VISIBLE
        btnPauseResume.text = "Pause"
        txtProgressSpeed.visibility = View.GONE
        if (!isResume) {
            dlProgressBar.isIndeterminate = true
            dlProgressBar.progress = 0
        }
        txtProgressStage.text = if (isResume) "Resuming download…" else "Preparing fast download…"
        txtProgressStats.text = media.title
        txtProgressEta.text = ""
        txtProgressDetail.text = task.summaryLabel
        updateDownloadNotif(
            title = media.title,
            statusText = if (isResume) "Resuming download…" else "Preparing download…",
            percent = 0,
            indeterminate = true,
            force = true
        )

        val outDir = getOutputDir()
        val finalStem = if (isResume && task.activeStem.isNotBlank()) {
            // CRITICAL: Reuse exact same filename stem on Resume so yt-dlp continues the existing .part file!
            task.activeStem
        } else {
            val safeStem = MediaExtractors.cleanTitle(media.title, media.author)
            val qTag = when {
                task.mode == "raw" -> " ($rawId)"
                task.mode == "video" && task.videoQuality != "best" ->
                    " (${if (task.videoQuality == "2160") "4K" else "${task.videoQuality}p"})"
                else -> ""
            }
            val trimTag = if (isTrimmed) " [${startSec ?: 0}-${endSec ?: "end"}]" else ""
            val baseStem = "$safeStem$qTag$trimTag"
            val existingMatches = outDir.listFiles()?.count {
                it.isFile && it.name.startsWith(baseStem) && it.name.contains(" By ClipFetch.")
            } ?: 0
            val uniqueSuffix = if (existingMatches > 0) " (${existingMatches + 1})" else ""
            "$baseStem$uniqueSuffix By ClipFetch".also { task.activeStem = it }
        }
        val outTemplate = "${outDir.absolutePath}/$finalStem.%(ext)s"
        ClipFetchApp.appendLog("DL", "${if (isResume) "RESUME" else "START"} ${task.summaryLabel} -> $finalStem")

        val pid = UUID.randomUUID().toString()
        activeProcessId = pid
        val beforeSnapshot = outDir.listFiles()?.associate { it.name to (it.length() to it.lastModified()) } ?: emptyMap()

        activeJob = lifecycleScope.launch {
            try {
                val finalSavedName = withContext(Dispatchers.IO) {
                    val allowDirectYt = media.platform != "youtube"
                    val needH264 = task.mode == "video" && task.videoFormat == "mp4" &&
                        (task.compatH264 || (media.platform == "instagram" && media.durationSec in 1L..120L))
                    val fastFmt = if (!isResume && allowDirectYt) findDirectFastCandidate(task, isTrimmed) else null
                    if (fastFmt != null) {
                        val dest = File(outDir, "$finalStem.${fastFmt.ext.ifBlank { "mp4" }}")
                        val needsTranscode = needH264 && isKnownNonH264Codec(fastFmt.vcodec)
                        val dlTarget = if (needsTranscode) File(cacheDir, "cf_raw_${UUID.randomUUID().toString().take(8)}.mp4") else dest
                        activeDownloadFile = dlTarget
                        withContext(Dispatchers.Main) {
                            txtProgressStage.text = "Downloading…"
                            txtProgressDetail.text = dest.name
                        }
                        val ok = FastDownloader.downloadDirect(
                            url = fastFmt.url,
                            destFile = dlTarget,
                            headers = fastFmt.httpHeaders,
                            knownTotalBytes = fastFmt.filesize,
                            isCancelled = { cancelFlag },
                            isPaused = { pauseFlag },
                            onProgress = { dp ->
                                runOnUiThread {
                                    if (!cancelFlag && !pauseFlag) showDownloadProgress(dp, "Downloading…")
                                }
                            }
                        )
                        if (cancelFlag) {
                            if (needsTranscode) dlTarget.delete()
                            throw InterruptedException("Cancelled")
                        }
                        if (ok && dlTarget.exists() && dlTarget.length() > 0L) {
                            if (needsTranscode) {
                                withContext(Dispatchers.Main) {
                                    dlProgressBar.isIndeterminate = false
                                    dlProgressBar.progress = 0
                                    txtProgressStage.text = "Converting to H.264…"
                                    txtProgressSpeed.visibility = View.GONE
                                }
                                val tcOk = FastFFmpeg.transcodeToH264(
                                    context = this@MainActivity,
                                    inputFile = dlTarget,
                                    outputFile = dest,
                                    totalDurSec = media.durationSec,
                                    onProcessCreated = { activeFfmpegProcess = it },
                                    isCancelled = { cancelFlag },
                                    onProgress = { pct, spd ->
                                        runOnUiThread {
                                            if (!cancelFlag && pct >= 0) {
                                                dlProgressBar.progress = pct
                                                txtProgressStage.text = "Converting to H.264… $pct%"
                                                if (spd.isNotBlank()) {
                                                    txtProgressSpeed.text = spd
                                                    txtProgressSpeed.visibility = View.VISIBLE
                                                }
                                            }
                                        }
                                    }
                                )
                                activeFfmpegProcess = null
                                dlTarget.delete()
                                if (cancelFlag) { dest.delete(); throw InterruptedException("Cancelled") }
                                if (tcOk) return@withContext dest.name
                            } else {
                                return@withContext dest.name
                            }
                        }
                    }

                    // FAST PATH B (non-YouTube split streams only): parallel 4x Range + direct libffmpeg mux
                    if (!isResume && !isTrimmed && allowDirectYt && task.mode == "video" && task.videoFormat in listOf("mp4", "mkv", "webm", "mov")) {
                        val sel = resolveSelectedVideo(
                            media = media,
                            isTrimmed = false,
                            videoFormat = task.videoFormat,
                            videoQuality = task.videoQuality,
                            compatH264 = task.compatH264,
                            accurateReencode = task.accurateReencode,
                            clipDurOverride = clipDur
                        )
                        val vf = sel.videoFmt
                        val af = sel.audioFmt
                        if (vf != null && af != null && vf.url.startsWith("https") && af.url.startsWith("https") &&
                            "m3u8" !in vf.protocol && "m3u8" !in af.protocol
                        ) {
                            val uid = UUID.randomUUID().toString().take(8)
                            val tmpV = File(cacheDir, "cf_v_$uid.${vf.ext.ifBlank { "mp4" }}")
                            val tmpA = File(cacheDir, "cf_a_$uid.${af.ext.ifBlank { "m4a" }}")
                            val dest = File(outDir, "$finalStem.${task.videoFormat}")
                            activeDownloadFile = dest
                            val totalExpected = (vf.filesize + af.filesize).coerceAtLeast(1L)
                            val vDone = AtomicLong(0L)
                            val aDone = AtomicLong(0L)
                            val t0 = System.currentTimeMillis()
                            withContext(Dispatchers.Main) {
                                txtProgressStage.text = "Fast downloading…"
                                txtProgressDetail.text = dest.name
                            }
                            var vOk = false
                            var aOk = false
                            val aThread = Thread {
                                aOk = FastDownloader.downloadDirect(
                                    url = af.url,
                                    destFile = tmpA,
                                    headers = af.httpHeaders,
                                    knownTotalBytes = af.filesize,
                                    isCancelled = { cancelFlag },
                                    isPaused = { pauseFlag },
                                    onProgress = { dp -> aDone.set(dp.bytesDone) }
                                )
                            }
                            aThread.start()
                            vOk = FastDownloader.downloadDirect(
                                url = vf.url,
                                destFile = tmpV,
                                headers = vf.httpHeaders,
                                knownTotalBytes = vf.filesize,
                                isCancelled = { cancelFlag },
                                isPaused = { pauseFlag },
                                onProgress = { dp ->
                                    vDone.set(dp.bytesDone)
                                    val combined = vDone.get() + aDone.get()
                                    val elapsed = ((System.currentTimeMillis() - t0) / 1000.0).coerceAtLeast(0.15)
                                    val spd = (combined / elapsed).toLong()
                                    val pct = ((combined * 100L) / totalExpected).toInt().coerceIn(0, 99)
                                    val eta = if (totalExpected > combined && spd > 0L) (totalExpected - combined) / spd else 0L
                                    runOnUiThread {
                                        if (!cancelFlag && !pauseFlag) {
                                            showDownloadProgress(DownloadProgress(pct, combined, totalExpected, spd, eta), "Downloading…")
                                        }
                                    }
                                }
                            )
                            aThread.join()
                            if (cancelFlag) {
                                tmpV.delete(); tmpA.delete()
                                throw InterruptedException("Cancelled")
                            }
                            if (vOk && aOk) {
                                val needsTranscode = needH264 && isKnownNonH264Codec(vf.vcodec)
                                withContext(Dispatchers.Main) {
                                    dlProgressBar.isIndeterminate = true
                                    txtProgressStage.text = if (needsTranscode) "Converting to H.264…" else "Merging video & audio…"
                                    txtProgressSpeed.visibility = View.GONE
                                    txtProgressEta.text = ""
                                }
                                val okFinal = if (needsTranscode) {
                                    val tmpMux = File(cacheDir, "cf_mux_$uid.mp4")
                                    val mOk = FastFFmpeg.muxFiles(this@MainActivity, tmpV, tmpA, tmpMux, { activeFfmpegProcess = it }, { cancelFlag })
                                    val tcOk = mOk && FastFFmpeg.transcodeToH264(this@MainActivity, tmpMux, dest, media.durationSec, { activeFfmpegProcess = it }, { cancelFlag })
                                    tmpMux.delete()
                                    tcOk
                                } else {
                                    FastFFmpeg.muxFiles(
                                        context = this@MainActivity,
                                        videoFile = tmpV,
                                        audioFile = tmpA,
                                        outputFile = dest,
                                        onProcessCreated = { activeFfmpegProcess = it },
                                        isCancelled = { cancelFlag }
                                    )
                                }
                                activeFfmpegProcess = null
                                tmpV.delete(); tmpA.delete()
                                if (cancelFlag) { dest.delete(); throw InterruptedException("Cancelled") }
                                if (okFinal) return@withContext dest.name
                            } else {
                                tmpV.delete(); tmpA.delete()
                            }
                        }
                    }

                    // FAST PATH C (non-YouTube direct HTTPS seek): instant trim without Python!
                    if (!isResume && isTrimmed && allowDirectYt && task.mode == "video" && task.videoFormat in listOf("mp4", "mkv", "webm", "mov")) {
                        val sel = resolveSelectedVideo(
                            media = media,
                            isTrimmed = true,
                            videoFormat = task.videoFormat,
                            videoQuality = task.videoQuality,
                            compatH264 = task.compatH264,
                            accurateReencode = task.accurateReencode,
                            clipDurOverride = clipDur
                        )
                        val vf = sel.videoFmt
                        val af = sel.audioFmt
                        if (vf != null && vf.url.startsWith("https") && "m3u8" !in vf.protocol &&
                            (af == null || (af.url.startsWith("https") && "m3u8" !in af.protocol))
                        ) {
                            val dest = File(outDir, "$finalStem.${task.videoFormat}")
                            activeDownloadFile = dest
                            val forceReencode = task.accurateReencode

                            withContext(Dispatchers.Main) {
                                dlProgressBar.isIndeterminate = false
                                dlProgressBar.progress = 0
                                txtProgressStage.text = if (forceReencode) "Cutting clip (H.264)…" else "Instant trimming…"
                                txtProgressDetail.text = dest.name
                            }
                            val trimOk = FastFFmpeg.trimDirect(
                                context = this@MainActivity,
                                videoUrl = vf.url,
                                audioUrl = af?.url,
                                headers = vf.httpHeaders,
                                startSec = startSec,
                                endSec = endSec,
                                totalDurSec = media.durationSec,
                                outputFile = dest,
                                accurateReencode = forceReencode,
                                onProcessCreated = { activeFfmpegProcess = it },
                                isCancelled = { cancelFlag },
                                onProgress = { pct, spd ->
                                    runOnUiThread {
                                        if (!cancelFlag) {
                                            if (pct >= 0) {
                                                dlProgressBar.isIndeterminate = false
                                                dlProgressBar.progress = pct
                                                txtProgressStage.text = "Trimming… $pct%"
                                            }
                                            if (spd.isNotBlank()) {
                                                txtProgressSpeed.text = spd
                                                txtProgressSpeed.visibility = View.VISIBLE
                                            }
                                        }
                                    }
                                }
                            )
                            activeFfmpegProcess = null
                            if (cancelFlag) { dest.delete(); throw InterruptedException("Cancelled") }
                            if (trimOk) return@withContext dest.name
                            dest.delete()
                        }
                    }

                    // FULL ENGINE PATH: yt-dlp + FFmpeg (with QuickJS bypass + Universal H.264/AAC across ALL platforms!)
                    fun buildDownloadRequest(): YoutubeDLRequest = YoutubeDLRequest(media.targetUrl).apply {
                        if (isResume) {
                            // CRITICAL: --continue + --no-overwrites keeps existing .part bytes and resumes accurately!
                            addOption("--continue")
                            addOption("--no-overwrites")
                        } else {
                            addOption("--no-continue")
                            addOption("--force-overwrites")
                        }
                        addOption("--newline")
                        addOption("--no-mtime")
                        addOption("--no-playlist")
                        addOption("--no-check-certificates")
                        addOption("--socket-timeout", "20")
                        addOption("--retries", "5")
                        addOption("--fragment-retries", "10")
                        addOption("--file-access-retries", "3")
                        addOption("--retry-sleep", "linear=1::2")
                        addOption("--concurrent-fragments", "6")
                        addOption("--buffer-size", "16M")
                        addOption("--http-chunk-size", "10M")
                        if (media.platform == "youtube") {
                            addOption("--no-js-runtimes")
                            addOption("--extractor-args", "youtube:skip=hls,dash,translated_subs")
                        }
                        addOption("-o", outTemplate)

                        when (task.mode) {
                            "raw" -> {
                                addOption("-f", rawId)
                            }
                            "audio" -> {
                                addOption("-f", "bestaudio[ext=m4a][protocol=https]/bestaudio[vcodec=none]/bestaudio/best")
                                if (!(task.audioBitrate == "source" && task.audioFormat in listOf("m4a", "opus"))) {
                                    addOption("-x")
                                    addOption("--audio-format", task.audioFormat)
                                    if (task.audioFormat !in listOf("wav", "flac") && task.audioBitrate != "source") {
                                        addOption("--audio-quality", "${task.audioBitrate}K")
                                    }
                                }
                                if (media.platform == "spotify" || task.audioFormat in listOf("mp3", "m4a", "opus", "flac", "ogg")) {
                                    addOption("--embed-metadata")
                                    addOption("--embed-thumbnail")
                                }
                            }
                            else -> {
                                val resolved = resolveSelectedVideo(
                                    media = media,
                                    isTrimmed = isTrimmed,
                                    videoFormat = task.videoFormat,
                                    videoQuality = task.videoQuality,
                                    compatH264 = task.compatH264,
                                    accurateReencode = task.accurateReencode,
                                    clipDurOverride = clipDur
                                )
                                addOption("-f", resolved.ytDlpExpr)
                                if (task.videoFormat == "mp4" && task.compatH264) {
                                    // Enforce smooth mobile-playable H.264 / AAC across ALL platforms (YT, IG, FB, X!)
                                    addOption("-S", "vcodec:h264,res,acodec:m4a")
                                }
                                if (task.videoFormat == "gif") {
                                    addOption("--recode-video", "gif")
                                    addOption("--postprocessor-args", "VideoConvertor:-vf fps=${task.gifFps},scale=${task.gifWidth}:-1:flags=lanczos -loop 0")
                                } else {
                                    addOption("--merge-output-format", task.videoFormat)
                                    if (task.videoFormat in listOf("mp4", "mov")) {
                                        addOption("--postprocessor-args", "Merger:-movflags +faststart")
                                    }
                                }
                            }
                        }

                        if (isTrimmed) {
                            val s = startSec?.toString() ?: "0"
                            val e = endSec?.toString() ?: "inf"
                            addOption("--download-sections", "*$s-$e")
                            addOption("--downloader-args", "ffmpeg_i:-reconnect 1 -reconnect_streamed 1 -reconnect_delay_max 5")
                            if (task.mode == "audio") {
                                addOption("--downloader-args", "ffmpeg_o:-threads 0")
                            } else if (task.accurateReencode) {
                                // Smart Auto Cut decided frame-accurate re-encode is fast for this short <=45s H.264 clip!
                                addOption("--force-keyframes-at-cuts")
                                addOption("--downloader-args", "ffmpeg_o:-c:v libx264 -preset superfast -crf 25 -maxrate 2600k -bufsize 5200k -profile:v main -level 4.1 -pix_fmt yuv420p -threads 0 -c:a aac -b:a 128k -movflags +faststart")
                            } else {
                                // Smart Auto Cut chose instant stream-copy (-c copy) for long / 4K / AV1 / VP9 clips!
                                addOption("--downloader-args", "ffmpeg_o:-c copy -avoid_negative_ts make_zero -movflags +faststart")
                            }
                        }
                    }

                    val speedRegex = Regex("""at\s+([0-9.]+[KMG]i?B/s)""")
                    val ofRegex = Regex("""of\s+~?\s*([0-9.]+[KMG]i?B)""")
                    val pctRegex = Regex("""\[download\]\s+(\d+(?:\.\d+)?)%""")
                    val ffTimeRegex = Regex("""time=(\d+):(\d+):(\d+(?:\.\d+)?)""")
                    val ffSpeedRegex = Regex("""speed=\s*([\d.]+x)""")
                    val ffSizeRegex = Regex("""size=\s*(\d+[kMG]?i?B)""")
                    var lastLogError = ""
                    ClipFetchApp.executeYtDlpFast(
                        requestBuilder = { buildDownloadRequest() },
                        processId = pid,
                        // Never trigger slow ~85s QuickJS fallback mid-download on large YT files or trimmed clips!
                        allowQuickJsFallback = false,
                        isCancelled = { cancelFlag }
                    ) { progress, eta, line ->
                        android.util.Log.i("ClipFetchYT", line.take(240))
                        if (!line.startsWith("[download]   ") || line.contains("100%") || line.contains("Resuming")) {
                            ClipFetchApp.appendLog("yt-dlp", line)
                        }
                        if (line.contains("ERROR:", ignoreCase = true)) lastLogError = line.take(180)
                        runOnUiThread {
                            if (cancelFlag || ytDlpPausedForResume) return@runOnUiThread
                            val low = line.lowercase(Locale.US)
                            val ffTimeMatch = ffTimeRegex.find(line)
                            val ffPct = if (ffTimeMatch != null && clipDur > 0L) {
                                val hh = ffTimeMatch.groupValues[1].toLongOrNull() ?: 0L
                                val mm = ffTimeMatch.groupValues[2].toLongOrNull() ?: 0L
                                val ss = ffTimeMatch.groupValues[3].toDoubleOrNull() ?: 0.0
                                val curSec = hh * 3600.0 + mm * 60.0 + ss
                                ((curSec / clipDur.toDouble()) * 100.0).toInt().coerceIn(0, 99)
                            } else -1
                            val parsedPct = pctRegex.find(line)?.groupValues?.get(1)?.toFloatOrNull()
                            val displayPct = when {
                                ffPct >= 0 -> ffPct
                                parsedPct != null -> parsedPct.toInt().coerceIn(0, 100)
                                progress >= 0f -> progress.toInt().coerceIn(0, 100)
                                else -> -1
                            }
                            if ("merger" in low || "merging formats" in low || "extractaudio" in low || "videoconvertor" in low) {
                                dlProgressBar.isIndeterminate = true
                                txtProgressStage.text = "Merging & saving…"
                                txtProgressSpeed.visibility = View.GONE
                                updateDownloadNotif(media.title, "Merging & saving…", 99, indeterminate = true)
                            } else if (ffTimeMatch != null && displayPct >= 0) {
                                smoothProgressTo(displayPct)
                                txtProgressStage.text = if (isTrimmed) "Trimming… $displayPct%" else "Saving… $displayPct%"
                                val ffSpd = ffSpeedRegex.find(line)?.groupValues?.get(1).orEmpty()
                                if (ffSpd.isNotBlank()) {
                                    txtProgressSpeed.text = ffSpd
                                    txtProgressSpeed.visibility = View.VISIBLE
                                }
                                ffSizeRegex.find(line)?.groupValues?.get(1)?.let { sz ->
                                    txtProgressStats.text = "Saved $sz"
                                }
                                updateDownloadNotif(
                                    media.title,
                                    "${if (isTrimmed) "Trimming…" else "Saving…"} $displayPct%${if (ffSpd.isNotBlank()) " · $ffSpd" else ""}",
                                    displayPct,
                                    indeterminate = false
                                )
                            } else if (displayPct >= 0) {
                                smoothProgressTo(displayPct)
                                txtProgressStage.text = if (isTrimmed) "Trimming… $displayPct%"
                                else "Downloading… $displayPct%"
                                val spdTxt = speedRegex.find(line)?.groupValues?.get(1).orEmpty()
                                updateDownloadNotif(
                                    media.title,
                                    "${if (isTrimmed) "Trimming…" else "Downloading…"} $displayPct%${if (spdTxt.isNotBlank()) " · $spdTxt" else ""}",
                                    displayPct,
                                    indeterminate = false
                                )
                            } else if ("[youtube]" in low || "downloading webpage" in low || "downloading ios" in low || "downloading android" in low) {
                                txtProgressStage.text = "Fetching stream info…"
                            } else if ("input #0" in low || "opening '" in low || "[download] destination:" in low) {
                                txtProgressStage.text = if (isTrimmed) "Connecting to video stream…" else "Starting download…"
                            }
                            val spd = speedRegex.find(line)?.groupValues?.get(1).orEmpty()
                            val tot = ofRegex.find(line)?.groupValues?.get(1).orEmpty()
                            if (spd.isNotBlank()) {
                                txtProgressSpeed.text = spd
                                txtProgressSpeed.visibility = View.VISIBLE
                            }
                            if (tot.isNotBlank()) txtProgressStats.text = "Total $tot"
                            txtProgressEta.text = if (eta > 0) "ETA ${eta}s" else ""
                            if (!low.startsWith("warning:")) txtProgressDetail.text = line.take(110)
                        }
                    }

                    // STRICT VERIFICATION: Never show "Saved!" unless a new/updated non-empty file actually exists on disk!
                    val afterFiles = outDir.listFiles()?.filter { it.isFile && it.length() > 0L && !it.name.endsWith(".part") && !it.name.endsWith(".ytdl") }.orEmpty()
                    val createdOrUpdated = afterFiles.filter { f ->
                        val prev = beforeSnapshot[f.name]
                        prev == null || prev.first != f.length() || prev.second != f.lastModified()
                    }.maxByOrNull { it.lastModified() }

                    if (createdOrUpdated == null) {
                        throw IllegalStateException(lastLogError.ifBlank { "File was not saved to Downloads/ClipFetch/." })
                    }
                    createdOrUpdated.name
                }

                val files = outDir.listFiles()?.toList().orEmpty()
                if (isAutoCleanTempEnabled()) {
                    cleanTempPartFiles(task.activeStem)
                }
                scanSavedFiles(files)
                refreshHistory()
                ClipFetchApp.appendLog("DL", "SAVED: $finalSavedName")

                task.status = QueueStatus.COMPLETED
                task.savedName = finalSavedName
                task.detail = finalSavedName
                dlProgressBar.isIndeterminate = false
                dlProgressBar.progress = 100
                txtProgressStage.text = "Saved to Downloads/ClipFetch!"
                txtProgressSpeed.visibility = View.GONE
                txtProgressStats.text = "100% Complete"
                txtProgressEta.text = ""
                txtProgressDetail.text = finalSavedName
                finishDownloadNotif(media.title, finalSavedName, isSuccess = true)
                Toast.makeText(this@MainActivity, "Saved: $finalSavedName", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                val isStillMine = (activeTask?.id == task.id)
                if (isStillMine && !cancelFlag && !ytDlpPausedForResume && activeProcessId != null) {
                    task.status = QueueStatus.FAILED
                    task.detail = e.message ?: "Unknown error"
                    dlProgressBar.isIndeterminate = false
                    dlProgressBar.progress = 0
                    txtProgressStage.text = "Download failed"
                    txtProgressSpeed.visibility = View.GONE
                    txtProgressStats.text = ""
                    txtProgressEta.text = ""
                    txtProgressDetail.text = task.detail
                    finishDownloadNotif(media.title, task.detail, isSuccess = false)
                }
            } finally {
                // CRITICAL: Guard with task ID so cancelling task #1 NEVER wipes task #2's Pause/Cancel buttons!
                if (activeTask?.id == task.id) {
                    val wasPaused = ytDlpPausedForResume
                    val wasCancelled = cancelFlag
                    activeDownloadFile = null
                    activeProcessId = null
                    activeJob = null
                    if (!wasPaused) {
                        activeTask = null
                        if (!wasCancelled) processNextInQueue()
                        else {
                            renderQueueUi()
                            updateSummaryAndSize()
                        }
                    } else {
                        renderQueueUi()
                        updateSummaryAndSize()
                    }
                }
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

    private fun showSettingsDialog() {
        val dlg = Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
        dlg.setContentView(R.layout.dialog_settings)
        dlg.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dlg.window?.setWindowAnimations(R.style.ClipFetchDialogAnim)
        val dlgRoot = dlg.findViewById<View>(R.id.btnCloseSettings).parent.parent as View

        val prefs = getPrefs()
        val btnClose = dlg.findViewById<ImageButton>(R.id.btnCloseSettings)
        val btnThemeLight = dlg.findViewById<TextView>(R.id.setThemeLight)
        val btnThemeDark = dlg.findViewById<TextView>(R.id.setThemeDark)
        val txtThemeTitle = dlg.findViewById<TextView>(R.id.setThemeTitle)
        val txtThemeSub = dlg.findViewById<TextView>(R.id.setThemeSub)
        val swH264 = dlg.findViewById<SwitchMaterial>(R.id.setSwitchH264)
        val swAutoLoad = dlg.findViewById<SwitchMaterial>(R.id.setSwitchAutoLoad)
        val swAutoClean = dlg.findViewById<SwitchMaterial>(R.id.setSwitchAutoClean)
        val txtStorage = dlg.findViewById<TextView>(R.id.setTxtStorage)
        val btnCleanTemp = dlg.findViewById<MaterialButton>(R.id.setBtnCleanTemp)
        val btnUpdateEngine = dlg.findViewById<MaterialButton>(R.id.setBtnUpdateEngine)
        val btnViewLogs = dlg.findViewById<MaterialButton>(R.id.setBtnViewLogs)
        val txtVer = dlg.findViewById<TextView>(R.id.setTxtVersion)
        val btnLicense = dlg.findViewById<MaterialButton>(R.id.setBtnLicense)

        txtVer.text = "ClipFetch v${BuildConfig.VERSION_NAME}"

        fun renderThemeSelector(isDark: Boolean) {
            val p = themePalette(isDark)
            txtThemeTitle.text = if (isDark) "Dark theme" else "Light theme"
            txtThemeSub.text = if (isDark) "Sleek obsidian dark mode is active." else "Clean classic light mode is active."
            btnThemeLight.background = if (!isDark) makeRoundedBg(p.accent, null, 8f) else null
            btnThemeLight.setTextColor(if (!isDark) Color.WHITE else p.textSoft)
            btnThemeDark.background = if (isDark) makeRoundedBg(p.accent, null, 8f) else null
            btnThemeDark.setTextColor(if (isDark) Color.WHITE else p.textSoft)
            recolorDialogRecursive(dlgRoot, p)
            dlgRoot.setBackgroundColor(p.bg)
            (dlgRoot as? ViewGroup)?.getChildAt(0)?.setBackgroundColor(p.surface)
            dlg.window?.let { w ->
                w.statusBarColor = p.surface
                w.navigationBarColor = p.bg
                androidx.core.view.WindowInsetsControllerCompat(w, w.decorView).apply {
                    isAppearanceLightStatusBars = !p.isDark
                    isAppearanceLightNavigationBars = !p.isDark
                }
            }
        }

        val initialDark = prefs.getBoolean("dark_theme", true)
        renderThemeSelector(initialDark)
        swH264.isChecked = prefs.getBoolean("default_h264", false)
        swAutoLoad.isChecked = prefs.getBoolean("auto_load", true)
        swAutoClean.isChecked = prefs.getBoolean("auto_clean_temp", true)

        fun updateStorageText() {
            val all = getOutputDir().listFiles()?.filter { it.isFile }.orEmpty()
            val temps = all.count { it.name.endsWith(".part") || it.name.endsWith(".ytdl") || it.name.endsWith(".temp") }
            val totalB = all.sumOf { it.length() }
            txtStorage.text = "Folder: Downloads/ClipFetch/ · ${all.size} files (${formatBytes(totalB)})${if (temps > 0) " · $temps temp" else ""}"
        }
        updateStorageText()

        fun chooseTheme(dark: Boolean) {
            if (prefs.getBoolean("dark_theme", true) == dark) return
            prefs.edit().putBoolean("dark_theme", dark).commit()
            ClipFetchApp.appendLog("Settings", "Theme switched to ${if (dark) "Dark" else "Light"} (in-place)")
            applyThemeInPlace(dark, dlgRoot)
            renderThemeSelector(dark)
        }
        btnThemeLight.setOnClickListener { chooseTheme(false) }
        btnThemeDark.setOnClickListener { chooseTheme(true) }
        swH264.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("default_h264", checked).apply()
            switchCompatMp4.isChecked = checked
            updateSummaryAndSize()
        }
        swAutoLoad.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("auto_load", checked).apply()
        }
        swAutoClean.setOnCheckedChangeListener { _, checked ->
            prefs.edit().putBoolean("auto_clean_temp", checked).apply()
        }
        btnCleanTemp.setOnClickListener {
            val (cnt, freed) = cleanTempPartFiles(null)
            updateStorageText()
            refreshHistory()
            val msg = if (cnt > 0) "Deleted $cnt temp file(s) · freed ${formatBytes(freed)}" else "No leftover .part/.ytdl files found"
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            ClipFetchApp.appendLog("Clean", msg)
        }
        btnUpdateEngine.setOnClickListener { updateYtDlp() }
        btnViewLogs.setOnClickListener { showLogsDialog() }
        btnLicense.setOnClickListener { showAboutDialog() }
        btnClose.setOnClickListener { dlg.dismiss() }
        dlg.show()
    }

    private fun showLogsDialog() {
        val dlg = Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
        dlg.setContentView(R.layout.dialog_logs)
        dlg.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dlg.window?.setWindowAnimations(R.style.ClipFetchDialogAnim)
        val p = themePalette()
        val dlgRoot = dlg.findViewById<View>(R.id.btnCloseLogs).parent.parent as ViewGroup
        dlgRoot.setBackgroundColor(p.bg)
        dlgRoot.getChildAt(0).setBackgroundColor(p.surface)
        if (dlgRoot.childCount > 1) dlgRoot.getChildAt(1).setBackgroundColor(p.tabBar)
        recolorDialogRecursive(dlgRoot, p)
        dlg.window?.let { w ->
            w.statusBarColor = p.surface
            w.navigationBarColor = p.bg
            androidx.core.view.WindowInsetsControllerCompat(w, w.decorView).apply {
                isAppearanceLightStatusBars = !p.isDark
                isAppearanceLightNavigationBars = !p.isDark
            }
        }

        val txtBody = dlg.findViewById<TextView>(R.id.txtLogsBody)
        val btnCopy = dlg.findViewById<TextView>(R.id.btnCopyLogs)
        val btnClear = dlg.findViewById<TextView>(R.id.btnClearLogs)
        val btnClose = dlg.findViewById<ImageButton>(R.id.btnCloseLogs)

        txtBody.text = ClipFetchApp.getLogsText()
        btnCopy.setOnClickListener {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("ClipFetch Logs", txtBody.text))
            Toast.makeText(this, "Logs copied", Toast.LENGTH_SHORT).show()
        }
        btnClear.setOnClickListener {
            ClipFetchApp.clearLogs()
            txtBody.text = ClipFetchApp.getLogsText()
            Toast.makeText(this, "Logs cleared", Toast.LENGTH_SHORT).show()
        }
        btnClose.setOnClickListener { dlg.dismiss() }
        dlg.show()
    }

    private fun showAboutDialog() {
        val licenseText = try {
            assets.open("LICENSE").bufferedReader().use { it.readText() }
        } catch (_: Exception) {
            "MIT License\n\nCopyright (c) 2026 ${BuildConfig.APP_AUTHOR}"
        }
        AlertDialog.Builder(this)
            .setTitle("ClipFetch v${BuildConfig.VERSION_NAME} (Standalone)")
            .setMessage("Developer: ${BuildConfig.APP_AUTHOR}\nEngine: Embedded yt-dlp + FFmpeg + Media3 ExoPlayer + 4× Fast Downloader\nSaves to: Downloads/ClipFetch/\n\n$licenseText")
            .setPositiveButton("Close", null)
            .show()
    }
}
