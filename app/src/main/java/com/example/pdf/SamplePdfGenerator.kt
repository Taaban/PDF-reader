package com.example.pdf

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Creates a real, multi-page PDF study guide locally on-device via Android's PdfDocument API.
 * Used exclusively when the user taps "Try with a sample study guide" so they can experience
 * genuine PDF rendering, 3-5 page sliding-window loading, reflow text extraction, soft color
 * inversion, breaks, highlights, and daily sessions immediately.
 */
object SamplePdfGenerator {

    private data class GuideChapter(
        val label: String,
        val title: String,
        val paragraphs: List<String>
    )

    private val chapters = listOf(
        GuideChapter(
            label = "Chapter 1",
            title = "Why Small Sessions Outlast Marathons",
            paragraphs = listOf(
                "Long textbooks feel intimidating not because any single paragraph is impossibly hard, but because the mind resists facing three hundred undifferentiated pages at once. Breaking a reading into a calm daily slice removes friction before you even open the cover.",
                "Cognitive science consistently shows that distributed practice outperforms cramming. When you encounter an idea across several days, the brain consolidates links during sleep and quietly strengthens recall pathways without extra effort.",
                "Begin every session with a clear stopping point. Knowing that today ends cleanly on page twelve lowers mental fatigue and encourages deeper attention on each sentence you read."
            )
        ),
        GuideChapter(
            label = "Chapter 1",
            title = "Designing a Calm Reading Environment",
            paragraphs = listOf(
                "Visual noise drains working memory just as quickly as background chatter. Soft paper-toned surfaces, balanced line spacing, and restrained typography let your eyes glide horizontally without strain or glare.",
                "In low light, stark white backgrounds feel like staring into a lamp. Switching to a warm inverted filter or espresso dark theme softens extreme luminance shifts while preserving crisp legibility across diagrams and body prose.",
                "Silence non-essential alerts during your reading block. Even a brief glance at an incoming notification can take minutes to recover full reading comprehension."
            )
        ),
        GuideChapter(
            label = "Chapter 2",
            title = "The Role of Intentional Breaks",
            paragraphs = listOf(
                "A short pause between blocks is not wasted time. During a three to five minute rest, attention resets and the prefrontal cortex releases subtle strain accumulated from continuous decoding.",
                "Stand up, look past the room toward a distant window to relax eye accommodation, and let your shoulders drop. Avoid filling your break with rapid scrolling on social feeds, which competes with what you just studied.",
                "When you return from a quiet break, notice how quickly the previous paragraph reconnects in memory. Paced breaks turn stamina from a willpower contest into a sustainable rhythm."
            )
        ),
        GuideChapter(
            label = "Chapter 2",
            title = "Finding Your Natural Daily Pace",
            paragraphs = listOf(
                "Choosing pages per day works well when building an open-ended habit, such as reading ten pages of essays every morning with tea. Target finish dates shine when preparing for a seminar, exam, or book club deadline.",
                "Be honest about realistic energy on weekdays versus weekends. Scheduling rest days prevents a missed Saturday from turning into guilt that derails an entire reading plan.",
                "A modest pace kept faithfully for thirty days covers more ground than an ambitious schedule abandoned after four afternoons."
            )
        ),
        GuideChapter(
            label = "Chapter 3",
            title = "Active Reading Without Clutter",
            paragraphs = listOf(
                "Highlighting every other line creates a colorful page that teaches nothing later. Instead, pause at the end of a key section and mark only the single sentence that reframes your understanding.",
                "Bookmarks act as gentle bread crumbs. Pair a bookmarked page with a brief three-word reminder such as 'key formula', 'compare ch.1', or 'revisit Friday' so returning feels effortless.",
                "In reflow mode, paragraphs adapt cleanly to handheld screens. Free from pinching and horizontal panning, your mind stays focused on structure and argument rather than layout mechanics."
            )
        ),
        GuideChapter(
            label = "Chapter 3",
            title = "Summarizing From Memory",
            paragraphs = listOf(
                "Before closing a completed session, look away for thirty seconds and recall two ideas in your own words. This tiny retrieval step multiplies long-term retention compared to passive re-reading.",
                "Notice where your summary feels hazy. Those gentle gaps point precisely to the paragraph worth revisiting during tomorrow's warm-up minute.",
                "Over weeks, short mental recaps sharpen how you spot thesis statements, definitions, and supporting evidence on your very first pass."
            )
        ),
        GuideChapter(
            label = "Chapter 4",
            title = "Reading Dense Technical Pages",
            paragraphs = listOf(
                "Equations, charts, and multi-column references benefit from full page view where spatial relationships stay intact. Switch seamlessly between Page View and Reflow Mode as the material changes.",
                "Slow down at diagrams and read axis labels aloud mentally. Visual figures often carry the core intuition that the surrounding text merely summarizes.",
                "When a dense chapter slows your reading speed by half, adjust tomorrow's page pace rather than skimming past foundational definitions."
            )
        ),
        GuideChapter(
            label = "Chapter 4",
            title = "Tracking Progress With Kindness",
            paragraphs = listOf(
                "Progress trackers work best as quiet mirrors, not harsh judges. A gentle streak calendar celebrates consistency without demanding perfection every single day of the year.",
                "Watching steady sessions tick from one to twelve builds quiet confidence. Large books shrink into approachable chapters, and finished volumes become tangible milestones.",
                "Even five unhurried pages on a busy evening keep your relationship with the material alive and warm."
            )
        ),
        GuideChapter(
            label = "Chapter 5",
            title = "Evening Wind-Down Reading",
            paragraphs = listOf(
                "Late reading pairs beautifully with warm inverted pages and softened brightness. Removing harsh blue-white glare helps your eyes unwind before sleep.",
                "Choose conceptual or reflective chapters for evening blocks and save problem sets or unfamiliar proofs for crisp morning hours.",
                "Let a short final break mark the end of studying so your mind closes the chapter cleanly for the night."
            )
        ),
        GuideChapter(
            label = "Chapter 5",
            title = "Building a Personal Study Library",
            paragraphs = listOf(
                "Keep only two or three active reading plans running simultaneously. Too many competing daily slices fragment focus and dilute the satisfaction of steady progress.",
                "When you finish a PDF, glance back over your bookmarked pages and muted highlights. In five minutes, you recover the distilled essence of the entire volume.",
                "A small curated library visited calmly every day becomes one of the most durable habits a learner can build."
            )
        ),
        GuideChapter(
            label = "Chapter 6",
            title = "Memory Anchors and Cross-Links",
            paragraphs = listOf(
                "New knowledge sticks fastest when tethered to something familiar. Ask yourself how a new paragraph echoes, extends, or challenges an idea you already trust.",
                "Brief margin notes written in plain everyday phrasing stay far clearer months later than formal copied textbook sentences.",
                "Treat each reading session as a quiet conversation with the author rather than a checklist item to rush through."
            )
        ),
        GuideChapter(
            label = "Chapter 6",
            title = "Closing Notes for Steady Learners",
            paragraphs = listOf(
                "Consistency beats intensity across nearly every intellectual craft. Ten attentive pages read calmly tomorrow morning will outpace frantic weekend catch-up sessions.",
                "Use Page View whenever structure and figures lead the explanation, switch to Reflow Mode for long prose, and invert pages whenever light grows dim.",
                "May your reading feel unhurried, focused, and deeply rewarding — one manageable session at a time."
            )
        )
    )

