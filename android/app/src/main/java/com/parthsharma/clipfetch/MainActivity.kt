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
    private lateinit var btnVpnTop: TextView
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
    private lateinit var storySelectorSection: LinearLayout
    private lateinit var txtStorySelectorLabel: TextView
    private lateinit var btnDownloadAllStories: TextView
    private lateinit var storySectionsWrap: LinearLayout
    private lateinit var storyStripContainer: LinearLayout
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
    private var currentStoryIndex: Int = 0
    private val selectedStoryIndices = linkedSetOf<Int>()
    private var isStoryRawOpen: Boolean = false
    private var selectedChapterIndex: Int = -1
    private val selectedPhotoIndices = linkedSetOf<Int>()

    // Live download notification bar state
    private val notifChannelId = "clipfetch_downloads"
    private val notifIdProgress = 4201
    private val notifIdDone = 4202
    private val actionNotifPauseResume = "com.parthsharma.clipfetch.NOTIF_PAUSE_RESUME"
    private val actionNotifCancel = "com.parthsharma.clipfetch.NOTIF_CANCEL"
    private var lastNotifPct: Int = -2
    private var lastNotifMs: Long = 0L
    private var lastNotifTitle: String = ""
    private var lastNotifStatusText: String = ""
    private var lastNotifIndeterminate: Boolean = false
    private val sessionCompletedFiles = mutableListOf<File>()
    private val notifLogoBitmap: Bitmap? by lazy {
        try {
            BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher_round)
                ?: BitmapFactory.decodeResource(resources, R.mipmap.ic_launcher)
        } catch (_: Throwable) {
            null
        }
    }
    private val notifActionReceiver = object : android.content.BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.action) {
                actionNotifPauseResume -> {
                    if (activeTask != null || pausedResumeTask != null || ytDlpPausedForResume) {
                        togglePauseResume()
                        updateDownloadNotif(
                            title = activeTask?.media?.title ?: pausedResumeTask?.media?.title ?: lastNotifTitle,
                            statusText = if (pauseFlag || ytDlpPausedForResume) "Paused" else lastNotifStatusText.ifBlank { "Resuming…" },
                            percent = lastNotifPct.coerceAtLeast(0),
                            indeterminate = false,
                            force = true
                        )
                    }
                }
                actionNotifCancel -> {
                    cancelActiveDownload()
                    scheduleHideCancelledCard()
                }
            }
        }
    }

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
        var activeStem: String = "",
        val storyItemIndex: Int = -1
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
    private var activeFetchJob: Job? = null
    @Volatile private var activeHiddenWvCancel: (() -> Unit)? = null
    private var lastAutoLoadedUrl: String = ""
    private var autoLoadJob: Job? = null
    private var vpnCallback: android.net.ConnectivityManager.NetworkCallback? = null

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
    private val rawFilters = listOf("all" to "All", "video+audio" to "Video+Audio", "video" to "Video", "audio" to "Audio", "photo" to "Photo")

    override fun onCreate(savedInstanceState: Bundle?) {
        ClipFetchApp.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Instant 0ms handoff from OS launch icon to ClipFetch's animated splash overlay!
            splashScreen.setOnExitAnimationListener { splashView -> splashView.remove() }
        }
        setContentView(R.layout.activity_main)
        bindViews()
        applyEdgeToEdgeInsets(findViewById(R.id.mainColumn))
        applyEdgeToEdgeInsets(splashOverlay)
        ensureNotifChannel()
        applyUserPreferences()
        MediaExtractors.webPageFetcher = { url, waitForMedia, timeoutMs ->
            fetchPageViaHiddenWebView(url, waitForMedia, timeoutMs)
        }
        MediaExtractors.igBrowserJsonFetcher = { apiUrls, username ->
            igFetchViaHiddenWebView(apiUrls, username)
        }
        MediaExtractors.igStoriesPageFetcher = { username, userId ->
            fetchIgStoriesPageViaWebView(username, userId)
        }
        MediaExtractors.fbStoriesPageFetcher = { storyUrl ->
            fetchFbStoriesPageViaWebView(storyUrl)
        }
        // Always apply saved theme colors explicitly so Light theme never shows Dark on cold start!
        applyThemeInPlace(isDarkThemeEnabled(), animateFade = false)
        registerVpnWatcher()
        updateVpnTopBadge()
        registerNotifActionsReceiver()
        requestNeededPermissions()
        setupListeners()
        rebuildFormatChips()
        rebuildRawFilterChips()
        refreshHistory()
        watchEngineReady()
        handleShareIntent(intent)
        if (savedInstanceState == null) {
            playSplashAnimation()
            lifecycleScope.launch {
                delay(4000L)
                if (!isFinishing && !isDestroyed) checkForAppUpdate(silent = true)
            }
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
    private fun attachPressSpring(view: View, strong: Boolean = false) {
        val targetScale = if (strong) 0.90f else 0.965f
        view.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    if (strong) v.performHapticFeedback(android.view.HapticFeedbackConstants.VIRTUAL_KEY)
                    v.animate().scaleX(targetScale).scaleY(targetScale).alpha(0.85f)
                        .setDuration(if (strong) 80L else 110L).setInterpolator(smoothEaseOut).start()
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL ->
                    v.animate().scaleX(1f).scaleY(1f).alpha(1f)
                        .setDuration(if (strong) 220L else 240L)
                        .setInterpolator(if (strong) android.view.animation.OvershootInterpolator(2.2f) else smoothEaseOut)
                        .start()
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

    private fun applyEdgeToEdgeInsets(target: View?) {
        target ?: return
        androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(target) { v, insets ->
            val bars = insets.getInsets(
                androidx.core.view.WindowInsetsCompat.Type.systemBars() or
                    androidx.core.view.WindowInsetsCompat.Type.displayCutout() or
                    androidx.core.view.WindowInsetsCompat.Type.ime()
            )
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }
        androidx.core.view.ViewCompat.requestApplyInsets(target)
    }

    private fun applySystemBars(p: ThemeColors) {
        window.statusBarColor = p.surface
        window.navigationBarColor = p.bg
        findViewById<View>(R.id.rootContainer)?.setBackgroundColor(p.surface)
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

    private fun registerNotifActionsReceiver() {
        val filter = android.content.IntentFilter().apply {
            addAction(actionNotifPauseResume)
            addAction(actionNotifCancel)
        }
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                registerReceiver(notifActionReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
            } else {
                @Suppress("DEPRECATION")
                registerReceiver(notifActionReceiver, filter)
            }
        } catch (_: Exception) {}
    }

    private fun notifActionIntent(action: String, reqCode: Int): PendingIntent {
        val intent = Intent(action).setPackage(packageName)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or
            (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
        return PendingIntent.getBroadcast(this, reqCode, intent, flags)
    }

    private fun notifOpenFileIntent(file: File): PendingIntent {
        return try {
            val (uri, mime) = getFileUriAndMime(file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0)
            PendingIntent.getActivity(this, file.name.hashCode() and 0x7FFFFFFF, intent, flags)
        } catch (_: Exception) {
            notifOpenIntent()
        }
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
        if (!force && percent == lastNotifPct && (now - lastNotifMs) < 500L) return
        if (!force && (now - lastNotifMs) < 320L && percent in 1..99) return
        lastNotifPct = percent
        lastNotifMs = now
        lastNotifTitle = title
        lastNotifStatusText = statusText
        lastNotifIndeterminate = indeterminate
        ensureNotifChannel()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        val isPausedNow = pauseFlag || ytDlpPausedForResume
        val queuedLeft = downloadQueue.count { it.status == QueueStatus.QUEUED }
        val pctLabel = when {
            isPausedNow -> "Paused" + (if (percent in 0..100) " · $percent%" else "")
            !indeterminate && percent in 0..100 -> "$percent%"
            else -> ""
        }
        val sub = buildString {
            if (pctLabel.isNotBlank()) append(pctLabel)
            if (queuedLeft > 0) {
                if (isNotEmpty()) append(" · ")
                append("+$queuedLeft queued")
            }
        }
        val builder = NotificationCompat.Builder(this, notifChannelId)
            .setSmallIcon(if (isPausedNow) android.R.drawable.ic_media_pause else android.R.drawable.stat_sys_download)
            .setLargeIcon(notifLogoBitmap)
            .setContentTitle(title.ifBlank { "ClipFetch Download" })
            .setContentText(if (isPausedNow) "Paused · Tap Resume to continue" else statusText)
            .setSubText(sub)
            .setOnlyAlertOnce(true)
            .setOngoing(true)
            .setSilent(true)
            .setColor(Color.parseColor("#FF4747"))
            .setContentIntent(notifOpenIntent())
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .addAction(
                if (isPausedNow) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                if (isPausedNow) "Resume" else "Pause",
                notifActionIntent(actionNotifPauseResume, 101)
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "Cancel",
                notifActionIntent(actionNotifCancel, 102)
            )
        if (indeterminate && !isPausedNow) builder.setProgress(0, 0, true)
        else builder.setProgress(100, percent.coerceIn(0, 100), false)
        try { nm.notify(notifIdProgress, builder.build()) } catch (_: SecurityException) {}
    }

    private fun cancelDownloadNotif() {
        lastNotifPct = -2
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        nm.cancel(notifIdProgress)
    }

    private fun finishDownloadNotif(title: String, message: String, isSuccess: Boolean, savedFilesForNotif: List<File> = emptyList()) {
        cancelDownloadNotif()
        if (!canPostNotifications()) return
        ensureNotifChannel()
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        if (isSuccess && savedFilesForNotif.isNotEmpty()) {
            val existing = savedFilesForNotif.filter { it.exists() && it.isFile }
            sessionCompletedFiles.addAll(existing.filter { nf -> sessionCompletedFiles.none { it.absolutePath == nf.absolutePath } })
        }
        val queuedLeft = downloadQueue.count { it.status == QueueStatus.QUEUED }
        val batchFiles = if (isSuccess && sessionCompletedFiles.isNotEmpty()) sessionCompletedFiles.toList() else savedFilesForNotif.filter { it.exists() }
        val totalActualBytes = batchFiles.sumOf { it.length() }
        val sizeStr = if (totalActualBytes > 0L) formatBytes(totalActualBytes) else ""

        val notifTitle: String
        val shortText: String
        val bigText: String
        var openPi = notifOpenIntent()

        if (isSuccess && batchFiles.size == 1) {
            val f = batchFiles.first()
            openPi = notifOpenFileIntent(f)
            val ext = f.extension.uppercase(Locale.US).ifBlank { "FILE" }
            notifTitle = "Downloaded · ${title.ifBlank { f.nameWithoutExtension }}"
            shortText = "$ext · ${if (sizeStr.isNotBlank()) sizeStr else "Saved"} · Downloads/ClipFetch"
            bigText = buildString {
                append("File: ${f.name}\n")
                if (sizeStr.isNotBlank()) append("Actual size: $sizeStr ($ext)\n")
                append("Saved to: Downloads/ClipFetch/")
                if (queuedLeft > 0) append("\nRemaining in queue: $queuedLeft")
            }
        } else if (isSuccess && batchFiles.size > 1) {
            val vidCnt = batchFiles.count { it.extension.lowercase(Locale.US) in listOf("mp4", "mkv", "webm", "mov", "avi") }
            val imgCnt = batchFiles.count { it.extension.lowercase(Locale.US) in listOf("jpg", "jpeg", "png", "webp") }
            val audCnt = batchFiles.count { it.extension.lowercase(Locale.US) in listOf("mp3", "m4a", "wav", "flac", "ogg", "opus", "aac") }
            val breakdown = buildList {
                if (vidCnt > 0) add("$vidCnt video${if (vidCnt == 1) "" else "s"}")
                if (imgCnt > 0) add("$imgCnt photo${if (imgCnt == 1) "" else "s"}")
                if (audCnt > 0) add("$audCnt audio")
            }.joinToString(", ")
            notifTitle = "${batchFiles.size} files downloaded ✓"
            shortText = "${if (sizeStr.isNotBlank()) "$sizeStr total · " else ""}Downloads/ClipFetch"
            bigText = buildString {
                append("Downloaded: ${batchFiles.size} file(s)")
                if (breakdown.isNotBlank()) append(" ($breakdown)")
                if (sizeStr.isNotBlank()) append("\nTotal actual size: $sizeStr")
                append("\nLatest: ${batchFiles.last().name}")
                append("\nSaved to: Downloads/ClipFetch/")
            }
        } else {
            notifTitle = if (isSuccess) "Downloaded · ${title.ifBlank { "ClipFetch" }}" else "Download failed"
            shortText = message
            bigText = message
        }

        val builder = NotificationCompat.Builder(this, notifChannelId)
            .setSmallIcon(if (isSuccess) android.R.drawable.stat_sys_download_done else android.R.drawable.stat_notify_error)
            .setLargeIcon(notifLogoBitmap)
            .setContentTitle(notifTitle)
            .setContentText(shortText)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigText))
            .setSubText(if (isSuccess) "Complete" else "Failed")
            .setColor(Color.parseColor(if (isSuccess) "#22C55E" else "#FF4747"))
            .setAutoCancel(true)
            .setOngoing(false)
            .setSilent(true)
            .setContentIntent(openPi)
            .setPriority(NotificationCompat.PRIORITY_LOW)
        if (isSuccess && batchFiles.size == 1) {
            builder.addAction(android.R.drawable.ic_media_play, "Open", openPi)
        }
        try { nm.notify(notifIdDone, builder.build()) } catch (_: SecurityException) {}
        if (queuedLeft == 0) sessionCompletedFiles.clear()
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

        // Header buttons (clicky rounded pill surfaces)
        btnUpdate.background = makeRoundedBg(
            Color.parseColor(if (isDark) "#1F22C55E" else "#1A16A34A"),
            Color.parseColor(if (isDark) "#5922C55E" else "#4D16A34A"),
            9f
        )
        btnUpdate.setTextColor(Color.parseColor(if (isDark) "#4ADE80" else "#15803D"))
        btnRefresh.background = makeRoundedBg(p.inputBg, p.inputBorder, 9f)
        btnRefresh.setTextColor(p.text)
        btnSettings.background = makeRoundedBg(p.inputBg, p.inputBorder, 9f)
        btnSettings.imageTintList = ColorStateList.valueOf(p.textSoft)
        updateVpnTopBadge()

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
        currentMedia?.storyItems?.let { if (it.size > 1) rebuildStorySelectorStrip() }
        txtStorySelectorLabel.setTextColor(p.textMuted)
        btnDownloadAllStories.background = makeRoundedBg(Color.parseColor(if (isDark) "#1A22C55E" else "#1416A34A"), Color.parseColor(if (isDark) "#5922C55E" else "#4D16A34A"), 8f)
        btnDownloadAllStories.setTextColor(Color.parseColor(if (isDark) "#22C55E" else "#15803D"))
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
                if (view.id == R.id.setBtnUpdateEngine ||
                    view.id == R.id.tpBtnApply ||
                    view.id == R.id.setBtnLoginIg ||
                    view.id == R.id.setBtnLoginFb ||
                    view.id == R.id.setBtnLoginYt ||
                    view.id == R.id.setBtnLoginSnap ||
                    view.id == R.id.setBtnCheckAppUpdate ||
                    view.id == R.id.btnVpnAndroidSettings
                ) return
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
        updateVpnTopBadge()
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
        unregisterVpnWatcher()
        try { unregisterReceiver(notifActionReceiver) } catch (_: Exception) {}
        activeHiddenWvCancel?.invoke()
        MediaExtractors.webPageFetcher = null
        MediaExtractors.igBrowserJsonFetcher = null
        MediaExtractors.igStoriesPageFetcher = null
        MediaExtractors.fbStoriesPageFetcher = null
        releaseSpotifyPlayer()
        releaseVideoPreview()
        cancelFlag = true
        activeJob?.cancel()
        autoLoadJob?.cancel()
    }

    /**
     * Headless Chromium WebView page loader — uses the phone's real TLS/HTTP2 stack & JS engine
     * to bypass Snapchat's Envoy API Gateway HTTP 400 and TikTok anti-bot checks cleanly.
     */
    @SuppressLint("SetJavaScriptEnabled")
    private fun fetchPageViaHiddenWebView(url: String, waitForMedia: Boolean, timeoutMs: Long): WebPageFetchResult? {
        if (isFinishing || isDestroyed) return null
        val latch = java.util.concurrent.CountDownLatch(1)
        val resultRef = java.util.concurrent.atomic.AtomicReference<WebPageFetchResult?>(null)
        val intercepted = java.util.Collections.synchronizedSet(linkedSetOf<String>())
        val finished = java.util.concurrent.atomic.AtomicBoolean(false)
        var webViewRef: android.webkit.WebView? = null
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())

        fun cleanup(wv: android.webkit.WebView?) {
            try {
                (wv?.parent as? ViewGroup)?.removeView(wv)
                wv?.stopLoading()
                wv?.destroy()
            } catch (_: Exception) {
            }
        }

        mainHandler.post {
            try {
                val root = findViewById<ViewGroup>(R.id.rootContainer)
                val wv = android.webkit.WebView(this).apply {
                    layoutParams = FrameLayout.LayoutParams(1, 1)
                    visibility = View.INVISIBLE
                    alpha = 0f
                }
                webViewRef = wv
                val isSnap = "snapchat.com" in url.lowercase(Locale.US)
                val cm = android.webkit.CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(wv, !isSnap)
                if (isSnap && !CookieStore.isSnapchatLoggedIn(this)) {
                    // Never carry stale/poisoned anonymous snapchat.com cookies into a retry (keeps logged-in Snapchat/IG/YT sessions untouched!)
                    listOf("https://www.snapchat.com", "https://story.snapchat.com", "https://snapchat.com").forEach { u ->
                        val ck = try { cm.getCookie(u).orEmpty() } catch (_: Exception) { "" }
                        ck.split(";").forEach { pair ->
                            val name = pair.substringBefore("=").trim()
                            if (name.isNotBlank()) {
                                cm.setCookie(u, "$name=; Max-Age=0; Path=/; Domain=.snapchat.com")
                                cm.setCookie(u, "$name=; Max-Age=0; Path=/")
                            }
                        }
                    }
                    try { cm.flush() } catch (_: Exception) {}
                }
                val stockUa = wv.settings.userAgentString.orEmpty()
                val realChromeUa = stockUa
                    .replace("; wv)", ")")
                    .replace("Version/4.0 ", "")
                    .ifBlank { stockUa }
                val chromeMajor = Regex("""Chrome/(\d+)""").find(realChromeUa)?.groupValues?.get(1) ?: "134"
                val desktopUa = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeMajor.0.0.0 Safari/537.36"
                wv.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = true
                    loadsImagesAutomatically = true
                    cacheMode = android.webkit.WebSettings.LOAD_NO_CACHE
                    // Match phone's REAL Chromium version so User-Agent matches Sec-CH-UA 100%!
                    userAgentString = realChromeUa
                }

                val snapIdMatch = Regex("""snapchat\.com/(?:(?:add/|@)[A-Za-z0-9._-]+/)?(?:spotlight/)?([A-Za-z0-9_-]{16,})""", RegexOption.IGNORE_CASE).find(url)
                val snapIdFullJs = snapIdMatch?.groupValues?.get(1).orEmpty()
                val snapIsSpotlightJs = "/spotlight/" in url.lowercase(Locale.US)
                val snapIsEmbedJs = snapIsSpotlightJs && "/embed" in url.lowercase(Locale.US)
                // First ~24 chars of a /add/<user>/<id> snap URL are the SHARED Story ID!
                // Match the UNIQUE part (full ID prefix up to 38 chars, or the segment right after ZwAA/wAA)!
                val snapUniqueJs = when {
                    snapIdFullJs.isBlank() -> ""
                    "ZwAA" in snapIdFullJs -> snapIdFullJs.substringAfter("ZwAA").take(14)
                    "wAA" in snapIdFullJs -> snapIdFullJs.substringAfter("wAA").take(14)
                    snapIdFullJs.length > 26 -> snapIdFullJs.substring(20).take(14)
                    else -> snapIdFullJs
                }
                val jsExtract =
                    "(function(){" +
                        "try{" +
                        "var nd=document.getElementById('__NEXT_DATA__');" +
                        "var ud=document.getElementById('__UNIVERSAL_DATA_FOR_REHYDRATION__');" +
                        "var domVids=Array.from(document.querySelectorAll('video,source')).map(function(v){return v.currentSrc||v.src||'';}).filter(Boolean);" +
                        "var ogv=Array.from(document.querySelectorAll('meta[property=\"og:video\"],meta[property=\"og:video:secure_url\"]')).map(function(m){return m.getAttribute('content')||'';}).filter(Boolean);" +
                        "var imgs=Array.from(document.querySelectorAll('meta[property=\"og:image\"],meta[property=\"twitter:image\"]')).map(function(m){return m.getAttribute('content')||'';})" +
                        ".concat(Array.from(document.querySelectorAll('video')).map(function(v){return v.getAttribute('poster')||v.poster||'';}))" +
                        ".concat(Array.from(document.querySelectorAll('link[rel=\"preload\"][as=\"image\"]')).map(function(l){return l.getAttribute('href')||'';}))" +
                        ".filter(Boolean);" +
                        "var targetFull='" + snapIdFullJs.take(40).replace("'", "") + "';" +
                        "var targetUnique='" + snapUniqueJs.replace("'", "") + "';" +
                        "var isSpot=" + (if (snapIsSpotlightJs) "true" else "false") + ";" +
                        "var isSpotEmbed=" + (if (snapIsEmbedJs) "true" else "false") + ";" +
                        "if(isSpotEmbed){try{var pb=document.querySelector('button[aria-label*=\"play\" i],[data-testid*=\"play\" i]');if(pb)pb.click();}catch(pe){}}" +
                        "var exactHits=[];" +
                        "var storyVideoHits=[];" +
                        "var scriptHits=[];" +
                        "var scripts=document.querySelectorAll('script');" +
                        "for(var si=0;si<scripts.length;si++){" +
                        "var st=scripts[si].textContent||'';" +
                        "var unesc=st.replace(/\\\\\\//g,'/').replace(/\\\\u002F/gi,'/').replace(/\\\\u0026/gi,'&');" +
                        "if(targetFull&&targetUnique){" +
                        "var exactNeedle=unesc.indexOf(targetFull)>=0?targetFull:(unesc.indexOf(targetUnique)>=0?targetUnique:'');" +
                        "if(exactNeedle){" +
                        "var idx=unesc.indexOf(exactNeedle);" +
                        "while(idx>=0&&exactHits.length<12){" +
                        "var sl=unesc.slice(Math.max(0,idx-1200),Math.min(unesc.length,idx+2400));" +
                        "var sm=sl.match(/https?:\\/\\/(?:cf-st|bolt-gcdn)\\.sc-cdn\\.net[^\\s\"'<>\\\\]+/g)||[];" +
                        "for(var sj=0;sj<sm.length&&exactHits.length<12;sj++){exactHits.push(sm[sj]);}" +
                        "idx=unesc.indexOf(exactNeedle,idx+exactNeedle.length);" +
                        "}" +
                        "}" +
                        "}" +
                        "if(st.indexOf('sc-cdn.net')>=0||st.indexOf('snapUrls')>=0||st.indexOf('videoMetadata')>=0||st.indexOf('contentUrl')>=0){" +
                        "if(!nd&&st.trim().startsWith('{')&&st.length>200&&st.indexOf('props')>=0){nd={textContent:st};}" +
                        "var ms=unesc.match(/https?:\\/\\/(?:cf-st|bolt-gcdn)\\.sc-cdn\\.net[^\\s\"'<>\\\\]+/g)||[];" +
                        "for(var mi=0;mi<ms.length&&scriptHits.length<50;mi++){" +
                        "var mu=ms[mi];" +
                        "if(mu.indexOf('.1034.IRZXSOY')>=0||mu.indexOf('.1023.IRZXSOY')>=0||mu.indexOf('.27.IRZXSOY')>=0||mu.indexOf('.mp4')>=0){if(storyVideoHits.length<40)storyVideoHits.push(mu);}" +
                        "scriptHits.push(mu);" +
                        "}" +
                        "}" +
                        "}" +
                        "var perfHits=[];" +
                        "if(window.performance&&performance.getEntriesByType){" +
                        "var entries=performance.getEntriesByType('resource')||[];" +
                        "for(var pi=0;pi<entries.length;pi++){" +
                        "var nm=entries[pi].name||'';" +
                        "if((nm.indexOf('sc-cdn.net')>=0||nm.indexOf('tiktok')>=0)&&(nm.indexOf('.mp4')>=0||nm.indexOf('mime_type=video')>=0||nm.indexOf('/d/')>=0)){perfHits.push(nm);}" +
                        "}" +
                        "}" +
                        "var vids=[];" +
                        "var exactFound=false;" +
                        "if(exactHits.length>0){vids=exactHits;exactFound=true;}" +
                        "else if(isSpotEmbed){vids=ogv.concat(domVids).concat(perfHits).concat(storyVideoHits);}" +
                        "else if(isSpot){vids=ogv.concat(domVids).concat(perfHits);}" +
                        "else if(targetFull){vids=ogv.concat(domVids).concat(storyVideoHits);}" +
                        "else{vids=ogv.concat(domVids).concat(perfHits).concat(scriptHits);}" +
                        "var t=(document.querySelector('meta[property=\"og:title\"]')||{}).content||document.title||'';" +
                        "var btxt=(document.body&&document.body.innerText?document.body.innerText.replace(/\\s+/g,' ').trim().slice(0,140):'');" +
                        "return JSON.stringify({finalUrl:location.href,title:t,bodyText:btxt,exactFound:exactFound,nextData:nd?nd.textContent:'',universalData:ud?ud.textContent:'',videoUrls:vids,imageUrls:imgs,html:document.documentElement?document.documentElement.outerHTML.slice(0," + (if (isSnap) "450000" else "180000") + "):''});" +
                        "}catch(e){return JSON.stringify({error:String(e)});}" +
                        "})();"

                var attempts = 0
                val maxAttempts = (timeoutMs / 1000L).toInt().coerceIn(5, 16)
                var sawHit = false
                val mainHttpStatus = java.util.concurrent.atomic.AtomicInteger(0)

                fun probe() {
                    if (finished.get()) return
                    attempts++
                    try {
                        wv.evaluateJavascript(jsExtract) { raw ->
                            if (finished.get()) return@evaluateJavascript
                            val parsed = try {
                                // evaluateJavascript returns a JSON-encoded string literal
                                val unq = if (raw != null && raw.startsWith("\"") && raw.endsWith("\"")) {
                                    org.json.JSONArray("[$raw]").getString(0)
                                } else raw.orEmpty()
                                if (unq.startsWith("{")) org.json.JSONObject(unq) else null
                            } catch (_: Exception) { null }

                            val nd = parsed?.optString("nextData").orEmpty()
                            val ud = parsed?.optString("universalData").orEmpty()
                            val vList = mutableListOf<String>()
                            parsed?.optJSONArray("videoUrls")?.let { arr ->
                                for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let { vList.add(it) }
                            }
                            val iList = mutableListOf<String>()
                            parsed?.optJSONArray("imageUrls")?.let { arr ->
                                for (i in 0 until arr.length()) arr.optString(i).takeIf { it.isNotBlank() }?.let { iList.add(it) }
                            }
                            val html = parsed?.optString("html").orEmpty()
                            val hasUseful = ("snapUrls" in nd || "mediaUrl" in nd || "contentUrl" in nd ||
                                "itemStruct" in ud || vList.any { it.startsWith("http") } ||
                                intercepted.any { ".mp4" in it.lowercase() || "mime_type=video" in it.lowercase() })
                            if (attempts <= 2 || hasUseful) {
                                val diag = if (isSnap && !hasUseful && attempts >= 2) {
                                    " title='${parsed?.optString("title").orEmpty().take(40)}' body='${parsed?.optString("bodyText").orEmpty().take(80)}' sc=${Regex("sc-cdn\\.net").findAll(html).count()}"
                                } else ""
                                ClipFetchApp.appendLog("WV", "probe #$attempts raw=${raw?.length ?: -1} useful=$hasUseful vids=${vList.size} html=${html.length} err=${parsed?.optString("error").orEmpty()}$diag")
                            }

                            if (hasUseful && !(isSnap && mainHttpStatus.get() == 404) && (sawHit || !waitForMedia || attempts >= 3)) {
                                if (finished.compareAndSet(false, true)) {
                                    resultRef.set(
                                        WebPageFetchResult(
                                            finalUrl = parsed?.optString("finalUrl").orEmpty().ifBlank { url },
                                            html = html,
                                            nextData = nd,
                                            universalData = ud,
                                            videoUrls = vList,
                                            imageUrls = iList,
                                            interceptedMedia = intercepted.toList(),
                                            title = parsed?.optString("title").orEmpty(),
                                            httpStatus = mainHttpStatus.get()
                                        )
                                    )
                                    cleanup(wv)
                                    latch.countDown()
                                }
                            } else {
                                if (hasUseful) sawHit = true
                                val dead404 = mainHttpStatus.get() == 404 && (!isSnap || attempts >= 2)
                                if (attempts >= maxAttempts || (dead404 && (isSnap || (!hasUseful && attempts >= 2)))) {
                                    if (finished.compareAndSet(false, true)) {
                                        if (html.length > 500 || nd.isNotBlank() || ud.isNotBlank() || intercepted.isNotEmpty() || dead404) {
                                            resultRef.set(
                                                WebPageFetchResult(
                                                    finalUrl = parsed?.optString("finalUrl").orEmpty().ifBlank { url },
                                                    html = html,
                                                    nextData = nd,
                                                    universalData = ud,
                                                    videoUrls = if (isSnap && mainHttpStatus.get() == 404) emptyList() else vList,
                                                    imageUrls = if (isSnap && mainHttpStatus.get() == 404) emptyList() else iList,
                                                    interceptedMedia = if (isSnap && mainHttpStatus.get() == 404) emptyList() else intercepted.toList(),
                                                    title = parsed?.optString("title").orEmpty(),
                                                    httpStatus = mainHttpStatus.get()
                                                )
                                            )
                                        }
                                        cleanup(wv)
                                        latch.countDown()
                                    }
                                } else {
                                    mainHandler.postDelayed({ probe() }, 950L)
                                }
                            }
                        }
                    } catch (_: Exception) {
                        if (finished.compareAndSet(false, true)) {
                            cleanup(wv)
                            latch.countDown()
                        }
                    }
                }

                wv.webViewClient = object : android.webkit.WebViewClient() {
                    override fun shouldOverrideUrlLoading(
                        view: android.webkit.WebView?,
                        request: android.webkit.WebResourceRequest?
                    ): Boolean {
                        val scheme = request?.url?.scheme?.lowercase(Locale.US).orEmpty()
                        // Block snapchat://, intent://, market:// so the app can NEVER hijack our hidden WebView!
                        if (scheme != "http" && scheme != "https") {
                            ClipFetchApp.appendLog("WV", "Blocked redirect scheme: $scheme")
                            return true
                        }
                        return false
                    }

                    override fun shouldInterceptRequest(
                        view: android.webkit.WebView?,
                        request: android.webkit.WebResourceRequest?
                    ): android.webkit.WebResourceResponse? {
                        val rUrl = request?.url?.toString().orEmpty()
                        val low = rUrl.lowercase(Locale.US)
                        if (low.startsWith("http") &&
                            (("sc-cdn.net" in low && (".mp4" in low || "media" in low)) ||
                                ("tiktok" in low && (".mp4" in low || "mime_type=video" in low)) ||
                                ("video_url" in low))
                        ) {
                            intercepted.add(rUrl)
                        }
                        return super.shouldInterceptRequest(view, request)
                    }

                    override fun onPageFinished(view: android.webkit.WebView?, loadedUrl: String?) {
                        super.onPageFinished(view, loadedUrl)
                        ClipFetchApp.appendLog("WV", "onPageFinished -> ${loadedUrl?.take(100)}")
                        mainHandler.postDelayed({ probe() }, 900L)
                    }

                    var retryStep = 0
                    override fun onReceivedHttpError(
                        view: android.webkit.WebView?,
                        request: android.webkit.WebResourceRequest?,
                        errorResponse: android.webkit.WebResourceResponse?
                    ) {
                        if (request?.isForMainFrame == true) {
                            val code = errorResponse?.statusCode ?: 0
                            mainHttpStatus.set(code)
                            ClipFetchApp.appendLog("WV", "HTTP $code on main frame: ${request.url?.toString()?.take(80)}")
                            if ((code == 400 || code == 403) && view != null && retryStep < 2) {
                                retryStep++
                                val step = retryStep
                                mainHandler.postDelayed({
                                    if (finished.get()) return@postDelayed
                                    mainHttpStatus.set(0)
                                    if (step == 1) {
                                        val stripped = url.substringBefore("?")
                                        ClipFetchApp.appendLog("WV", "Retry #1 stock UA -> ${stripped.take(80)}")
                                        view.settings.userAgentString = stockUa
                                        view.loadUrl(stripped, mapOf("Accept-Language" to "en-US,en;q=0.9"))
                                    } else {
                                        val stripped = url.substringBefore("?")
                                        ClipFetchApp.appendLog("WV", "Retry #2 desktop Chrome/$chromeMajor UA")
                                        view.settings.userAgentString = desktopUa
                                        view.loadUrl(stripped, mapOf("Accept-Language" to "en-US,en;q=0.9", "Referer" to "https://www.snapchat.com/"))
                                    }
                                }, 450L)
                            }
                        }
                    }

                    override fun onReceivedError(
                        view: android.webkit.WebView?,
                        request: android.webkit.WebResourceRequest?,
                        error: android.webkit.WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            ClipFetchApp.appendLog("WV", "ERR ${error?.errorCode} ${error?.description}")
                        }
                    }
                }

                ClipFetchApp.appendLog("WV", "loadUrl -> ${url.take(100)}")
                activeHiddenWvCancel = {
                    if (finished.compareAndSet(false, true)) {
                        mainHandler.post { cleanup(webViewRef) }
                        latch.countDown()
                    }
                }
                root.addView(wv)
                wv.loadUrl(url)
                mainHandler.postDelayed({ probe() }, 2800L)
                mainHandler.postDelayed({
                    if (finished.compareAndSet(false, true)) {
                        ClipFetchApp.appendLog("WV", "TIMEOUT attempts=$attempts intercepted=${intercepted.size}")
                        cleanup(webViewRef)
                        latch.countDown()
                    }
                }, timeoutMs + 2500L)
            } catch (e: Exception) {
                ClipFetchApp.appendLog("WV", "EXCEPTION ${e.javaClass.simpleName}: ${e.message}")
                if (finished.compareAndSet(false, true)) {
                    cleanup(webViewRef)
                    latch.countDown()
                }
            }
        }
        try {
            latch.await(timeoutMs + 3500L, java.util.concurrent.TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            if (finished.compareAndSet(false, true)) {
                mainHandler.post { cleanup(webViewRef) }
            }
        } finally {
            activeHiddenWvCancel = null
        }
        return resultRef.get()
    }

    /**
     * Same-origin authenticated Instagram API fetcher executed inside Chromium WebView so
     * live session cookies, csrftoken, and real TLS/HTTP2 fingerprints work seamlessly.
     */
    @SuppressLint("SetJavaScriptEnabled")
    private fun igFetchViaHiddenWebView(apiUrls: List<String>, username: String): Map<String, String> {
        if (isFinishing || isDestroyed || apiUrls.isEmpty()) return emptyMap()
        val latch = java.util.concurrent.CountDownLatch(1)
        val outMap = java.util.concurrent.atomic.AtomicReference<Map<String, String>>(emptyMap())
        val finished = java.util.concurrent.atomic.AtomicBoolean(false)
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        var webViewRef: android.webkit.WebView? = null

        fun cleanup(wv: android.webkit.WebView?) {
            try {
                (wv?.parent as? ViewGroup)?.removeView(wv)
                wv?.stopLoading()
                wv?.destroy()
            } catch (_: Exception) {
            }
        }

        mainHandler.post {
            try {
                val root = findViewById<ViewGroup>(R.id.rootContainer)
                val wv = android.webkit.WebView(this).apply {
                    layoutParams = FrameLayout.LayoutParams(1, 1)
                    visibility = View.INVISIBLE
                    alpha = 0f
                }
                webViewRef = wv
                val cm = android.webkit.CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(wv, true)
                wv.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    userAgentString = MediaExtractors.MOBILE_UA
                }
                class Bridge {
                    @android.webkit.JavascriptInterface
                    fun onDone(jsonStr: String) {
                        val map = linkedMapOf<String, String>()
                        try {
                            val obj = org.json.JSONObject(jsonStr)
                            val keys = obj.keys()
                            while (keys.hasNext()) {
                                val k = keys.next()
                                map[k] = obj.optString(k, "")
                            }
                        } catch (_: Exception) {
                        }
                        if (finished.compareAndSet(false, true)) {
                            outMap.set(map)
                            mainHandler.post { cleanup(webViewRef) }
                            latch.countDown()
                        }
                    }
                }
                wv.addJavascriptInterface(Bridge(), "CFBridge")
                var fired = false
                wv.webViewClient = object : android.webkit.WebViewClient() {
                    override fun onPageFinished(view: android.webkit.WebView?, loadedUrl: String?) {
                        super.onPageFinished(view, loadedUrl)
                        if (fired || loadedUrl == null || "instagram.com" !in loadedUrl) return
                        fired = true
                        val urlsJson = org.json.JSONArray(apiUrls).toString()
                        val script = """
                            (async function(){
                              var out = {};
                              try {
                                var m = document.cookie.match(/csrftoken=([^;]+)/);
                                var csrf = m ? decodeURIComponent(m[1]) : '';
                                var urls = $urlsJson;
                                for (var i = 0; i < urls.length; i++) {
                                  try {
                                    var r = await fetch(urls[i], {
                                      credentials: 'include',
                                      headers: {
                                        'X-IG-App-ID': '936619743392459',
                                        'X-ASBD-ID': '129477',
                                        'X-CSRFToken': csrf,
                                        'X-Requested-With': 'XMLHttpRequest'
                                      }
                                    });
                                    out[urls[i]] = await r.text();
                                  } catch (e) {
                                    out[urls[i]] = '';
                                  }
                                }
                              } catch (e) {}
                              CFBridge.onDone(JSON.stringify(out));
                            })();
                        """.trimIndent()
                        view?.evaluateJavascript(script, null)
                    }
                }
                root.addView(wv)
                wv.loadUrl("https://www.instagram.com/$username/")
                mainHandler.postDelayed({
                    if (finished.compareAndSet(false, true)) {
                        cleanup(webViewRef)
                        latch.countDown()
                    }
                }, 14000L)
            } catch (_: Exception) {
                if (finished.compareAndSet(false, true)) {
                    cleanup(webViewRef)
                    latch.countDown()
                }
            }
        }
        try {
            latch.await(15000L, java.util.concurrent.TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
        }
        return outMap.get()
    }

    /**
     * Navigates the real logged-in Chromium WebView directly to https://www.instagram.com/stories/<username>/
     * Hooks fetch/XMLHttpRequest AND scans embedded <script type="application/json"> blobs so active
     * stories are captured straight from Instagram's own live player (immune to doc_id rotations!).
     */
    @SuppressLint("SetJavaScriptEnabled")
    private fun fetchIgStoriesPageViaWebView(username: String, userId: String): List<String> {
        if (isFinishing || isDestroyed) return emptyList()
        val latch = java.util.concurrent.CountDownLatch(1)
        val blobs = java.util.Collections.synchronizedList(mutableListOf<String>())
        val finished = java.util.concurrent.atomic.AtomicBoolean(false)
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        var webViewRef: android.webkit.WebView? = null

        fun cleanup(wv: android.webkit.WebView?) {
            try {
                (wv?.parent as? ViewGroup)?.removeView(wv)
                wv?.stopLoading()
                wv?.destroy()
            } catch (_: Exception) {
            }
        }

        mainHandler.post {
            try {
                val root = findViewById<ViewGroup>(R.id.rootContainer)
                val wv = android.webkit.WebView(this).apply {
                    layoutParams = FrameLayout.LayoutParams(360, 640)
                    visibility = View.INVISIBLE
                    alpha = 0f
                }
                webViewRef = wv
                val cm = android.webkit.CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(wv, true)
                wv.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    userAgentString = MediaExtractors.MOBILE_UA
                }
                class StoryBridge {
                    @android.webkit.JavascriptInterface
                    fun onJson(raw: String) {
                        val hasMedia = "video_versions" in raw || "image_versions2" in raw
                        if (raw.length > 200 && (hasMedia || "xdt_api__v1__feed__reels_media" in raw)) {
                            blobs.add(raw)
                            ClipFetchApp.appendLog("IGStoryWV", "Captured JSON blob len=${raw.length} hasMedia=$hasMedia")
                            try { java.io.File(cacheDir, "last_ig_story.json").writeText(raw.take(200_000)) } catch (_: Exception) {}
                            if (hasMedia && finished.compareAndSet(false, true)) {
                                mainHandler.postDelayed({
                                    cleanup(webViewRef)
                                    latch.countDown()
                                }, 900L)
                            }
                        }
                    }
                }
                wv.addJavascriptInterface(StoryBridge(), "CFStory")

                val hookJs = """
                    (function(){
                      if (window.__cfStoryHooked) return;
                      window.__cfStoryHooked = true;
                      var origFetch = window.fetch;
                      if (origFetch) {
                        window.fetch = function() {
                          return origFetch.apply(this, arguments).then(function(res) {
                            try {
                              var u = String(res.url || '');
                              if (u.indexOf('graphql') >= 0 || u.indexOf('reels_media') >= 0 || u.indexOf('story') >= 0) {
                                res.clone().text().then(function(t){ CFStory.onJson(t); }).catch(function(){});
                              }
                            } catch(e) {}
                            return res;
                          });
                        };
                      }
                      var origOpen = XMLHttpRequest.prototype.open;
                      XMLHttpRequest.prototype.open = function(m, u) {
                        this.__cfUrl = String(u || '');
                        return origOpen.apply(this, arguments);
                      };
                      var origSend = XMLHttpRequest.prototype.send;
                      XMLHttpRequest.prototype.send = function() {
                        this.addEventListener('load', function(){
                          try {
                            var u = this.__cfUrl || '';
                            if (u.indexOf('graphql') >= 0 || u.indexOf('reels_media') >= 0 || u.indexOf('story') >= 0) {
                              CFStory.onJson(String(this.responseText || ''));
                            }
                          } catch(e) {}
                        });
                        return origSend.apply(this, arguments);
                      };
                    })();
                """.trimIndent()

                val scanJs = """
                    (function(){
                      try {
                        // Click "View story" confirmation button if Instagram shows it on mobile web!
                        var btns = Array.from(document.querySelectorAll('button, [role="button"]'));
                        for (var i = 0; i < btns.length; i++) {
                          var tx = (btns[i].textContent || '').trim().toLowerCase();
                          if (tx === 'view story' || tx === 'watch story' || tx.indexOf('view story') >= 0) {
                            btns[i].click();
                            break;
                          }
                        }
                        // Scan embedded JSON scripts for xdt_api__v1__feed__reels_media / story items
                        var sc = document.querySelectorAll('script[type="application/json"]');
                        for (var j = 0; j < sc.length; j++) {
                          var txt = sc[j].textContent || '';
                          if (txt.indexOf('xdt_api__v1__feed__reels_media') >= 0 || txt.indexOf('video_versions') >= 0 || txt.indexOf('image_versions2') >= 0) {
                            CFStory.onJson(txt);
                          }
                        }
                      } catch(e) {}
                    })();
                """.trimIndent()

                wv.webViewClient = object : android.webkit.WebViewClient() {
                    override fun onPageStarted(view: android.webkit.WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        view?.evaluateJavascript(hookJs, null)
                    }

                    override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        view?.evaluateJavascript(hookJs, null)
                        mainHandler.postDelayed({ view?.evaluateJavascript(scanJs, null) }, 1200L)
                        mainHandler.postDelayed({ view?.evaluateJavascript(scanJs, null) }, 3000L)
                        mainHandler.postDelayed({ view?.evaluateJavascript(scanJs, null) }, 5500L)
                    }
                }
                root.addView(wv)
                wv.loadUrl("https://www.instagram.com/stories/$username/")
                mainHandler.postDelayed({
                    if (finished.compareAndSet(false, true)) {
                        cleanup(webViewRef)
                        latch.countDown()
                    }
                }, 13000L)
            } catch (_: Exception) {
                if (finished.compareAndSet(false, true)) {
                    cleanup(webViewRef)
                    latch.countDown()
                }
            }
        }
        try {
            latch.await(14500L, java.util.concurrent.TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
        }
        return blobs.toList()
    }

    /**
     * Authenticated hidden Chromium WebView loader for Facebook Stories (facebook.com/stories/...).
     * Captures GraphQL/XHR JSON blobs, embedded <script type="application/json"> blobs, and live DOM
     * <video>/<img> story media so both public and logged-in private Facebook stories download cleanly.
     */
    @SuppressLint("SetJavaScriptEnabled")
    private fun fetchFbStoriesPageViaWebView(storyUrl: String): List<String> {
        if (isFinishing || isDestroyed) return emptyList()
        val latch = java.util.concurrent.CountDownLatch(1)
        val results = java.util.Collections.synchronizedList(mutableListOf<String>())
        val finished = java.util.concurrent.atomic.AtomicBoolean(false)
        val foundMedia = java.util.concurrent.atomic.AtomicBoolean(false)
        val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
        var webViewRef: android.webkit.WebView? = null

        fun cleanup(wv: android.webkit.WebView?) {
            try {
                (wv?.parent as? ViewGroup)?.removeView(wv)
                wv?.stopLoading()
                wv?.destroy()
            } catch (_: Exception) {
            }
        }

        mainHandler.post {
            try {
                val root = findViewById<ViewGroup>(R.id.rootContainer)
                val wv = android.webkit.WebView(this).apply {
                    layoutParams = FrameLayout.LayoutParams(390, 844)
                    visibility = View.INVISIBLE
                    alpha = 0f
                }
                webViewRef = wv
                val cm = android.webkit.CookieManager.getInstance()
                cm.setAcceptCookie(true)
                cm.setAcceptThirdPartyCookies(wv, true)
                wv.settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    userAgentString = MediaExtractors.MOBILE_UA
                }
                class FbStoryBridge {
                    @android.webkit.JavascriptInterface
                    fun onData(raw: String) {
                        if (raw.length < 10) return
                        results.add(raw)
                        val isMedia = raw.startsWith("VID:") ||
                            "browser_native_hd_url" in raw ||
                            "browser_native_sd_url" in raw ||
                            "playable_url" in raw ||
                            "hd_src" in raw ||
                            "sd_src" in raw
                        if (isMedia && foundMedia.compareAndSet(false, true)) {
                            ClipFetchApp.appendLog("FBStoryWV", "Captured Facebook story media blob len=${raw.length}")
                            mainHandler.postDelayed({
                                if (finished.compareAndSet(false, true)) {
                                    cleanup(webViewRef)
                                    latch.countDown()
                                }
                            }, 1800L)
                        }
                    }
                }
                wv.addJavascriptInterface(FbStoryBridge(), "CFFbStory")

                val hookJs = """
                    (function(){
                      if (window.__cfFbHooked) return;
                      window.__cfFbHooked = true;
                      var origFetch = window.fetch;
                      if (origFetch) {
                        window.fetch = function() {
                          return origFetch.apply(this, arguments).then(function(res) {
                            try {
                              var u = String(res.url || '');
                              if (u.indexOf('graphql') >= 0 || u.indexOf('stor') >= 0) {
                                res.clone().text().then(function(t){ if (t && t.length > 100) CFFbStory.onData(t); }).catch(function(){});
                              }
                            } catch(e) {}
                            return res;
                          });
                        };
                      }
                      var origOpen = XMLHttpRequest.prototype.open;
                      XMLHttpRequest.prototype.open = function(m, u) {
                        this.__cfFbUrl = String(u || '');
                        return origOpen.apply(this, arguments);
                      };
                      var origSend = XMLHttpRequest.prototype.send;
                      XMLHttpRequest.prototype.send = function() {
                        this.addEventListener('load', function(){
                          try {
                            var u = this.__cfFbUrl || '';
                            if (u.indexOf('graphql') >= 0 || u.indexOf('stor') >= 0) {
                              var rt = String(this.responseText || '');
                              if (rt.length > 100) CFFbStory.onData(rt);
                            }
                          } catch(e) {}
                        });
                        return origSend.apply(this, arguments);
                      };
                    })();
                """.trimIndent()

                val scanJs = """
                    (function(){
                      try {
                        if (document.title) CFFbStory.onData('TITLE:' + document.title);
                        var btns = Array.from(document.querySelectorAll('button, [role="button"], a'));
                        for (var i = 0; i < btns.length; i++) {
                          var tx = (btns[i].textContent || '').trim().toLowerCase();
                          if (tx === 'view story' || tx === 'watch story' || tx === 'tap to view story' || tx === 'see story') {
                            btns[i].click();
                            break;
                          }
                        }
                        var vids = document.querySelectorAll('video, video source');
                        for (var v = 0; v < vids.length; v++) {
                          var vs = vids[v].currentSrc || vids[v].getAttribute('src') || '';
                          if (vs.indexOf('http') === 0) CFFbStory.onData('VID:' + vs);
                        }
                        var imgs = document.querySelectorAll('img');
                        for (var im = 0; im < imgs.length; im++) {
                          var iu = imgs[im].currentSrc || imgs[im].getAttribute('src') || '';
                          if (iu.indexOf('scontent') >= 0 && (imgs[im].naturalWidth >= 300 || imgs[im].clientWidth >= 180)) {
                            CFFbStory.onData('IMG:' + iu);
                          }
                        }
                        var scripts = document.querySelectorAll('script');
                        for (var j = 0; j < scripts.length; j++) {
                          var txt = scripts[j].textContent || '';
                          if (txt.indexOf('browser_native_') >= 0 || txt.indexOf('playable_url') >= 0 || txt.indexOf('hd_src') >= 0 || txt.indexOf('scontent') >= 0) {
                            if (txt.length > 150 && txt.length < 600000) CFFbStory.onData(txt);
                          }
                        }
                      } catch(e) {}
                    })();
                """.trimIndent()

                wv.webViewClient = object : android.webkit.WebViewClient() {
                    override fun onPageStarted(view: android.webkit.WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                        super.onPageStarted(view, url, favicon)
                        view?.evaluateJavascript(hookJs, null)
                    }

                    override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        view?.evaluateJavascript(hookJs, null)
                        mainHandler.postDelayed({ view?.evaluateJavascript(scanJs, null) }, 1200L)
                        mainHandler.postDelayed({ view?.evaluateJavascript(scanJs, null) }, 3200L)
                        mainHandler.postDelayed({ view?.evaluateJavascript(scanJs, null) }, 5800L)
                    }

                    override fun onLoadResource(view: android.webkit.WebView?, url: String?) {
                        super.onLoadResource(view, url)
                        val u = url.orEmpty()
                        val low = u.lowercase(Locale.US)
                        if (u.startsWith("http") && ("fbcdn.net" in low || "video" in low) && ".mp4" in low && "audio" !in low) {
                            results.add("VID:$u")
                            if (foundMedia.compareAndSet(false, true)) {
                                mainHandler.postDelayed({
                                    if (finished.compareAndSet(false, true)) {
                                        cleanup(webViewRef)
                                        latch.countDown()
                                    }
                                }, 1800L)
                            }
                        }
                    }
                }
                activeHiddenWvCancel = {
                    if (finished.compareAndSet(false, true)) {
                        cleanup(webViewRef)
                        latch.countDown()
                    }
                }
                root.addView(wv)
                wv.loadUrl(storyUrl)
                mainHandler.postDelayed({
                    if (finished.compareAndSet(false, true)) {
                        cleanup(webViewRef)
                        latch.countDown()
                    }
                }, 14000L)
            } catch (_: Exception) {
                if (finished.compareAndSet(false, true)) {
                    cleanup(webViewRef)
                    latch.countDown()
                }
            }
        }
        try {
            latch.await(15500L, java.util.concurrent.TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
        }
        activeHiddenWvCancel = null
        return results.toList()
    }

    private fun bindViews() {
        txtEngineStatus = findViewById(R.id.txtEngineStatus)
        btnVpnTop = findViewById(R.id.btnVpnTop)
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
        storySelectorSection = findViewById(R.id.storySelectorSection)
        txtStorySelectorLabel = findViewById(R.id.txtStorySelectorLabel)
        btnDownloadAllStories = findViewById(R.id.btnDownloadAllStories)
        storySectionsWrap = findViewById(R.id.storySectionsWrap)
        storyStripContainer = findViewById(R.id.storyStripContainer)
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
        btnVpnTop.setOnClickListener { showVpnControlDialog() }
        listOf(btnVpnTop, btnUpdate, btnRefresh, btnSettings).forEach { attachPressSpring(it, strong = true) }
        listOf(btnLoad, btnPaste, btnDownload, btnPauseResume, btnCancel).forEach { attachPressSpring(it) }

        btnClearUrl.setOnClickListener {
            cancelActiveFetch()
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

        // Photo / Story carousel & fullscreen lightbox
        btnPhotoPrev.setOnClickListener {
            if ((currentMedia?.storyItems?.size ?: 0) > 1) shiftStoryPreview(-1) else shiftPhotoPreview(-1)
        }
        btnPhotoNext.setOnClickListener {
            if ((currentMedia?.storyItems?.size ?: 0) > 1) shiftStoryPreview(1) else shiftPhotoPreview(1)
        }
        btnDownloadAllStories.setOnClickListener { downloadAllStories() }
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

    private fun cancelActiveFetch() {
        autoLoadJob?.cancel()
        autoLoadJob = null
        activeFetchJob?.cancel()
        activeFetchJob = null
        activeHiddenWvCancel?.invoke()
        activeHiddenWvCancel = null
        isFetching = false
        activeFetchUrl = ""
        btnLoad.isEnabled = true
        btnLoad.text = "Load Media"
    }

    private fun resetUi() {
        cancelActiveFetch()
        cancelActiveDownload()
        releaseSpotifyPlayer()
        releaseVideoPreview()
        currentMedia = null
        currentStoryIndex = 0
        selectedStoryIndices.clear()
        isStoryRawOpen = false
        lastAutoLoadedUrl = ""
        urlInput.setText("")
        showError(null)
        spotifyCard.visibility = View.GONE
        previewCard.visibility = View.GONE
        trimCard.visibility = View.GONE
        storySelectorSection.visibility = View.GONE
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
        val isMultiStory = (media?.storyItems?.size ?: 0) > 1
        val tabBar = findViewById<View>(R.id.modeTabBar)
        if (isMultiStory) {
            // Simple, clutter-free multi-story mode: NO redundant Photos tab, NO IMAGE FORMAT, NO duplicate SELECT PHOTOS grid!
            tabBar?.visibility = View.GONE
            panelStandard.visibility = View.GONE
            photoSection.visibility = View.GONE
            switchCompatMp4.visibility = View.GONE
            gifOptions.visibility = View.GONE
            if (isStoryRawOpen && selectedMode == "raw") {
                panelRaw.visibility = View.VISIBLE
                trimCard.visibility = if (media != null && media.durationSec > 0) View.VISIBLE else View.GONE
                restoreVideoPreviewHeader()
            } else {
                panelRaw.visibility = View.GONE
                if (media?.hasPhotos == true) {
                    trimCard.visibility = View.GONE
                    releaseVideoPreview()
                    updatePhotoPreviewUi()
                } else {
                    trimCard.visibility = if (media != null && media.durationSec > 0) View.VISIBLE else View.GONE
                    restoreVideoPreviewHeader()
                }
            }
            return
        }
        tabBar?.visibility = View.VISIBLE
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
        updateStoryCarouselArrows()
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
            if ("/shorts/" in low || "/reel/" in low || "/reels/" in low || "/spotlight/" in low ||
            media.platform in listOf("instagram", "snapchat", "tiktok")) return true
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
                val singleUnknownFmt = avail.isEmpty() && (currentMedia?.formats?.size == 1)
                val qualities = when {
                    avail.size == 1 -> listOf(avail[0].toString())
                    singleUnknownFmt -> listOf("best")
                    avail.isNotEmpty() -> listOf("best") + avail.map { it.toString() }
                    else -> allVideoQualities
                }
                if (selectedVideoQuality !in qualities) {
                    selectedVideoQuality = qualities.firstOrNull { it == "1080" } ?: qualities.first()
                }
                qualities.forEach { q ->
                    val lbl = when {
                        q == "best" && singleUnknownFmt -> "Original"
                        q == "best" -> "Best"
                        q == "2160" -> "4K"
                        else -> "${q}p"
                    }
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

    private fun allRawFormatsForMedia(media: LoadedMedia?): List<FormatInfo> {
        if (media == null) return emptyList()
        if (media.storyItems.size > 1) {
            val out = mutableListOf<FormatInfo>()
            media.storyItems.forEachIndexed { idx, si ->
                val itemNum = idx + 1
                if (si.isVideo && si.extraFormats.isNotEmpty()) {
                    // Emit ALL proper raw formats (V+A, VID, AUD) for every video in an IG/FB carousel!
                    si.extraFormats.forEach { ef ->
                        out.add(
                            ef.copy(
                                formatId = "item-$itemNum-${ef.formatId}",
                                note = "Item $itemNum/${media.storyItems.size}${if (ef.note.isNotBlank()) " · ${ef.note}" else ""}"
                            )
                        )
                    }
                } else if (si.isVideo) {
                    out.add(
                        FormatInfo(
                            formatId = "story-$itemNum",
                            ext = "mp4",
                            kind = "video+audio",
                            width = si.width,
                            height = si.height,
                            fps = 0,
                            vcodec = si.vcodec,
                            acodec = si.acodec,
                            protocol = "https",
                            tbr = if (si.filesize > 0L && si.durationSec > 0L) (si.filesize * 8.0) / (si.durationSec * 1000.0) else 0.0,
                            filesize = si.filesize,
                            exactSize = si.exactSize,
                            url = si.url,
                            note = "Item $itemNum/${media.storyItems.size} · Clean MP4",
                            httpHeaders = si.httpHeaders
                        )
                    )
                } else {
                    out.add(
                        FormatInfo(
                            formatId = "story-$itemNum",
                            ext = "jpg",
                            kind = "photo",
                            width = si.width,
                            height = si.height,
                            fps = 0,
                            vcodec = "none",
                            acodec = "none",
                            protocol = "https",
                            tbr = 0.0,
                            filesize = si.filesize,
                            exactSize = si.exactSize,
                            url = si.url,
                            note = "Item $itemNum/${media.storyItems.size} · Original Photo",
                            httpHeaders = si.httpHeaders
                        )
                    )
                }
            }
            return out
        }
        return media.formats
    }

    private fun rawItemSortKey(formatId: String): Int = when {
        formatId.startsWith("story-") -> formatId.removePrefix("story-").toIntOrNull() ?: 999
        formatId.startsWith("item-") -> formatId.removePrefix("item-").substringBefore("-").toIntOrNull() ?: 999
        else -> 999
    }

    private fun rebuildRawList() {
        rawListContainer.removeAllViews()
        val formats = allRawFormatsForMedia(currentMedia)
            .filter { selectedRawFilter == "all" || it.kind == selectedRawFilter }
            .sortedWith(
                if ((currentMedia?.storyItems?.size ?: 0) > 1) {
                    compareBy<FormatInfo> { rawItemSortKey(it.formatId) }
                        .thenByDescending { if (it.kind == "video+audio") 3 else if (it.kind == "video") 2 else if (it.kind == "photo") 1 else 0 }
                        .thenByDescending { it.height }
                        .thenByDescending { it.filesize }
                } else {
                    compareByDescending<FormatInfo> { if (it.kind == "video+audio") 2 else if (it.kind == "video") 1 else 0 }
                        .thenByDescending { it.height }
                        .thenByDescending { it.tbr }
                        .thenByDescending { it.filesize }
                }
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
                "photo" -> if (p.isDark) "#C084FC" else "#7E22CE"
                else -> if (p.isDark) "#F59E0B" else "#B45309"
            }
            val typeLabel = when (f.kind) {
                "video+audio" -> "V+A"
                "video" -> "VID"
                "photo" -> "PHOTO"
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
            if (f.note.isNotBlank() && (f.formatId.startsWith("story-") || f.formatId.startsWith("item-"))) subParts.add(f.note)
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
            """https?://(?:www\.|m\.|music\.|mobile\.|open\.|t\.|vt\.|vm\.|story\.)?(?:youtube\.com|youtu\.be|instagram\.com|facebook\.com|fb\.watch|twitter\.com|x\.com|fxtwitter\.com|vxtwitter\.com|spotify\.com|spotify\.link|snapchat\.com|tiktok\.com)/\S+""",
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
        activeFetchJob?.cancel()
        activeHiddenWvCancel?.invoke()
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

        activeFetchJob = lifecycleScope.launch {
            try {
                val media = withContext(Dispatchers.IO) { MediaExtractors.extract(url, forceRefresh = forceRefresh) }
                if (activeFetchUrl != url) return@launch
                currentMedia = media
                lastAutoLoadedUrl = url
                currentPhotoIndex = 0
                currentStoryIndex = 0
                selectedStoryIndices.clear()
                isStoryRawOpen = false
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
                    badgePlatform.text = when (media.platform) {
                        "twitter" -> "X / TWITTER"
                        "snapchat" -> "SNAPCHAT"
                        "tiktok" -> "TIKTOK"
                        else -> media.platform.uppercase(Locale.US)
                    }
                    badgePlatform.backgroundTintList = ColorStateList.valueOf(
                        when (media.platform) {
                            "instagram" -> Color.parseColor("#E1306C")
                            "facebook" -> Color.parseColor("#1877F2")
                            "twitter" -> Color.parseColor("#1F2937")
                            "snapchat" -> Color.parseColor("#FFFC00")
                            "tiktok" -> Color.parseColor("#00E5DB")
                            else -> Color.parseColor("#FF4747")
                        }
                    )
                    badgePlatform.setTextColor(
                        if (media.platform in listOf("snapchat", "tiktok")) Color.parseColor("#111827")
                        else Color.WHITE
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
                } else if (media.availableQualities.isEmpty()) {
                    selectedVideoQuality = "best"
                }

                smoothShowCard(formatCard)
                updateTabStyles()
                applyModeVisibility()
                rebuildFormatChips()
                if (media.storyItems.size > 1) {
                    rebuildStorySelectorStrip()
                    storySelectorSection.visibility = View.VISIBLE
                    applyActiveStorySelection(0)
                } else {
                    storySelectorSection.visibility = View.GONE
                }
                if (media.hasPhotos) {
                    rebuildPhotoGrid()
                    updatePhotoPreviewUi()
                }
                if (media.formats.isNotEmpty()) rebuildRawList()
                updateClipBadgeAndSummary()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                if (activeFetchUrl == url) {
                    clearLoadedMediaOnError()
                    showError(e.message ?: "Could not load media.")
                }
            } finally {
                if (activeFetchUrl == url || activeFetchUrl.isBlank()) {
                    isFetching = false
                    activeFetchUrl = ""
                    btnLoad.isEnabled = true
                    btnLoad.text = "Load Media"
                }
            }
        }
    }

    private fun clearLoadedMediaOnError() {
        releaseSpotifyPlayer()
        releaseVideoPreview()
        currentMedia = null
        currentStoryIndex = 0
        selectedStoryIndices.clear()
        isStoryRawOpen = false
        inputRawId.setText("")
        spotifyCard.visibility = View.GONE
        previewCard.visibility = View.GONE
        trimCard.visibility = View.GONE
        storySelectorSection.visibility = View.GONE
        formatCard.visibility = View.GONE
        txtSizeBadge.visibility = View.GONE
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

    // --- Multi-Story Selector Strip (Instagram Stories & Snapchat Stories) ---

    private fun updateStoryCarouselArrows() {
        val total = currentMedia?.storyItems?.size ?: 0
        if (total > 1) {
            btnPhotoPrev.visibility = View.VISIBLE
            btnPhotoNext.visibility = View.VISIBLE
            badgePhotoCounter.visibility = View.VISIBLE
            badgePhotoCounter.text = "Story ${currentStoryIndex + 1} / $total"
        }
    }

    private fun shiftStoryPreview(delta: Int) {
        val total = currentMedia?.storyItems?.size ?: 0
        if (total <= 1) return
        val next = (currentStoryIndex + delta + total) % total
        applyActiveStorySelection(next)
    }

    private fun buildMediaForStory(base: LoadedMedia, idx: Int): LoadedMedia {
        val items = base.storyItems
        if (items.isEmpty()) return base
        val safeIdx = idx.coerceIn(0, items.lastIndex)
        val si = items[safeIdx]
        val tier = if (si.isVideo) {
            val short = minOf(si.width, si.height)
            when {
                si.width <= 0 || si.height <= 0 -> 0
                short >= 1800 -> 2160
                short >= 1200 -> 1440
                short >= 900 -> 1080
                short >= 620 -> 720
                short >= 480 -> 540
                short >= 400 -> 480
                short >= 300 -> 360
                short >= 200 -> 240
                else -> 144
            }
        } else 0
        val fList = if (si.isVideo) {
            if (si.extraFormats.isNotEmpty()) {
                si.extraFormats
            } else if (!si.audioUrl.isNullOrBlank()) {
                listOf(
                    FormatInfo(
                        formatId = "story-${safeIdx + 1}-v",
                        ext = "mp4",
                        kind = "video",
                        width = si.width,
                        height = si.height,
                        fps = 0,
                        vcodec = si.vcodec,
                        acodec = "none",
                        protocol = "https",
                        tbr = 0.0,
                        filesize = si.filesize,
                        exactSize = si.exactSize,
                        url = si.url,
                        note = "Item ${safeIdx + 1}/${items.size} (video)",
                        httpHeaders = si.httpHeaders
                    ),
                    FormatInfo(
                        formatId = "story-${safeIdx + 1}-a",
                        ext = "m4a",
                        kind = "audio",
                        width = 0,
                        height = 0,
                        fps = 0,
                        vcodec = "none",
                        acodec = si.acodec,
                        protocol = "https",
                        tbr = 128.0,
                        filesize = 0L,
                        exactSize = false,
                        url = si.audioUrl,
                        note = "Item ${safeIdx + 1}/${items.size} (audio)",
                        httpHeaders = si.httpHeaders
                    )
                )
            } else {
                listOf(
                    FormatInfo(
                        formatId = "story-${safeIdx + 1}",
                        ext = "mp4",
                        kind = "video+audio",
                        width = si.width,
                        height = si.height,
                        fps = 0,
                        vcodec = si.vcodec,
                        acodec = si.acodec,
                        protocol = "https",
                        tbr = if (si.filesize > 0L && si.durationSec > 0L) (si.filesize * 8.0) / (si.durationSec * 1000.0) else 0.0,
                        filesize = si.filesize,
                        exactSize = si.exactSize,
                        url = si.url,
                        note = "Story ${safeIdx + 1}/${items.size}",
                        httpHeaders = si.httpHeaders
                    )
                )
            }
        } else emptyList()
        val pList = if (!si.isVideo) {
            listOf(PhotoItem(1, si.url, si.width, si.height, "jpg", si.filesize, si.exactSize))
        } else emptyList()
        val stdTiers = if (si.isVideo && si.extraFormats.isNotEmpty()) {
            listOf(2160, 1440, 1080, 720, 540, 480, 360, 240, 144).filter { q ->
                si.extraFormats.any { ef -> ef.kind != "audio" && shortQualityTier(ef.width, ef.height) in (q - 40)..(q + 40) }
            }
        } else if (tier > 0) listOf(tier) else emptyList()
        return base.copy(
            mediaType = if (si.isVideo) "video" else "photo",
            durationSec = si.durationSec,
            thumbUrl = si.thumbUrl ?: si.url,
            hasVideos = si.isVideo,
            hasPhotos = !si.isVideo,
            availableQualities = stdTiers,
            formats = fList,
            photos = pList,
            previewUrl = if (si.isVideo) si.url else null,
            previewAudioUrl = if (si.isVideo) si.audioUrl else null,
            previewHeaders = si.httpHeaders
        )
    }

    private fun applyActiveStorySelection(idx: Int) {
        val base = currentMedia ?: return
        val items = base.storyItems
        if (items.isEmpty()) return
        val safeIdx = idx.coerceIn(0, items.lastIndex)
        currentStoryIndex = safeIdx
        val si = items[safeIdx]
        val updated = buildMediaForStory(base, safeIdx)
        currentMedia = updated
        currentPhotoIndex = 0
        selectedPhotoIndices.clear()
        for (i in updated.photos.indices) selectedPhotoIndices.add(i)

        releaseVideoPreview()
        currentVideoWidth = si.width
        currentVideoHeight = si.height
        previewQualityOptions = buildPreviewQualityOptions(updated)
        activePreviewQualityLabel = "Auto"

        imgThumb.visibility = View.VISIBLE
        videoPreview.visibility = View.GONE
        imgThumb.load(updated.thumbUrl) { crossfade(true) }
        if (si.width > 0 && si.height > 0) {
            applyPreviewAspectRatio(videoPreview, si.width, si.height)
        }
        badgeDuration.text = if (si.isVideo && si.durationSec > 0) formatClock(si.durationSec) else ""
        badgeDuration.visibility = if (si.isVideo && si.durationSec > 0) View.VISIBLE else View.GONE

        tabVideo.visibility = if (updated.hasVideos) View.VISIBLE else View.GONE
        tabAudio.visibility = if (updated.hasVideos) View.VISIBLE else View.GONE
        tabPhoto.visibility = if (updated.hasPhotos) View.VISIBLE else View.GONE
        tabRaw.visibility = if (updated.formats.isNotEmpty()) View.VISIBLE else View.GONE

        selectedMode = if (si.isVideo) "video" else "photo"
        selectedVideoQuality = updated.availableQualities.firstOrNull()?.toString() ?: "best"

        setupTrimForMedia(updated)
        updateTabStyles()
        applyModeVisibility()
        rebuildFormatChips()
        if (updated.hasPhotos) {
            rebuildPhotoGrid()
            updatePhotoPreviewUi()
        }
        if (updated.formats.isNotEmpty()) rebuildRawList()
        rebuildStorySelectorStrip()
        updateStoryCarouselArrows()
        updateClipBadgeAndSummary()
    }

    private fun buildStoryTileCard(
        idx: Int,
        si: StoryItem,
        active: Boolean,
        p: ThemeColors,
        d: Float
    ): View {
        val checked = idx in selectedStoryIndices
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val lp = LinearLayout.LayoutParams((78f * d).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT)
            lp.marginEnd = (8f * d).toInt()
            layoutParams = lp
            setPadding((4f * d).toInt(), (4f * d).toInt(), (4f * d).toInt(), (6f * d).toInt())
            background = makeRoundedBg(
                fill = if (active || checked) p.chipActiveBg else p.inputBg,
                stroke = if (active) p.accent else if (checked) Color.parseColor("#22C55E") else p.inputBorder,
                radiusDp = 10f,
                strokeDp = if (active || checked) 2f else 1f
            )
            setOnClickListener {
                if (currentStoryIndex != idx) applyActiveStorySelection(idx)
            }
        }

        val imgWrap = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, (88f * d).toInt())
        }
        val iv = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(Color.BLACK)
            load(si.thumbUrl ?: si.url) { crossfade(true) }
        }
        val kindBadge = TextView(this).apply {
            text = if (si.isVideo) {
                if (si.durationSec > 0) "▶ ${si.durationSec}s" else "▶ VID"
            } else "PHOTO"
            setTextColor(Color.WHITE)
            textSize = 9f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding((5f * d).toInt(), (2f * d).toInt(), (5f * d).toInt(), (2f * d).toInt())
            background = makeRoundedBg(Color.parseColor("#B3000000"), null, 4f)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.START
            ).apply { setMargins((3f * d).toInt(), 0, 0, (3f * d).toInt()) }
        }
        val numBadge = TextView(this).apply {
            text = "${idx + 1}"
            setTextColor(Color.WHITE)
            textSize = 9.5f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding((5f * d).toInt(), (1f * d).toInt(), (5f * d).toInt(), (1f * d).toInt())
            background = makeRoundedBg(if (active) p.accent else Color.parseColor("#B3000000"), null, 4f)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.END
            ).apply { setMargins(0, (3f * d).toInt(), (3f * d).toInt(), 0) }
        }
        // Unified multi-select checkbox on EVERY story card (videos AND photos!)
        val cb = TextView(this).apply {
            text = if (checked) "✓" else ""
            setTextColor(Color.WHITE)
            textSize = 11f
            setTypeface(null, android.graphics.Typeface.BOLD)
            gravity = Gravity.CENTER
            background = makeRoundedBg(
                fill = if (checked) Color.parseColor("#22C55E") else Color.parseColor("#99000000"),
                stroke = if (checked) Color.parseColor("#22C55E") else Color.WHITE,
                radiusDp = 11f,
                strokeDp = 1.2f
            )
            layoutParams = FrameLayout.LayoutParams((22f * d).toInt(), (22f * d).toInt(), Gravity.TOP or Gravity.START).apply {
                setMargins((3f * d).toInt(), (3f * d).toInt(), 0, 0)
            }
            setOnClickListener {
                if (idx in selectedStoryIndices) selectedStoryIndices.remove(idx)
                else selectedStoryIndices.add(idx)
                rebuildStorySelectorStrip()
                updateSummaryAndSize()
            }
        }
        imgWrap.addView(iv)
        imgWrap.addView(kindBadge)
        imgWrap.addView(numBadge)
        imgWrap.addView(cb)

        card.addView(imgWrap)
        val ageLabel = if (si.timestampSec > 0L) {
            val diffMin = ((System.currentTimeMillis() / 1000L) - si.timestampSec).coerceAtLeast(0L) / 60L
            when {
                diffMin < 1L -> "just now"
                diffMin < 60L -> "${diffMin}m ago"
                diffMin < 1440L -> "${diffMin / 60L}h ago"
                else -> "${diffMin / 1440L}d ago"
            }
        } else ""
        val szLabel = TextView(this).apply {
            val baseTxt = if (si.filesize > 0L) formatBytes(si.filesize) else if (si.isVideo) "MP4" else "JPG"
            text = if (ageLabel.isNotBlank()) "$baseTxt · $ageLabel" else baseTxt
            setTextColor(if (active) p.text else p.textSoft)
            textSize = 9f
            setTypeface(null, if (active) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            maxLines = 1
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = (4f * d).toInt()
            }
        }
        card.addView(szLabel)
        return card
    }

    private fun downloadSelectedStories(indicesOverride: List<Int>? = null) {
        val base = currentMedia ?: return
        val items = base.storyItems
        val chosen = (indicesOverride ?: selectedStoryIndices.sorted()).filter { it in items.indices }
        if (chosen.isEmpty()) return
        autoHideProgressJob?.cancel()
        val stemBase = base.author.removePrefix("@").ifBlank { base.title.substringBefore(" (") }
        chosen.forEach { idx ->
            val si = items[idx]
            val singleMedia = buildMediaForStory(base, idx).copy(title = "$stemBase Story ${idx + 1}")
            downloadQueue.add(
                DownloadTask(
                    media = singleMedia,
                    mode = if (si.isVideo) "video" else "photo",
                    videoFormat = "mp4",
                    videoQuality = singleMedia.availableQualities.firstOrNull()?.toString() ?: "best",
                    audioFormat = selectedAudioFormat,
                    audioBitrate = selectedAudioBitrate,
                    photoFormat = "original",
                    photoQuality = photoQuality,
                    photoIndices = if (si.isVideo) emptyList() else listOf(0),
                    zipPhotos = false,
                    compatH264 = false,
                    accurateReencode = false,
                    gifFps = gifFps,
                    gifWidth = gifWidth,
                    rawId = "",
                    startSec = null,
                    endSec = null,
                    summaryLabel = run {
                        val isMutedVid = si.isVideo && si.acodec == "none" && si.audioUrl.isNullOrBlank() &&
                            si.extraFormats.none { it.kind == "audio" || it.kind == "video+audio" }
                        when {
                            isMutedVid -> "Story ${idx + 1}/${items.size} · MP4 (No audio)"
                            si.isVideo -> "Story ${idx + 1}/${items.size} · Original MP4"
                            else -> "Story ${idx + 1}/${items.size} · Original Photo"
                        }
                    },
                    storyItemIndex = idx + 1
                )
            )
        }
        progressCard.visibility = View.VISIBLE
        Toast.makeText(this, "Queued ${chosen.size} item(s) in original format!", Toast.LENGTH_SHORT).show()
        if (!isQueueRunning && activeTask == null && !ytDlpPausedForResume) processNextInQueue()
        else { renderQueueUi(); updateSummaryAndSize() }
    }

    private fun rebuildStorySelectorStrip() {
        val base = currentMedia ?: return
        val items = base.storyItems
        storySectionsWrap.removeAllViews()
        storyStripContainer.removeAllViews()
        if (items.size <= 1) {
            storySelectorSection.visibility = View.GONE
            return
        }
        storySelectorSection.visibility = View.VISIBLE
        val videoEntries = items.mapIndexedNotNull { i, si -> if (si.isVideo) i to si else null }
        val photoEntries = items.mapIndexedNotNull { i, si -> if (!si.isVideo) i to si else null }
        val isMixedSnap = base.platform == "snapchat" && videoEntries.isNotEmpty() && photoEntries.isNotEmpty()
        btnDownloadAllStories.text = "Download All (${items.size})"

        val p = themePalette()
        val d = resources.displayMetrics.density

        // Clean unified action bar: All | None | Raw Formats
        val selCount = selectedStoryIndices.count { it in items.indices }
        val actionBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = (6f * d).toInt()
                bottomMargin = (4f * d).toInt()
            }
        }
        actionBar.addView(TextView(this).apply {
            text = if (selCount > 0) "$selCount of ${items.size} selected" else "Tap ✓ to multi-select"
            setTextColor(if (selCount > 0) Color.parseColor(if (p.isDark) "#4ADE80" else "#15803D") else p.textMuted)
            textSize = 10.5f
            setTypeface(null, if (selCount > 0) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        actionBar.addView(TextView(this).apply {
            text = "Select All"
            setTextColor(p.text)
            textSize = 11f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding((7f * d).toInt(), (4f * d).toInt(), (7f * d).toInt(), (4f * d).toInt())
            setOnClickListener {
                items.indices.forEach { selectedStoryIndices.add(it) }
                rebuildStorySelectorStrip()
                updateSummaryAndSize()
            }
        })
        actionBar.addView(TextView(this).apply {
            text = "None"
            setTextColor(p.textSoft)
            textSize = 11f
            setPadding((6f * d).toInt(), (4f * d).toInt(), (6f * d).toInt(), (4f * d).toInt())
            setOnClickListener {
                selectedStoryIndices.clear()
                rebuildStorySelectorStrip()
                updateSummaryAndSize()
            }
        })
        val rawBtn = TextView(this).apply {
            text = if (isStoryRawOpen) "Hide Raw" else "Raw Formats"
            setTextColor(if (isStoryRawOpen) Color.WHITE else p.text)
            textSize = 10.5f
            setTypeface(null, android.graphics.Typeface.BOLD)
            background = makeRoundedBg(
                fill = if (isStoryRawOpen) p.accent else p.inputBg,
                stroke = if (isStoryRawOpen) p.accent else p.inputBorder,
                radiusDp = 7f
            )
            setPadding((8f * d).toInt(), (4f * d).toInt(), (8f * d).toInt(), (4f * d).toInt())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginStart = (4f * d).toInt()
            }
            setOnClickListener {
                isStoryRawOpen = !isStoryRawOpen
                selectedMode = if (isStoryRawOpen) "raw" else if (currentMedia?.hasPhotos == true) "photo" else "video"
                if (isStoryRawOpen) rebuildRawList()
                applyModeVisibility()
                rebuildStorySelectorStrip()
                updateSummaryAndSize()
            }
        }
        actionBar.addView(rawBtn)
        storySectionsWrap.addView(actionBar)

        fun addStripRow(entries: List<Pair<Int, StoryItem>>, topMarginDp: Int = 4) {
            val hsv = android.widget.HorizontalScrollView(this).apply {
                isHorizontalScrollBarEnabled = true
                isScrollbarFadingEnabled = false
                setPadding(0, 0, 0, (4f * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    topMargin = (topMarginDp * d).toInt()
                }
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            entries.forEach { (idx, si) ->
                row.addView(buildStoryTileCard(idx, si, idx == currentStoryIndex, p, d))
            }
            hsv.addView(row)
            storySectionsWrap.addView(hsv)
        }

        // Always keep Snapchat 24h stories AND IG/FB mixed carousels in ONE exact chronological / post serial strip!
        val hasTimestamps = items.any { it.timestampSec > 0L }
        txtStorySelectorLabel.text = when {
            base.platform == "snapchat" && hasTimestamps ->
                "SNAPCHAT 24H STORIES (${items.size} · OLDEST → NEWEST)"
            isMixedSnap ->
                "SNAPCHAT STORY (${items.size}: ${videoEntries.size} VID · ${photoEntries.size} PHOTO)"
            videoEntries.isNotEmpty() && photoEntries.isNotEmpty() ->
                "POST CAROUSEL (${videoEntries.size} VID · ${photoEntries.size} PHOTO)"
            else ->
                "STORIES (${items.size}) · ORIGINAL FORMAT"
        }
        addStripRow(items.mapIndexed { i, si -> i to si }, topMarginDp = 4)
    }

    private fun downloadAllStories() {
        val base = currentMedia ?: return
        val items = base.storyItems
        if (items.size <= 1) return
        autoHideProgressJob?.cancel()
        val stemBase = base.author.removePrefix("@").ifBlank { base.title.substringBefore(" (") }
        items.forEachIndexed { idx, si ->
            val singleMedia = buildMediaForStory(base, idx).copy(title = "$stemBase Story ${idx + 1}")
            val mode = if (si.isVideo) "video" else "photo"
            val label = if (si.isVideo) "Story ${idx + 1}/${items.size} · MP4" else "Story ${idx + 1}/${items.size} · Photo"
            val task = DownloadTask(
                media = singleMedia,
                mode = mode,
                videoFormat = "mp4",
                videoQuality = singleMedia.availableQualities.firstOrNull()?.toString() ?: "best",
                audioFormat = selectedAudioFormat,
                audioBitrate = selectedAudioBitrate,
                photoFormat = "original",
                photoQuality = photoQuality,
                photoIndices = if (si.isVideo) emptyList() else listOf(0),
                zipPhotos = false,
                compatH264 = false,
                accurateReencode = false,
                gifFps = gifFps,
                gifWidth = gifWidth,
                rawId = "",
                startSec = null,
                endSec = null,
                summaryLabel = label,
                storyItemIndex = idx + 1
            )
            downloadQueue.add(task)
        }
        progressCard.visibility = View.VISIBLE
        Toast.makeText(this, "Queued all ${items.size} stories!", Toast.LENGTH_SHORT).show()
        if (!isQueueRunning && activeTask == null && !ytDlpPausedForResume) {
            processNextInQueue()
        } else {
            renderQueueUi()
            updateSummaryAndSize()
        }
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
        val isMultiStory = media.storyItems.size > 1
        btnPhotoPrev.visibility = if (multi || isMultiStory) View.VISIBLE else View.GONE
        btnPhotoNext.visibility = if (multi || isMultiStory) View.VISIBLE else View.GONE
        badgePhotoCounter.visibility = if (multi || isMultiStory) View.VISIBLE else View.GONE
        badgePhotoCounter.text = if (isMultiStory) "Story ${currentStoryIndex + 1} / ${media.storyItems.size}" else "${idx + 1} / ${photos.size}"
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
        if (media != null && media.storyItems.size > 1 && selectedMode != "raw") {
            val items = media.storyItems
            val sel = selectedStoryIndices.filter { it in items.indices }.sorted()
            val busy = activeTask != null || isQueueRunning
            if (sel.isNotEmpty()) {
                val sumBytes = sel.sumOf { items[it].filesize }
                val vidCnt = sel.count { items[it].isVideo }
                val phoCnt = sel.size - vidCnt
                val breakdown = buildList {
                    if (vidCnt > 0) add("$vidCnt ${if (vidCnt == 1) "video" else "videos"}")
                    if (phoCnt > 0) add("$phoCnt ${if (phoCnt == 1) "photo" else "photos"}")
                }.joinToString(" + ")
                txtSummary.text = "Selected: $breakdown · Original format"
                txtSizeBadge.text = if (sumBytes > 0L) formatBytes(sumBytes) else ""
                txtSizeBadge.visibility = if (sumBytes > 0L) View.VISIBLE else View.GONE
                btnDownload.isEnabled = true
                btnDownload.text = if (busy) "Add ${sel.size} Selected to Queue" else "Download Selected (${sel.size})"
            } else {
                val cur = items.getOrNull(currentStoryIndex)
                val kind = if (cur?.isVideo == true) "Original MP4" else "Original Photo"
                txtSummary.text = "Story ${currentStoryIndex + 1}/${items.size} · $kind"
                val sz = cur?.filesize ?: 0L
                txtSizeBadge.text = if (sz > 0L) formatBytes(sz) else ""
                txtSizeBadge.visibility = if (sz > 0L) View.VISIBLE else View.GONE
                btnDownload.isEnabled = true
                btnDownload.text = if (busy) "Add Story ${currentStoryIndex + 1}/${items.size} to Queue" else "Download Story ${currentStoryIndex + 1}/${items.size}"
            }
            return
        }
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
                        val f = allRawFormatsForMedia(media).firstOrNull { it.formatId == pid }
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
                val isMultiStory = (media?.storyItems?.size ?: 0) > 1
                val storyTotal = media?.storyItems?.size ?: 0
                txtSummary.text = if (isMultiStory) "Story ${currentStoryIndex + 1}/$storyTotal · $fmtLabel Photo" else "$fmtLabel · $count ${if (count == 1) "photo" else "photos"}$zipLabel"
                btnDownload.isEnabled = count > 0
                val busy = activeTask != null || isQueueRunning
                btnDownload.text = when {
                    count == 0 -> "Select at least 1 photo"
                    isMultiStory && busy -> "Add Story ${currentStoryIndex + 1}/$storyTotal to Queue"
                    isMultiStory -> "Download Story ${currentStoryIndex + 1}/$storyTotal"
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
                val qLabel = when {
                    selectedVideoQuality == "best" && media != null && media.availableQualities.isEmpty() && media.formats.size == 1 -> "Original"
                    selectedVideoQuality == "best" -> "Best"
                    selectedVideoQuality == "2160" -> "4K"
                    else -> "${selectedVideoQuality}p"
                }
                val sel = if (media != null) resolveSelectedVideo(media, isTrimmed) else null
                val vc = sel?.videoFmt?.vcodec?.lowercase(Locale.US).orEmpty()
                val alreadyH264 = isH264Codec(vc)
                val wantH264 = selectedVideoFormat == "mp4" && switchCompatMp4.isChecked
                // Clarify H.264 toggle honestly when the stream is already native H.264 (IG/Snapchat)!
                if (selectedVideoFormat == "mp4") {
                    switchCompatMp4.text = if (alreadyH264 && media != null && media.formats.none { isKnownNonH264Codec(it.vcodec) }) {
                        "Universal H.264 / AAC (already H.264)"
                    } else {
                        "Universal H.264 / AAC (smooth mobile playback)"
                    }
                }
                val codecTag = when {
                    selectedVideoFormat == "gif" -> " · ${gifFps}fps/${gifWidth}px"
                    media != null && sel != null -> {
                        val clipDurNow = getEffectiveClipDuration()
                        val autoExact = isTrimmed && shouldAutoReencodeTrim(media, clipDurNow, sel.videoFmt, selectedVideoFormat)
                        val willTranscode = isKnownNonH264Codec(vc) &&
                            (autoExact || (!isTrimmed && wantH264))
                        when {
                            willTranscode -> " · H.264*"
                            vc.startsWith("vp9") || vc.startsWith("vp09") -> " · VP9"
                            vc.startsWith("av01") || vc.startsWith("av1") -> " · AV1"
                            vc.startsWith("hevc") || vc.startsWith("hev1") || vc.startsWith("hvc1") -> " · HEVC"
                            alreadyH264 || wantH264 -> " · H.264"
                            else -> ""
                        }
                    }
                    selectedVideoFormat == "mp4" && switchCompatMp4.isChecked -> " · H.264"
                    else -> ""
                }
                val isMultiStory = (media?.storyItems?.size ?: 0) > 1
                val storyTotal = media?.storyItems?.size ?: 0
                txtSummary.text = if (isMultiStory) "Story ${currentStoryIndex + 1}/$storyTotal · ${selectedVideoFormat.uppercase(Locale.US)} · $qLabel$codecTag · $trimText"
                    else "${selectedVideoFormat.uppercase(Locale.US)} · $qLabel$codecTag · $trimText"
                btnDownload.isEnabled = media != null
                btnDownload.text = when {
                    isMultiStory && (activeTask != null || isQueueRunning) -> "Add Story ${currentStoryIndex + 1}/$storyTotal to Queue"
                    isMultiStory -> "Download Story ${currentStoryIndex + 1}/$storyTotal"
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
        // Strictly respect the user's Universal H.264 / AAC toggle across ALL platforms (YT, IG, FB, X, Snapchat, TikTok).
        // When OFF, compact native AV1/VP9 streams are kept instead of forcing H.264!
        val preferH264 = videoFormat == "mp4" && compatH264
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
        val cappedH264Bytes = { dSec: Long -> (((2600.0 + 128.0) * 1000.0) / 8.0) * dSec }
        if (totalBytes > 0L && isTrimmed && dur > 0L && clipDur > 0L) {
            val baseClipBytes = (totalBytes.toDouble() * clipDur.toDouble()) / dur.toDouble()
            // Auto Cut: frame-accurate only for short <=45s H.264 clips; instant -c copy for long/4K/AV1/VP9!
            totalBytes = if (autoExact && videoFmt != null) {
                minOf(baseClipBytes * 1.12, cappedH264Bytes(clipDur)).roundToLong()
            } else {
                baseClipBytes.roundToLong()
            }
            isExact = false
        } else if (totalBytes > 0L && !isTrimmed && videoFmt != null && preferH264 && isKnownNonH264Codec(videoFmt.vcodec) && dur > 0L) {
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
        val notifEta = if (dp.etaSec > 0) " · ETA ${dp.etaSec}s" else ""
        val notifBytes = if (bytesStr.isNotBlank()) " · $bytesStr" else ""
        updateDownloadNotif(
            title = activeTask?.media?.title ?: lastNotifTitle,
            statusText = "$labelPrefix${if (dp.percent >= 0) " ${dp.percent}%" else ""}$notifBytes$notifSpeed$notifEta",
            percent = dp.percent,
            indeterminate = dp.percent < 0
        )
    }

    private fun startDownload() {
        val media = currentMedia ?: return
        if (media.storyItems.size > 1 && selectedMode != "raw" && selectedStoryIndices.isNotEmpty()) {
            downloadSelectedStories()
            return
        }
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
        if (selectedMode == "raw" && media.storyItems.size > 1 && rawId.startsWith("story-")) {
            val sIdx = rawId.removePrefix("story-").toIntOrNull()?.minus(1)
            if (sIdx != null && sIdx in media.storyItems.indices) {
                downloadSelectedStories(listOf(sIdx))
                return
            }
        }
        if (selectedMode == "raw" && media.storyItems.size > 1 && rawId.startsWith("item-")) {
            val rest = rawId.removePrefix("item-")
            val itemNum = rest.substringBefore("-").toIntOrNull()
            val realFid = rest.substringAfter("-", "")
            val sIdx = itemNum?.minus(1)
            if (sIdx != null && sIdx in media.storyItems.indices && realFid.isNotBlank()) {
                val baseStem = media.author.removePrefix("@").ifBlank { media.title.substringBefore(" (") }
                val singleMedia = buildMediaForStory(media, sIdx).copy(title = "$baseStem Item $itemNum")
                autoHideProgressJob?.cancel()
                downloadQueue.add(
                    DownloadTask(
                        media = singleMedia,
                        mode = "raw",
                        videoFormat = selectedVideoFormat,
                        videoQuality = selectedVideoQuality,
                        audioFormat = selectedAudioFormat,
                        audioBitrate = selectedAudioBitrate,
                        photoFormat = selectedPhotoFormat,
                        photoQuality = photoQuality,
                        photoIndices = emptyList(),
                        zipPhotos = false,
                        compatH264 = false,
                        accurateReencode = false,
                        gifFps = gifFps,
                        gifWidth = gifWidth,
                        rawId = realFid,
                        startSec = null,
                        endSec = null,
                        summaryLabel = "Item $itemNum · Raw $realFid",
                        storyItemIndex = itemNum
                    )
                )
                progressCard.visibility = View.VISIBLE
                if (!isQueueRunning && activeTask == null && !ytDlpPausedForResume) processNextInQueue()
                else { renderQueueUi(); updateSummaryAndSize() }
                return
            }
        }
        if (selectedMode == "photo" && selectedPhotoIndices.isEmpty()) {
            showError("Select at least one photo to download.")
            return
        }
        showError(null)
        autoHideProgressJob?.cancel()

        val summaryLbl = txtSummary.text.toString()
        val taskMedia = if (media.storyItems.size > 1) {
            val baseStem = media.author.removePrefix("@").ifBlank { media.title.substringBefore(" (") }
            media.copy(title = "$baseStem Story ${currentStoryIndex + 1}")
        } else media
        val task = DownloadTask(
            media = taskMedia,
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
                finishDownloadNotif(task.media.title, resultText, isSuccess = true, savedFilesForNotif = savedFiles)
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
                val hasNoAudioAnywhere = media.formats.none { it.kind == "audio" }
                if ((best.kind == "video+audio" || (best.kind == "video" && hasNoAudioAnywhere)) &&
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
                    // Route YouTube directly to yt-dlp (visionos) so googlevideo.com HTTP 403 never stalls or restarts progress at 8–10%.
                    // Non-YouTube platforms keep FastDownloader (4x Range) untouched!
                    val allowDirectYt = media.platform != "youtube"
                    val needH264 = task.mode == "video" && task.videoFormat == "mp4" && task.compatH264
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
                            val runPair: (FormatInfo, FormatInfo) -> Pair<Boolean, Boolean> = { vFmt, aFmt ->
                                vDone.set(0L)
                                aDone.set(0L)
                                var okA = false
                                val aThread = Thread {
                                    okA = FastDownloader.downloadDirect(
                                        url = aFmt.url,
                                        destFile = tmpA,
                                        headers = aFmt.httpHeaders,
                                        knownTotalBytes = aFmt.filesize,
                                        isCancelled = { cancelFlag },
                                        isPaused = { pauseFlag },
                                        onProgress = { dp ->
                                            aDone.set(dp.bytesDone)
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
                                }
                                aThread.start()
                                val okV = FastDownloader.downloadDirect(
                                    url = vFmt.url,
                                    destFile = tmpV,
                                    headers = vFmt.httpHeaders,
                                    knownTotalBytes = vFmt.filesize,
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
                                okV to okA
                            }
                            val firstTry = runPair(vf, af)
                            vOk = firstTry.first
                            aOk = firstTry.second
                            // On YouTube, if the cached stream URL expired or returned 403, refresh once and retry!
                            if ((!vOk || !aOk) && !cancelFlag && media.platform == "youtube") {
                                try {
                                    ClipFetchApp.appendLog("DL", "Refreshing YouTube stream URLs after partial failure…")
                                    val freshMedia = MediaExtractors.extract(media.targetUrl, forceRefresh = true)
                                    val freshSel = resolveSelectedVideo(
                                        media = freshMedia,
                                        isTrimmed = false,
                                        videoFormat = task.videoFormat,
                                        videoQuality = task.videoQuality,
                                        compatH264 = task.compatH264,
                                        accurateReencode = task.accurateReencode,
                                        clipDurOverride = clipDur
                                    )
                                    if (freshSel.videoFmt != null && freshSel.audioFmt != null) {
                                        val secondTry = runPair(freshSel.videoFmt, freshSel.audioFmt)
                                        vOk = secondTry.first
                                        aOk = secondTry.second
                                    }
                                } catch (_: Exception) {}
                            }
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
                    fun buildDownloadRequest(ytClientOverride: String? = null): YoutubeDLRequest = YoutubeDLRequest(media.targetUrl).apply {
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
                        if (media.platform != "youtube" && task.storyItemIndex > 0) {
                            // Carousel fallback: download ONLY the requested item so yt-dlp never crashes on photo slides!
                            addOption("--playlist-items", "${task.storyItemIndex}")
                        } else {
                            addOption("--no-playlist")
                        }
                        addOption("--no-check-certificates")
                        addOption("--socket-timeout", "20")
                        addOption("--retries", "5")
                        addOption("--fragment-retries", "10")
                        addOption("--file-access-retries", "3")
                        addOption("--retry-sleep", "linear=1::2")
                        addOption("--concurrent-fragments", "6")
                        addOption("--buffer-size", "16M")
                        addOption("--http-chunk-size", "10M")
                        if (CookieStore.hasCookiesFile(this@MainActivity)) {
                            addOption("--cookies", CookieStore.getFile(this@MainActivity).absolutePath)
                        }
                        if (media.platform == "youtube") {
                            // Restored previous working v3.6.5 YouTube configuration (no SABR-only player_client override!)
                            if (ytClientOverride != null) {
                                addOption("--extractor-args", "youtube:player_client=$ytClientOverride")
                            } else {
                                addOption("--no-js-runtimes")
                                addOption("--extractor-args", "youtube:skip=hls,dash,translated_subs")
                            }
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
                    val ytProgressHandler: (Float, Long, String) -> Unit = { progress, eta, line ->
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
                                val totTxt = ofRegex.find(line)?.groupValues?.get(1).orEmpty()
                                val etaTxt = if (eta > 0) " · ETA ${eta}s" else ""
                                updateDownloadNotif(
                                    media.title,
                                    "${if (isTrimmed) "Trimming…" else "Downloading…"} $displayPct%${if (totTxt.isNotBlank()) " · $totTxt" else ""}${if (spdTxt.isNotBlank()) " · $spdTxt" else ""}$etaTxt",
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
                    try {
                        ClipFetchApp.executeYtDlpFast(
                            requestBuilder = { buildDownloadRequest() },
                            processId = pid,
                            allowQuickJsFallback = false,
                            isCancelled = { cancelFlag },
                            onProgress = ytProgressHandler
                        )
                    } catch (e: Exception) {
                        val msg = e.message.orEmpty()
                        if (!cancelFlag && media.platform == "youtube" && ("403" in msg || "forbidden" in msg.lowercase(Locale.US) || "po token" in msg.lowercase(Locale.US))) {
                            ClipFetchApp.appendLog("yt-dlp", "HTTP 403 on primary YT clients — retrying with mweb,tv,web_embedded…")
                            runOnUiThread { txtProgressStage.text = "Retrying stream…" }
                            ClipFetchApp.executeYtDlpFast(
                                requestBuilder = { buildDownloadRequest("mweb,tv,web_embedded;skip=translated_subs") },
                                processId = pid,
                                allowQuickJsFallback = true,
                                isCancelled = { cancelFlag },
                                onProgress = ytProgressHandler
                            )
                        } else {
                            throw e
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
                val savedFileObj = File(outDir, finalSavedName)
                finishDownloadNotif(media.title, finalSavedName, isSuccess = true, savedFilesForNotif = listOf(savedFileObj))
                Toast.makeText(this@MainActivity, "Saved: $finalSavedName", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                val isStillMine = (activeTask?.id == task.id)
                if (isStillMine && !cancelFlag && !ytDlpPausedForResume && activeProcessId != null) {
                    val rawMsg = e.message.orEmpty()
                    // Prefer the real ERROR: line instead of harmless leading WARNING: lines!
                    val cleanErr = rawMsg.lineSequence()
                        .map { it.trim() }
                        .firstOrNull { it.startsWith("ERROR:", ignoreCase = true) }
                        ?: rawMsg.lineSequence()
                            .map { it.trim() }
                            .filter { it.isNotBlank() && !it.startsWith("WARNING:", ignoreCase = true) }
                            .lastOrNull()
                        ?: rawMsg.ifBlank { "Unknown error" }
                    ClipFetchApp.appendLog("DL_ERR", rawMsg.take(260))
                    task.status = QueueStatus.FAILED
                    task.detail = cleanErr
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

    private var isUpdatingYtDlp: Boolean = false

    private fun updateYtDlp() {
        if (isUpdatingYtDlp) {
            Toast.makeText(this, "yt-dlp update already running…", Toast.LENGTH_SHORT).show()
            return
        }
        isUpdatingYtDlp = true
        btnUpdate.isEnabled = false
        btnUpdate.alpha = 0.5f
        btnUpdate.text = "…"
        Toast.makeText(this, "Checking yt-dlp updates…", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch {
            try {
                val curVer = withContext(Dispatchers.IO) {
                    try { YoutubeDL.getInstance().version(this@MainActivity).orEmpty() } catch (_: Exception) { "" }
                }
                val status = withContext(Dispatchers.IO) {
                    YoutubeDL.getInstance().updateYoutubeDL(this@MainActivity, YoutubeDL.UpdateChannel._STABLE)
                }
                val newVer = withContext(Dispatchers.IO) {
                    try { YoutubeDL.getInstance().version(this@MainActivity).orEmpty() } catch (_: Exception) { curVer }
                }
                val msg = when (status) {
                    YoutubeDL.UpdateStatus.DONE -> "yt-dlp updated to ${newVer.ifBlank { "latest" }} ✓"
                    YoutubeDL.UpdateStatus.ALREADY_UP_TO_DATE -> "yt-dlp is already up to date (${newVer.ifBlank { "latest" }})"
                    else -> "yt-dlp status: $status (${newVer.ifBlank { curVer }})"
                }
                ClipFetchApp.appendLog("Update", msg)
                Toast.makeText(this@MainActivity, msg, Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                val curVer = withContext(Dispatchers.IO) {
                    try { YoutubeDL.getInstance().version(this@MainActivity).orEmpty() } catch (_: Exception) { "" }
                }
                val errText = e.message?.take(140).orEmpty().ifBlank { e.javaClass.simpleName }
                val friendly = if ("403" in errText || "rate limit" in errText.lowercase(Locale.US)) {
                    "GitHub rate limit reached. Your current yt-dlp ${curVer.ifBlank { "version" }} still works — retry later."
                } else {
                    "Update failed (using yt-dlp ${curVer.ifBlank { "current" }}): $errText"
                }
                ClipFetchApp.appendLog("Update", "ERR: $errText")
                Toast.makeText(this@MainActivity, friendly, Toast.LENGTH_LONG).show()
            } finally {
                isUpdatingYtDlp = false
                btnUpdate.isEnabled = true
                btnUpdate.alpha = 1f
                btnUpdate.text = "Update"
            }
        }
    }

    // --- Live VPN Status Badge & Full VPN / Network Control Center ---

    private fun isSystemVpnActive(): Boolean {
        return try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val active = cm.activeNetwork
                val caps = if (active != null) cm.getNetworkCapabilities(active) else null
                if (caps?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) == true) return true
                @Suppress("DEPRECATION")
                cm.allNetworks.any { n ->
                    cm.getNetworkCapabilities(n)?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_VPN) == true
                }
            } else false
        } catch (_: Exception) {
            false
        }
    }

    private fun registerVpnWatcher() {
        if (vpnCallback != null) return
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            val req = android.net.NetworkRequest.Builder()
                .addTransportType(android.net.NetworkCapabilities.TRANSPORT_VPN)
                .removeCapability(android.net.NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
                .build()
            val cb = object : android.net.ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: android.net.Network) {
                    runOnUiThread { updateVpnTopBadge() }
                }
                override fun onLost(network: android.net.Network) {
                    runOnUiThread { updateVpnTopBadge() }
                }
            }
            cm.registerNetworkCallback(req, cb)
            vpnCallback = cb
        } catch (_: Exception) {
        }
    }

    private fun unregisterVpnWatcher() {
        val cb = vpnCallback ?: return
        vpnCallback = null
        try {
            val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
            cm.unregisterNetworkCallback(cb)
        } catch (_: Exception) {
        }
    }

    private fun updateVpnTopBadge() {
        val p = themePalette()
        val vpnOn = isSystemVpnActive()
        val proxyOn = getPrefs().getString("snapchat_proxy", "").orEmpty().isNotBlank()
        when {
            vpnOn -> {
                btnVpnTop.text = "● VPN"
                btnVpnTop.background = makeRoundedBg(
                    Color.parseColor(if (p.isDark) "#2622C55E" else "#1A16A34A"),
                    Color.parseColor(if (p.isDark) "#6622C55E" else "#5916A34A"),
                    9f
                )
                btnVpnTop.setTextColor(Color.parseColor(if (p.isDark) "#4ADE80" else "#15803D"))
            }
            proxyOn -> {
                btnVpnTop.text = "● PRX"
                btnVpnTop.background = makeRoundedBg(
                    Color.parseColor("#26F59E0B"),
                    Color.parseColor("#66F59E0B"),
                    9f
                )
                btnVpnTop.setTextColor(Color.parseColor(if (p.isDark) "#FBBF24" else "#B45309"))
            }
            else -> {
                btnVpnTop.text = "VPN"
                btnVpnTop.background = makeRoundedBg(p.inputBg, p.inputBorder, 9f)
                btnVpnTop.setTextColor(p.textSoft)
            }
        }
    }

    private fun countryFlagEmoji(code: String): String {
        val cc = code.trim().uppercase(Locale.US)
        if (cc.length != 2 || cc.any { it !in 'A'..'Z' }) return "🌐"
        val first = Character.toChars(0x1F1E6 + (cc[0] - 'A'))
        val second = Character.toChars(0x1F1E6 + (cc[1] - 'A'))
        return String(first) + String(second)
    }

    private fun loadProxyProfiles(): MutableList<Pair<String, String>> {
        val raw = getPrefs().getString("vpn_proxy_profiles", "").orEmpty()
        val list = mutableListOf<Pair<String, String>>()
        if (raw.isNotBlank()) {
            try {
                val arr = org.json.JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val label = o.optString("label").trim()
                    val url = o.optString("url").trim()
                    if (label.isNotBlank() && url.isNotBlank()) list.add(label to url)
                }
            } catch (_: Exception) {}
        }
        return list
    }

    private fun saveProxyProfiles(list: List<Pair<String, String>>) {
        val arr = org.json.JSONArray()
        list.forEach { (label, url) ->
            arr.put(org.json.JSONObject().put("label", label).put("url", url))
        }
        getPrefs().edit().putString("vpn_proxy_profiles", arr.toString()).apply()
    }

    private fun showVpnControlDialog() {
        val dlg = Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
        dlg.setContentView(R.layout.dialog_vpn)
        dlg.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dlg.window?.setWindowAnimations(R.style.ClipFetchDialogAnim)

        val p = themePalette()
        val root = dlg.findViewById<ViewGroup>(R.id.vpnDialogRoot)
        applyEdgeToEdgeInsets(root)
        root.setBackgroundColor(p.bg)
        root.getChildAt(0).setBackgroundColor(p.surface)
        recolorDialogRecursive(root, p)
        dlg.window?.let { w ->
            w.statusBarColor = p.surface
            w.navigationBarColor = p.bg
            androidx.core.view.WindowInsetsControllerCompat(w, w.decorView).apply {
                isAppearanceLightStatusBars = !p.isDark
                isAppearanceLightNavigationBars = !p.isDark
            }
        }

        val btnClose = dlg.findViewById<ImageButton>(R.id.btnCloseVpn)
        val badgeStatus = dlg.findViewById<TextView>(R.id.vpnStatusBadge)
        val txtCountry = dlg.findViewById<TextView>(R.id.vpnCountryText)
        val txtIp = dlg.findViewById<TextView>(R.id.vpnIpDetails)
        val txtSnap = dlg.findViewById<TextView>(R.id.vpnSnapStatus)
        val btnRefreshIp = dlg.findViewById<MaterialButton>(R.id.btnVpnRefreshIp)
        val btnTestSnap = dlg.findViewById<MaterialButton>(R.id.btnVpnTestSnap)
        val siteStatusList = dlg.findViewById<LinearLayout>(R.id.vpnSiteStatusList)
        val appsList = dlg.findViewById<LinearLayout>(R.id.vpnAppsList)
        val btnAndroidVpn = dlg.findViewById<MaterialButton>(R.id.btnVpnAndroidSettings)
        val proxyList = dlg.findViewById<LinearLayout>(R.id.vpnProxyList)
        val inputLabel = dlg.findViewById<EditText>(R.id.vpnInputLabel)
        val inputUrl = dlg.findViewById<EditText>(R.id.vpnInputUrl)
        val btnAddProxy = dlg.findViewById<MaterialButton>(R.id.btnVpnAddProxy)

        fun renderStatusBadge() {
            val vpnOn = isSystemVpnActive()
            val proxyOn = getPrefs().getString("snapchat_proxy", "").orEmpty().isNotBlank()
            when {
                vpnOn -> {
                    badgeStatus.text = "● VPN CONNECTED"
                    badgeStatus.background = makeRoundedBg(Color.parseColor("#2622C55E"), Color.parseColor("#6622C55E"), 8f)
                    badgeStatus.setTextColor(Color.parseColor(if (p.isDark) "#4ADE80" else "#15803D"))
                }
                proxyOn -> {
                    badgeStatus.text = "● PROXY ACTIVE"
                    badgeStatus.background = makeRoundedBg(Color.parseColor("#26F59E0B"), Color.parseColor("#66F59E0B"), 8f)
                    badgeStatus.setTextColor(Color.parseColor(if (p.isDark) "#FBBF24" else "#B45309"))
                }
                else -> {
                    badgeStatus.text = "DIRECT"
                    badgeStatus.background = makeRoundedBg(p.inputBg, p.inputBorder, 8f)
                    badgeStatus.setTextColor(p.textSoft)
                }
            }
            updateVpnTopBadge()
        }

        fun fetchExitIp() {
            txtCountry.text = "Checking IP & country…"
            txtIp.text = "Contacting ipwho.is…"
            lifecycleScope.launch {
                val res = withContext(Dispatchers.IO) {
                    try {
                        val activeProxy = getPrefs().getString("snapchat_proxy", "").orEmpty().trim()
                        val conn = if (activeProxy.isNotBlank()) {
                            val uri = java.net.URI(if ("://" in activeProxy) activeProxy else "http://$activeProxy")
                            val type = if (uri.scheme?.startsWith("socks", true) == true) java.net.Proxy.Type.SOCKS else java.net.Proxy.Type.HTTP
                            val port = if (uri.port > 0) uri.port else 8080
                            URL("https://ipwho.is/").openConnection(java.net.Proxy(type, java.net.InetSocketAddress(uri.host, port))) as HttpURLConnection
                        } else {
                            URL("https://ipwho.is/").openConnection() as HttpURLConnection
                        }
                        conn.connectTimeout = 7000
                        conn.readTimeout = 7000
                        conn.setRequestProperty("User-Agent", MediaExtractors.MOBILE_UA)
                        val body = conn.inputStream.bufferedReader().use { it.readText() }
                        conn.disconnect()
                        org.json.JSONObject(body)
                    } catch (e: Exception) {
                        null
                    }
                }
                if (res != null && res.optBoolean("success", false)) {
                    val cc = res.optString("country_code")
                    val country = res.optString("country")
                    val city = res.optString("city")
                    val ip = res.optString("ip")
                    val isp = res.optJSONObject("connection")?.optString("isp").orEmpty()
                    txtCountry.text = "${countryFlagEmoji(cc)}  $country"
                    txtIp.text = "IP: $ip" + (if (city.isNotBlank()) " · $city" else "") + (if (isp.isNotBlank()) "\nISP: $isp" else "")
                } else {
                    txtCountry.text = "Could not detect IP"
                    txtIp.text = "Check your internet or proxy configuration and retry."
                }
            }
        }

        fun testAllSites() {
            val sites = listOf(
                "YouTube" to "https://www.youtube.com/",
                "Instagram" to "https://www.instagram.com/",
                "Facebook" to "https://www.facebook.com/",
                "X / Twitter" to "https://x.com/",
                "Spotify" to "https://open.spotify.com/",
                "Snapchat" to "https://www.snapchat.com/",
                "TikTok" to "https://www.tiktok.com/"
            )
            txtSnap.text = "Testing all 7 sites…"
            txtSnap.setTextColor(p.textSoft)
            btnTestSnap.isEnabled = false
            btnTestSnap.text = "Testing…"
            siteStatusList.visibility = View.VISIBLE
            siteStatusList.removeAllViews()
            val dd = resources.displayMetrics.density
            lifecycleScope.launch {
                val activeProxy = getPrefs().getString("snapchat_proxy", "").orEmpty().trim()
                val results = withContext(Dispatchers.IO) {
                    val pool = java.util.concurrent.Executors.newFixedThreadPool(7)
                    try {
                        val futs = sites.map { (name, target) ->
                            pool.submit(java.util.concurrent.Callable {
                                val tStart = System.currentTimeMillis()
                                try {
                                    val conn = if ((name == "Snapchat" || name == "TikTok") && activeProxy.isNotBlank()) {
                                        val uri = java.net.URI(if ("://" in activeProxy) activeProxy else "http://$activeProxy")
                                        val type = if (uri.scheme?.startsWith("socks", true) == true) java.net.Proxy.Type.SOCKS else java.net.Proxy.Type.HTTP
                                        val port = if (uri.port > 0) uri.port else 8080
                                        URL(target).openConnection(java.net.Proxy(type, java.net.InetSocketAddress(uri.host, port))) as HttpURLConnection
                                    } else {
                                        URL(target).openConnection() as HttpURLConnection
                                    }
                                    conn.requestMethod = "GET"
                                    conn.instanceFollowRedirects = true
                                    conn.connectTimeout = 6000
                                    conn.readTimeout = 6000
                                    conn.setRequestProperty("User-Agent", MediaExtractors.MOBILE_UA)
                                    // Include standard browser navigation headers so Facebook/X don't return false HTTP 400!
                                    conn.setRequestProperty("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                                    conn.setRequestProperty("Accept-Language", "en-US,en;q=0.9")
                                    conn.setRequestProperty("Sec-Fetch-Mode", "navigate")
                                    conn.setRequestProperty("Sec-Fetch-Site", "none")
                                    val rc = conn.responseCode
                                    conn.disconnect()
                                    Triple(name, rc, System.currentTimeMillis() - tStart)
                                } catch (_: Exception) {
                                    Triple(name, -1, System.currentTimeMillis() - tStart)
                                }
                            })
                        }
                        futs.map { it.get() }
                    } finally {
                        pool.shutdownNow()
                    }
                }
                siteStatusList.removeAllViews()
                var okCount = 0
                results.forEach { (name, code, ms) ->
                    val isOk = code in 200..399
                    val isBlocked = code == 400 || code == 403 || code == 429
                    if (isOk) okCount++
                    val row = LinearLayout(this@MainActivity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        background = makeRoundedBg(p.inputBg, p.inputBorder, 8f)
                        setPadding((10f * dd).toInt(), (6f * dd).toInt(), (10f * dd).toInt(), (6f * dd).toInt())
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                            bottomMargin = (5f * dd).toInt()
                        }
                    }
                    row.addView(TextView(this@MainActivity).apply {
                        text = name
                        setTextColor(p.text)
                        textSize = 12f
                        setTypeface(null, android.graphics.Typeface.BOLD)
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    })
                    row.addView(TextView(this@MainActivity).apply {
                        text = when {
                            isOk -> "✓ HTTP $code · ${ms}ms"
                            isBlocked -> "⚠ Blocked ($code)"
                            code > 0 -> "HTTP $code · ${ms}ms"
                            else -> "✕ Unreachable"
                        }
                        setTextColor(
                            when {
                                isOk -> Color.parseColor(if (p.isDark) "#4ADE80" else "#15803D")
                                isBlocked -> Color.parseColor("#F59E0B")
                                else -> p.accent
                            }
                        )
                        textSize = 11f
                        setTypeface(null, android.graphics.Typeface.BOLD)
                    })
                    siteStatusList.addView(row)
                }
                txtSnap.text = "All-sites check: $okCount / ${results.size} reachable"
                txtSnap.setTextColor(if (okCount == results.size) Color.parseColor(if (p.isDark) "#4ADE80" else "#15803D") else p.textSoft)
                btnTestSnap.isEnabled = true
                btnTestSnap.text = "Test All Sites"
            }
        }

        val d = resources.displayMetrics.density

        // Auto-detect installed VPN apps for 1-tap country switching
        val knownVpns = listOf(
            "com.nordvpn.android" to "NordVPN",
            "ch.protonvpn.android" to "ProtonVPN",
            "com.cloudflare.onedotonedotonedotone" to "Cloudflare WARP (1.1.1.1)",
            "net.mullvad.mullvadvpn" to "Mullvad VPN",
            "com.windscribe.vpn" to "Windscribe",
            "com.wireguard.android" to "WireGuard",
            "de.blinkt.openvpn" to "OpenVPN",
            "com.surfshark.vpnclient.android" to "Surfshark",
            "com.expressvpn.vpn" to "ExpressVPN",
            "com.psiphon3.subscription" to "Psiphon Pro",
            "com.giamping.azvpn" to "AZ VPN"
        )
        val pm = packageManager
        appsList.removeAllViews()
        var foundVpnCount = 0
        knownVpns.forEach { (pkg, fallbackName) ->
            val launch = try { pm.getLaunchIntentForPackage(pkg) } catch (_: Exception) { null } ?: return@forEach
            foundVpnCount++
            val appName = try {
                val ai = pm.getApplicationInfo(pkg, 0)
                pm.getApplicationLabel(ai).toString().ifBlank { fallbackName }
            } catch (_: Exception) { fallbackName }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = makeRoundedBg(p.inputBg, p.inputBorder, 10f)
                setPadding((12f * d).toInt(), (8f * d).toInt(), (8f * d).toInt(), (8f * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = (6f * d).toInt()
                }
            }
            val tv = TextView(this).apply {
                text = appName
                setTextColor(p.text)
                textSize = 13f
                setTypeface(null, android.graphics.Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            val openBtn = MaterialButton(this, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = "Open"
                isAllCaps = false
                setTextColor(p.text)
                textSize = 11.5f
                insetTop = 0; insetBottom = 0
                strokeColor = ColorStateList.valueOf(p.inputBorder)
                cornerRadius = (8f * d).toInt()
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, (34f * d).toInt())
                setOnClickListener {
                    try { startActivity(launch) } catch (_: Exception) {}
                }
            }
            row.addView(tv)
            row.addView(openBtn)
            appsList.addView(row)
        }
        if (foundVpnCount == 0) {
            appsList.addView(TextView(this).apply {
                text = "No known VPN apps detected on this phone. Install ProtonVPN / Cloudflare WARP / NordVPN to switch countries."
                setTextColor(p.textMuted)
                textSize = 11.5f
            })
        }

        // Proxy profiles UI
        fun renderProxies() {
            proxyList.removeAllViews()
            val activeUrl = getPrefs().getString("snapchat_proxy", "").orEmpty().trim()
            val directRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                val active = activeUrl.isBlank()
                background = makeRoundedBg(if (active) p.chipActiveBg else p.inputBg, if (active) p.accent else p.inputBorder, 10f, if (active) 1.5f else 1f)
                setPadding((12f * d).toInt(), (9f * d).toInt(), (10f * d).toInt(), (9f * d).toInt())
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = (6f * d).toInt()
                }
                setOnClickListener {
                    getPrefs().edit().putString("snapchat_proxy", "").apply()
                    renderStatusBadge()
                    renderProxies()
                    fetchExitIp()
                }
            }
            directRow.addView(TextView(this).apply {
                text = if (activeUrl.isBlank()) "✓  Direct (Wi-Fi / Active VPN app)" else "Direct (Wi-Fi / Active VPN app)"
                setTextColor(p.text)
                textSize = 12.5f
                setTypeface(null, if (activeUrl.isBlank()) android.graphics.Typeface.BOLD else android.graphics.Typeface.NORMAL)
            })
            proxyList.addView(directRow)

            val profiles = loadProxyProfiles()
            profiles.forEachIndexed { idx, (label, url) ->
                val active = activeUrl == url
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = makeRoundedBg(if (active) p.chipActiveBg else p.inputBg, if (active) p.accent else p.inputBorder, 10f, if (active) 1.5f else 1f)
                    setPadding((12f * d).toInt(), (8f * d).toInt(), (6f * d).toInt(), (8f * d).toInt())
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                        bottomMargin = (6f * d).toInt()
                    }
                    setOnClickListener {
                        getPrefs().edit().putString("snapchat_proxy", url).apply()
                        renderStatusBadge()
                        renderProxies()
                        fetchExitIp()
                    }
                }
                val col = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                col.addView(TextView(this).apply {
                    text = (if (active) "✓  " else "") + label
                    setTextColor(p.text)
                    textSize = 12.5f
                    setTypeface(null, android.graphics.Typeface.BOLD)
                })
                col.addView(TextView(this).apply {
                    text = url
                    setTextColor(p.textMuted)
                    textSize = 10.5f
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.MIDDLE
                })
                val delBtn = TextView(this).apply {
                    text = "✕"
                    setTextColor(p.accent)
                    textSize = 14f
                    setPadding((10f * d).toInt(), (4f * d).toInt(), (10f * d).toInt(), (4f * d).toInt())
                    setOnClickListener {
                        val updated = loadProxyProfiles()
                        if (idx in updated.indices) {
                            val removed = updated.removeAt(idx)
                            saveProxyProfiles(updated)
                            if (getPrefs().getString("snapchat_proxy", "") == removed.second) {
                                getPrefs().edit().putString("snapchat_proxy", "").apply()
                            }
                            renderStatusBadge()
                            renderProxies()
                        }
                    }
                }
                row.addView(col)
                row.addView(delBtn)
                proxyList.addView(row)
            }
        }

        btnAddProxy.setOnClickListener {
            val lbl = inputLabel.text.toString().trim()
            val url = inputUrl.text.toString().trim()
            if (lbl.isBlank() || url.isBlank()) {
                Toast.makeText(this, "Enter both a label/country and proxy URL", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!url.startsWith("http://", true) && !url.startsWith("https://", true) && !url.startsWith("socks", true)) {
                Toast.makeText(this, "Proxy URL must start with http://, https://, or socks5://", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            val list = loadProxyProfiles()
            list.add(lbl to url)
            saveProxyProfiles(list)
            getPrefs().edit().putString("snapchat_proxy", url).apply()
            inputLabel.setText("")
            inputUrl.setText("")
            renderStatusBadge()
            renderProxies()
            fetchExitIp()
            Toast.makeText(this, "Saved & activated $lbl", Toast.LENGTH_SHORT).show()
        }

        btnAndroidVpn.setOnClickListener {
            try {
                startActivity(Intent(android.provider.Settings.ACTION_VPN_SETTINGS))
            } catch (_: Exception) {
                try { startActivity(Intent(android.provider.Settings.ACTION_SETTINGS)) } catch (_: Exception) {}
            }
        }
        btnRefreshIp.setOnClickListener { renderStatusBadge(); fetchExitIp() }
        btnTestSnap.setOnClickListener { testAllSites() }
        btnClose.setOnClickListener { dlg.dismiss() }

        renderStatusBadge()
        renderProxies()
        fetchExitIp()
        dlg.show()
    }

    private fun showSettingsDialog() {
        val dlg = Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
        dlg.setContentView(R.layout.dialog_settings)
        dlg.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dlg.window?.setWindowAnimations(R.style.ClipFetchDialogAnim)
        val dlgRoot = dlg.findViewById<View>(R.id.btnCloseSettings).parent.parent as View
        applyEdgeToEdgeInsets(dlgRoot)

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
        val txtAccStatus = dlg.findViewById<TextView>(R.id.setTxtAccountStatus)
        val btnLoginIg = dlg.findViewById<MaterialButton>(R.id.setBtnLoginIg)
        val btnLoginFb = dlg.findViewById<MaterialButton>(R.id.setBtnLoginFb)
        val btnLoginYt = dlg.findViewById<MaterialButton>(R.id.setBtnLoginYt)
        val btnLoginSnap = dlg.findViewById<MaterialButton>(R.id.setBtnLoginSnap)
        val btnClearCookies = dlg.findViewById<MaterialButton>(R.id.setBtnClearCookies)
        val btnOpenVpn = dlg.findViewById<MaterialButton>(R.id.setBtnOpenVpn)
        val inputProxy = dlg.findViewById<EditText>(R.id.setInputProxy)
        val btnSaveProxy = dlg.findViewById<MaterialButton>(R.id.setBtnSaveProxy)
        val btnUpdateEngine = dlg.findViewById<MaterialButton>(R.id.setBtnUpdateEngine)
        val btnViewLogs = dlg.findViewById<MaterialButton>(R.id.setBtnViewLogs)
        val txtVer = dlg.findViewById<TextView>(R.id.setTxtVersion)
        val btnCheckAppUpdate = dlg.findViewById<MaterialButton>(R.id.setBtnCheckAppUpdate)
        val btnLicense = dlg.findViewById<MaterialButton>(R.id.setBtnLicense)

        fun updateAccountStatus() {
            val igOk = CookieStore.isInstagramLoggedIn(this)
            val fbOk = CookieStore.isFacebookLoggedIn(this)
            val ytOk = CookieStore.isYouTubeLoggedIn(this)
            val scOk = CookieStore.isSnapchatLoggedIn(this)
            txtAccStatus.text = "IG: ${if (igOk) "✓" else "Off"} · FB: ${if (fbOk) "✓" else "Off"} · YT: ${if (ytOk) "✓" else "Off"} · Snap: ${if (scOk) "✓" else "Off"}"
        }
        updateAccountStatus()
        inputProxy.setText(prefs.getString("snapchat_proxy", "").orEmpty())
        btnOpenVpn.setOnClickListener {
            dlg.dismiss()
            showVpnControlDialog()
        }
        btnSaveProxy.setOnClickListener {
            val raw = inputProxy.text.toString().trim()
            if (raw.isNotEmpty() && !raw.startsWith("http://", true) && !raw.startsWith("https://", true) && !raw.startsWith("socks", true)) {
                Toast.makeText(this, "Start proxy with http://, https://, or socks5://", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }
            prefs.edit().putString("snapchat_proxy", raw).apply()
            Toast.makeText(this, if (raw.isBlank()) "Proxy cleared (direct connection)" else "Proxy saved for Snapchat & TikTok!", Toast.LENGTH_SHORT).show()
            ClipFetchApp.appendLog("Proxy", if (raw.isBlank()) "Cleared" else "Saved custom Snapchat & TikTok proxy")
        }
        btnLoginFb.setOnClickListener {
            showWebLoginDialog(
                title = "Sign in to Facebook",
                loginUrl = "https://m.facebook.com/login/",
                domain = ".facebook.com",
                captureUrls = listOf(
                    "https://m.facebook.com/",
                    "https://www.facebook.com/"
                ),
                checkLoggedIn = { CookieStore.isFacebookLoggedIn(this) },
                onSaved = { updateAccountStatus() }
            )
        }
        btnLoginSnap.setOnClickListener {
            showWebLoginDialog(
                title = "Sign in to Snapchat",
                loginUrl = "https://accounts.snapchat.com/accounts/v2/login",
                domain = ".snapchat.com",
                captureUrls = listOf(
                    "https://www.snapchat.com/",
                    "https://story.snapchat.com/",
                    "https://web.snapchat.com/",
                    "https://accounts.snapchat.com/"
                ),
                checkLoggedIn = { CookieStore.isSnapchatLoggedIn(this) },
                onSaved = { updateAccountStatus() }
            )
        }
        btnLoginIg.setOnClickListener {
            showWebLoginDialog(
                title = "Sign in to Instagram",
                loginUrl = "https://www.instagram.com/accounts/login/",
                domain = ".instagram.com",
                captureUrls = listOf("https://www.instagram.com/", "https://i.instagram.com/"),
                checkLoggedIn = { CookieStore.isInstagramLoggedIn(this) },
                onSaved = { updateAccountStatus() }
            )
        }
        btnLoginYt.setOnClickListener {
            showWebLoginDialog(
                title = "Sign in to YouTube",
                loginUrl = "https://accounts.google.com/ServiceLogin?service=youtube&continue=https://www.youtube.com/",
                domain = ".youtube.com",
                captureUrls = listOf("https://www.youtube.com/", "https://m.youtube.com/", "https://www.google.com/"),
                checkLoggedIn = { CookieStore.isYouTubeLoggedIn(this) },
                onSaved = { updateAccountStatus() }
            )
        }
        btnClearCookies.setOnClickListener {
            CookieStore.clearAll(this)
            updateAccountStatus()
            Toast.makeText(this, "Cleared all saved logins & cookies", Toast.LENGTH_SHORT).show()
            ClipFetchApp.appendLog("Auth", "Cleared all cookies")
        }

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
        btnCheckAppUpdate.setOnClickListener { checkForAppUpdate(silent = false) }
        btnLicense.setOnClickListener { showAboutDialog() }
        btnClose.setOnClickListener { dlg.dismiss() }
        dlg.show()
    }

    // --- Built-In GitHub Releases App Updater ---

    private fun compareSemVer(a: String, b: String): Int {
        val pa = a.trim().removePrefix("v").removePrefix("V").substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val pb = b.trim().removePrefix("v").removePrefix("V").substringBefore("-").split(".").map { it.toIntOrNull() ?: 0 }
        val n = maxOf(pa.size, pb.size)
        for (i in 0 until n) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }

    private fun checkForAppUpdate(silent: Boolean) {
        if (!silent) {
            Toast.makeText(this, "Checking GitHub for ClipFetch updates…", Toast.LENGTH_SHORT).show()
        }
        lifecycleScope.launch {
            val info = withContext(Dispatchers.IO) {
                try {
                    val conn = URL("https://api.github.com/repos/Parthsharma321/ClipFetch/releases/latest").openConnection() as HttpURLConnection
                    conn.requestMethod = "GET"
                    conn.connectTimeout = 9000
                    conn.readTimeout = 9000
                    conn.setRequestProperty("User-Agent", "ClipFetch-Android/${BuildConfig.VERSION_NAME}")
                    conn.setRequestProperty("Accept", "application/vnd.github+json")
                    val code = conn.responseCode
                    if (code !in 200..299) {
                        conn.disconnect()
                        return@withContext null
                    }
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    conn.disconnect()
                    org.json.JSONObject(body)
                } catch (_: Exception) {
                    null
                }
            }
            if (isFinishing || isDestroyed) return@launch
            if (info == null) {
                if (!silent) Toast.makeText(this@MainActivity, "Could not reach GitHub Releases. Check your connection.", Toast.LENGTH_LONG).show()
                return@launch
            }
            val tag = info.optString("tag_name").trim()
            val cleanLatest = tag.removePrefix("v").removePrefix("V")
            val current = BuildConfig.VERSION_NAME
            if (cleanLatest.isBlank() || compareSemVer(cleanLatest, current) <= 0) {
                if (!silent) Toast.makeText(this@MainActivity, "You're up to date (v$current)!", Toast.LENGTH_SHORT).show()
                return@launch
            }
            // Pick matching ABI APK asset (arm64-v8a / armeabi-v7a / universal fallback)
            val preferredAbi = Build.SUPPORTED_ABIS.firstOrNull { it == "arm64-v8a" || it == "armeabi-v7a" } ?: "arm64-v8a"
            val assets = info.optJSONArray("assets")
            var apkUrl = ""
            var apkName = ""
            var apkSize = 0L
            if (assets != null) {
                val apkAssets = mutableListOf<Triple<String, String, Long>>()
                for (i in 0 until assets.length()) {
                    val a = assets.optJSONObject(i) ?: continue
                    val name = a.optString("name")
                    val dlUrl = a.optString("browser_download_url")
                    val sz = a.optLong("size", 0L)
                    if (name.endsWith(".apk", ignoreCase = true) && dlUrl.startsWith("http")) {
                        apkAssets.add(Triple(name, dlUrl, sz))
                    }
                }
                val chosen = apkAssets.firstOrNull { preferredAbi in it.first }
                    ?: apkAssets.firstOrNull { "universal" in it.first.lowercase(Locale.US) }
                    ?: apkAssets.firstOrNull()
                if (chosen != null) {
                    apkName = chosen.first
                    apkUrl = chosen.second
                    apkSize = chosen.third
                }
            }
            val notes = info.optString("body").trim().ifBlank { "Bug fixes and improvements." }.take(1200)
            val htmlUrl = info.optString("html_url").ifBlank { "https://github.com/Parthsharma321/ClipFetch/releases/latest" }
            val msg = buildString {
                append("New version: v$cleanLatest (current: v$current)\n")
                if (apkSize > 0L) append("Download size: ${formatBytes(apkSize)} ($preferredAbi)\n")
                append("\n$notes")
            }
            AlertDialog.Builder(this@MainActivity)
                .setTitle("ClipFetch Update Available")
                .setMessage(msg)
                .setPositiveButton(if (apkUrl.isNotBlank()) "Download & Install" else "Open Releases") { _, _ ->
                    if (apkUrl.isNotBlank()) {
                        downloadAndInstallUpdate(apkUrl, apkName.ifBlank { "ClipFetch-v$cleanLatest.apk" }, apkSize)
                    } else {
                        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(htmlUrl))) } catch (_: Exception) {}
                    }
                }
                .setNegativeButton("Later", null)
                .show()
        }
    }

    private fun downloadAndInstallUpdate(apkUrl: String, fileName: String, expectedSize: Long) {
        val d = resources.displayMetrics.density
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((20f * d).toInt(), (14f * d).toInt(), (20f * d).toInt(), (10f * d).toInt())
        }
        val statusTv = TextView(this).apply {
            text = "Connecting to GitHub…"
            textSize = 13f
        }
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = 0
            isIndeterminate = true
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = (10f * d).toInt()
            }
        }
        box.addView(statusTv)
        box.addView(bar)
        val pDlg = AlertDialog.Builder(this)
            .setTitle("Downloading $fileName")
            .setView(box)
            .setCancelable(false)
            .create()
        pDlg.show()

        lifecycleScope.launch {
            val outFile = File(cacheDir, "ClipFetch-update.apk")
            val ok = withContext(Dispatchers.IO) {
                try {
                    if (outFile.exists()) outFile.delete()
                    val conn = URL(apkUrl).openConnection() as HttpURLConnection
                    conn.instanceFollowRedirects = true
                    conn.connectTimeout = 15000
                    conn.readTimeout = 30000
                    conn.setRequestProperty("User-Agent", "ClipFetch-Android/${BuildConfig.VERSION_NAME}")
                    if (conn.responseCode !in 200..299) {
                        conn.disconnect()
                        return@withContext false
                    }
                    val total = conn.contentLengthLong.takeIf { it > 0L } ?: expectedSize
                    var done = 0L
                    var lastUi = 0L
                    conn.inputStream.use { inp ->
                        outFile.outputStream().use { out ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val r = inp.read(buf)
                                if (r <= 0) break
                                out.write(buf, 0, r)
                                done += r
                                val now = System.currentTimeMillis()
                                if (now - lastUi > 150L) {
                                    lastUi = now
                                    val pct = if (total > 0L) ((done * 100L) / total).toInt().coerceIn(0, 100) else 0
                                    runOnUiThread {
                                        bar.isIndeterminate = total <= 0L
                                        bar.progress = pct
                                        statusTv.text = if (total > 0L) "$pct% · ${formatBytes(done)} / ${formatBytes(total)}" else formatBytes(done)
                                    }
                                }
                            }
                        }
                    }
                    conn.disconnect()
                    outFile.exists() && outFile.length() > 1_000_000L
                } catch (e: Exception) {
                    ClipFetchApp.appendLog("Updater", "Download failed: ${e.message}")
                    false
                }
            }
            pDlg.dismiss()
            if (!ok) {
                Toast.makeText(this@MainActivity, "Update download failed. Please retry.", Toast.LENGTH_LONG).show()
                return@launch
            }
            installApkFile(outFile)
        }
    }

    private fun installApkFile(apkFile: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !packageManager.canRequestPackageInstalls()) {
            AlertDialog.Builder(this)
                .setTitle("Allow App Installs")
                .setMessage("Android requires permission for ClipFetch to install downloaded updates. Enable 'Allow from this source', then tap Install again.")
                .setPositiveButton("Open Settings") { _, _ ->
                    try {
                        startActivity(Intent(android.provider.Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")))
                    } catch (_: Exception) {}
                }
                .setNegativeButton("Cancel", null)
                .show()
            return
        }
        try {
            val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", apkFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(this, "Could not launch installer: ${e.message}", Toast.LENGTH_LONG).show()
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun showWebLoginDialog(
        title: String,
        loginUrl: String,
        domain: String,
        captureUrls: List<String>,
        checkLoggedIn: () -> Boolean,
        onSaved: () -> Unit
    ) {
        val dlg = Dialog(this, android.R.style.Theme_DeviceDefault_NoActionBar)
        dlg.setContentView(R.layout.dialog_login_web)
        dlg.window?.setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        dlg.window?.setWindowAnimations(R.style.ClipFetchDialogAnim)

        val p = themePalette()
        val txtTitle = dlg.findViewById<TextView>(R.id.txtLoginTitle)
        val btnSave = dlg.findViewById<MaterialButton>(R.id.btnSaveLogin)
        val btnClose = dlg.findViewById<ImageButton>(R.id.btnCloseLogin)
        val prog = dlg.findViewById<ProgressBar>(R.id.loginProgress)
        val wv = dlg.findViewById<android.webkit.WebView>(R.id.loginWebView)
        txtTitle.text = title

        val root = btnClose.parent.parent as ViewGroup
        applyEdgeToEdgeInsets(root)
        root.setBackgroundColor(p.bg)
        root.getChildAt(0).setBackgroundColor(p.surface)
        recolorDialogRecursive(root, p)
        dlg.window?.let { w ->
            w.statusBarColor = p.surface
            w.navigationBarColor = p.bg
            androidx.core.view.WindowInsetsControllerCompat(w, w.decorView).apply {
                isAppearanceLightStatusBars = !p.isDark
                isAppearanceLightNavigationBars = !p.isDark
            }
        }

        val cm = android.webkit.CookieManager.getInstance()
        cm.setAcceptCookie(true)
        cm.setAcceptThirdPartyCookies(wv, true)
        wv.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            useWideViewPort = true
            loadWithOverviewMode = true
            userAgentString =
                "Mozilla/5.0 (Linux; Android 13; SM-A127F) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        }
        wv.webChromeClient = object : android.webkit.WebChromeClient() {
            override fun onProgressChanged(view: android.webkit.WebView?, newProgress: Int) {
                prog.progress = newProgress
                prog.visibility = if (newProgress in 1..99) View.VISIBLE else View.GONE
            }
        }
        wv.webViewClient = object : android.webkit.WebViewClient() {
            override fun onPageFinished(view: android.webkit.WebView?, url: String?) {
                super.onPageFinished(view, url)
                val count = CookieStore.captureFromWebView(this@MainActivity, captureUrls, domain)
                if (count > 0 && checkLoggedIn()) {
                    onSaved()
                    btnSave.text = "Saved ✓"
                }
            }
        }
        btnSave.setOnClickListener {
            val count = CookieStore.captureFromWebView(this@MainActivity, captureUrls, domain)
            onSaved()
            if (checkLoggedIn()) {
                Toast.makeText(this, "Signed in! Saved $count session cookie(s) privately.", Toast.LENGTH_SHORT).show()
                ClipFetchApp.appendLog("Auth", "$title connected ($count cookies)")
                dlg.dismiss()
            } else {
                Toast.makeText(this, "Complete sign-in first, then tap Save.", Toast.LENGTH_SHORT).show()
            }
        }
        btnClose.setOnClickListener {
            CookieStore.captureFromWebView(this@MainActivity, captureUrls, domain)
            onSaved()
            dlg.dismiss()
        }
        dlg.setOnDismissListener {
            try { wv.destroy() } catch (_: Exception) {}
        }
        wv.loadUrl(loginUrl)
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
