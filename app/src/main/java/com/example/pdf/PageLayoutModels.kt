package com.example.pdf

import kotlin.math.abs

enum class LayoutTier {
    /** Fast start / middle / end OCR strip sampling to calibrate line pitch & text height. */
    SAMPLED,
    /** On-demand full-page OCR for 100% line boxes, graphic masking, and text selection. */
    FULL
}

enum class OcrStatus {
    SAMPLING,
    SMART_READY,
    SCANNING_FULL,
    FULL_READY,
    IMAGE_ONLY,
    FALLBACK
}

enum class LayoutRegionType {
    TEXT_LINE,
    GRAPHIC,
    EMPTY_SPACE
}

data class SampledTypographyMetrics(
    val medianTextHeightNorm: Float,
    val medianLinePitchNorm: Float,
    val leftMarginNorm: Float,
    val rightMarginNorm: Float,
    val sampleWordCount: Int
)

data class DetectedRegion(
    val leftNorm: Float,
    val topNorm: Float,
    val rightNorm: Float,
    val bottomNorm: Float,
    val type: LayoutRegionType,
    val text: String = "",
    val label: String = ""
) {
    val widthNorm: Float get() = (rightNorm - leftNorm).coerceAtLeast(0f)
    val heightNorm: Float get() = (bottomNorm - topNorm).coerceAtLeast(0f)
    val centerYNorm: Float get() = (topNorm + bottomNorm) * 0.5f
}

