package com.example.ui.navigation

object Routes {
    const val SPLASH = "splash"
    const val HOME = "home"
    const val FILES = "files"
    const val PREVIEW = "preview/{docId}"
    const val DISCOVER = "discover"
    const val PRINTERS = "printers"
    const val ADD_PRINTER = "add_printer?printerId={printerId}"
    const val PRINTER_DETAILS = "printer_details/{printerId}"
    const val PRINT_SETTINGS = "print_settings?printerId={printerId}"
    const val JOB_TRACKING = "job_tracking/{jobId}"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val STORAGE = "storage"
    const val ABOUT = "about"
    const val DIAGNOSTICS = "diagnostics"

    fun preview(docId: String): String = "preview/$docId"
    fun addPrinter(printerId: String? = null): String =
        if (printerId.isNullOrBlank()) "add_printer" else "add_printer?printerId=$printerId"
    fun printerDetails(printerId: String): String = "printer_details/$printerId"
    fun printSettings(printerId: String? = null): String =
        if (printerId.isNullOrBlank()) "print_settings" else "print_settings?printerId=$printerId"
    fun jobTracking(jobId: String): String = "job_tracking/$jobId"
}
