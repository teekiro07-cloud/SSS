package com.example.domain.model

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class PrinterCapabilities(
    val supportedDocumentFormats: List<String> = emptyList(),
    val supportedMediaRaw: List<String> = emptyList(),
    val supportedPaperSizes: List<String> = emptyList(),
    val supportsColor: Boolean? = null,
    val supportedColorModes: List<String> = emptyList(),
    val supportedSides: List<String> = emptyList(),
    val minCopies: Int = 1,
    val maxCopies: Int? = null,
    val supportedTrays: List<String> = emptyList(),
    val supportedQualities: List<Int> = emptyList(),
    val printerStateCode: Int? = null,
    val printerStateReasons: List<String> = emptyList(),
    val ippVersions: List<String> = emptyList(),
    val uriAuthSupported: List<String> = emptyList(),
    val markerNames: List<String> = emptyList(),
    val markerLevels: List<Int> = emptyList(),
    val queriedAt: Long = System.currentTimeMillis()
) {
    fun supportsDuplex(): Boolean =
        supportedSides.any { it.contains("two-sided", ignoreCase = true) }

    fun supportsLongEdgeDuplex(): Boolean =
        supportedSides.any { it.equals("two-sided-long-edge", ignoreCase = true) }

    fun supportsShortEdgeDuplex(): Boolean =
        supportedSides.any { it.equals("two-sided-short-edge", ignoreCase = true) }
}

@JsonClass(generateAdapter = true)
data class PrintSettings(
    val paperSize: PaperSizeOption = PaperSizeOption.A4,
    val orientation: PageOrientationOption = PageOrientationOption.PORTRAIT,
    val colorMode: ColorModeOption = ColorModeOption.COLOR,
    val copies: Int = 1,
    val pageRangeMode: PageRangeMode = PageRangeMode.ALL,
    val singlePageNumber: Int = 1,
    val customPageRangeText: String = "",
    val duplexMode: DuplexModeOption = DuplexModeOption.NONE,
    val selectedTray: String? = null,
    val quality: PrintQualityOption = PrintQualityOption.NORMAL
)