data class PageLayoutMap(
    val pageNumber: Int,
    val textLines: List<DetectedRegion> = emptyList(),
    val graphics: List<DetectedRegion> = emptyList(),
    val emptySpaces: List<DetectedRegion> = emptyList(),
    val metrics: SampledTypographyMetrics? = null,
    val tier: LayoutTier = LayoutTier.SAMPLED,
    val status: OcrStatus = OcrStatus.FALLBACK
) {
    val totalLines: Int get() = textLines.size
    val hasSelectableText: Boolean
        get() = tier == LayoutTier.FULL && status == OcrStatus.FULL_READY && textLines.any { it.text.isNotBlank() }

    companion object {
        fun fromFallbackBands(
            pageNumber: Int,
            bands: List<DetectedLineBand>,
            status: OcrStatus = OcrStatus.SAMPLING
        ): PageLayoutMap {
            val rawLines = bands.map { band ->
                DetectedRegion(
                    leftNorm = 0.05f,
                    topNorm = band.topNorm.coerceIn(0f, 1f),
                    rightNorm = 0.95f,
                    bottomNorm = band.bottomNorm.coerceIn(0f, 1f),
                    type = LayoutRegionType.TEXT_LINE
                )
            }
            val lines = mergeSameRowLines(rawLines)
            val gaps = computeEmptySpaces(lines, emptyList())
            return PageLayoutMap(
                pageNumber = pageNumber,
                textLines = lines,
                graphics = emptyList(),
                emptySpaces = gaps,
                tier = LayoutTier.SAMPLED,
                status = status
            )
        }

        /**
         * Merges split fragments that belong to the same visual row (e.g., wide word gaps,
         * bold/inline segments, or slight baseline skew from OCR) into a single left-to-right
         * [LayoutRegionType.TEXT_LINE] entry so line stepping never bounces sideways on one row.
         */
        fun mergeSameRowLines(lines: List<DetectedRegion>): List<DetectedRegion> {
            if (lines.size <= 1) return lines
            val sorted = lines.sortedWith(compareBy<DetectedRegion> { it.topNorm }.thenBy { it.leftNorm })
            val rows = mutableListOf<MutableList<DetectedRegion>>()
            for (candidate in sorted) {
                val lastRow = rows.lastOrNull()
                if (lastRow == null) {
                    rows.add(mutableListOf(candidate))
                    continue
                }
                val rowTop = lastRow.minOf { it.topNorm }
                val rowBottom = lastRow.maxOf { it.bottomNorm }
                val rowHeight = (rowBottom - rowTop).coerceAtLeast(0.001f)
                val rowMeanCenterY = lastRow.map { it.centerYNorm }.average().toFloat()
                val candHeight = candidate.heightNorm.coerceAtLeast(0.001f)
                val minHeight = minOf(rowHeight, candHeight)
                val maxBaseHeight = maxOf(lastRow.maxOf { it.heightNorm }, candHeight).coerceAtLeast(0.001f)
                val combinedHeight = (maxOf(rowBottom, candidate.bottomNorm) - minOf(rowTop, candidate.topNorm))
                val overlap = (minOf(rowBottom, candidate.bottomNorm) - maxOf(rowTop, candidate.topNorm)).coerceAtLeast(0f)
                val strongVerticalOverlap = overlap >= minHeight * 0.50f
                val closeBaseline = abs(rowMeanCenterY - candidate.centerYNorm) <= minHeight * 0.42f &&
                    combinedHeight <= maxBaseHeight * 1.55f
                if (strongVerticalOverlap || closeBaseline) {
                    lastRow.add(candidate)
                } else {
                    rows.add(mutableListOf(candidate))
                }
            }
            return rows.map { row ->
                if (row.size == 1) {
                    row.first()
                } else {
                    val ordered = row.sortedBy { it.leftNorm }
                    val mergedText = ordered
                        .mapNotNull { it.text.trim().takeIf(String::isNotEmpty) }
                        .joinToString(" ")
                    DetectedRegion(
                        leftNorm = ordered.minOf { it.leftNorm },
                        topNorm = ordered.minOf { it.topNorm },
                        rightNorm = ordered.maxOf { it.rightNorm },
                        bottomNorm = ordered.maxOf { it.bottomNorm },
                        type = LayoutRegionType.TEXT_LINE,
                        text = mergedText
                    )
                }
            }.sortedWith(compareBy<DetectedRegion> { it.topNorm }.thenBy { it.leftNorm })
        }

        fun computeEmptySpaces(
            textLines: List<DetectedRegion>,
            graphics: List<DetectedRegion>,
            minGapNorm: Float = 0.045f
        ): List<DetectedRegion> {
            val occupied = (textLines + graphics)
                .map { it.topNorm.coerceIn(0f, 1f) to it.bottomNorm.coerceIn(0f, 1f) }
                .sortedBy { it.first }
            if (occupied.isEmpty()) {
                return listOf(DetectedRegion(0f, 0f, 1f, 1f, LayoutRegionType.EMPTY_SPACE))
            }
            val merged = mutableListOf<Pair<Float, Float>>()
            for (interval in occupied) {
                if (merged.isEmpty() || interval.first > merged.last().second) {
                    merged.add(interval)
                } else {
                    val last = merged.removeAt(merged.lastIndex)
                    merged.add(last.first to maxOf(last.second, interval.second))
                }
            }
            val gaps = mutableListOf<DetectedRegion>()
            var cursor = 0f
            for ((start, end) in merged) {
                if (start - cursor >= minGapNorm) {
                    gaps.add(DetectedRegion(0f, cursor, 1f, start, LayoutRegionType.EMPTY_SPACE))
                }
                cursor = maxOf(cursor, end)
            }
            if (1f - cursor >= minGapNorm) {
                gaps.add(DetectedRegion(0f, cursor, 1f, 1f, LayoutRegionType.EMPTY_SPACE))
            }
            return gaps
        }
    }
}

data class FocusWindowFrame(
    val activeLineIndex: Int,
    val windowStartLine: Int,
    val windowEndLine: Int,
    val targetCameraY: Float,
    val windowHeightPx: Float
)

data class JumpDecision(
    val activeLineIndex: Int,
    val targetCameraY: Float,
    val windowHeightPx: Float,
    val visibleStartLine: Int,
    val visibleEndLine: Int,
    val skippedGraphic: DetectedRegion? = null,
    val reachedPageEnd: Boolean = false,
    val reachedPageStart: Boolean = false
)

/**
 * Pure, line-faithful Focus Zoom camera planner.
 *
 * - Never skips unread text lines: every edge scroll advances strictly by **1 readable line**,
 *   so one line slides up into the top blur and one new line reveals at the bottom.
 * - Automatically bypasses empty whitespace sections and non-text graphic regions (since only
 *   [LayoutRegionType.TEXT_LINE] items are stepped), reporting any bypassed graphic for the
 *   subtle View-image chip.
 * - Keeps exactly [focusLineCount] lines sharp in view (default **2**). When multiple lines are
 *   in focus and not clamped at page start or end, the **middle line** is the active underlined
 *   focus line (`halfBefore = (k - 1) / 2`).
 */
object SmartJumpEngine {