    suspend fun generateSamplePdf(context: Context): PdfImportResult = withContext(Dispatchers.IO) {
        val booksDir = File(context.filesDir, "books").apply { mkdirs() }
        val file = File(booksDir, "sample_calm_study_guide.pdf")
        try {
            val document = PdfDocument()
            val pageWidth = 595 // A4 points
            val pageHeight = 842
            val marginX = 58f
            val contentWidth = pageWidth - marginX * 2f

            // Cover page (Page 1)
            val coverInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
            val coverPage = document.startPage(coverInfo)
            val coverCanvas = coverPage.canvas
            coverCanvas.drawColor(Color.rgb(249, 246, 240))

            val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(140, 94, 68)
                strokeWidth = 1.5f
            }
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(140, 94, 68)
                textSize = 12f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
                letterSpacing = 0.16f
            }
            val coverTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(46, 42, 37)
                textSize = 34f
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            }
            val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(110, 102, 92)
                textSize = 14.5f
                typeface = Typeface.create(Typeface.SERIF, Typeface.ITALIC)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(46, 42, 37)
                textSize = 13.5f
                typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
            }

            coverCanvas.drawLine(marginX, 180f, marginX + 64f, 180f, accentPaint)
            coverCanvas.drawText("STUDY GUIDE", marginX, 212f, labelPaint)
            coverCanvas.drawText("The Art of Calm,", marginX, 266f, coverTitlePaint)
            coverCanvas.drawText("Focused Reading", marginX, 312f, coverTitlePaint)
            drawWrappedText(
                coverCanvas,
                "A concise companion on dividing long texts into gentle daily sessions, protecting visual comfort, and building lasting comprehension without overwhelm.",
                marginX,
                368f,
                contentWidth,
                23f,
                subtitlePaint
            )
            coverCanvas.drawLine(marginX, 720f, pageWidth - marginX, 720f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(220, 211, 194)
                strokeWidth = 1f
            })
            val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.rgb(120, 112, 102)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            }
            coverCanvas.drawText("FOLIO SAMPLE EDITION  •  13 PAGES", marginX, 744f, footerPaint)
            document.finishPage(coverPage)

            // Content pages (Pages 2..13)
            chapters.forEachIndexed { idx, chapter ->
                val pageNum = idx + 2
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
                val page = document.startPage(pageInfo)
                val canvas = page.canvas
                canvas.drawColor(Color.rgb(252, 250, 245))

                val rulePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(220, 211, 194)
                    strokeWidth = 0.9f
                }
                val headingPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(46, 42, 37)
                    textSize = 22f
                    typeface = Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                }

                // Running header
                canvas.drawText(chapter.label.uppercase(), marginX, 62f, labelPaint)
                canvas.drawLine(marginX, 76f, pageWidth - marginX, 76f, rulePaint)

                // Title
                var y = drawWrappedText(
                    canvas,
                    chapter.title,
                    marginX,
                    124f,
                    contentWidth,
                    30f,
                    headingPaint
                )
                y += 18f

                // Body paragraphs
                chapter.paragraphs.forEach { paragraph ->
                    y = drawWrappedText(canvas, paragraph, marginX, y, contentWidth, 23.5f, bodyPaint)
                    y += 18f
                }

                // Minimalist visual accent rule & study tip box
                y += 12f
                val tipBg = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.rgb(241, 236, 225)
                }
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
                drawWrappedText(
                    canvas,
                    "Pause for twenty seconds and name one idea from this page that feels most useful for your next study block.",
                    marginX + 18f,
                    y + 48f,
                    contentWidth - 36f,
                    17.5f,
                    tipText
                )

                // Footer page number
                canvas.drawLine(marginX, pageHeight - 62f, pageWidth - marginX, pageHeight - 62f, rulePaint)
                canvas.drawText("The Art of Calm, Focused Reading", marginX, pageHeight - 40f, footerPaint)
                val numText = "$pageNum / 13"
                val numWidth = footerPaint.measureText(numText)
                canvas.drawText(numText, pageWidth - marginX - numWidth, pageHeight - 40f, footerPaint)

                document.finishPage(page)
            }

            FileOutputStream(file).use { out ->
                document.writeTo(out)
            }
            document.close()

            PdfImportResult.Success(
                title = "The Art of Calm, Focused Reading",
                localPath = file.absolutePath,
                totalPages = 13
            )
        } catch (e: Exception) {
            PdfImportResult.Error("Unable to create the sample study guide.")
        }
    }

    private fun drawWrappedText(
        canvas: android.graphics.Canvas,
        text: String,
        x: Float,
        startY: Float,
        maxWidth: Float,
        lineHeight: Float,
        paint: Paint
    ): Float {
        val words = text.split(" ")
        val line = StringBuilder()
        var y = startY
        for (word in words) {
            val candidate = if (line.isEmpty()) word else "$line $word"
            if (paint.measureText(candidate) > maxWidth && line.isNotEmpty()) {
                canvas.drawText(line.toString(), x, y, paint)
                line.clear()
                line.append(word)
                y += lineHeight
            } else {
                line.clear()
                line.append(candidate)
            }
        }
        if (line.isNotEmpty()) {
            canvas.drawText(line.toString(), x, y, paint)
            y += lineHeight
        }
        return y
    }
}
