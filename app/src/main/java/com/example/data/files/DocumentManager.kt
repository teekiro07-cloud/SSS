package com.example.data.files

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.media.ExifInterface
import android.net.Uri
import android.provider.OpenableColumns
import com.example.R
import com.example.data.repository.DiagnosticRepository
import com.example.domain.model.LogCategory
import com.example.domain.model.LogLevel
import com.example.domain.model.SelectedDocument
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class DocumentManager(
    private val context: Context,
    private val diagnosticRepository: DiagnosticRepository
) {
    private val tempDir: File by lazy {
        File(context.cacheDir, "print_temp").apply { mkdirs() }
    }

    companion object {
        val SUPPORTED_MIME_TYPES = setOf(
            "application/pdf",
            "image/jpeg",
            "image/jpg",
            "image/png",
            "image/webp"
        )
        val SUPPORTED_EXTENSIONS = setOf("pdf", "jpg", "jpeg", "png", "webp")
    }

    suspend fun inspectAndValidateUri(
        uri: Uri,
        existingId: String? = null,
        existingRotation: Int = 0
    ): SelectedDocument = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }

        val id = existingId ?: UUID.randomUUID().toString()
        var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "document"
        var fileSize = -1L

        val queryOk = runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0 && !cursor.isNull(nameIdx)) {
                        displayName = cursor.getString(nameIdx)
                    }
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        fileSize = cursor.getLong(sizeIdx)
                    }
                }
            }
        }.isSuccess

        val resolvedMime = context.contentResolver.getType(uri)?.lowercase() ?: ""
        val extension = displayName.substringAfterLast('.', "").lowercase()

        // Verify readability
        val headerBytes = runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val buf = ByteArray(1024)
                val read = stream.read(buf)
                if (read <= 0) ByteArray(0) else buf.copyOf(read)
            }
        }.getOrNull()

        if (!queryOk && headerBytes == null) {
            diagnosticRepository.log(
                LogLevel.ERROR,
                LogCategory.FILE,
                "File access failed",
                "URI=$uri"
            )
            return@withContext SelectedDocument(
                id = id,
                uriString = uri.toString(),
                displayName = displayName,
                mimeType = resolvedMime,
                extension = extension,
                fileSizeBytes = fileSize.coerceAtLeast(0L),
                isValid = false,
                errorResId = R.string.err_file_access,
                previewRotationDegrees = existingRotation
            )
        }

        if (headerBytes == null || headerBytes.isEmpty()) {
            diagnosticRepository.log(
                LogLevel.ERROR,
                LogCategory.FILE,
                "File is empty or unreadable",
                "name=$displayName"
            )
            return@withContext SelectedDocument(
                id = id,
                uriString = uri.toString(),
                displayName = displayName,
                mimeType = resolvedMime,
                extension = extension,
                fileSizeBytes = 0L,
                isValid = false,
                errorResId = R.string.err_file_corrupt,
                previewRotationDegrees = existingRotation
            )
        }

        val detectedFormat = detectMagicFormat(headerBytes)
        val effectiveMime = when {
            detectedFormat != null -> detectedFormat
            resolvedMime in SUPPORTED_MIME_TYPES -> if (resolvedMime == "image/jpg") "image/jpeg" else resolvedMime
            extension in SUPPORTED_EXTENSIONS -> mimeFromExtension(extension)
            else -> ""
        }

        if (effectiveMime !in SUPPORTED_MIME_TYPES) {
            diagnosticRepository.log(
                LogLevel.WARN,
                LogCategory.FILE,
                "Unsupported file format",
                "name=$displayName, mime=$resolvedMime, ext=$extension"
            )
            return@withContext SelectedDocument(
                id = id,
                uriString = uri.toString(),
                displayName = displayName,
                mimeType = resolvedMime.ifBlank { effectiveMime },
                extension = extension,
                fileSizeBytes = fileSize.coerceAtLeast(0L),
                isValid = false,
                errorResId = R.string.err_unsupported_format,
                previewRotationDegrees = existingRotation
            )
        }

        if (fileSize <= 0L) {
            fileSize = runCatching {
                context.contentResolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: -1L
            }.getOrDefault(-1L)
        }

        if (effectiveMime == "application/pdf") {
            val pageCountResult = runCatching {
                context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        renderer.pageCount
                    }
                } ?: throw IllegalStateException("Null file descriptor")
            }
            val pages = pageCountResult.getOrNull()
            if (pages == null || pages <= 0) {
                val errDetail = pageCountResult.exceptionOrNull()?.message
                diagnosticRepository.log(
                    LogLevel.ERROR,
                    LogCategory.FILE,
                    "PDF validation failed",
                    "name=$displayName, err=$errDetail"
                )
                return@withContext SelectedDocument(
                    id = id,
                    uriString = uri.toString(),
                    displayName = displayName,
                    mimeType = effectiveMime,
                    extension = extension.ifBlank { "pdf" },
                    fileSizeBytes = fileSize.coerceAtLeast(0L),
                    isValid = false,
                    errorResId = R.string.err_file_corrupt,
                    errorDetail = errDetail,
                    previewRotationDegrees = existingRotation
                )
            }
            return@withContext SelectedDocument(
                id = id,
                uriString = uri.toString(),
                displayName = displayName,
                mimeType = effectiveMime,
                extension = extension.ifBlank { "pdf" },
                fileSizeBytes = fileSize.coerceAtLeast(0L),
                isValid = true,
                pageCount = pages,
                previewRotationDegrees = 0
            )
        } else {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            val decoded = runCatching {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
            }.isSuccess
            if (!decoded || bounds.outWidth <= 0 || bounds.outHeight <= 0) {
                diagnosticRepository.log(
                    LogLevel.ERROR,
                    LogCategory.FILE,
                    "Image validation failed",
                    "name=$displayName"
                )
                return@withContext SelectedDocument(
                    id = id,
                    uriString = uri.toString(),
                    displayName = displayName,
                    mimeType = effectiveMime,
                    extension = extension,
                    fileSizeBytes = fileSize.coerceAtLeast(0L),
                    isValid = false,
                    errorResId = R.string.err_file_corrupt,
                    previewRotationDegrees = existingRotation
                )
            }
            return@withContext SelectedDocument(
                id = id,
                uriString = uri.toString(),
                displayName = displayName,
                mimeType = effectiveMime,
                extension = extension.ifBlank { effectiveMime.substringAfter('/') },
                fileSizeBytes = fileSize.coerceAtLeast(0L),
                isValid = true,
                imageWidth = bounds.outWidth,
                imageHeight = bounds.outHeight,
                previewRotationDegrees = existingRotation
            )
        }
    }

    suspend fun renderPdfPage(
        uri: Uri,
        pageIndex: Int,
        targetWidthPx: Int
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val safeWidth = targetWidthPx.coerceIn(320, 2200)
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    require(pageIndex in 0 until renderer.pageCount) {
                        "Page index $pageIndex out of bounds (${renderer.pageCount})"
                    }
                    renderer.openPage(pageIndex).use { page ->
                        val ratio = page.height.toFloat() / page.width.coerceAtLeast(1).toFloat()
                        val targetHeight = (safeWidth * ratio).toInt().coerceIn(320, 3200)
                        val bitmap = Bitmap.createBitmap(safeWidth, targetHeight, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)
                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmap
                    }
                }
            } ?: error("Unable to open PDF descriptor")
        }.onFailure { err ->
            diagnosticRepository.log(
                LogLevel.ERROR,
                LogCategory.FILE,
                "PDF preview render failed",
                err.message
            )
        }
    }

    suspend fun loadSampledImage(
        uri: Uri,
        maxDimensionPx: Int = 2048
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            } ?: error("Unable to open image stream")

            require(bounds.outWidth > 0 && bounds.outHeight > 0) { "Invalid image dimensions" }

            var inSampleSize = 1
            while ((bounds.outWidth / inSampleSize) > maxDimensionPx ||
                (bounds.outHeight / inSampleSize) > maxDimensionPx
            ) {
                inSampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply {
                this.inSampleSize = inSampleSize
                this.inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            val rawBitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: error("Failed to decode image bitmap")

            val exifRotation = readExifRotation(uri)
            if (exifRotation != 0) {
                val matrix = Matrix().apply { postRotate(exifRotation.toFloat()) }
                val rotated = Bitmap.createBitmap(
                    rawBitmap,
                    0,
                    0,
                    rawBitmap.width,
                    rawBitmap.height,
                    matrix,
                    true
                )
                if (rotated != rawBitmap) rawBitmap.recycle()
                rotated
            } else {
                rawBitmap
            }
        }.onFailure { err ->
            diagnosticRepository.log(
                LogLevel.ERROR,
                LogCategory.FILE,
                "Image preview decode failed",
                err.message
            )
        }
    }

    suspend fun createTempCopy(uri: Uri, extension: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val outFile = File(tempDir, "doc_${UUID.randomUUID()}.$extension")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: error("Cannot open input stream")
            outFile
        }
    }

    suspend fun createSubsetPdfFile(
        uri: Uri,
        zeroBasedPages: List<Int>,
        dpi: Int = 200
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val outFile = File(tempDir, "subset_${UUID.randomUUID()}.pdf")
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { renderer ->
                    val pdfDoc = PdfDocument()
                    try {
                        val scale = dpi / 72f
                        for ((idx, pageIdx) in zeroBasedPages.withIndex()) {
                            require(pageIdx in 0 until renderer.pageCount) { "Invalid page $pageIdx" }
                            renderer.openPage(pageIdx).use { page ->
                                val pageInfo = PdfDocument.PageInfo.Builder(page.width, page.height, idx + 1).create()
                                val outPage = pdfDoc.startPage(pageInfo)
                                val renderW = (page.width * scale).toInt().coerceIn(300, 2480)
                                val renderH = (page.height * scale).toInt().coerceIn(300, 3508)
                                val bmp = Bitmap.createBitmap(renderW, renderH, Bitmap.Config.ARGB_8888)
                                try {
                                    bmp.eraseColor(Color.WHITE)
                                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                    val destRect = android.graphics.Rect(0, 0, page.width, page.height)
                                    outPage.canvas.drawBitmap(bmp, null, destRect, null)
                                } finally {
                                    bmp.recycle()
                                }
                                pdfDoc.finishPage(outPage)
                            }
                        }
                        FileOutputStream(outFile).use { fos -> pdfDoc.writeTo(fos) }
                    } finally {
                        pdfDoc.close()
                    }
                }
            } ?: error("Unable to open source PDF")
            outFile
        }
    }

    suspend fun convertImageToPngFile(uri: Uri, rotationDegrees: Int): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = loadSampledImage(uri, maxDimensionPx = 2400).getOrThrow()
            val finalBmp = if (rotationDegrees % 360 != 0) {
                val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true).also {
                    if (it != bmp) bmp.recycle()
                }
            } else {
                bmp
            }
            val outFile = File(tempDir, "img_${UUID.randomUUID()}.png")
            try {
                FileOutputStream(outFile).use { fos ->
                    finalBmp.compress(Bitmap.CompressFormat.PNG, 100, fos)
                }
            } finally {
                finalBmp.recycle()
            }
            outFile
        }
    }

    suspend fun convertImageToPdfFile(
        uri: Uri,
        pageWidthPts: Int,
        pageHeightPts: Int,
        rotationDegrees: Int
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val bmp = loadSampledImage(uri, maxDimensionPx = 2400).getOrThrow()
            val rotatedBmp = if (rotationDegrees % 360 != 0) {
                val matrix = Matrix().apply { postRotate(rotationDegrees.toFloat()) }
                Bitmap.createBitmap(bmp, 0, 0, bmp.width, bmp.height, matrix, true).also {
                    if (it != bmp) bmp.recycle()
                }
            } else {
                bmp
            }
            val outFile = File(tempDir, "imgpdf_${UUID.randomUUID()}.pdf")
            val pdfDoc = PdfDocument()
            try {
                val pageInfo = PdfDocument.PageInfo.Builder(pageWidthPts, pageHeightPts, 1).create()
                val page = pdfDoc.startPage(pageInfo)
                val margin = 24f
                val availW = pageWidthPts - margin * 2
                val availH = pageHeightPts - margin * 2
                val scale = minOf(availW / rotatedBmp.width.toFloat(), availH / rotatedBmp.height.toFloat())
                val drawW = rotatedBmp.width * scale
                val drawH = rotatedBmp.height * scale
                val left = (pageWidthPts - drawW) / 2f
                val top = (pageHeightPts - drawH) / 2f
                val rect = android.graphics.RectF(left, top, left + drawW, top + drawH)
                page.canvas.drawColor(Color.WHITE)
                page.canvas.drawBitmap(rotatedBmp, null, rect, null)
                pdfDoc.finishPage(page)
                FileOutputStream(outFile).use { fos -> pdfDoc.writeTo(fos) }
            } finally {
                pdfDoc.close()
                rotatedBmp.recycle()
            }
            outFile
        }
    }

    fun cleanupTempFiles() {
        runCatching {
            tempDir.listFiles()?.forEach { it.delete() }
        }
    }

    private fun readExifRotation(uri: Uri): Int = runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val exif = ExifInterface(stream)
            when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                ExifInterface.ORIENTATION_ROTATE_90 -> 90
                ExifInterface.ORIENTATION_ROTATE_180 -> 180
                ExifInterface.ORIENTATION_ROTATE_270 -> 270
                else -> 0
            }
        } ?: 0
    }.getOrDefault(0)

    private fun detectMagicFormat(bytes: ByteArray): String? {
        if (bytes.size >= 5) {
            val headerStr = String(bytes, 0, minOf(bytes.size, 64), Charsets.ISO_8859_1)
            if (headerStr.trimStart('\u00EF', '\u00BB', '\u00BF', ' ', '\r', '\n', '\t').startsWith("%PDF-")) {
                return "application/pdf"
            }
        }
        if (bytes.size >= 3 &&
            bytes[0] == 0xFF.toByte() &&
            bytes[1] == 0xD8.toByte() &&
            bytes[2] == 0xFF.toByte()
        ) {
            return "image/jpeg"
        }
        if (bytes.size >= 8 &&
            bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte() &&
            bytes[4] == 0x0D.toByte() &&
            bytes[5] == 0x0A.toByte() &&
            bytes[6] == 0x1A.toByte() &&
            bytes[7] == 0x0A.toByte()
        ) {
            return "image/png"
        }
        if (bytes.size >= 12 &&
            bytes[0] == 'R'.code.toByte() &&
            bytes[1] == 'I'.code.toByte() &&
            bytes[2] == 'F'.code.toByte() &&
            bytes[3] == 'F'.code.toByte() &&
            bytes[8] == 'W'.code.toByte() &&
            bytes[9] == 'E'.code.toByte() &&
            bytes[10] == 'B'.code.toByte() &&
            bytes[11] == 'P'.code.toByte()
        ) {
            return "image/webp"
        }
        return null
    }

    private fun mimeFromExtension(ext: String): String = when (ext.lowercase()) {
        "pdf" -> "application/pdf"
        "jpg", "jpeg" -> "image/jpeg"
        "png" -> "image/png"
        "webp" -> "image/webp"
        else -> ""
    }
}
