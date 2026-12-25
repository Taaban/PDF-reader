package com.example

import com.example.pdf.DetectedRegion
import com.example.pdf.LayoutRegionType
import com.example.pdf.LayoutTier
import com.example.pdf.OcrStatus
import com.example.pdf.PageLayoutMap
import com.example.pdf.SmartJumpEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartJumpEngineTest {

    private fun makeLines(
        count: Int,
        startTop: Float = 0.05f,
        lineH: Float = 0.022f,
        pitch: Float = 0.036f
    ): List<DetectedRegion> {
        return (0 until count).map { i ->
            val top = startTop + i * pitch
            DetectedRegion(
                leftNorm = 0.08f,
                topNorm = top,
                rightNorm = 0.92f,
                bottomNorm = (top + lineH).coerceAtMost(1f),
                type = LayoutRegionType.TEXT_LINE,
                text = "Line ${i + 1}"
            )
        }
    }

    @Test
    fun `default 3-line window hides one and reveals one with middle line centered on edge scroll`() {
        val lines = makeLines(count = 10)
        val layout = PageLayoutMap(pageNumber = 1, textLines = lines, tier = LayoutTier.SAMPLED, status = OcrStatus.SMART_READY)

        var active = 0
        val visited = mutableListOf(active)
        val f0 = SmartJumpEngine.computeFocusWindow(layout, active, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertEquals(0, f0.windowStartLine)
        assertEquals(2, f0.windowEndLine)
        assertEquals(0, f0.activeLineIndex)

        // Step to line 1 (middle of [0..2])
        val s1 = SmartJumpEngine.stepForward(layout, active, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertEquals(1, s1.activeLineIndex)
        assertEquals(0, s1.visibleStartLine)
        assertEquals(2, s1.visibleEndLine)
        active = s1.activeLineIndex
        visited.add(active)

        // Step to line 2 (middle of [1..3]) -> line 0 hides, line 3 reveals!
        val s2 = SmartJumpEngine.stepForward(layout, active, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertEquals(2, s2.activeLineIndex)
        assertEquals(1, s2.visibleStartLine)
        assertEquals(3, s2.visibleEndLine)
        active = s2.activeLineIndex
        visited.add(active)

        // Step to line 3 (middle of [2..4]) -> line 1 hides, line 4 reveals!
        val s3 = SmartJumpEngine.stepForward(layout, active, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertEquals(3, s3.activeLineIndex)
        assertEquals(2, s3.visibleStartLine)
        assertEquals(4, s3.visibleEndLine)
        active = s3.activeLineIndex
        visited.add(active)

        assertEquals(listOf(0, 1, 2, 3), visited)
    }

    @Test
    fun `2-line window hides one and reveals one on every edge scroll without skipping`() {
        val lines = makeLines(count = 10)
        val layout = PageLayoutMap(pageNumber = 1, textLines = lines, tier = LayoutTier.SAMPLED, status = OcrStatus.SMART_READY)

        var active = 0
        val visited = mutableListOf(active)
        val f0 = SmartJumpEngine.computeFocusWindow(layout, active, focusLineCount = 2, 1600f, 10f, 60f, 600f)
        assertEquals(0, f0.windowStartLine)
        assertEquals(1, f0.windowEndLine)

        repeat(4) {
            val step = SmartJumpEngine.stepForward(layout, active, focusLineCount = 2, 1600f, 10f, 60f, 600f)
            assertEquals(active + 1, step.activeLineIndex)
            assertEquals(step.activeLineIndex, step.visibleStartLine)
            assertEquals(step.activeLineIndex + 1, step.visibleEndLine)
            active = step.activeLineIndex
            visited.add(active)
        }

        // Every single line is visited in sequence; none skipped
        assertEquals(listOf(0, 1, 2, 3, 4), visited)
    }

    @Test
    fun `multiple line focus centers the middle line except at page start or end`() {
        val lines = makeLines(count = 10)
        val layout = PageLayoutMap(pageNumber = 1, textLines = lines, tier = LayoutTier.FULL, status = OcrStatus.FULL_READY)

        // 3 lines in focus: start clamps to [0..2], active 0
        val start = SmartJumpEngine.computeFocusWindow(layout, 0, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertEquals(0, start.windowStartLine)
        assertEquals(2, start.windowEndLine)
        assertEquals(0, start.activeLineIndex)

        // Middle of page: active 5 sits in the exact middle of [4..6]
        val middle3 = SmartJumpEngine.computeFocusWindow(layout, 5, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertEquals(4, middle3.windowStartLine)
        assertEquals(6, middle3.windowEndLine)
        assertEquals(5, middle3.activeLineIndex)

        // 5 lines in focus: active 5 sits in the exact middle of [3..7]
        val middle5 = SmartJumpEngine.computeFocusWindow(layout, 5, focusLineCount = 5, 1600f, 10f, 60f, 600f)
        assertEquals(3, middle5.windowStartLine)
        assertEquals(7, middle5.windowEndLine)
        assertEquals(5, middle5.activeLineIndex)

        // End of page: clamps to [7..9], active 9
        val end = SmartJumpEngine.computeFocusWindow(layout, 9, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertEquals(7, end.windowStartLine)
        assertEquals(9, end.windowEndLine)
        assertEquals(9, end.activeLineIndex)
    }

    @Test
    fun `stepping skips empty section and graphic block and reports skipped figure chip`() {
        val topParagraph = makeLines(count = 3, startTop = 0.05f, lineH = 0.02f, pitch = 0.035f)
        val graphic = DetectedRegion(0.1f, 0.18f, 0.9f, 0.45f, LayoutRegionType.GRAPHIC, label = "Figure")
        val bottomParagraph = makeLines(count = 4, startTop = 0.49f, lineH = 0.02f, pitch = 0.035f)
        val layout = PageLayoutMap(
            pageNumber = 2,
            textLines = topParagraph + bottomParagraph,
            graphics = listOf(graphic),
            tier = LayoutTier.FULL,
            status = OcrStatus.FULL_READY
        )

        // From line 2 (last line before figure) to line 3 (first line after figure)
        val next = SmartJumpEngine.stepForward(layout, currentActiveLine = 2, focusLineCount = 2, 1500f, 10f, 60f, 600f)
        assertEquals(3, next.activeLineIndex)
        assertNotNull(next.skippedGraphic)
        assertEquals("Figure", next.skippedGraphic?.label)

        // Backward from line 3 returns directly to line 2 and reports the crossed figure
        val prev = SmartJumpEngine.stepBackward(layout, currentActiveLine = 3, focusLineCount = 2, 1500f, 10f, 60f, 600f)
        assertEquals(2, prev.activeLineIndex)
        assertNotNull(prev.skippedGraphic)
    }

    @Test
    fun `image only page reports page start and page end safely`() {
        val layout = PageLayoutMap(
            pageNumber = 1,
            textLines = emptyList(),
            graphics = listOf(DetectedRegion(0.1f, 0.1f, 0.9f, 0.9f, LayoutRegionType.GRAPHIC, label = "Figure")),
            tier = LayoutTier.SAMPLED,
            status = OcrStatus.IMAGE_ONLY
        )
        assertTrue(SmartJumpEngine.stepForward(layout, 0, 2, 1200f, 10f, 60f, 500f).reachedPageEnd)
        assertTrue(SmartJumpEngine.stepBackward(layout, 0, 2, 1200f, 10f, 60f, 500f).reachedPageStart)
    }

    @Test
    fun `peek height targets the exact next line after focused window end`() {
        val lines = makeLines(count = 10, startTop = 0.05f, lineH = 0.025f, pitch = 0.04f)
        val layout = PageLayoutMap(pageNumber = 1, textLines = lines, tier = LayoutTier.SAMPLED, status = OcrStatus.SMART_READY)

        val peekPx = SmartJumpEngine.peekLineHeightPx(
            layout = layout,
            windowEndLine = 1,
            cameraY = 0.05f * 1500f - 10f,
            focusHeightPx = 120f,
            zoomedPageHeightPx = 1500f,
            minPeekPx = 56f,
            maxPeekPx = 140f,
            extraPadPx = 16f
        )
        assertTrue("Expected peek height in [56, 140], got $peekPx", peekPx in 56f..140f)
    }

    @Test
    fun `skipToNextSection and skipToPrevSection jump across blank gaps and graphics`() {
        val section1 = makeLines(count = 3, startTop = 0.05f, lineH = 0.02f, pitch = 0.032f)
        // Blank gap of > 0.09f before section 2
        val section2 = makeLines(count = 3, startTop = 0.24f, lineH = 0.02f, pitch = 0.032f)
        // Graphic between section 2 and section 3
        val graphic = DetectedRegion(0.1f, 0.36f, 0.9f, 0.56f, LayoutRegionType.GRAPHIC, label = "Diagram")
        val section3 = makeLines(count = 3, startTop = 0.60f, lineH = 0.02f, pitch = 0.032f)
        val layout = PageLayoutMap(
            pageNumber = 1,
            textLines = section1 + section2 + section3,
            graphics = listOf(graphic),
            tier = LayoutTier.FULL,
            status = OcrStatus.FULL_READY
        )

        // From line 0 -> skips to start of section 2 (index 3)
        val next1 = SmartJumpEngine.skipToNextSection(layout, currentActiveLine = 0, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertNotNull(next1)
        assertEquals(3, next1?.activeLineIndex)

        // From line 3 -> skips across Diagram to start of section 3 (index 6) and reports skipped graphic
        val next2 = SmartJumpEngine.skipToNextSection(layout, currentActiveLine = 3, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertNotNull(next2)
        assertEquals(6, next2?.activeLineIndex)
        assertEquals("Diagram", next2?.skippedGraphic?.label)

        // From last section (line 7) -> no further section break on page
        val next3 = SmartJumpEngine.skipToNextSection(layout, currentActiveLine = 7, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertEquals(null, next3)

        // Backward from line 6 (start of section 3) -> jumps back to start of section 2 (index 3) and reports Diagram
        val prev1 = SmartJumpEngine.skipToPrevSection(layout, currentActiveLine = 6, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertNotNull(prev1)
        assertEquals(3, prev1?.activeLineIndex)
        assertEquals("Diagram", prev1?.skippedGraphic?.label)

        // Backward from mid-section (line 5) -> jumps back to start of current section (index 3)
        val prevMid = SmartJumpEngine.skipToPrevSection(layout, currentActiveLine = 5, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertNotNull(prevMid)
        assertEquals(3, prevMid?.activeLineIndex)

        // Backward from start of section 2 (line 3) -> jumps back to start of section 1 (index 0)
        val prev2 = SmartJumpEngine.skipToPrevSection(layout, currentActiveLine = 3, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertNotNull(prev2)
        assertEquals(0, prev2?.activeLineIndex)

        // Backward from line 0 -> null (caller can skip to previous page)
        val prevNone = SmartJumpEngine.skipToPrevSection(layout, currentActiveLine = 0, focusLineCount = 3, 1600f, 10f, 60f, 600f)
        assertEquals(null, prevNone)
    }

    @Test
    fun `mergeSameRowLines combines split fragments left-to-right and keeps stacked rows separate`() {
        val raw = listOf(
            // Row 1 split into two fragments where right half has slightly smaller topNorm
            DetectedRegion(0.54f, 0.200f, 0.90f, 0.222f, LayoutRegionType.TEXT_LINE, text = "world"),
            DetectedRegion(0.08f, 0.203f, 0.45f, 0.225f, LayoutRegionType.TEXT_LINE, text = "Hello"),
            // Distinct Row 2 directly beneath Row 1
            DetectedRegion(0.08f, 0.240f, 0.88f, 0.262f, LayoutRegionType.TEXT_LINE, text = "Second line"),
            // Row 3 with tiny inline superscript/bullet fragment overlapping vertically
            DetectedRegion(0.06f, 0.305f, 0.08f, 0.318f, LayoutRegionType.TEXT_LINE, text = "1."),
            DetectedRegion(0.11f, 0.300f, 0.72f, 0.322f, LayoutRegionType.TEXT_LINE, text = "Item one")
        )

        val merged = PageLayoutMap.mergeSameRowLines(raw)
        assertEquals(3, merged.size)

        // Row 1 merged in reading order (left -> right)
        assertEquals("Hello world", merged[0].text)
        assertEquals(0.08f, merged[0].leftNorm, 0.0001f)
        assertEquals(0.90f, merged[0].rightNorm, 0.0001f)
        assertEquals(0.200f, merged[0].topNorm, 0.0001f)
        assertEquals(0.225f, merged[0].bottomNorm, 0.0001f)

        // Row 2 remains distinct
        assertEquals("Second line", merged[1].text)

        // Row 3 merges bullet/number prefix cleanly
        assertEquals("1. Item one", merged[2].text)
        assertEquals(0.06f, merged[2].leftNorm, 0.0001f)
        assertEquals(0.72f, merged[2].rightNorm, 0.0001f)

        // Strictly ordered top-to-bottom
        assertTrue(merged[0].topNorm < merged[1].topNorm)
        assertTrue(merged[1].topNorm < merged[2].topNorm)
    }

    @Test
    fun `mergeSameRowLines does not chain-merge tightly stacked distinct lines`() {
        val tight = listOf(
            DetectedRegion(0.08f, 0.100f, 0.90f, 0.120f, LayoutRegionType.TEXT_LINE, text = "Line A"),
            DetectedRegion(0.08f, 0.122f, 0.90f, 0.142f, LayoutRegionType.TEXT_LINE, text = "Line B"),
            DetectedRegion(0.08f, 0.144f, 0.90f, 0.164f, LayoutRegionType.TEXT_LINE, text = "Line C")
        )
        val merged = PageLayoutMap.mergeSameRowLines(tight)
        assertEquals(3, merged.size)
        assertEquals(listOf("Line A", "Line B", "Line C"), merged.map { it.text })
    }
}
