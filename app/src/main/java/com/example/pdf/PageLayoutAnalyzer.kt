package com.example.pdf

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.util.LruCache
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

/**
 * Two-tier offline layout & OCR analyzer powered by bundled ML Kit Latin Text Recognition.
 *
 * - **Tier 1 ([analyzeSampled]) — Default fast mode**:
 *   Runs a millisecond bitmap ink/gap projection scan, extracts up to 3 compact word strips
 *   (initial / middle / end text zones), stitches them vertically into one small composite
 *   bitmap for a **single** ML Kit OCR call, and uses the recovered text height, line spacing,
 *   and margins to calibrate exact [LayoutRegionType.TEXT_LINE], [LayoutRegionType.GRAPHIC],
 *   and [LayoutRegionType.EMPTY_SPACE] regions across the entire page.
 *
 * - **Tier 2 ([analyzeFull]) — On-demand Full OCR mode**:
 *   Runs ML Kit OCR across the entire rendered page bitmap for exact word/line bounding boxes,
 *   high-precision non-text graphic masking, and inline selectable/copyable text.
 */
class PageLayoutAnalyzer : Closeable {

    companion object {
        private const val SAMPLED_CACHE_SIZE = 16
        private const val FULL_CACHE_SIZE = 6
    }

    private val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
    private val mutex = Mutex()
    private val sampledCache = LruCache<Int, PageLayoutMap>(SAMPLED_CACHE_SIZE)
    private val fullCache = LruCache<Int, PageLayoutMap>(FULL_CACHE_SIZE)
    private var closed = false

    fun getCachedSampled(pageNumber: Int): PageLayoutMap? =
        synchronized(sampledCache) { sampledCache.get(pageNumber) }

    fun getCachedFull(pageNumber: Int): PageLayoutMap? =
        synchronized(fullCache) { fullCache.get(pageNumber) }