    fun computeFocusWindow(
        layout: PageLayoutMap,
        activeLineIndex: Int,
        focusLineCount: Int,
        zoomedPageHeightPx: Float,
        topPadPx: Float,
        minWindowPx: Float,
        maxWindowPx: Float
    ): FocusWindowFrame {
        val lines = layout.textLines
        val k = focusLineCount.coerceIn(1, 5)
        val pitchPx = ((layout.metrics?.medianLinePitchNorm ?: 0.036f) * zoomedPageHeightPx).coerceAtLeast(18f)
        val nominalWindowH = (k * pitchPx + topPadPx * 2f).coerceIn(minWindowPx, maxWindowPx)

        if (lines.isEmpty()) {
            return FocusWindowFrame(
                activeLineIndex = 0,
                windowStartLine = 0,
                windowEndLine = 0,
                targetCameraY = 0f,
                windowHeightPx = nominalWindowH
            )
        }

        val activeIdx = activeLineIndex.coerceIn(0, lines.lastIndex)
        val halfBefore = (k - 1) / 2
        val maxStart = (lines.size - k).coerceAtLeast(0)
        val windowStart = (activeIdx - halfBefore).coerceIn(0, maxStart)
        val windowEnd = (windowStart + k - 1).coerceAtMost(lines.lastIndex)

        val startTopPx = lines[windowStart].topNorm * zoomedPageHeightPx
        val endBottomPx = lines[windowEnd].bottomNorm * zoomedPageHeightPx
        val rawSpanPx = (endBottomPx - startTopPx) + topPadPx * 2f

        // Match sharp window tightly around the active lines (capped so giant gaps/figures don't explode window)
        val windowHeightPx = rawSpanPx.coerceIn(
            minOf(minWindowPx, nominalWindowH * 0.75f).coerceAtLeast(24f),
            minOf(maxWindowPx, nominalWindowH * 1.38f).coerceAtLeast(minWindowPx)
        )

        // If a graphic sits between windowStart and activeIdx, anchor camera directly to activeIdx
        val hasGraphicInsideBeforeActive = activeIdx > windowStart &&
            findLargestGraphicBetween(
                layout.graphics,
                lines[windowStart].bottomNorm,
                lines[activeIdx].topNorm
            ) != null

        val anchorTopPx = if (hasGraphicInsideBeforeActive) {
            lines[activeIdx].topNorm * zoomedPageHeightPx
        } else {
            startTopPx
        }

        return FocusWindowFrame(
            activeLineIndex = activeIdx,
            windowStartLine = windowStart,
            windowEndLine = windowEnd,
            targetCameraY = (anchorTopPx - topPadPx).coerceAtLeast(0f),
            windowHeightPx = windowHeightPx
        )
    }

    fun stepForward(
        layout: PageLayoutMap,
        currentActiveLine: Int,
        focusLineCount: Int,
        zoomedPageHeightPx: Float,
        topPadPx: Float,
        minWindowPx: Float,
        maxWindowPx: Float
    ): JumpDecision {
        val lines = layout.textLines
        if (lines.isEmpty()) {
            return JumpDecision(
                activeLineIndex = 0,
                targetCameraY = 0f,
                windowHeightPx = minWindowPx,
                visibleStartLine = 0,
                visibleEndLine = 0,
                reachedPageEnd = true
            )
        }

        val clampedCur = currentActiveLine.coerceIn(0, lines.lastIndex)
        if (clampedCur >= lines.lastIndex) {
            val frame = computeFocusWindow(layout, clampedCur, focusLineCount, zoomedPageHeightPx, topPadPx, minWindowPx, maxWindowPx)
            return JumpDecision(
                activeLineIndex = clampedCur,
                targetCameraY = frame.targetCameraY,
                windowHeightPx = frame.windowHeightPx,
                visibleStartLine = frame.windowStartLine,
                visibleEndLine = frame.windowEndLine,
                reachedPageEnd = true
            )
        }

        val nextIdx = clampedCur + 1
        val skippedGraphic = findLargestGraphicBetween(
            graphics = layout.graphics,
            fromBottomNorm = lines[clampedCur].bottomNorm,
            toTopNorm = lines[nextIdx].topNorm
        )
        val frame = computeFocusWindow(layout, nextIdx, focusLineCount, zoomedPageHeightPx, topPadPx, minWindowPx, maxWindowPx)

        return JumpDecision(
            activeLineIndex = nextIdx,
            targetCameraY = frame.targetCameraY,
            windowHeightPx = frame.windowHeightPx,
            visibleStartLine = frame.windowStartLine,
            visibleEndLine = frame.windowEndLine,
            skippedGraphic = skippedGraphic,
            reachedPageEnd = false
        )
    }

