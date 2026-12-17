package com.example.ui.i18n

import android.content.Context
import android.content.res.Configuration
import android.content.res.Resources
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.PrintJobStatus
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

val LocalAppResources = staticCompositionLocalOf<Resources> {
    error("LocalAppResources not provided")
}

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ARABIC }

fun Context.resourcesForLanguage(language: AppLanguage): Resources {
    val locale = Locale(language.tag)
    val config = Configuration(resources.configuration)
    config.setLocale(locale)
    config.setLayoutDirection(locale)
    return createConfigurationContext(config).resources
}

@Composable
fun appStr(@StringRes resId: Int, vararg args: Any): String {
    val res = LocalAppResources.current
    return if (args.isEmpty()) res.getString(resId) else res.getString(resId, *args)
}

fun formatBytes(bytes: Long): String {
    if (bytes < 1024L) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.1f KB", kb)
    val mb = kb / 1024.0
    return String.format(Locale.US, "%.2f MB", mb)
}

fun formatTimestamp(millis: Long?, language: AppLanguage): String {
    if (millis == null || millis <= 0L) return "—"
    val locale = Locale(language.tag)
    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", locale)
    return sdf.format(Date(millis))
}

@StringRes
fun connectionStatusRes(status: ConnectionStatus): Int = when (status) {
    ConnectionStatus.NOT_TESTED -> R.string.conn_not_tested
    ConnectionStatus.TESTING -> R.string.conn_testing
    ConnectionStatus.SERVICE_VERIFIED -> R.string.conn_service_verified
    ConnectionStatus.HOST_REACHABLE_ONLY -> R.string.conn_host_only
    ConnectionStatus.UNREACHABLE -> R.string.conn_unreachable
    ConnectionStatus.TIMEOUT -> R.string.conn_timeout
    ConnectionStatus.PROTOCOL_UNSUPPORTED -> R.string.conn_protocol_unsupported
    ConnectionStatus.AUTH_REQUIRED -> R.string.conn_auth_required
}

@StringRes
fun jobStatusRes(status: PrintJobStatus): Int = when (status) {
    PrintJobStatus.CREATED -> R.string.job_status_created
    PrintJobStatus.PENDING -> R.string.job_status_pending
    PrintJobStatus.SENDING -> R.string.job_status_sending
    PrintJobStatus.ACCEPTED -> R.string.job_status_accepted
    PrintJobStatus.PROCESSING -> R.string.job_status_processing
    PrintJobStatus.COMPLETED -> R.string.job_status_completed
    PrintJobStatus.FAILED -> R.string.job_status_failed
    PrintJobStatus.CANCELLED -> R.string.job_status_cancelled
    PrintJobStatus.UNKNOWN -> R.string.job_status_unknown
}
