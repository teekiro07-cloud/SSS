package com.example.data.print

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintJob
import android.print.PrintJobInfo
import android.print.PrintManager
import android.print.pdf.PrintedPdfDocument
import com.example.data.files.DocumentManager
import com.example.data.repository.DiagnosticRepository
import com.example.domain.model.ColorModeOption
import com.example.domain.model.DuplexModeOption
import com.example.domain.model.LogCategory
import com.example.domain.model.LogLevel
import com.example.domain.model.PageOrientationOption
import com.example.domain.model.PageRangeMode
import com.example.domain.model.PaperSizeOption
import com.example.domain.model.PrintJobStatus
import com.example.domain.model.PrintSettings
import com.example.domain.model.SelectedDocument
import com.example.domain.print.PageRangeParser
import com.example.domain.print.PageRangeResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.FileOutputStream

class AndroidPrintFrameworkEngine(
    private val context: Context,
    private val documentManager: DocumentManager,
    private val diagnosticRepository: DiagnosticRepository
) {
    fun isPrintFrameworkAvailable(): Boolean {
        val pm = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        val hasFeature = context.packageManager.hasSystemFeature(PackageManager.FEATURE_PRINTING)
        return pm != null && hasFeature
    }

    fun startPrintJob(
        activity: Activity,
        document: SelectedDocument,
        settings: PrintSettings,
        scope: CoroutineScope,
        onStatusChanged: (PrintJobStatus, String?, String?, String?) -> Unit
    ): PrintJob? {
        val printManager = activity.getSystemService(Context.PRINT_SERVICE) as? PrintManager
        if (printManager == null) {
            scope.launch {
                diagnosticRepository.log(
                    LogLevel.ERROR,
                    LogCategory.PRINT_FRAMEWORK,
                    "PrintManager unavailable"
                )
            }
            onStatusChanged(PrintJobStatus.FAILED, "PrintManager service unavailable", "Print service not available", null)
            return null
        }

        val uri = Uri.parse(document.uriString)
        val jobName = "Yaseen - ${document.displayName}"
        val attributes = buildPrintAttributes(settings)

        val adapter = if (document.isPdf) {
            PdfPrintDocumentAdapter(
                context = activity,
                uri = uri,
                document = document,
                settings = settings,
                onError = { msg ->
                    scope.launch {
                        diagnosticRepository.log(LogLevel.ERROR, LogCategory.PRINT_FRAMEWORK, "PDF PrintAdapter error", msg)
                    }
                    onStatusChanged(PrintJobStatus.FAILED, msg, msg, null)
                },
                onCancelled = {
                    onStatusChanged(PrintJobStatus.CANCELLED, "Cancelled during layout/write", null, null)
                }
            )
        } else {
            ImagePrintDocumentAdapter(
                context = activity,
                uri = uri,
                document = document,
                documentManager = documentManager,
                onError = { msg ->
                    scope.launch {
                        diagnosticRepository.log(LogLevel.ERROR, LogCategory.PRINT_FRAMEWORK, "Image PrintAdapter error", msg)
                    }
                    onStatusChanged(PrintJobStatus.FAILED, msg, msg, null)
                },
                onCancelled = {
                    onStatusChanged(PrintJobStatus.CANCELLED, "Cancelled during layout/write", null, null)
                }
            )
        }

        return runCatching {
            val printJob = printManager.print(jobName, adapter, attributes)
            val extId = printJob.id.toString()
            val mapped = mapPrintJobInfoState(printJob.info)
            scope.launch {
                diagnosticRepository.log(
                    LogLevel.INFO,
                    LogCategory.PRINT_FRAMEWORK,
                    "Android PrintJob handed to PrintManager",
                    "jobId=$extId, state=${printJob.info.state}"
                )
            }
            onStatusChanged(mapped.first, mapped.second, null, extId)
            printJob
        }.onFailure { err ->
            scope.launch {
                diagnosticRepository.log(
                    LogLevel.ERROR,
                    LogCategory.PRINT_FRAMEWORK,
                    "PrintManager.print failed",
                    err.message
                )
            }
            onStatusChanged(PrintJobStatus.FAILED, err.message, err.message, null)
        }.getOrNull()
    }

    fun queryAndroidPrintJobStatus(externalJobId: String?): Pair<PrintJobStatus, String?> {
        if (externalJobId.isNullOrBlank()) {
            return PrintJobStatus.UNKNOWN to "Missing system print job ID"
        }
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
            ?: return PrintJobStatus.UNKNOWN to "PrintManager unavailable"
        val job = runCatching {
            printManager.printJobs.firstOrNull { it.id.toString() == externalJobId }
        }.getOrNull()
        if (job == null) {
            return PrintJobStatus.UNKNOWN to "System job no longer listed in active PrintManager queue"
        }
        return mapPrintJobInfoState(job.info)
    }

    fun cancelAndroidPrintJob(externalJobId: String?): Boolean {
        if (externalJobId.isNullOrBlank()) return false
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return false
        val job = runCatching {
            printManager.printJobs.firstOrNull { it.id.toString() == externalJobId }
        }.getOrNull() ?: return false
        job.cancel()
        return true
    }

    private fun mapPrintJobInfoState(info: PrintJobInfo): Pair<PrintJobStatus, String?> = when (info.state) {
        PrintJobInfo.STATE_CREATED -> PrintJobStatus.CREATED to "Created in Android Print Spooler"
        PrintJobInfo.STATE_QUEUED -> PrintJobStatus.ACCEPTED to "Queued/accepted by system print service"
        PrintJobInfo.STATE_STARTED -> PrintJobStatus.PROCESSING to "Processing in system print service"
        PrintJobInfo.STATE_BLOCKED -> PrintJobStatus.FAILED to "Blocked by print service"
        PrintJobInfo.STATE_COMPLETED -> PrintJobStatus.COMPLETED to "Reported completed by Android print service"
        PrintJobInfo.STATE_FAILED -> PrintJobStatus.FAILED to "Failed in system print service"
        PrintJobInfo.STATE_CANCELED -> PrintJobStatus.CANCELLED to "Cancelled"
        else -> PrintJobStatus.UNKNOWN to "Unknown state (${info.state})"
    }

    private fun buildPrintAttributes(settings: PrintSettings): PrintAttributes {
        val baseMedia = when (settings.paperSize) {
            PaperSizeOption.A4 -> PrintAttributes.MediaSize.ISO_A4
            PaperSizeOption.A3 -> PrintAttributes.MediaSize.ISO_A3
            PaperSizeOption.A5 -> PrintAttributes.MediaSize.ISO_A5
            PaperSizeOption.LETTER -> PrintAttributes.MediaSize.NA_LETTER
            PaperSizeOption.LEGAL -> PrintAttributes.MediaSize.NA_LEGAL
        }
        val media = if (settings.orientation == PageOrientationOption.LANDSCAPE) {
            baseMedia.asLandscape()
        } else {
            baseMedia.asPortrait()
        }
        val color = when (settings.colorMode) {
            ColorModeOption.COLOR -> PrintAttributes.COLOR_MODE_COLOR
            ColorModeOption.MONOCHROME -> PrintAttributes.COLOR_MODE_MONOCHROME
        }
        val duplex = when (settings.duplexMode) {
            DuplexModeOption.NONE -> PrintAttributes.DUPLEX_MODE_NONE
            DuplexModeOption.LONG_EDGE -> PrintAttributes.DUPLEX_MODE_LONG_EDGE
            DuplexModeOption.SHORT_EDGE -> PrintAttributes.DUPLEX_MODE_SHORT_EDGE
        }
        return PrintAttributes.Builder()
            .setMediaSize(media)
            .setColorMode(color)
            .setDuplexMode(duplex)
            .build()
    }
}