    /**
     * Tier 1: Fast Start / Middle / End sampled OCR calibration combined with full-page
     * visual density classification for blank spaces and graphics.
     */
    suspend fun analyzeSampled(pageNumber: Int, bitmap: Bitmap): PageLayoutMap =
        withContext(Dispatchers.IO) {
            getCachedSampled(pageNumber)?.let { return@withContext it }

            mutex.withLock {
                if (closed || bitmap.isRecycled) {
                    return@withLock PageLayoutMap(pageNumber, tier = LayoutTier.SAMPLED, status = OcrStatus.FALLBACK)
                }
                getCachedSampled(pageNumber)?.let { return@withLock it }

                val w = bitmap.width
                val h = bitmap.height
                if (w < 64 || h < 64) {
                    return@withLock PageLayoutMap(pageNumber, tier = LayoutTier.SAMPLED, status = OcrStatus.FALLBACK)
                }

                // 1. Millisecond horizontal scan for raw ink bands & background brightness
                val scan = scanHorizontalDensity(bitmap)
                val rawBands = extractRawInkBands(scan, h)

                if (rawBands.isEmpty()) {
                    val emptyLayout = PageLayoutMap(
                        pageNumber = pageNumber,
                        emptySpaces = listOf(DetectedRegion(0f, 0f, 1f, 1f, LayoutRegionType.EMPTY_SPACE)),
                        tier = LayoutTier.SAMPLED,
                        status = OcrStatus.IMAGE_ONLY
                    )
                    synchronized(sampledCache) { sampledCache.put(pageNumber, emptyLayout) }
                    return@withLock emptyLayout
                }

                // 2. Pick up to 3 compact word strips: initial (top), middle, and end (bottom)
                val probeStrips = selectSampleStrips(rawBands, h)
                val metrics = if (probeStrips.isNotEmpty()) {
                    runStitchedProbeOcr(bitmap, probeStrips, h)
                } else null

                // 3. Classify full-page lines vs graphics vs empty spaces using calibrated metrics
                val refinedLines = mutableListOf<DetectedRegion>()
                val graphics = mutableListOf<DetectedRegion>()

                val textHeightNorm = metrics?.medianTextHeightNorm?.coerceIn(0.011f, 0.065f)
                val maxReasonablePitch = ((textHeightNorm ?: 0.025f) * 2.2f).coerceIn(0.032f, 0.075f)
                val linePitchNorm = metrics?.medianLinePitchNorm?.coerceIn(
                    (textHeightNorm ?: 0.020f) * 1.12f,
                    maxReasonablePitch
                ) ?: 0.036f
                val maxSingleLineNorm = ((textHeightNorm ?: 0.026f) * 1.95f).coerceIn(0.030f, 0.085f)
                val minValidTextHNorm = ((textHeightNorm ?: 0.012f) * 0.42f).coerceIn(0.006f, 0.018f)

                val leftMargin = (metrics?.leftMarginNorm ?: 0.05f).coerceIn(0.02f, 0.25f)
                val rightMargin = (metrics?.rightMarginNorm ?: 0.95f).coerceIn(0.75f, 0.98f)

                for (band in rawBands) {
                    val bandHNorm = (band.bottomPx - band.topPx).toFloat() / h
                    if (bandHNorm < minValidTextHNorm) continue

                    val colorRatio = measureBandColorfulness(bitmap, band.topPx, band.bottomPx)
                    val densityStats = measureBandInkStats(scan, band.topPx, band.bottomPx)

                    // Strong colorful blocks or heavy solid/diagram bands taller than a line → GRAPHIC
                    val looksLikeGraphic =
                        (bandHNorm >= 0.055f && colorRatio >= 0.07f) ||
                            (bandHNorm >= 0.075f && densityStats.peakRowCoverage >= 0.46f && densityStats.internalBlankRatio < 0.08f) ||
                            (bandHNorm >= 0.14f && densityStats.internalBlankRatio < 0.12f && densityStats.avgRowCoverage >= 0.26f) ||
                            (bandHNorm >= 0.065f && densityStats.avgRowCoverage >= 0.58f)

                    if (looksLikeGraphic) {
                        val hBounds = measureHorizontalBounds(bitmap, band.topPx, band.bottomPx, scan.inkThreshold)
                        graphics.add(
                            DetectedRegion(
                                leftNorm = hBounds.first,
                                topNorm = band.topPx.toFloat() / h,
                                rightNorm = hBounds.second,
                                bottomNorm = band.bottomPx.toFloat() / h,
                                type = LayoutRegionType.GRAPHIC,
                                label = "Figure"
                            )
                        )
                        continue
                    }

                    if (bandHNorm <= maxSingleLineNorm) {
                        refinedLines.add(
                            DetectedRegion(
                                leftNorm = leftMargin,
                                topNorm = band.topPx.toFloat() / h,
                                rightNorm = rightMargin,
                                bottomNorm = band.bottomPx.toFloat() / h,
                                type = LayoutRegionType.TEXT_LINE
                            )
                        )
                    } else {
                        // Tall multi-line cluster (e.g., tight scan spacing): subdivide using calibrated OCR pitch
                        val stepPx = (linePitchNorm * h).coerceAtLeast(18f)
                        val lineHNorm = (textHeightNorm ?: (linePitchNorm * 0.72f)).coerceAtMost(linePitchNorm * 0.92f)
                        var cursor = band.topPx.toFloat()
                        while (cursor < band.bottomPx - stepPx * 0.42f) {
                            val topN = (cursor / h).coerceIn(0f, 1f)
                            val bottomN = (topN + lineHNorm).coerceAtMost(band.bottomPx.toFloat() / h)
                            refinedLines.add(
                                DetectedRegion(
                                    leftNorm = leftMargin,
                                    topNorm = topN,
                                    rightNorm = rightMargin,
                                    bottomNorm = bottomN,
                                    type = LayoutRegionType.TEXT_LINE
                                )
                            )
                            cursor += stepPx
                        }
                    }
                }

                // Merge only tiny stray slivers close to a neighbor (never re-merge two full subdivided lines)
                val sliverThresholdNorm = minValidTextHNorm * 1.6f
                val compactLines = mutableListOf<DetectedRegion>()
                for (line in refinedLines.sortedWith(compareBy<DetectedRegion> { it.topNorm }.thenBy { it.leftNorm })) {
                    val prev = compactLines.lastOrNull()
                    if (prev != null &&
                        minOf(prev.heightNorm, line.heightNorm) < sliverThresholdNorm &&
                        (line.topNorm - prev.bottomNorm) < 0.004f &&
                        (maxOf(prev.bottomNorm, line.bottomNorm) - minOf(prev.topNorm, line.topNorm)) <= maxSingleLineNorm
                    ) {
                        compactLines[compactLines.lastIndex] = prev.copy(
                            leftNorm = minOf(prev.leftNorm, line.leftNorm),
                            topNorm = minOf(prev.topNorm, line.topNorm),
                            rightNorm = maxOf(prev.rightNorm, line.rightNorm),
                            bottomNorm = maxOf(prev.bottomNorm, line.bottomNorm)
                        )
                    } else {
                        compactLines.add(line)
                    }
                }
                val finalLines = PageLayoutMap.mergeSameRowLines(compactLines)

                // Merge nearby graphic blocks separated by tiny slivers
                val mergedGraphics = mergeCloseGraphics(graphics)
                val emptySpaces = PageLayoutMap.computeEmptySpaces(finalLines, mergedGraphics)

                val finalStatus = when {
                    finalLines.isEmpty() && mergedGraphics.isNotEmpty() -> OcrStatus.IMAGE_ONLY
                    finalLines.isEmpty() -> OcrStatus.IMAGE_ONLY
                    metrics != null && metrics.sampleWordCount >= 2 -> OcrStatus.SMART_READY
                    else -> OcrStatus.FALLBACK
                }

                val result = PageLayoutMap(
                    pageNumber = pageNumber,
                    textLines = finalLines,
                    graphics = mergedGraphics,
                    emptySpaces = emptySpaces,
                    metrics = metrics,
                    tier = LayoutTier.SAMPLED,
                    status = finalStatus
                )
                synchronized(sampledCache) { sampledCache.put(pageNumber, result) }
                result
            }
        }

