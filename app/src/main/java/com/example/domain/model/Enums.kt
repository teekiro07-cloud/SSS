package com.example.domain.model

enum class PrinterProtocol {
    IPP,
    IPPS,
    RAW_SOCKET
}

enum class DiscoverySource {
    NSD,
    MANUAL
}

enum class ConnectionStatus {
    NOT_TESTED,
    TESTING,
    SERVICE_VERIFIED,
    HOST_REACHABLE_ONLY,
    UNREACHABLE,
    TIMEOUT,
    PROTOCOL_UNSUPPORTED,
    AUTH_REQUIRED
}

enum class PrintPath {
    ANDROID_PRINT_FRAMEWORK,
    DIRECT_IPP
}

enum class PrintJobStatus {
    CREATED,
    PENDING,
    SENDING,
    ACCEPTED,
    PROCESSING,
    COMPLETED,
    FAILED,
    CANCELLED,
    UNKNOWN
}

enum class PaperSizeOption(val pwgMediaName: String, val displayLabel: String) {
    A4("iso_a4_210x297mm", "A4"),
    A3("iso_a3_297x420mm", "A3"),
    A5("iso_a5_148x210mm", "A5"),
    LETTER("na_letter_8.5x11in", "Letter"),
    LEGAL("na_legal_8.5x14in", "Legal")
}

enum class PageOrientationOption(val ippValue: Int) {
    PORTRAIT(3),
    LANDSCAPE(4)
}

enum class ColorModeOption(val ippColorMode: String) {
    COLOR("color"),
    MONOCHROME("monochrome")
}

enum class DuplexModeOption(val ippSides: String) {
    NONE("one-sided"),
    LONG_EDGE("two-sided-long-edge"),
    SHORT_EDGE("two-sided-short-edge")
}

enum class PageRangeMode {
    ALL,
    SINGLE,
    CUSTOM
}

enum class PrintQualityOption(val ippQuality: Int) {
    DRAFT(3),
    NORMAL(4),
    HIGH(5)
}

enum class AppLanguage(val tag: String) {
    ARABIC("ar"),
    ENGLISH("en")
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class LogLevel {
    INFO,
    WARN,
    ERROR
}

enum class LogCategory {
    NSD,
    IPP,
    PRINT_FRAMEWORK,
    FILE,
    STORAGE,
    CONNECTION
}