private class PdfPrintDocumentAdapter(
    private val context: Context,
    private val uri: Uri,
    private val document: SelectedDocument,
    private val settings: PrintSettings,
    private val onError: (String) -> Unit,
    private val onCancelled: () -> Unit
) : PrintDocumentAdapter() {

    private var targetPagesZeroBased: List<Int> = emptyList()
    private var printAttrs: PrintAttributes? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback?,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback?.onLayoutCancelled()
            onCancelled()
            return
        }
        printAttrs = newAttributes
        val totalPages = document.pageCount ?: 0
        if (totalPages <= 0) {
            callback?.onLayoutFailed("Invalid PDF page count")
            onError("Invalid PDF page count")
            return
        }
        val resolved = PageRangeParser.resolvePages(
            mode = settings.pageRangeMode,
            singlePage = settings.singlePageNumber,
            customRangeText = settings.customPageRangeText,
            totalPages = totalPages
        )
        when (resolved) {
            is PageRangeResult.Invalid -> {
                callback?.onLayoutFailed(resolved.reason)
                onError(resolved.reason)
                return
            }
            is PageRangeResult.Valid -> {
                targetPagesZeroBased = resolved.zeroBasedPages
            }
        }

        val info = PrintDocumentInfo.Builder(document.displayName)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
            .setPageCount(targetPagesZeroBased.size)
            .build()
        callback?.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor?,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback?.onWriteCancelled()
            onCancelled()
            return
        }
        if (destination == null) {
            callback?.onWriteFailed("Null destination descriptor")
            onError("Null destination descriptor")
            return
        }

        try {
            val totalDocPages = document.pageCount ?: 0
            val isFullCopy = settings.pageRangeMode == PageRangeMode.ALL &&
                targetPagesZeroBased.size == totalDocPages &&
                (pages == null || pages.any { it == PageRange.ALL_PAGES })

            if (isFullCopy) {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(destination.fileDescriptor).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            if (cancellationSignal?.isCanceled == true) {
                                callback?.onWriteCancelled()
                                onCancelled()
                                return
                            }
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                        }
                    }
                } ?: throw IllegalStateException("Cannot read PDF stream")
                callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } else {
                // Subset or system-selected page range: render requested pages cleanly into PrintedPdfDocument
                val attrs = printAttrs ?: PrintAttributes.Builder()
                    .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
                    .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
                    .build()
                val outPdf = PrintedPdfDocument(context, attrs)
                try {
                    context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                        PdfRenderer(pfd).use { renderer ->
                            val selectedIndices = expandRequestedPages(pages, targetPagesZeroBased)
                            for ((outIdx, docPageIndex) in selectedIndices.withIndex()) {
                                if (cancellationSignal?.isCanceled == true) {
                                    callback?.onWriteCancelled()
                                    onCancelled()
                                    return
                                }
                                renderer.openPage(docPageIndex).use { srcPage ->
                                    val outPage = outPdf.startPage(outIdx)
                                    val canvas = outPage.canvas
                                    val contentRect = outPage.info.contentRect
                                    val bmpW = (srcPage.width * 2).coerceIn(400, 2200)
                                    val bmpH = (srcPage.height * 2).coerceIn(400, 3000)
                                    val bmp = Bitmap.createBitmap(bmpW, bmpH, Bitmap.Config.ARGB_8888)
                                    try {
                                        bmp.eraseColor(Color.WHITE)
                                        srcPage.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_PRINT)
                                        val scale = minOf(
                                            contentRect.width().toFloat() / bmpW,
                                            contentRect.height().toFloat() / bmpH
                                        )
                                        val drawW = bmpW * scale
                                        val drawH = bmpH * scale
                                        val left = contentRect.left + (contentRect.width() - drawW) / 2f
                                        val top = contentRect.top + (contentRect.height() - drawH) / 2f
                                        canvas.drawBitmap(bmp, null, RectF(left, top, left + drawW, top + drawH), null)
                                    } finally {
                                        bmp.recycle()
                                    }
                                    outPdf.finishPage(outPage)
                                }
                            }
                        }
                    } ?: throw IllegalStateException("Cannot open source PDF")

                    FileOutputStream(destination.fileDescriptor).use { fos ->
                        outPdf.writeTo(fos)
                    }
                    callback?.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
                } finally {
                    outPdf.close()
                }
            }
        } catch (t: Throwable) {
            val msg = t.message ?: "PDF write failure"
            callback?.onWriteFailed(msg)
            onError(msg)
        }
    }

    private fun expandRequestedPages(
        systemRanges: Array<out PageRange>?,
        filteredPages: List<Int>
    ): List<Int> {
        if (systemRanges == null || systemRanges.any { it == PageRange.ALL_PAGES }) {
            return filteredPages
        }
        val result = mutableListOf<Int>()
        for (range in systemRanges) {
            for (idx in range.start..range.end) {
                if (idx in filteredPages.indices) {
                    result.add(filteredPages[idx])
                }
            }
        }
        return if (result.isEmpty()) filteredPages else result.distinct()
    }
}