    /**
     * Tier 2: Full-page offline ML Kit OCR for exact line bounding boxes, high-accuracy
     * non-text graphic masking, and inline selectable/copyable text.
     */
    suspend fun analyzeFull(pageNumber: Int, bitmap: Bitmap): PageLayoutMap =
        withContext(Dispatchers.IO) {
            getCachedFull(pageNumber)?.let { return@withContext it }

            mutex.withLock {
                if (closed || bitmap.isRecycled) {
                    return@withLock PageLayoutMap(pageNumber, tier = LayoutTier.FULL, status = OcrStatus.FALLBACK)
                }
                getCachedFull(pageNumber)?.let { return@withLock it }

                val w = bitmap.width
                val h = bitmap.height
                if (w < 64 || h < 64) {
                    return@withLock PageLayoutMap(pageNumber, tier = LayoutTier.FULL, status = OcrStatus.FALLBACK)
                }

                val ocrResult = runCatching {
                    val image = InputImage.fromBitmap(bitmap, 0)
                    recognizer.process(image).awaitTask()
                }.getOrNull() ?: run {
                    // Fallback gracefully to sampled cache if full OCR throws
                    return@withLock getCachedSampled(pageNumber)
                        ?: PageLayoutMap(pageNumber, tier = LayoutTier.SAMPLED, status = OcrStatus.FALLBACK)
                }

                val textLines = mutableListOf<DetectedRegion>()
                val rawRects = mutableListOf<NormalizedRect>()

                for (block in ocrResult.textBlocks) {
                    for (line in block.lines) {
                        val box = line.boundingBox ?: continue
                        val cleanText = line.text.trim()
                        if (cleanText.isEmpty() || box.height() < 5 || box.width() < 8) continue
                        val l = (box.left.toFloat() / w).coerceIn(0f, 1f)
                        val t = (box.top.toFloat() / h).coerceIn(0f, 1f)
                        val r = (box.right.toFloat() / w).coerceIn(l + 0.005f, 1f)
                        val b = (box.bottom.toFloat() / h).coerceIn(t + 0.005f, 1f)
                        rawRects.add(NormalizedRect(l, t, r, b))
                        textLines.add(
                            DetectedRegion(
                                leftNorm = l,
                                topNorm = t,
                                rightNorm = r,
                                bottomNorm = b,
                                type = LayoutRegionType.TEXT_LINE,
                                text = cleanText
                            )
                        )
                    }
                }

                val sortedLines = PageLayoutMap.mergeSameRowLines(textLines)

                val metrics = computeMetricsFromLines(sortedLines)
                val graphics = detectNonTextGraphics(bitmap, rawRects)
                val emptySpaces = PageLayoutMap.computeEmptySpaces(sortedLines, graphics)

                val status = when {
                    sortedLines.isEmpty() -> OcrStatus.IMAGE_ONLY
                    else -> OcrStatus.FULL_READY
                }

                val result = PageLayoutMap(
                    pageNumber = pageNumber,
                    textLines = sortedLines,
                    graphics = graphics,
                    emptySpaces = emptySpaces,
                    metrics = metrics,
                    tier = LayoutTier.FULL,
                    status = status
                )
                synchronized(fullCache) { fullCache.put(pageNumber, result) }
                result
            }
        }

