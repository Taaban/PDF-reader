package com.example.pdf

import android.content.Context
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

sealed class PdfImportResult {
    data class Success(
        val title: String,
        val localPath: String,
        val totalPages: Int
    ) : PdfImportResult()

    data class Error(val message: String) : PdfImportResult()
}

object PdfImporter {

    suspend fun importFromUri(context: Context, uri: Uri): PdfImportResult = withContext(Dispatchers.IO) {
        val booksDir = File(context.filesDir, "books").apply { mkdirs() }
        val targetFile = File(booksDir, "pdf_${UUID.randomUUID()}.pdf")
        try {
            val rawName = queryDisplayName(context, uri) ?: "Study Document"
            val cleanTitle = rawName
                .removeSuffix(".pdf")
                .removeSuffix(".PDF")
                .replace('_', ' ')
                .replace(Regex("\\s+"), " ")
                .trim()
                .ifBlank { "Study Document" }

            val input = context.contentResolver.openInputStream(uri)
                ?: return@withContext PdfImportResult.Error("Could not read the selected file.")

            input.use { inStream ->
                FileOutputStream(targetFile).use { outStream ->
                    inStream.copyTo(outStream)
                }
            }

            if (!targetFile.exists() || targetFile.length() == 0L) {
                targetFile.delete()
                return@withContext PdfImportResult.Error("The selected file appears to be empty.")
            }

            val pageCount = inspectPageCount(targetFile)
            if (pageCount <= 0) {
                targetFile.delete()
                return@withContext PdfImportResult.Error(
                    "This PDF could not be opened. It may be password-protected or corrupted."
                )
            }

            PdfImportResult.Success(
                title = cleanTitle,
                localPath = targetFile.absolutePath,
                totalPages = pageCount
            )
        } catch (e: SecurityException) {
            if (targetFile.exists()) targetFile.delete()
            PdfImportResult.Error("Permission to read this PDF was denied.")
        } catch (e: Exception) {
            if (targetFile.exists()) targetFile.delete()
            PdfImportResult.Error("This PDF could not be opened. It may be password-protected or corrupted.")
        }
    }

    private fun inspectPageCount(file: File): Int {
        return runCatching {
            ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    renderer.pageCount
                }
            }
        }.getOrDefault(0)
    }

    private fun queryDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }
}
