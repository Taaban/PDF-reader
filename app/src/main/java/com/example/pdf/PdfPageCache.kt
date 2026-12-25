package com.example.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

data class DetectedLineBand(
    val topNorm: Float,
    val bottomNorm: Float
) {
    val heightNorm: Float get() = (bottomNorm - topNorm).coerceAtLeast(0.008f)
}

data class RenderedPdfPage(
    val pageNumber: Int,
    val imageBitmap: ImageBitmap,
    val aspectRatio: Float,
    val detectedLines: List<DetectedLineBand> = emptyList()
)

/**
 * High-performance sliding-window PDF page renderer.
 *
 * Improvements for silky-smooth scrolling:
 * - Pre-wraps each Bitmap as an immutable Compose [ImageBitmap] off the main thread so
 *   zero allocations occur during draw/scroll frames.
 * - Detects real horizontal text-line bands via a fast luminance projection scan on the
 *   rendered Bitmap so Focus Zoom can advance cleanly **line by line** even on scanned PDFs.
 * - Tracks exact PDF page aspect ratios (`width / height`) so placeholders match the final
 *   page height before rendering completes — eliminating layout jumps and scroll jank.
 * - Keeps at most [MAX_RESIDENT_PAGES] (5) rendered pages resident in memory, starting with
 *   3 pages around the active page and gradually prefetching outward.
 */