    /**
     * Picks up to 3 compact vertical strips (initial, middle, and end text bands) and stitches
     * them into a single small bitmap so ML Kit runs only ONE fast inference pass to calibrate
     * text size, line pitch, and margins.
     */
    private suspend fun runStitchedProbeOcr(
        source: Bitmap,
        strips: List<PixelBand>,
        pageHeight: Int
    ): SampledTypographyMetrics? {
        val w = source.width
        val separatorPx = 36
        val totalProbeH = strips.sumOf { (it.bottomPx - it.topPx).coerceAtLeast(1) } +
            separatorPx * (strips.size - 1).coerceAtLeast(0)
        if (totalProbeH < 24 || w < 64) return null

        val composite = Bitmap.createBitmap(w, totalProbeH, Bitmap.Config.ARGB_8888)
        return try {
            val canvas = Canvas(composite)
            canvas.drawColor(Color.WHITE)

            data class StripMapping(val dstTop: Int, val dstBottom: Int, val srcTop: Int)
            val mappings = mutableListOf<StripMapping>()
            var yCursor = 0
            for (strip in strips) {
                val stripH = (strip.bottomPx - strip.topPx).coerceAtLeast(1)
                val crop = Bitmap.createBitmap(source, 0, strip.topPx, w, stripH)
                canvas.drawBitmap(crop, 0f, yCursor.toFloat(), null)
                crop.recycle()
                mappings.add(StripMapping(yCursor, yCursor + stripH, strip.topPx))
                yCursor += stripH + separatorPx
            }

            val ocr = runCatching {
                recognizer.process(InputImage.fromBitmap(composite, 0)).awaitTask()
            }.getOrNull() ?: return null

            val lineHeights = mutableListOf<Float>()
            val pitches = mutableListOf<Float>()
            val lefts = mutableListOf<Float>()
            val rights = mutableListOf<Float>()
            var wordCount = 0

            val linesPerStrip = mutableMapOf<Int, MutableList<Pair<Float, Float>>>()
            for (block in ocr.textBlocks) {
                for (line in block.lines) {
                    val box = line.boundingBox ?: continue
                    val words = line.elements.size
                    if (words == 0 || box.height() < 6) continue
                    val midY = (box.top + box.bottom) / 2
                    val stripIdx = mappings.indexOfFirst { midY in it.dstTop..it.dstBottom }
                    if (stripIdx < 0) continue

                    val mapping = mappings[stripIdx]
                    val realTop = (box.top - mapping.dstTop + mapping.srcTop).toFloat() / pageHeight
                    val realBottom = (box.bottom - mapping.dstTop + mapping.srcTop).toFloat() / pageHeight
                    val hNorm = (realBottom - realTop).coerceIn(0.008f, 0.08f)

                    lineHeights.add(hNorm)
                    lefts.add((box.left.toFloat() / w).coerceIn(0f, 0.5f))
                    rights.add((box.right.toFloat() / w).coerceIn(0.5f, 1f))
                    wordCount += words
                    linesPerStrip.getOrPut(stripIdx) { mutableListOf() }.add(realTop to realBottom)
                }
            }

            if (lineHeights.isEmpty()) return null

            for ((_, stripLines) in linesPerStrip) {
                val sorted = stripLines.sortedBy { it.first }
                for (i in 0 until sorted.lastIndex) {
                    val pitch = sorted[i + 1].first - sorted[i].first
                    if (pitch in 0.012f..0.095f) pitches.add(pitch)
                }
            }

            val medianH = lineHeights.median()
            val medianPitch = if (pitches.isNotEmpty()) pitches.median() else (medianH * 1.45f).coerceIn(0.018f, 0.08f)
            val leftMargin = lefts.sorted().getOrElse((lefts.size * 0.15f).toInt()) { 0.05f }
            val rightMargin = rights.sorted().getOrElse((rights.size * 0.85f).toInt()) { 0.95f }

            SampledTypographyMetrics(
                medianTextHeightNorm = medianH,
                medianLinePitchNorm = medianPitch,
                leftMarginNorm = leftMargin,
                rightMarginNorm = rightMargin,
                sampleWordCount = wordCount
            )
        } finally {
            if (!composite.isRecycled) composite.recycle()
        }
    }

