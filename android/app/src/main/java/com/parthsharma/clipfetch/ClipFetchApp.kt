package com.parthsharma.clipfetch

import android.app.Application
import android.util.Log
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL

class ClipFetchApp : Application() {
    companion object {
        const val TAG = "ClipFetch"
        @Volatile var isEngineReady = false
        @Volatile var initError: String? = null
    }

    override fun onCreate() {
        super.onCreate()
        // Actual extraction happens in background from MainActivity so launch is instant.
        Thread {
            try {
                YoutubeDL.getInstance().init(this)
                FFmpeg.getInstance().init(this)
                isEngineReady = true
                initError = null
            } catch (e: Exception) {
                Log.e(TAG, "Failed to initialize ClipFetch engine", e)
                initError = e.message ?: "Engine init failed"
            }
        }.start()
    }
}
