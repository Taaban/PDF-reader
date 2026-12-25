package com.example.pdf

import android.util.LruCache
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File

data class ReflowBlock(
    val id: String,
    val pageNumber: Int,
    val text: String,
    val isHeading: Boolean
)

data class ReflowPageContent(
    val pageNumber: Int,
    val blocks: List<ReflowBlock>,
    val hasExtractableText: Boolean
)

/**
 * Lazy Acrobat-style reflow text extractor powered by PDFBox-Android.
 *
 * Extracts only the requested single page at a time, retaining at most [MAX_CACHED_PAGES] (5)
 * pages in memory around the reader's active position so long PDFs open immediately and
 * smoothly stream forward as the user reads.
 */
class ReflowTextExtractor(private val pdfFile: File) : Closeable {

    companion object {
        const val MAX_CACHED_PAGES = 5
    }

    private val mutex = Mutex()
    private var document: PDDocument? = null
    private var closed = false
    private val cache = LruCache<Int, ReflowPageContent>(MAX_CACHED_PAGES)

    fun getCached(pageNumber1Based: Int): ReflowPageContent? {
        return synchronized(cache) { cache.get(pageNumber1Based) }
    }

    fun residentPageNumbers(): Set<Int> {
        return synchronized(cache) { cache.snapshot().keys.toSet() }
    }

    suspend fun extractPage(pageNumber1Based: Int): ReflowPageContent = withContext(Dispatchers.IO) {
        getCached(pageNumber1Based)?.let { return@withContext it }

        mutex.withLock {
            synchronized(cache) { cache.get(pageNumber1Based) }?.let { return@withLock it }
            if (closed || !pdfFile.exists()) {
                return@withLock ReflowPageContent(pageNumber1Based, emptyList(), false)
            }

            runCatching {
                val doc = document ?: PDDocument.load(pdfFile).also { document = it }
                if (pageNumber1Based !in 1..doc.numberOfPages) {
                    return@runCatching ReflowPageContent(pageNumber1Based, emptyList(), false)
                }

                val stripper = PDFTextStripper().apply {
                    startPage = pageNumber1Based
                    endPage = pageNumber1Based
                    sortByPosition = true
                }
                val rawText = stripper.getText(doc) ?: ""
                val blocks = parseIntoReflowBlocks(pageNumber1Based, rawText)
                val content = ReflowPageContent(
                    pageNumber = pageNumber1Based,
                    blocks = blocks,
                    hasExtractableText = blocks.isNotEmpty()
                )
                synchronized(cache) { cache.put(pageNumber1Based, content) }
                content
            }.getOrElse {
                ReflowPageContent(pageNumber1Based, emptyList(), false)
            }
        }
    }

    fun trimOutsideWindow(centerPage1Based: Int, radius: Int = 2) {
        val minPage = (centerPage1Based - radius).coerceAtLeast(1)
        val maxPage = centerPage1Based + radius
        synchronized(cache) {
            val keysToRemove = cache.snapshot().keys.filter { it < minPage || it > maxPage }
            keysToRemove.forEach { cache.remove(it) }
        }
    }

    private fun parseIntoReflowBlocks(pageNumber: Int, rawText: String): List<ReflowBlock> {
        val normalized = rawText
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace(Regex("-\\n([a-z])"), "$1") // join hyphenated line breaks

        val lines = normalized.lines().map { it.trim() }
        val rawParagraphs = mutableListOf<String>()
        val buffer = StringBuilder()

        for (line in lines) {
            if (line.isBlank()) {
                if (buffer.isNotEmpty()) {
                    rawParagraphs.add(buffer.toString().trim())
                    buffer.clear()
                }
            } else if (isStandaloneHeadingLine(line)) {
                if (buffer.isNotEmpty()) {
                    rawParagraphs.add(buffer.toString().trim())
                    buffer.clear()
                }
                rawParagraphs.add(line)
            } else {
                if (buffer.isNotEmpty()) buffer.append(" ")
                buffer.append(line)
                // If line ends cleanly with sentence punctuation and next paragraph starts short, keep flowing
            }
        }
        if (buffer.isNotEmpty()) {
            rawParagraphs.add(buffer.toString().trim())
        }

        // Clean redundant spaces and filter tiny page-number artifacts
        val cleaned = rawParagraphs
            .map { it.replace(Regex("\\s{2,}"), " ").trim() }
            .filter { para ->
                para.length >= 2 && !Regex("^\\d{1,4}$").matches(para)
            }

        return cleaned.mapIndexed { idx, para ->
            val heading = isStandaloneHeadingLine(para) || (idx == 0 && para.length < 64 && !para.endsWith("."))
            ReflowBlock(
                id = "p${pageNumber}_b$idx",
                pageNumber = pageNumber,
                text = para,
                isHeading = heading
            )
        }
    }

    private fun isStandaloneHeadingLine(line: String): Boolean {
        if (line.length !in 3..68) return false
        if (line.endsWith(".") || line.endsWith(",") || line.endsWith(";")) return false
        if (Regex("^(Chapter|Section|Part|Lesson|Module)\\s+\\d+", RegexOption.IGNORE_CASE).containsMatchIn(line)) {
            return true
        }
        if (Regex("^\\d+(\\.\\d+)*\\s+[A-Z]").containsMatchIn(line)) {
            return true
        }
        val letters = line.filter { it.isLetter() }
        return letters.length >= 4 && letters.all { it.isUpperCase() }
    }

    override fun close() {
        closed = true
        synchronized(cache) { cache.evictAll() }
        runCatching { document?.close() }
        document = null
    }
}