    private fun selectSampleStrips(rawBands: List<PixelBand>, pageHeight: Int): List<PixelBand> {
        val textCandidates = rawBands.filter {
            val hNorm = (it.bottomPx - it.topPx).toFloat() / pageHeight
            hNorm in 0.008f..0.075f
        }.ifEmpty { rawBands }

        if (textCandidates.isEmpty()) return emptyList()

        val maxStripH = (pageHeight * 0.11f).toInt().coerceIn(72, 160)
        val pad = 8

        fun bandAround(centerIdx: Int): PixelBand {
            val anchor = textCandidates[centerIdx.coerceIn(0, textCandidates.lastIndex)]
            val top = (anchor.topPx - pad).coerceAtLeast(0)
            var bottom = (anchor.bottomPx + pad).coerceAtMost(pageHeight)
            var idx = centerIdx + 1
            while (idx < textCandidates.size && textCandidates[idx].bottomPx - top <= maxStripH) {
                bottom = (textCandidates[idx].bottomPx + pad).coerceAtMost(pageHeight)
                idx++
            }
            return PixelBand(top, bottom)
        }

        val indices = linkedSetOf(
            0,
            textCandidates.size / 2,
            (textCandidates.lastIndex - 1).coerceAtLeast(0)
        )

        val chosen = mutableListOf<PixelBand>()
        for (idx in indices) {
            val strip = bandAround(idx)
            if (chosen.none { abs(it.topPx - strip.topPx) < maxStripH / 2 }) {
                chosen.add(strip)
            }
        }
        return chosen.sortedBy { it.topPx }
    }

