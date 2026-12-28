package com.parthsharma.clipfetch

import android.util.Log
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.io.RandomAccessFile
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

data class DownloadProgress(
    val percent: Int,
    val bytesDone: Long,
    val totalBytes: Long,
    val speedBps: Long,
    val etaSec: Long
)

/**
 * High-speed native Kotlin HTTP/2 downloader powered by OkHttp + 4x parallel bounded 2 MB slices.
 * Uses &range=start-end query param on googlevideo.com (HTTP 200 @ 3-10 MB/s!) and Range header elsewhere.
 */
object FastDownloader {
    private const val TAG = "ClipFetchPerf"
    private const val CHUNK_BUF = 128 * 1024
    private const val SLICE_BYTES = 2L * 1024L * 1024L // 2 MB bounded slices
    private const val PARALLEL_THRESHOLD = 400_000L
    private const val THREADS = 4

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .retryOnConnectionFailure(true)
            .build()
    }

    fun downloadDirect(
        url: String,
        destFile: File,
        headers: Map<String, String> = emptyMap(),
        knownTotalBytes: Long = 0L,
        isCancelled: () -> Boolean,
        isPaused: () -> Boolean = { false },
        onProgress: (DownloadProgress) -> Unit
    ): Boolean {
        val t0 = System.currentTimeMillis()
        val pausedMs = AtomicLong(0L)
        return try {
            val totalBytes = if (knownTotalBytes > 0L) knownTotalBytes else probeExactSize(url, headers)
            if (totalBytes >= PARALLEL_THRESHOLD) {
                Log.i(TAG, "FastDownloader(OkHttp): 4x bounded-slice download (${totalBytes / 1024} KB)")
                downloadChunkedParallel(url, destFile, headers, totalBytes, t0, pausedMs, isCancelled, isPaused, onProgress)
            } else {
                Log.i(TAG, "FastDownloader(OkHttp): single-stream (${if (totalBytes > 0) "${totalBytes / 1024} KB" else "unknown"})")
                downloadSingle(url, destFile, headers, totalBytes, t0, pausedMs, isCancelled, isPaused, onProgress)
            }
            val elapsed = (System.currentTimeMillis() - t0 - pausedMs.get()).coerceAtLeast(1L)
            val kbps = (destFile.length() / 1024.0) / (elapsed / 1000.0)
            Log.i(TAG, "FastDownloader: DONE ${destFile.length() / 1024} KB in ${elapsed} ms (${"%.0f".format(kbps)} KB/s)")
            destFile.exists() && destFile.length() > 0L
        } catch (e: Exception) {
            Log.w(TAG, "FastDownloader failed (${e.message}), will fallback to yt-dlp")
            try { destFile.delete() } catch (_: Exception) {}
            false
        }
    }

    private fun buildRequest(url: String, headers: Map<String, String>, range: String? = null): Request {
        val rb = Request.Builder().url(url)
        rb.header("User-Agent", headers["User-Agent"] ?: MediaExtractors.UA)
        headers.forEach { (k, v) ->
            if (!k.equals("User-Agent", ignoreCase = true) && !k.equals("Accept-Encoding", ignoreCase = true) && v.isNotBlank()) {
                rb.header(k, v)
            }
        }
        rb.header("Accept-Encoding", "identity")
        if (range != null) rb.header("Range", range)
        return rb.build()
    }

    private fun probeExactSize(url: String, headers: Map<String, String>): Long {
        return try {
            client.newCall(buildRequest(url, headers, range = "bytes=0-0")).execute().use { resp ->
                val cr = resp.header("Content-Range")
                val total = cr?.substringAfter("/")?.trim()?.toLongOrNull()
                    ?: if (resp.code == 200) (resp.body?.contentLength() ?: 0L) else 0L
                if (total > 0L) total else 0L
            }
        } catch (_: Exception) {
            0L
        }
    }

    private fun emitProgress(
        bytesDone: Long,
        totalBytes: Long,
        startMs: Long,
        pausedMs: Long,
        onProgress: (DownloadProgress) -> Unit
    ) {
        val elapsedSec = ((System.currentTimeMillis() - startMs - pausedMs) / 1000.0).coerceAtLeast(0.15)
        val speed = (bytesDone / elapsedSec).toLong()
        val pct = if (totalBytes > 0L) ((bytesDone * 100L) / totalBytes).toInt().coerceIn(0, 100) else -1
        val eta = if (totalBytes > bytesDone && speed > 0L) (totalBytes - bytesDone) / speed else 0L
        onProgress(DownloadProgress(pct, bytesDone, totalBytes, speed, eta))
    }

    private fun awaitIfPaused(isPaused: () -> Boolean, isCancelled: () -> Boolean, pausedMs: AtomicLong) {
        if (!isPaused()) return
        val p0 = System.currentTimeMillis()
        while (isPaused() && !isCancelled()) {
            Thread.sleep(120L)
        }
        pausedMs.addAndGet((System.currentTimeMillis() - p0).coerceAtLeast(0L))
    }

    private fun downloadSingle(
        url: String,
        destFile: File,
        headers: Map<String, String>,
        knownLen: Long,
        startMs: Long,
        pausedMs: AtomicLong,
        isCancelled: () -> Boolean,
        isPaused: () -> Boolean,
        onProgress: (DownloadProgress) -> Unit
    ) {
        val isGv = "googlevideo.com" in url
        val targetUrl = if (isGv && knownLen > 0L && "range=" !in url) "$url&range=0-${knownLen - 1L}" else url
        val rangeHdr = if (isGv || knownLen <= 0L) null else "bytes=0-${knownLen - 1L}"
        client.newCall(buildRequest(targetUrl, headers, range = rangeHdr)).execute().use { resp ->
            if (!resp.isSuccessful) throw IllegalStateException("HTTP ${resp.code}")
            val body = resp.body ?: throw IllegalStateException("Empty body")
            val total = if (knownLen > 0L) knownLen else body.contentLength()
            val buf = ByteArray(CHUNK_BUF)
            var done = 0L
            var lastEmit = 0L
            body.byteStream().use { inp ->
                FileOutputStream(destFile).use { out ->
                    while (true) {
                        awaitIfPaused(isPaused, isCancelled, pausedMs)
                        if (isCancelled()) throw InterruptedException("Cancelled")
                        val n = inp.read(buf)
                        if (n <= 0) break
                        out.write(buf, 0, n)
                        done += n
                        val now = System.currentTimeMillis()
                        if (now - lastEmit >= 120L) {
                            lastEmit = now
                            emitProgress(done, total, startMs, pausedMs.get(), onProgress)
                        }
                    }
                }
            }
            emitProgress(done, total.coerceAtLeast(done), startMs, pausedMs.get(), onProgress)
        }
    }

    private fun downloadChunkedParallel(
        url: String,
        destFile: File,
        headers: Map<String, String>,
        totalBytes: Long,
        startMs: Long,
        pausedMs: AtomicLong,
        isCancelled: () -> Boolean,
        isPaused: () -> Boolean,
        onProgress: (DownloadProgress) -> Unit
    ) {
        RandomAccessFile(destFile, "rw").use { it.setLength(totalBytes) }
        val isGv = "googlevideo.com" in url

        val queue = ConcurrentLinkedQueue<Pair<Long, Long>>()
        var pos = 0L
        while (pos < totalBytes) {
            val end = minOf(pos + SLICE_BYTES - 1L, totalBytes - 1L)
            queue.add(pos to end)
            pos = end + 1L
        }

        val workerCount = minOf(THREADS, queue.size).coerceAtLeast(1)
        val pool = Executors.newFixedThreadPool(workerCount)
        val doneCounter = AtomicLong(0L)
        val lastEmit = AtomicLong(0L)
        val failed = AtomicBoolean(false)
        val firstErr = AtomicReference<Throwable?>(null)

        try {
            val futures = mutableListOf<Future<*>>()
            for (i in 0 until workerCount) {
                futures.add(pool.submit {
                    val buf = ByteArray(CHUNK_BUF)
                    val threadPaused = AtomicLong(0L)
                    RandomAccessFile(destFile, "rw").use { raf ->
                        while (!failed.get() && !isCancelled()) {
                            val slice = queue.poll() ?: break
                            var attempt = 0
                            var sliceOk = false
                            var lastSliceErr: Exception? = null
                            while (attempt < 2 && !sliceOk && !failed.get() && !isCancelled()) {
                                attempt++
                                var sliceBytesRead = 0L
                                val useQueryRange = isGv && "range=" !in url && attempt == 1
                                val sliceUrl = if (useQueryRange) "$url&range=${slice.first}-${slice.second}" else url
                                val rangeHdr = if (useQueryRange) null else "bytes=${slice.first}-${slice.second}"
                                try {
                                    client.newCall(buildRequest(sliceUrl, headers, range = rangeHdr)).execute().use { resp ->
                                        if (!resp.isSuccessful) {
                                            Log.w(TAG, "OkHttp slice ${slice.first}-${slice.second} HTTP ${resp.code} (qRange=$useQueryRange)")
                                            throw IllegalStateException("Range HTTP ${resp.code}")
                                        }
                                        val inp = resp.body?.byteStream() ?: throw IllegalStateException("Empty slice")
                                        raf.seek(slice.first)
                                        inp.use { stream ->
                                            while (true) {
                                                awaitIfPaused(isPaused, isCancelled, if (i == 0) pausedMs else threadPaused)
                                                if (isCancelled()) throw InterruptedException("Cancelled")
                                                val n = stream.read(buf)
                                                if (n <= 0) break
                                                raf.write(buf, 0, n)
                                                sliceBytesRead += n.toLong()
                                                val done = doneCounter.addAndGet(n.toLong())
                                                val now = System.currentTimeMillis()
                                                val prev = lastEmit.get()
                                                if (now - prev >= 120L && lastEmit.compareAndSet(prev, now)) {
                                                    emitProgress(done, totalBytes, startMs, pausedMs.get(), onProgress)
                                                }
                                            }
                                        }
                                    }
                                    sliceOk = true
                                } catch (e: Exception) {
                                    if (sliceBytesRead > 0L) doneCounter.addAndGet(-sliceBytesRead)
                                    lastSliceErr = e
                                }
                            }
                            if (!sliceOk && !isCancelled()) {
                                failed.set(true)
                                firstErr.compareAndSet(null, lastSliceErr ?: IllegalStateException("Slice failed"))
                                break
                            }
                        }
                    }
                })
            }
            futures.forEach { it.get() }
            if (isCancelled()) throw InterruptedException("Cancelled")
            firstErr.get()?.let { throw it }
            emitProgress(totalBytes, totalBytes, startMs, pausedMs.get(), onProgress)
        } finally {
            pool.shutdownNow()
        }
    }
}