    fun stepBackward(
        layout: PageLayoutMap,
        currentActiveLine: Int,
        focusLineCount: Int,
        zoomedPageHeightPx: Float,
        topPadPx: Float,
        minWindowPx: Float,
        maxWindowPx: Float
    ): JumpDecision {
        val lines = layout.textLines
        if (lines.isEmpty()) {
            return JumpDecision(
                activeLineIndex = 0,
                targetCameraY = 0f,
                windowHeightPx = minWindowPx,
                visibleStartLine = 0,
                visibleEndLine = 0,
                reachedPageStart = true
            )
        }

        val clampedCur = currentActiveLine.coerceIn(0, lines.lastIndex)
        if (clampedCur <= 0) {
            val frame = computeFocusWindow(layout, 0, focusLineCount, zoomedPageHeightPx, topPadPx, minWindowPx, maxWindowPx)
            return JumpDecision(
                activeLineIndex = 0,
                targetCameraY = frame.targetCameraY,
                windowHeightPx = frame.windowHeightPx,
                visibleStartLine = frame.windowStartLine,
                visibleEndLine = frame.windowEndLine,
                reachedPageStart = true
            )
        }

        val prevIdx = clampedCur - 1
        val skippedGraphic = findLargestGraphicBetween(
            graphics = layout.graphics,
            fromBottomNorm = lines[prevIdx].bottomNorm,
            toTopNorm = lines[clampedCur].topNorm
        )
        val frame = computeFocusWindow(layout, prevIdx, focusLineCount, zoomedPageHeightPx, topPadPx, minWindowPx, maxWindowPx)

        return JumpDecision(
            activeLineIndex = prevIdx,
            targetCameraY = frame.targetCameraY,
            windowHeightPx = frame.windowHeightPx,
            visibleStartLine = frame.windowStartLine,
            visibleEndLine = frame.windowEndLine,
            skippedGraphic = skippedGraphic,
            reachedPageStart = false
        )
    }

    fun closestLineIndexForCameraY(
        layout: PageLayoutMap,
        cameraY: Float,
        focusHeightPx: Float,
        zoomedPageHeightPx: Float
    ): Int {
        val lines = layout.textLines
        if (lines.isEmpty() || zoomedPageHeightPx <= 1f) return 0
        val centerY = cameraY + focusHeightPx * 0.42f
        return lines.indices.minByOrNull { idx ->
            abs(lines[idx].centerYNorm * zoomedPageHeightPx - centerY)
        } ?: 0
    }

    fun peekLineHeightPx(
        layout: PageLayoutMap,
        windowEndLine: Int,
        cameraY: Float,
        focusHeightPx: Float,
        zoomedPageHeightPx: Float,
        minPeekPx: Float,
        maxPeekPx: Float,
        extraPadPx: Float
    ): Float {
        val lines = layout.textLines
        val winBottom = cameraY + focusHeightPx
        val nextUpcoming = lines.getOrNull(windowEndLine + 1)
        if (nextUpcoming != null) {
            val top = nextUpcoming.topNorm * zoomedPageHeightPx
            val lineH = (nextUpcoming.bottomNorm - nextUpcoming.topNorm) * zoomedPageHeightPx
            val gap = (top - winBottom).coerceAtLeast(0f)
            if (gap <= maxPeekPx * 0.9f && lineH > 6f) {
                return (lineH + gap + extraPadPx).coerceIn(minPeekPx, maxPeekPx)
            }
        }
        val pitchPx = (layout.metrics?.medianLinePitchNorm ?: 0.036f) * zoomedPageHeightPx
        return (pitchPx + extraPadPx * 0.5f).coerceIn(minPeekPx, maxPeekPx)
    }