class PdfPageCache(
    private val pdfFile: File,
    private val targetWidthPx: Int = 920
) : Closeable {

    companion object {
        const val INITIAL_PRELOAD_RADIUS = 1 // 3 pages at start: [p-1, p, p+1]
        const val MAX_RESIDENT_PAGES = 5     // Cap resident bitmaps at 5 pages
    }

    private val mutex = Mutex()
    private var fileDescriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private var cachedPageCount: Int = 0
    private var defaultAspectRatio: Float = 0.707f // A4 fallback
    private var closed = false

    private val aspectRatios = mutableMapOf<Int, Float>()
    private val lruCache = LruCache<Int, RenderedPdfPage>(MAX_RESIDENT_PAGES)

    suspend fun openAndGetPageCount(): Int = withContext(Dispatchers.IO) {
        mutex.withLock {
            ensureOpenLocked()
            if (cachedPageCount > 0) {
                runCatching {
                    renderer?.openPage(0)?.use { first ->
                        if (first.height > 0) {
                            defaultAspectRatio = (first.width.toFloat() / first.height.toFloat())
                                .coerceIn(0.45f, 1.8f)
                            aspectRatios[1] = defaultAspectRatio
                        }
                    }
                }
            }
            cachedPageCount
        }
    }

    fun getDefaultAspectRatio(): Float = defaultAspectRatio

    fun getAspectRatio(pageNumber1Based: Int): Float = aspectRatios[pageNumber1Based] ?: defaultAspectRatio

    private fun ensureOpenLocked() {
        if (closed || renderer != null || !pdfFile.exists()) return
        val pfd = ParcelFileDescriptor.open(pdfFile, ParcelFileDescriptor.MODE_READ_ONLY)
        fileDescriptor = pfd
        renderer = PdfRenderer(pfd)
        cachedPageCount = renderer?.pageCount ?: 0
    }

    fun getCachedPage(pageNumber1Based: Int): RenderedPdfPage? {
        return synchronized(lruCache) { lruCache.get(pageNumber1Based) }
    }

    fun residentPageNumbers(): Set<Int> {
        return synchronized(lruCache) { lruCache.snapshot().keys.toSet() }
    }

    suspend fun renderPage(pageNumber1Based: Int): RenderedPdfPage? = withContext(Dispatchers.IO) {
        getCachedPage(pageNumber1Based)?.let { return@withContext it }

        mutex.withLock {
            if (closed) return@withLock null
            ensureOpenLocked()
            val pdfRenderer = renderer ?: return@withLock null
            val index = pageNumber1Based - 1
            if (index !in 0 until cachedPageCount) return@withLock null

            synchronized(lruCache) { lruCache.get(pageNumber1Based) }?.let { return@withLock it }

            runCatching {
                pdfRenderer.openPage(index).use { page ->
                    val ratio = if (page.height > 0) {
                        (page.width.toFloat() / page.height.toFloat()).coerceIn(0.45f, 1.8f)
                    } else defaultAspectRatio
                    aspectRatios[pageNumber1Based] = ratio

                    val safeWidth = targetWidthPx.coerceIn(720, 1180)
                    val bmpHeight = (safeWidth / ratio).toInt().coerceIn(240, 2200)

                    val bitmap = Bitmap.createBitmap(safeWidth, bmpHeight, Bitmap.Config.ARGB_8888)
                    val canvas = Canvas(bitmap)
                    canvas.drawColor(Color.WHITE)
                    page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                    val lines = detectTextLines(bitmap)

                    val rendered = RenderedPdfPage(
                        pageNumber = pageNumber1Based,
                        imageBitmap = bitmap.asImageBitmap(),
                        aspectRatio = ratio,
                        detectedLines = lines
                    )
                    synchronized(lruCache) {
                        lruCache.put(pageNumber1Based, rendered)
                    }
                    rendered
                }
            }.getOrNull()
        }
    }

    /**
     * Fast horizontal ink-density projection scan to find individual text lines on
     * scanned or image-based PDF pages. Works reliably on both bright white and
     * slightly grey/warm paper scans.
     */
    private fun detectTextLines(bitmap: Bitmap): List<DetectedLineBand> {
        val w = bitmap.width
        val h = bitmap.height
        if (w < 64 || h < 64) return emptyList()

        val xStart = (w * 0.04f).toInt().coerceAtLeast(0)
        val xEnd = (w * 0.96f).toInt().coerceAtMost(w)
        val xStep = 4
        val yStep = 2

        val sampleRowCount = (h + yStep - 1) / yStep
        val rowInkCounts = IntArray(sampleRowCount)
        val rowPixels = IntArray(w)

        // Estimate background brightness from sparse border/top samples
        var maxAvgLuma = 220
        val bgProbeRows = listOf(h / 40, h / 2, h - (h / 40).coerceAtLeast(1))
        for (py in bgProbeRows) {
            val safeY = py.coerceIn(0, h - 1)
            bitmap.getPixels(rowPixels, 0, w, 0, safeY, w, 1)
            var sum = 0
            var cnt = 0
            var x = xStart
            while (x < xEnd) {
                val c = rowPixels[x]
                val luma = ((c shr 16 and 0xFF) * 299 + (c shr 8 and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
                sum += luma
                cnt++
                x += xStep * 2
            }
            if (cnt > 0) maxAvgLuma = maxOf(maxAvgLuma, sum / cnt)
        }
        val inkThreshold = (maxAvgLuma - 34).coerceIn(110, 228)

        var y = 0
        var rIdx = 0
        while (y < h && rIdx < sampleRowCount) {
            bitmap.getPixels(rowPixels, 0, w, 0, y, w, 1)
            var ink = 0
            var x = xStart
            while (x < xEnd) {
                val c = rowPixels[x]
                val luma = ((c shr 16 and 0xFF) * 299 + (c shr 8 and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
                if (luma < inkThreshold) ink++
                x += xStep
            }
            rowInkCounts[rIdx] = ink
            y += yStep
            rIdx++
        }

        // Group contiguous ink rows into line bands (bridge 1-row gaps like dots on i/j)
        val bands = mutableListOf<DetectedLineBand>()
        val minInkPerRow = 3
        var inBand = false
        var bandStartRow = 0
        var gapRows = 0

        for (i in 0 until sampleRowCount) {
            if (rowInkCounts[i] >= minInkPerRow) {
                if (!inBand) {
                    inBand = true
                    bandStartRow = i
                }
                gapRows = 0
            } else if (inBand) {
                gapRows++
                if (gapRows > 1) {
                    val bandEndRow = i - gapRows
                    val topPx = bandStartRow * yStep
                    val bottomPx = (bandEndRow + 1) * yStep
                    val bandH = bottomPx - topPx
                    if (bandH >= 5) {
                        val maxSingleLinePx = (h * 0.085f).toInt().coerceAtLeast(36)
                        if (bandH <= maxSingleLinePx) {
                            bands.add(DetectedLineBand(topPx.toFloat() / h, bottomPx.toFloat() / h))
                        } else {
                            // Tall dense block / diagram: subdivide into comfortable line-sized steps
                            val step = (h * 0.036f).coerceAtLeast(24f)
                            var cur = topPx.toFloat()
                            while (cur < bottomPx - step * 0.4f) {
                                val next = (cur + step).coerceAtMost(bottomPx.toFloat())
                                bands.add(DetectedLineBand(cur / h, next / h))
                                cur = next
                            }
                        }
                    }
                    inBand = false
                    gapRows = 0
                }
            }
        }
        if (inBand) {
            val topPx = bandStartRow * yStep
            val bottomPx = sampleRowCount * yStep
            if (bottomPx - topPx >= 5) {
                bands.add(DetectedLineBand(topPx.toFloat() / h, (bottomPx.toFloat() / h).coerceAtMost(1f)))
            }
        }

        return bands
    }

    fun trimOutsideWindow(centerPage1Based: Int, radius: Int = 2) {
        val minPage = (centerPage1Based - radius).coerceAtLeast(1)
        val maxPage = centerPage1Based + radius
        synchronized(lruCache) {
            val toRemove = lruCache.snapshot().keys.filter { it < minPage || it > maxPage }
            toRemove.forEach { lruCache.remove(it) }
        }
    }

    override fun close() {
        closed = true
        synchronized(lruCache) { lruCache.evictAll() }
        runCatching { renderer?.close() }
        runCatching { fileDescriptor?.close() }
        renderer = null
        fileDescriptor = null
    }
}
