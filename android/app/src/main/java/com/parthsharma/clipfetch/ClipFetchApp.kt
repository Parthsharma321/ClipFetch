package com.parthsharma.clipfetch

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.appcompat.app.AppCompatDelegate
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import com.yausername.youtubedl_android.YoutubeDLResponse
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.lang.reflect.Field
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class ClipFetchApp : Application() {
    companion object {
        const val TAG = "ClipFetch"
        const val PREFS_NAME = "clipfetch_prefs"
        @Volatile var appContext: Context? = null
        @Volatile var isEngineReady = false
        @Volatile var initError: String? = null
        @Volatile var lastCrashTrace: String? = null

        private val logLock = Any()
        private val appLogs = ArrayDeque<String>(250)
        private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.US)

        fun appendLog(tag: String, msg: String) {
            val line = "[${timeFmt.format(Date())}] [$tag] ${msg.take(260)}"
            try { Log.i("ClipFetch", "[$tag] ${msg.take(260)}") } catch (_: Throwable) {}
            synchronized(logLock) {
                if (appLogs.size >= 260) appLogs.removeFirst()
                appLogs.addLast(line)
            }
        }

        fun getLogsText(): String = synchronized(logLock) {
            if (appLogs.isEmpty()) "No logs recorded yet."
            else appLogs.joinToString("\n")
        }

        fun clearLogs() = synchronized(logLock) { appLogs.clear() }

        fun applySavedTheme(ctx: Context) {
            val prefs = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val isDark = prefs.getBoolean("dark_theme", true)
            AppCompatDelegate.setDefaultNightMode(
                if (isDark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }

        private val quickJsLock = Any()
        @Volatile private var quickJsField: Field? = null
        @Volatile private var realQuickJsPath: File? = null
        @Volatile private var disabledQuickJsPath: File? = null

        private fun setupFastQuickJsBypass(appCtx: android.content.Context) {
            try {
                val field = YoutubeDL::class.java.getDeclaredField("quickJsPath").apply {
                    isAccessible = true
                }
                val original = field.get(null) as? File
                val dummy = File(appCtx.cacheDir, "no_qjs_disabled")
                if (dummy.exists()) dummy.delete()
                quickJsField = field
                realQuickJsPath = original
                disabledQuickJsPath = dummy
                // youtubedl-android 0.18.1 force-appends --js-runtimes quickjs:<quickJsPath>
                // after caller options, which hangs for ~74-90s on ARM Cortex-A55 phones.
                // Pointing it to a nonexistent file lets yt-dlp skip QuickJS in 0ms (~5s startup!).
                field.set(null, dummy)
                Log.i("ClipFetchYT", "Disabled default quickjs runtime for fast startup (real=$original)")
            } catch (e: Throwable) {
                Log.w(TAG, "Could not configure quickjs bypass: ${e.message}")
            }
        }

        private fun shouldRetryWithQuickJs(errorText: String, sawDownloadProgress: Boolean): Boolean {
            if (sawDownloadProgress) return false
            val low = errorText.lowercase()
            // Only retry with slow QuickJS (~85s) on genuine JS challenge/signature errors —
            // NEVER on transient HTTP 403/503 chunk resets or "no video formats found" (e.g. IG photos)!
            return "js challenge" in low ||
                "challenge solving failed" in low ||
                "nsig extraction failed" in low ||
                "unable to extract player" in low
        }

        /**
         * Executes yt-dlp without the slow ~85s QuickJS runtime by default.
         * Automatically retries ONCE with the real QuickJS binary only if YouTube
         * genuinely fails JS challenge / nsig extraction before any bytes download.
         */
        fun executeYtDlpFast(
            requestBuilder: () -> YoutubeDLRequest,
            processId: String? = null,
            allowQuickJsFallback: Boolean = true,
            isCancelled: () -> Boolean = { false },
            onProgress: ((Float, Long, String) -> Unit)? = null
        ): YoutubeDLResponse {
            val capturedErrors = StringBuilder()
            var sawDownloadProgress = false
            val wrappedCallback: ((Float, Long, String) -> Unit)? = if (onProgress != null || allowQuickJsFallback) {
                { progress, eta, line ->
                    if (progress >= 2f || line.contains("[download]   ") || line.contains("time=")) {
                        sawDownloadProgress = true
                    }
                    if (line.contains("ERROR:", ignoreCase = true) || line.contains("nsig", ignoreCase = true) || line.contains("challenge", ignoreCase = true)) {
                        capturedErrors.appendLine(line.take(220))
                    }
                    onProgress?.invoke(progress, eta, line)
                }
            } else null

            return try {
                // Ensure bypass is active during the fast attempt
                synchronized(quickJsLock) {
                    val f = quickJsField
                    val dummy = disabledQuickJsPath
                    if (f != null && dummy != null) {
                        if (dummy.exists()) dummy.delete()
                        f.set(null, dummy)
                    }
                }
                YoutubeDL.getInstance().execute(requestBuilder(), processId, wrappedCallback)
            } catch (e: Exception) {
                val combinedMsg = "${e.message.orEmpty()}\n$capturedErrors"
                val isCancel = e is InterruptedException ||
                    e is YoutubeDL.CanceledException ||
                    isCancelled()
                val real = realQuickJsPath
                val field = quickJsField
                if (!isCancel && allowQuickJsFallback && real != null && field != null && shouldRetryWithQuickJs(combinedMsg, sawDownloadProgress)) {
                    Log.w("ClipFetchYT", "Fast yt-dlp hit JS challenge (${e.message?.take(120)}); retrying ONCE with quickjs fallback")
                    appendLog("Engine", "Retrying with QuickJS challenge solver…")
                    synchronized(quickJsLock) {
                        try {
                            field.set(null, real)
                            YoutubeDL.getInstance().execute(requestBuilder(), processId, onProgress)
                        } finally {
                            disabledQuickJsPath?.let { dummy ->
                                if (dummy.exists()) dummy.delete()
                                try { field.set(null, dummy) } catch (_: Throwable) {}
                            }
                        }
                    }
                } else {
                    throw e
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        appContext = applicationContext
        applySavedTheme(this)
        appendLog("App", "ClipFetch v${BuildConfig.VERSION_NAME} starting")

        // Capture any unexpected crash stacktrace to app storage so it can be shown instead of silently disappearing
        val crashFile = File(filesDir, "last_crash.txt")
        if (crashFile.exists()) {
            lastCrashTrace = try { crashFile.readText().take(2500) } catch (_: Throwable) { null }
            try { crashFile.delete() } catch (_: Throwable) { }
        }
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                crashFile.writeText("Thread: ${thread.name}\n$sw")
            } catch (_: Throwable) {
            }
            prevHandler?.uncaughtException(thread, throwable)
        }

        // Delay heavy yt-dlp/FFmpeg init slightly at lowest priority so UI thread paints
        // the animated splash on Frame #1 with ZERO black screen delay!
        val appCtx = applicationContext
        Thread({
            try { Thread.sleep(450L) } catch (_: InterruptedException) {}
            try {
                YoutubeDL.getInstance().init(appCtx)
                FFmpeg.getInstance().init(appCtx)
                setupFastQuickJsBypass(appCtx)
                isEngineReady = true
                initError = null
                appendLog("Engine", "Offline engine ready (quickjs bypass active)")
            } catch (e: Throwable) {
                Log.e(TAG, "Failed to initialize ClipFetch engine", e)
                initError = "${e.javaClass.simpleName}: ${e.message ?: "Engine init failed"}"
                appendLog("EngineErr", initError ?: "Init failed")
            }
        }, "clipfetch-engine-init").apply {
            priority = Thread.MIN_PRIORITY
            start()
        }
    }
}