    /**
     * Finds the first line of the next paragraph/section separated by a meaningful blank gap
     * or a graphic block. Returns null if no further section break exists on the page.
     */
    fun skipToNextSection(
        layout: PageLayoutMap,
        currentActiveLine: Int,
        focusLineCount: Int,
        zoomedPageHeightPx: Float,
        topPadPx: Float,
        minWindowPx: Float,
        maxWindowPx: Float
    ): JumpDecision? {
        val lines = layout.textLines
        if (lines.size < 2) return null
        val cur = currentActiveLine.coerceIn(0, lines.lastIndex)
        if (cur >= lines.lastIndex) return null

        val pitchNorm = (layout.metrics?.medianLinePitchNorm ?: 0.036f).coerceIn(0.015f, 0.08f)
        val gapThreshold = maxOf(pitchNorm * 1.65f, 0.045f)

        var targetIdx: Int? = null
        var skippedGraphic: DetectedRegion? = null
        for (i in cur until lines.lastIndex) {
            val prev = lines[i]
            val next = lines[i + 1]
            val gap = next.topNorm - prev.bottomNorm
            val graphic = findLargestGraphicBetween(layout.graphics, prev.bottomNorm, next.topNorm)
            if (gap >= gapThreshold || graphic != null) {
                targetIdx = i + 1
                skippedGraphic = graphic
                break
            }
        }
        val dest = targetIdx ?: return null
        val frame = computeFocusWindow(layout, dest, focusLineCount, zoomedPageHeightPx, topPadPx, minWindowPx, maxWindowPx)
        return JumpDecision(
            activeLineIndex = dest,
            targetCameraY = frame.targetCameraY,
            windowHeightPx = frame.windowHeightPx,
            visibleStartLine = frame.windowStartLine,
            visibleEndLine = frame.windowEndLine,
            skippedGraphic = skippedGraphic,
            reachedPageEnd = false
        )
    }

    /**
     * Jumps back to the start of the current section (if mid-section) or to the start of
     * the previous section separated by a blank gap or graphic block.
     */
    fun skipToPrevSection(
        layout: PageLayoutMap,
        currentActiveLine: Int,
        focusLineCount: Int,
        zoomedPageHeightPx: Float,
        topPadPx: Float,
        minWindowPx: Float,
        maxWindowPx: Float
    ): JumpDecision? {
        val lines = layout.textLines
        if (lines.isEmpty()) return null
        val cur = currentActiveLine.coerceIn(0, lines.lastIndex)
        if (cur <= 0) return null

        val pitchNorm = (layout.metrics?.medianLinePitchNorm ?: 0.036f).coerceIn(0.015f, 0.08f)
        val gapThreshold = maxOf(pitchNorm * 1.65f, 0.045f)

        fun isSectionStart(idx: Int): Boolean {
            if (idx <= 0) return true
            val prev = lines[idx - 1]
            val curr = lines[idx]
            return (curr.topNorm - prev.bottomNorm) >= gapThreshold ||
                findLargestGraphicBetween(layout.graphics, prev.bottomNorm, curr.topNorm) != null
        }

        // If already near/at a section start, step across the break into the previous section
        var searchFrom = cur - 1
        while (searchFrom > 0 && !isSectionStart(searchFrom)) {
            searchFrom--
        }
        val skippedGraphic = if (searchFrom < cur) {
            findLargestGraphicBetween(layout.graphics, lines[searchFrom].bottomNorm, lines[cur].topNorm)
        } else null
        val frame = computeFocusWindow(layout, searchFrom, focusLineCount, zoomedPageHeightPx, topPadPx, minWindowPx, maxWindowPx)
        return JumpDecision(
            activeLineIndex = searchFrom,
            targetCameraY = frame.targetCameraY,
            windowHeightPx = frame.windowHeightPx,
            visibleStartLine = frame.windowStartLine,
            visibleEndLine = frame.windowEndLine,
            skippedGraphic = skippedGraphic,
            reachedPageStart = false
        )
    }

    private fun findLargestGraphicBetween(
        graphics: List<DetectedRegion>,
        fromBottomNorm: Float,
        toTopNorm: Float
    ): DetectedRegion? {
        if (graphics.isEmpty() || toTopNorm <= fromBottomNorm) return null
        return graphics
            .filter { g ->
                g.heightNorm >= 0.045f &&
                    g.bottomNorm > fromBottomNorm + 0.008f &&
                    g.topNorm < toTopNorm - 0.008f
            }
            .maxByOrNull { it.heightNorm * it.widthNorm.coerceAtLeast(0.25f) }
    }
}