private class ImagePrintDocumentAdapter(
    private val context: Context,
    private val uri: Uri,
    private val document: SelectedDocument,
    private val documentManager: DocumentManager,
    private val onError: (String) -> Unit,
    private val onCancelled: () -> Unit
) : PrintDocumentAdapter() {

    private var printAttrs: PrintAttributes? = null

    override fun onLayout(
        oldAttributes: PrintAttributes?,
        newAttributes: PrintAttributes?,
        cancellationSignal: CancellationSignal?,
        callback: LayoutResultCallback?,
        extras: Bundle?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback?.onLayoutCancelled()
            onCancelled()
            return
        }
        printAttrs = newAttributes
        val info = PrintDocumentInfo.Builder(document.displayName)
            .setContentType(PrintDocumentInfo.CONTENT_TYPE_PHOTO)
            .setPageCount(1)
            .build()
        callback?.onLayoutFinished(info, true)
    }

    override fun onWrite(
        pages: Array<out PageRange>?,
        destination: ParcelFileDescriptor?,
        cancellationSignal: CancellationSignal?,
        callback: WriteResultCallback?
    ) {
        if (cancellationSignal?.isCanceled == true) {
            callback?.onWriteCancelled()
            onCancelled()
            return
        }
        if (destination == null) {
            callback?.onWriteFailed("Null destination descriptor")
            onError("Null destination descriptor")
            return
        }

        val attrs = printAttrs ?: PrintAttributes.Builder()
            .setMediaSize(PrintAttributes.MediaSize.ISO_A4)
            .setMinMargins(PrintAttributes.Margins.NO_MARGINS)
            .build()

        val pdfDoc = PrintedPdfDocument(context, attrs)
        try {
            val loaded = kotlinx.coroutines.runBlocking(Dispatchers.IO) {
                documentManager.loadSampledImage(uri, maxDimensionPx = 2400)
            }.getOrThrow()

            val finalBitmap = if (document.previewRotationDegrees % 360 != 0) {
                val matrix = Matrix().apply { postRotate(document.previewRotationDegrees.toFloat()) }
                Bitmap.createBitmap(loaded, 0, 0, loaded.width, loaded.height, matrix, true).also {
                    if (it != loaded) loaded.recycle()
                }
            } else {
                loaded
            }

            try {
                if (cancellationSignal?.isCanceled == true) {
                    callback?.onWriteCancelled()
                    onCancelled()
                    return
                }
                val page = pdfDoc.startPage(0)
                val contentRect = page.info.contentRect
                val scale = minOf(
                    contentRect.width().toFloat() / finalBitmap.width.toFloat(),
                    contentRect.height().toFloat() / finalBitmap.height.toFloat()
                )
                val drawW = finalBitmap.width * scale
                val drawH = finalBitmap.height * scale
                val left = contentRect.left + (contentRect.width() - drawW) / 2f
                val top = contentRect.top + (contentRect.height() - drawH) / 2f
                page.canvas.drawColor(Color.WHITE)
                page.canvas.drawBitmap(finalBitmap, null, RectF(left, top, left + drawW, top + drawH), null)
                pdfDoc.finishPage(page)

                FileOutputStream(destination.fileDescriptor).use { fos ->
                    pdfDoc.writeTo(fos)
                }
                callback?.onWriteFinished(arrayOf(PageRange(0, 0)))
            } finally {
                finalBitmap.recycle()
            }
        } catch (t: Throwable) {
            val msg = t.message ?: "Image print write failed"
            callback?.onWriteFailed(msg)
            onError(msg)
        } finally {
            pdfDoc.close()
        }
    }
}