    /**
     * Masks out all OCR text rectangles and finds significant contiguous non-text ink/color
     * regions (photos, charts, diagrams, illustrations).
     */
    private fun detectNonTextGraphics(bitmap: Bitmap, textRects: List<NormalizedRect>): List<DetectedRegion> {
        val w = bitmap.width
        val h = bitmap.height
        val xStep = 6
        val yStep = 4
        val rowCount = (h + yStep - 1) / yStep
        val rowPixels = IntArray(w)
        val nonTextInkCoverage = FloatArray(rowCount)
        val rowColorCoverage = FloatArray(rowCount)
        val xStart = (w * 0.03f).toInt()
        val xEnd = (w * 0.97f).toInt()
        val sampleCols = ((xEnd - xStart) / xStep).coerceAtLeast(1)

        var bgLuma = 228
        val probe = rowPixels
        bitmap.getPixels(probe, 0, w, 0, (h / 30).coerceIn(0, h - 1), w, 1)
        var sum = 0; var cnt = 0; var px = xStart
        while (px < xEnd) {
            val c = probe[px]
            sum += ((c shr 16 and 0xFF) * 299 + (c shr 8 and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
            cnt++; px += xStep * 2
        }
        if (cnt > 0) bgLuma = maxOf(bgLuma, sum / cnt)
        val inkThreshold = (bgLuma - 32).coerceIn(112, 232)

        for (rIdx in 0 until rowCount) {
            val y = (rIdx * yStep).coerceAtMost(h - 1)
            val yNorm = y.toFloat() / h
            bitmap.getPixels(rowPixels, 0, w, 0, y, w, 1)
            val overlappingTexts = textRects.filter { yNorm >= it.top - 0.005f && yNorm <= it.bottom + 0.005f }
            var ink = 0
            var colorful = 0
            var x = xStart
            while (x < xEnd) {
                val xNorm = x.toFloat() / w
                val insideText = overlappingTexts.any { xNorm >= it.left - 0.008f && xNorm <= it.right + 0.008f }
                if (!insideText) {
                    val c = rowPixels[x]
                    val r = c shr 16 and 0xFF
                    val g = c shr 8 and 0xFF
                    val b = c and 0xFF
                    val luma = (r * 299 + g * 587 + b * 114) / 1000
                    val spread = maxOf(r, g, b) - minOf(r, g, b)
                    if (luma < inkThreshold) ink++
                    if (spread >= 32) colorful++
                }
                x += xStep
            }
            nonTextInkCoverage[rIdx] = ink.toFloat() / sampleCols
            rowColorCoverage[rIdx] = colorful.toFloat() / sampleCols
        }

        val graphics = mutableListOf<DetectedRegion>()
        var inGraphic = false
        var startRow = 0
        var gapRows = 0
        val minGraphicRows = ((h * 0.055f) / yStep).toInt().coerceAtLeast(8)

        for (i in 0 until rowCount) {
            val active = nonTextInkCoverage[i] >= 0.045f || rowColorCoverage[i] >= 0.035f
            if (active) {
                if (!inGraphic) {
                    inGraphic = true
                    startRow = i
                }
                gapRows = 0
            } else if (inGraphic) {
                gapRows++
                if (gapRows > 3) {
                    val endRow = i - gapRows
                    if (endRow - startRow >= minGraphicRows) {
                        val topPx = startRow * yStep
                        val bottomPx = ((endRow + 1) * yStep).coerceAtMost(h)
                        val bounds = measureHorizontalBounds(bitmap, topPx, bottomPx, inkThreshold)
                        graphics.add(
                            DetectedRegion(
                                leftNorm = bounds.first,
                                topNorm = topPx.toFloat() / h,
                                rightNorm = bounds.second,
                                bottomNorm = bottomPx.toFloat() / h,
                                type = LayoutRegionType.GRAPHIC,
                                label = "Figure"
                            )
                        )
                    }
                    inGraphic = false
                    gapRows = 0
                }
            }
        }
        if (inGraphic && rowCount - startRow >= minGraphicRows) {
            val topPx = startRow * yStep
            val bounds = measureHorizontalBounds(bitmap, topPx, h, inkThreshold)
            graphics.add(
                DetectedRegion(
                    leftNorm = bounds.first,
                    topNorm = topPx.toFloat() / h,
                    rightNorm = bounds.second,
                    bottomNorm = 1f,
                    type = LayoutRegionType.GRAPHIC,
                    label = "Figure"
                )
            )
        }
        return mergeCloseGraphics(graphics)
    }

    private fun scanHorizontalDensity(bitmap: Bitmap): DensityScan {
        val w = bitmap.width
        val h = bitmap.height
        val xStart = (w * 0.04f).toInt().coerceAtLeast(0)
        val xEnd = (w * 0.96f).toInt().coerceAtMost(w)
        val xStep = 4
        val yStep = 2
        val sampleCols = ((xEnd - xStart) / xStep).coerceAtLeast(1)
        val rowCount = (h + yStep - 1) / yStep
        val rowInkCounts = IntArray(rowCount)
        val rowPixels = IntArray(w)

        var maxAvgLuma = 220
        val bgProbes = listOf(h / 40, h / 2, h - (h / 40).coerceAtLeast(1))
        for (py in bgProbes) {
            val safeY = py.coerceIn(0, h - 1)
            bitmap.getPixels(rowPixels, 0, w, 0, safeY, w, 1)
            var sum = 0; var cnt = 0; var x = xStart
            while (x < xEnd) {
                val c = rowPixels[x]
                sum += ((c shr 16 and 0xFF) * 299 + (c shr 8 and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
                cnt++; x += xStep * 2
            }
            if (cnt > 0) maxAvgLuma = maxOf(maxAvgLuma, sum / cnt)
        }
        val inkThreshold = (maxAvgLuma - 34).coerceIn(110, 228)

        var y = 0; var rIdx = 0
        while (y < h && rIdx < rowCount) {
            bitmap.getPixels(rowPixels, 0, w, 0, y, w, 1)
            var ink = 0; var x = xStart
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
        return DensityScan(rowInkCounts, yStep, sampleCols, inkThreshold)
    }

    private fun extractRawInkBands(scan: DensityScan, pageHeight: Int): List<PixelBand> {
        val bands = mutableListOf<PixelBand>()
        val minInkPerRow = 3
        var inBand = false
        var startRow = 0
        var gapRows = 0

        for (i in scan.rowInkCounts.indices) {
            if (scan.rowInkCounts[i] >= minInkPerRow) {
                if (!inBand) {
                    inBand = true
                    startRow = i
                }
                gapRows = 0
            } else if (inBand) {
                gapRows++
                if (gapRows > 1) {
                    val endRow = i - gapRows
                    val topPx = startRow * scan.yStep
                    val bottomPx = ((endRow + 1) * scan.yStep).coerceAtMost(pageHeight)
                    if (bottomPx - topPx >= 5) bands.add(PixelBand(topPx, bottomPx))
                    inBand = false
                    gapRows = 0
                }
            }
        }
        if (inBand) {
            val topPx = startRow * scan.yStep
            if (pageHeight - topPx >= 5) bands.add(PixelBand(topPx, pageHeight))
        }
        return bands
    }

    private fun measureBandInkStats(scan: DensityScan, topPx: Int, bottomPx: Int): BandInkStats {
        val start = (topPx / scan.yStep).coerceIn(0, scan.rowInkCounts.lastIndex)
        val end = ((bottomPx - 1) / scan.yStep).coerceIn(start, scan.rowInkCounts.lastIndex)
        var peak = 0f
        var sum = 0f
        var blanks = 0
        val count = (end - start + 1).coerceAtLeast(1)
        for (i in start..end) {
            val cov = scan.rowInkCounts[i].toFloat() / scan.sampleCols
            if (cov > peak) peak = cov
            sum += cov
            if (cov < 0.02f) blanks++
        }
        return BandInkStats(
            avgRowCoverage = sum / count,
            peakRowCoverage = peak,
            internalBlankRatio = blanks.toFloat() / count
        )
    }

    private fun measureBandColorfulness(bitmap: Bitmap, topPx: Int, bottomPx: Int): Float {
        val w = bitmap.width
        val h = bitmap.height
        val rowPixels = IntArray(w)
        val yStep = ((bottomPx - topPx) / 14).coerceAtLeast(4)
        var colorful = 0
        var total = 0
        var y = topPx.coerceIn(0, h - 1)
        while (y < bottomPx.coerceAtMost(h)) {
            bitmap.getPixels(rowPixels, 0, w, 0, y, w, 1)
            var x = (w * 0.05f).toInt()
            val xEnd = (w * 0.95f).toInt()
            while (x < xEnd) {
                val c = rowPixels[x]
                val r = c shr 16 and 0xFF
                val g = c shr 8 and 0xFF
                val b = c and 0xFF
                val spread = maxOf(r, g, b) - minOf(r, g, b)
                if (spread >= 32) colorful++
                total++
                x += 8
            }
            y += yStep
        }
        return if (total > 0) colorful.toFloat() / total else 0f
    }

    private fun measureHorizontalBounds(bitmap: Bitmap, topPx: Int, bottomPx: Int, inkThreshold: Int): Pair<Float, Float> {
        val w = bitmap.width
        val h = bitmap.height
        val rowPixels = IntArray(w)
        var minX = w
        var maxX = 0
        val yStep = ((bottomPx - topPx) / 12).coerceAtLeast(4)
        var y = topPx.coerceIn(0, h - 1)
        while (y < bottomPx.coerceAtMost(h)) {
            bitmap.getPixels(rowPixels, 0, w, 0, y, w, 1)
            var x = 0
            while (x < w) {
                val c = rowPixels[x]
                val luma = ((c shr 16 and 0xFF) * 299 + (c shr 8 and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
                if (luma < inkThreshold) {
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                }
                x += 6
            }
            y += yStep
        }
        if (maxX <= minX) return 0.06f to 0.94f
        return (minX.toFloat() / w).coerceIn(0.02f, 0.45f) to (maxX.toFloat() / w).coerceIn(0.55f, 0.98f)
    }

    private fun mergeCloseGraphics(items: List<DetectedRegion>): List<DetectedRegion> {
        if (items.size <= 1) return items
        val sorted = items.sortedBy { it.topNorm }
        val merged = mutableListOf<DetectedRegion>()
        for (item in sorted) {
            val prev = merged.lastOrNull()
            if (prev != null && item.topNorm - prev.bottomNorm <= 0.025f) {
                merged[merged.lastIndex] = prev.copy(
                    leftNorm = minOf(prev.leftNorm, item.leftNorm),
                    rightNorm = maxOf(prev.rightNorm, item.rightNorm),
                    bottomNorm = maxOf(prev.bottomNorm, item.bottomNorm)
                )
            } else {
                merged.add(item)
            }
        }
        return merged
    }

    private fun computeMetricsFromLines(lines: List<DetectedRegion>): SampledTypographyMetrics? {
        if (lines.isEmpty()) return null
        val heights = lines.map { it.heightNorm }
        val pitches = lines.zipWithNext { a, b -> b.topNorm - a.topNorm }
            .filter { it in 0.012f..0.095f }
        val lefts = lines.map { it.leftNorm }.sorted()
        val rights = lines.map { it.rightNorm }.sorted()
        val medianH = heights.median()
        val medianPitch = if (pitches.isNotEmpty()) pitches.median() else (medianH * 1.42f).coerceIn(0.018f, 0.08f)
        return SampledTypographyMetrics(
            medianTextHeightNorm = medianH,
            medianLinePitchNorm = medianPitch,
            leftMarginNorm = lefts.getOrElse((lefts.size * 0.15f).toInt()) { 0.05f },
            rightMarginNorm = rights.getOrElse((rights.size * 0.85f).toInt()) { 0.95f },
            sampleWordCount = lines.sumOf { it.text.split(' ').count { tok -> tok.isNotBlank() } }
        )
    }

    private fun List<Float>.median(): Float {
        if (isEmpty()) return 0f
        val sorted = this.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[mid] else (sorted[mid - 1] + sorted[mid]) * 0.5f
    }

    override fun close() {
        closed = true
        runCatching { recognizer.close() }
        synchronized(sampledCache) { sampledCache.evictAll() }
        synchronized(fullCache) { fullCache.evictAll() }
    }

    private data class PixelBand(val topPx: Int, val bottomPx: Int)
    private data class NormalizedRect(val left: Float, val top: Float, val right: Float, val bottom: Float)
    private data class DensityScan(
        val rowInkCounts: IntArray,
        val yStep: Int,
        val sampleCols: Int,
        val inkThreshold: Int
    )
    private data class BandInkStats(
        val avgRowCoverage: Float,
        val peakRowCoverage: Float,
        val internalBlankRatio: Float
    )
}

private suspend fun Task<Text>.awaitTask(): Text = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { error ->
        if (cont.isActive) cont.resumeWithException(error)
    }
    addOnCanceledListener {
        cont.cancel()
    }
}
