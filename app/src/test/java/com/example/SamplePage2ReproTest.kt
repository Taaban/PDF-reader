package com.example

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import com.example.data.local.PageColorFilterMode
import com.example.pdf.DetectedLineBand
import com.example.pdf.DetectedRegion
import com.example.pdf.LayoutRegionType
import com.example.pdf.LayoutTier
import com.example.pdf.OcrStatus
import com.example.pdf.PageLayoutMap
import com.example.pdf.RenderedPdfPage
import com.example.pdf.SampledTypographyMetrics
import com.example.pdf.SmartJumpEngine
import com.example.ui.screens.FocusZoomViewer
import com.example.ui.theme.FolioTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import kotlin.math.abs

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SamplePage2ReproTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun renderSamplePage2Bitmap(widthPx: Int = 920): Bitmap {
        val pageWidth = 595f
        val pageHeight = 842f
        val scale = widthPx / pageWidth
        val heightPx = (pageHeight * scale).toInt()
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(scale, scale)

        val marginX = 58f
        val contentWidth = pageWidth - marginX * 2f

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(140, 94, 68)
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.16f
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(46, 42, 37)
            textSize = 13.5f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(120, 112, 102)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(220, 211, 194)
            strokeWidth = 0.9f
        }
        val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(46, 42, 37)
            textSize = 22f
            typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        }

        canvas.drawColor(Color.rgb(252, 250, 245))
        canvas.drawText("CHAPTER 1", marginX, 62f, labelPaint)
        canvas.drawLine(marginX, 76f, pageWidth - marginX, 76f, rulePaint)

        fun drawWrapped(text: String, x: Float, startY: Float, maxW: Float, lh: Float, p: Paint): Float {
            val words = text.split(" ")
            val line = StringBuilder()
            var y = startY
            for (word in words) {
                val cand = if (line.isEmpty()) word else "$line $word"
                if (p.measureText(cand) > maxW && line.isNotEmpty()) {
                    canvas.drawText(line.toString(), x, y, p)
                    line.clear()
                    line.append(word)
                    y += lh
                } else {
                    line.clear()
                    line.append(cand)
                }
            }
            if (line.isNotEmpty()) {
                canvas.drawText(line.toString(), x, y, p)
                y += lh
            }
            return y
        }

        var y = drawWrapped(
            "Why Small Sessions Outlast Marathons",
            marginX, 124f, contentWidth, 30f, headingPaint
        )
        y += 18f

        val paragraphs = listOf(
            "Long textbooks feel intimidating not because any single paragraph is impossibly hard, but because the mind resists facing three hundred undifferentiated pages at once. Breaking a reading into a calm daily slice removes friction before you even open the cover.",
            "Cognitive science consistently shows that distributed practice outperforms cramming. When you encounter an idea across several days, the brain consolidates links during sleep and quietly strengthens recall pathways without extra effort.",
            "Begin every session with a clear stopping point. Knowing that today ends cleanly on page twelve lowers mental fatigue and encourages deeper attention on each sentence you read."
        )
        paragraphs.forEach { p ->
            y = drawWrapped(p, marginX, y, contentWidth, 23.5f, bodyPaint)
            y += 18f
        }
        y += 12f
        val tipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(241, 236, 225) }
        canvas.drawRoundRect(marginX, y, pageWidth - marginX, y + 84f, 10f, 10f, tipBg)
        val tipLabel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(107, 125, 106)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.12f
        }
        val tipText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(78, 72, 65)
            textSize = 11.8f
            typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
        }
        canvas.drawText("REFLECTION PAUSE", marginX + 18f, y + 26f, tipLabel)
        drawWrapped(
            "Pause for twenty seconds and name one idea from this page that feels most useful for your next study block.",
            marginX + 18f, y + 48f, contentWidth - 36f, 17.5f, tipText
        )
        canvas.drawLine(marginX, pageHeight - 62f, pageWidth - marginX, pageHeight - 62f, rulePaint)
        canvas.drawText("The Art of Calm, Focused Reading", marginX, pageHeight - 40f, footerPaint)
        val numText = "2 / 13"
        canvas.drawText(numText, pageWidth - marginX - footerPaint.measureText(numText), pageHeight - 40f, footerPaint)

        return bitmap
    }

    @Test
    fun inspectPage2DetectedBandsAndGraphics() {
        val bmp = renderSamplePage2Bitmap(920)
        val w = bmp.width
        val h = bmp.height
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
            bmp.getPixels(rowPixels, 0, w, 0, py.coerceIn(0, h - 1), w, 1)
            var sum = 0; var cnt = 0; var x = xStart
            while (x < xEnd) {
                val c = rowPixels[x]
                sum += ((c shr 16 and 0xFF) * 299 + (c shr 8 and 0xFF) * 587 + (c and 0xFF) * 114) / 1000
                cnt++; x += xStep * 2
            }
            if (cnt > 0) maxAvgLuma = maxOf(maxAvgLuma, sum / cnt)
        }
        val inkThreshold = (maxAvgLuma - 34).coerceIn(110, 228)
        println("Page2 bitmap: ${w}x${h}, maxAvgLuma=$maxAvgLuma, inkThreshold=$inkThreshold")

        var y = 0; var rIdx = 0
        while (y < h && rIdx < rowCount) {
            bmp.getPixels(rowPixels, 0, w, 0, y, w, 1)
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

        val bands = mutableListOf<Pair<Int, Int>>()
        var inBand = false; var startRow = 0; var gapRows = 0
        for (i in rowInkCounts.indices) {
            if (rowInkCounts[i] >= 3) {
                if (!inBand) { inBand = true; startRow = i }
                gapRows = 0
            } else if (inBand) {
                gapRows++
                if (gapRows > 1) {
                    val endRow = i - gapRows
                    val topPx = startRow * yStep
                    val bottomPx = ((endRow + 1) * yStep).coerceAtMost(h)
                    if (bottomPx - topPx >= 5) bands.add(topPx to bottomPx)
                    inBand = false; gapRows = 0
                }
            }
        }
        println("Detected raw bands count = ${bands.size}")
        bands.forEachIndexed { i, (t, b) ->
            val start = (t / yStep).coerceIn(0, rowInkCounts.lastIndex)
            val end = ((b - 1) / yStep).coerceIn(start, rowInkCounts.lastIndex)
            var peak = 0f; var sum = 0f; var blanks = 0
            val count = (end - start + 1).coerceAtLeast(1)
            for (r in start..end) {
                val cov = rowInkCounts[r].toFloat() / sampleCols
                if (cov > peak) peak = cov
                sum += cov
                if (cov < 0.02f) blanks++
            }
            println(
                "  band[$i]: px=[$t..$b] h=${b - t} hNorm=${"%.4f".format((b - t).toFloat() / h)} " +
                    "avg=${"%.3f".format(sum / count)} peak=${"%.3f".format(peak)} blank=${"%.3f".format(blanks.toFloat() / count)}"
            )
        }
        assertTrue("Expected non-empty bands in native graphics mode", bands.isNotEmpty())
    }

    @Test
    fun focusZoomPage2_nextButtonAndOcrTransition() {
        val page1Bmp = Bitmap.createBitmap(920, 1302, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }.asImageBitmap()
        val page2Bmp = Bitmap.createBitmap(920, 1302, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }.asImageBitmap()

        val page1Lines = listOf(
            DetectedLineBand(0.24f, 0.258f), // STUDY GUIDE
            DetectedLineBand(0.28f, 0.32f),  // The Art of Calm,
            DetectedLineBand(0.34f, 0.38f),  // Focused Reading
            DetectedLineBand(0.42f, 0.44f),  // subtitle 1
            DetectedLineBand(0.45f, 0.47f),  // subtitle 2
            DetectedLineBand(0.87f, 0.89f)   // footer
        )
        val page2FallbackLines = listOf(
            DetectedLineBand(0.060f, 0.078f), // CHAPTER 1
            DetectedLineBand(0.120f, 0.152f), // Heading: Why Small Sessions Outlast Marathons
            DetectedLineBand(0.188f, 0.207f), // Body 1
            DetectedLineBand(0.216f, 0.235f), // Body 2
            DetectedLineBand(0.244f, 0.263f), // Body 3
            DetectedLineBand(0.272f, 0.291f), // Body 4
            DetectedLineBand(0.320f, 0.339f), // Body 5
            DetectedLineBand(0.348f, 0.367f)  // Body 6
        )
        val page2SmartLayout = PageLayoutMap(
            pageNumber = 2,
            textLines = page2FallbackLines.mapIndexed { idx, b ->
                DetectedRegion(
                    leftNorm = 0.097f,
                    topNorm = b.topNorm,
                    rightNorm = if (idx == 0) 0.26f else 0.90f,
                    bottomNorm = b.bottomNorm,
                    type = LayoutRegionType.TEXT_LINE
                )
            },
            metrics = SampledTypographyMetrics(
                medianTextHeightNorm = 0.019f,
                medianLinePitchNorm = 0.028f,
                leftMarginNorm = 0.097f,
                rightMarginNorm = 0.90f,
                sampleWordCount = 30
            ),
            tier = LayoutTier.SAMPLED,
            status = OcrStatus.SMART_READY
        )

        var currentPage by mutableIntStateOf(2)
        var pageLayouts by mutableStateOf(
            mapOf(
                1 to PageLayoutMap.fromFallbackBands(1, page1Lines, OcrStatus.SMART_READY),
                2 to PageLayoutMap.fromFallbackBands(2, page2FallbackLines, OcrStatus.SAMPLING)
            )
        )
        val renderedPages = mapOf(
            1 to RenderedPdfPage(1, page1Bmp, 595f / 842f, page1Lines),
            2 to RenderedPdfPage(2, page2Bmp, 595f / 842f, page2FallbackLines)
        )

        composeRule.setContent {
            FolioTheme {
                FocusZoomViewer(
                    totalPages = 13,
                    currentPage = currentPage,
                    defaultAspectRatio = 595f / 842f,
                    renderedPages = renderedPages,
                    pageLayouts = pageLayouts,
                    fullOcrPages = emptySet(),
                    colorFilterMode = PageColorFilterMode.NORMAL,
                    zoomLevel = 1.55f,
                    blurUpcoming = true,
                    focusLineCount = 3,
                    surfaceBackground = androidx.compose.ui.graphics.Color.White,
                    chromeVisible = true,
                    guideActive = false,
                    onRequestGuide = {},
                    onToggleFullOcr = {},
                    onSaveHighlight = { _, _ -> },
                    onZoomLevelChanged = {},
                    onToggleBlurUpcoming = {},
                    onFocusLineCountChanged = {},
                    onPageChanged = { currentPage = it },
                    onToggleChrome = {},
                    onHideChrome = {}
                )
            }
        }

        composeRule.waitForIdle()
        assertTrue("Expected Line 1 / 8", composeRule.onAllNodesWithText("Line 1 / 8").fetchSemanticsNodes().isNotEmpty())

        // Step to Line 2 (the heading)
        composeRule.onNodeWithTag("focus_zoom_next_section").performClick()
        composeRule.waitForIdle()
        assertTrue("Expected Line 2 / 8", composeRule.onAllNodesWithText("Line 2 / 8").fetchSemanticsNodes().isNotEmpty())

        // Simulate OCR status changing from SAMPLING -> SMART_READY while on heading
        pageLayouts = pageLayouts + (2 to page2SmartLayout)
        composeRule.waitForIdle()
        val afterOcrLine2 = composeRule.onAllNodesWithText("Line 2 / 8").fetchSemanticsNodes().isNotEmpty()
        println("After SAMPLING->SMART_READY on heading: still Line 2 / 8 = $afterOcrLine2")
        assertTrue("Should stay anchored on Line 2 / 8", afterOcrLine2)

        // Step to Line 3, 4, 5
        composeRule.onNodeWithTag("focus_zoom_next_section").performClick()
        composeRule.waitForIdle()
        assertTrue("Expected Line 3 / 8", composeRule.onAllNodesWithText("Line 3 / 8").fetchSemanticsNodes().isNotEmpty())

        composeRule.onNodeWithTag("focus_zoom_next_section").performClick()
        composeRule.waitForIdle()
        assertTrue("Expected Line 4 / 8", composeRule.onAllNodesWithText("Line 4 / 8").fetchSemanticsNodes().isNotEmpty())
    }

    @Test
    fun focusZoomPage1ToPage2_realBands_buttonAndEdgeSwipe() {
        val page1Bmp = Bitmap.createBitmap(920, 1301, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }.asImageBitmap()
        val page2Bmp = renderSamplePage2Bitmap(920).asImageBitmap()

        // Exact bands measured from renderSamplePage2Bitmap(920)
        val page1Bands = listOf(
            DetectedLineBand(0.240f, 0.256f), // STUDY GUIDE
            DetectedLineBand(0.280f, 0.318f), // The Art of Calm,
            DetectedLineBand(0.338f, 0.376f)  // Focused Reading
        )
        val page2Bands = listOf(
            DetectedLineBand(82f / 1301f, 96f / 1301f),   // CHAPTER 1
            DetectedLineBand(166f / 1301f, 194f / 1301f), // Why Small Sessions Outlast Marathons (HEADING)
            DetectedLineBand(250f / 1301f, 272f / 1301f), // body 1
            DetectedLineBand(286f / 1301f, 308f / 1301f), // body 2
            DetectedLineBand(324f / 1301f, 344f / 1301f), // body 3
            DetectedLineBand(360f / 1301f, 376f / 1301f), // body 4
            DetectedLineBand(424f / 1301f, 444f / 1301f), // body 5
            DetectedLineBand(460f / 1301f, 480f / 1301f), // body 6
            DetectedLineBand(496f / 1301f, 518f / 1301f), // body 7
            DetectedLineBand(532f / 1301f, 548f / 1301f), // body 8
            DetectedLineBand(596f / 1301f, 618f / 1301f), // body 9
            DetectedLineBand(634f / 1301f, 654f / 1301f), // body 10
            DetectedLineBand(674f / 1301f, 686f / 1301f), // body 11
            DetectedLineBand(796f / 1301f, 808f / 1301f), // REFLECTION PAUSE
            DetectedLineBand(828f / 1301f, 848f / 1301f), // tip 1
            DetectedLineBand(856f / 1301f, 874f / 1301f), // tip 2
            DetectedLineBand(1228f / 1301f, 1240f / 1301f) // footer
        )

        val page2Smart = PageLayoutMap(
            pageNumber = 2,
            textLines = page2Bands.map {
                DetectedRegion(0.097f, it.topNorm, 0.903f, it.bottomNorm, LayoutRegionType.TEXT_LINE)
            },
            metrics = SampledTypographyMetrics(
                medianTextHeightNorm = 0.0169f,
                medianLinePitchNorm = 0.0285f,
                leftMarginNorm = 0.097f,
                rightMarginNorm = 0.903f,
                sampleWordCount = 45
            ),
            tier = LayoutTier.SAMPLED,
            status = OcrStatus.SMART_READY
        )

        // Log SmartJumpEngine decisions for every line on Page 2
        println("=== SmartJumpEngine Page 2 (focusLineCount=3, H=1528*1.55=2368) ===")
        for (i in 0..5) {
            val f = SmartJumpEngine.computeFocusWindow(
                layout = page2Smart,
                activeLineIndex = i,
                focusLineCount = 3,
                zoomedPageHeightPx = 2368f,
                topPadPx = 28f,
                minWindowPx = 126f,
                maxWindowPx = 1056f
            )
            val lineBottomOnScreen = 480f + (page2Smart.textLines[i].bottomNorm * 2368f - f.targetCameraY)
            println(
                "  line=$i win=[${f.windowStartLine}..${f.windowEndLine}] camY=${"%.1f".format(f.targetCameraY)} " +
                    "winH=${"%.1f".format(f.windowHeightPx)} lineBottomScreen=${"%.1f".format(lineBottomOnScreen)}"
            )
        }

        var currentPage by mutableIntStateOf(1)
        val layouts = mapOf(
            1 to PageLayoutMap.fromFallbackBands(1, page1Bands, OcrStatus.SMART_READY),
            2 to page2Smart
        )
        val rendered = mapOf(
            1 to RenderedPdfPage(1, page1Bmp, 595f / 842f, page1Bands),
            2 to RenderedPdfPage(2, page2Bmp, 595f / 842f, page2Bands)
        )

        composeRule.setContent {
            FolioTheme {
                FocusZoomViewer(
                    totalPages = 13,
                    currentPage = currentPage,
                    defaultAspectRatio = 595f / 842f,
                    renderedPages = rendered,
                    pageLayouts = layouts,
                    fullOcrPages = emptySet(),
                    colorFilterMode = PageColorFilterMode.NORMAL,
                    zoomLevel = 1.55f,
                    blurUpcoming = true,
                    focusLineCount = 3,
                    surfaceBackground = androidx.compose.ui.graphics.Color.White,
                    chromeVisible = true,
                    guideActive = false,
                    onRequestGuide = {},
                    onToggleFullOcr = {},
                    onSaveHighlight = { _, _ -> },
                    onZoomLevelChanged = {},
                    onToggleBlurUpcoming = {},
                    onFocusLineCountChanged = {},
                    onPageChanged = { currentPage = it },
                    onToggleChrome = {},
                    onHideChrome = {}
                )
            }
        }

        composeRule.waitForIdle()
        // Advance through Page 1 to Page 2
        repeat(3) {
            composeRule.onNodeWithTag("focus_zoom_next_section").performClick()
            composeRule.mainClock.advanceTimeBy(450L)
            composeRule.waitForIdle()
        }
        assertTrue("Expected transition to page 2, got $currentPage", currentPage == 2)
        println("Arrived at page $currentPage")

        // Now step through Page 2 lines 1..6 and verify BOTH label and underline Y advance
        for (expectedLine in 1..6) {
            val found = composeRule.onAllNodesWithText("Line $expectedLine / 17").fetchSemanticsNodes().isNotEmpty()
            val ulBounds = composeRule.onNodeWithTag("focus_active_line_underline", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            println("  Page 2 step -> expected Line $expectedLine / 17: found=$found underlineTop=${"%.1f".format(ulBounds.top)} bottom=${"%.1f".format(ulBounds.bottom)}")
            assertTrue("Expected Line $expectedLine / 17 on page 2", found)
            if (expectedLine < 6) {
                composeRule.onNodeWithTag("focus_zoom_next_section").performClick()
                composeRule.mainClock.advanceTimeBy(450L)
                composeRule.waitForIdle()
            }
        }
    }

    @Test
    fun focusZoomPage1ToPage2_edgeSwipe_advancesPastHeading() {
        val page1Bmp = Bitmap.createBitmap(920, 1301, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }.asImageBitmap()
        val page2Bmp = renderSamplePage2Bitmap(920).asImageBitmap()

        val page1Bands = listOf(
            DetectedLineBand(0.240f, 0.256f), // STUDY GUIDE
            DetectedLineBand(0.280f, 0.318f), // The Art of Calm,
            DetectedLineBand(0.338f, 0.376f)  // Focused Reading
        )
        val page2Bands = listOf(
            DetectedLineBand(82f / 1301f, 96f / 1301f),   // CHAPTER 1
            DetectedLineBand(166f / 1301f, 194f / 1301f), // Heading: Why Small Sessions Outlast Marathons
            DetectedLineBand(250f / 1301f, 272f / 1301f), // body 1
            DetectedLineBand(286f / 1301f, 308f / 1301f), // body 2
            DetectedLineBand(324f / 1301f, 344f / 1301f), // body 3
            DetectedLineBand(360f / 1301f, 376f / 1301f), // body 4
            DetectedLineBand(424f / 1301f, 444f / 1301f)  // body 5
        )
        val page2Smart = PageLayoutMap(
            pageNumber = 2,
            textLines = page2Bands.map {
                DetectedRegion(0.097f, it.topNorm, 0.903f, it.bottomNorm, LayoutRegionType.TEXT_LINE)
            },
            metrics = SampledTypographyMetrics(
                medianTextHeightNorm = 0.0169f,
                medianLinePitchNorm = 0.0285f,
                leftMarginNorm = 0.097f,
                rightMarginNorm = 0.903f,
                sampleWordCount = 35
            ),
            tier = LayoutTier.SAMPLED,
            status = OcrStatus.SMART_READY
        )

        var currentPage by mutableIntStateOf(1)
        val layouts = mapOf(
            1 to PageLayoutMap.fromFallbackBands(1, page1Bands, OcrStatus.SMART_READY),
            2 to page2Smart
        )
        val rendered = mapOf(
            1 to RenderedPdfPage(1, page1Bmp, 595f / 842f, page1Bands),
            2 to RenderedPdfPage(2, page2Bmp, 595f / 842f, page2Bands)
        )

        composeRule.setContent {
            FolioTheme {
                FocusZoomViewer(
                    totalPages = 13,
                    currentPage = currentPage,
                    defaultAspectRatio = 595f / 842f,
                    renderedPages = rendered,
                    pageLayouts = layouts,
                    fullOcrPages = emptySet(),
                    colorFilterMode = PageColorFilterMode.NORMAL,
                    zoomLevel = 1.55f,
                    blurUpcoming = true,
                    focusLineCount = 3,
                    surfaceBackground = androidx.compose.ui.graphics.Color.White,
                    chromeVisible = true,
                    guideActive = false,
                    onRequestGuide = {},
                    onToggleFullOcr = {},
                    onSaveHighlight = { _, _ -> },
                    onZoomLevelChanged = {},
                    onToggleBlurUpcoming = {},
                    onFocusLineCountChanged = {},
                    onPageChanged = { currentPage = it },
                    onToggleChrome = {},
                    onHideChrome = {}
                )
            }
        }

        fun swipeLeftPastRightEdge() {
            org.robolectric.shadows.ShadowSystemClock.advanceBy(java.time.Duration.ofMillis(500))
            val root = composeRule.onNode(androidx.compose.ui.test.isRoot())
            root.performTouchInput {
                val y = height * 0.25f
                down(androidx.compose.ui.geometry.Offset(width * 0.92f, y))
                var x = width * 0.92f
                val step = width * 0.14f
                repeat(14) {
                    x -= step
                    moveTo(androidx.compose.ui.geometry.Offset(x, y))
                    advanceEventTime(16L)
                }
                up()
            }
            composeRule.mainClock.advanceTimeBy(450L)
            composeRule.waitForIdle()
        }

        composeRule.waitForIdle()
        // Advance through Page 1 (3 lines) to Page 2 using edge swipes
        repeat(3) { i ->
            swipeLeftPastRightEdge()
            val p1Labels = (1..3).filter { composeRule.onAllNodesWithText("Line $it / 3").fetchSemanticsNodes().isNotEmpty() }
            println("  After Page1 swipe #${i + 1}: currentPage=$currentPage p1Line=$p1Labels")
        }
        assertTrue("Expected edge-swipe transition to page 2, got $currentPage", currentPage == 2)

        // Verify Page 2 starts at Line 1 / 7, then advances via edge swipe to Line 2 (heading), Line 3, Line 4!
        val expectedLines = listOf(1, 2, 3, 4)
        for (expected in expectedLines) {
            val shown = (1..7).filter { composeRule.onAllNodesWithText("Line $it / 7").fetchSemanticsNodes().isNotEmpty() }
            val ulBounds = composeRule.onNodeWithTag("focus_active_line_underline", useUnmergedTree = true)
                .fetchSemanticsNode().boundsInRoot
            println("  Edge-swipe Page 2 -> expected Line $expected / 7: shown=$shown underlineTop=${"%.1f".format(ulBounds.top)}")
            assertTrue("Expected Line $expected / 7 after edge swipe on page 2, actual shown=$shown", expected in shown)
            if (expected < 4) {
                swipeLeftPastRightEdge()
            }
        }
    }
}
