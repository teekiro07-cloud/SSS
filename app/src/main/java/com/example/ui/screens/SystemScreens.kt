package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.domain.model.LogLevel
import com.example.domain.model.ThemeMode
import com.example.ui.components.CenteredPageContainer
import com.example.ui.components.EditorialCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionTitle
import com.example.ui.components.StatusPill
import com.example.ui.components.YaseenTopBar
import com.example.ui.i18n.appStr
import com.example.ui.i18n.formatBytes
import com.example.ui.i18n.formatTimestamp
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalStatusColors
import com.example.ui.viewmodel.MainViewModel

// Screen 12: General Settings Screen
@Composable
fun GeneralSettingsScreen(
    viewModel: MainViewModel,
    onNavigatePrintDefaults: () -> Unit,
    onNavigateStorageBackup: () -> Unit,
    onNavigateHelpDiagnostics: () -> Unit,
    onNavigateAbout: () -> Unit
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            CenteredPageContainer {
                Text(
                    text = appStr(R.string.settings_title),
                    style = MaterialTheme.typography.headlineSmall
                )

                // Language Switcher (Instant RTL/LTR)
                SectionTitle(title = appStr(R.string.settings_language), icon = Icons.Rounded.Language)
                EditorialCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = language == AppLanguage.ARABIC,
                            onClick = { viewModel.setLanguage(AppLanguage.ARABIC) },
                            label = { Text(appStr(R.string.lang_arabic)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_lang_arabic")
                        )
                        FilterChip(
                            selected = language == AppLanguage.ENGLISH,
                            onClick = { viewModel.setLanguage(AppLanguage.ENGLISH) },
                            label = { Text(appStr(R.string.lang_english)) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_lang_english")
                        )
                    }
                }

                // Theme Switcher
                SectionTitle(title = appStr(R.string.settings_theme), icon = Icons.Rounded.DarkMode)
                EditorialCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = themeMode == ThemeMode.SYSTEM,
                            onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) },
                            label = { Text(appStr(R.string.theme_system)) },
                            modifier = Modifier.testTag("theme_system_chip")
                        )
                        FilterChip(
                            selected = themeMode == ThemeMode.LIGHT,
                            onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) },
                            label = { Text(appStr(R.string.theme_light)) },
                            modifier = Modifier.testTag("theme_light_chip")
                        )
                        FilterChip(
                            selected = themeMode == ThemeMode.DARK,
                            onClick = { viewModel.setThemeMode(ThemeMode.DARK) },
                            label = { Text(appStr(R.string.theme_dark)) },
                            modifier = Modifier.testTag("theme_dark_chip")
                        )
                    }
                }

                // Navigation Links
                SettingsNavRow(
                    title = appStr(R.string.settings_print_defaults),
                    icon = Icons.Rounded.Tune,
                    tag = "settings_nav_print_defaults",
                    onClick = onNavigatePrintDefaults
                )
                SettingsNavRow(
                    title = appStr(R.string.settings_storage_backup),
                    icon = Icons.Rounded.Storage,
                    tag = "settings_nav_storage",
                    onClick = onNavigateStorageBackup
                )
                SettingsNavRow(
                    title = appStr(R.string.settings_help_diagnostics),
                    icon = Icons.Rounded.Build,
                    tag = "settings_nav_diagnostics",
                    onClick = onNavigateHelpDiagnostics
                )
                SettingsNavRow(
                    title = appStr(R.string.settings_about),
                    icon = Icons.Rounded.Info,
                    tag = "settings_nav_about",
                    onClick = onNavigateAbout
                )
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tag: String,
    onClick: () -> Unit
) {
    EditorialCard(onClick = onClick, modifier = Modifier.testTag(tag)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(12.dp))
                Text(title, style = MaterialTheme.typography.titleSmall)
            }
            Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = null)
        }
    }
}

// Screen 13: Storage & Local Backup Screen
@Composable
fun StorageBackupScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val stats by viewModel.storageStats.collectAsStateWithLifecycle()
    val printerCount by viewModel.printerCount.collectAsStateWithLifecycle()
    val jobCount by viewModel.jobCount.collectAsStateWithLifecycle()
    val sc = LocalStatusColors.current

    var statusBanner by remember { mutableStateOf<Pair<String, Boolean>?>(null) }

    val exportSuccessMsg = appStr(R.string.storage_export_success)
    val cacheClearedMsg = appStr(R.string.storage_cache_cleared)
    val saveErrorMsg = appStr(R.string.err_save_data)
    val res = com.example.ui.i18n.LocalAppResources.current

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            viewModel.exportBackup(uri) { result ->
                statusBanner = result.fold(
                    onSuccess = { exportSuccessMsg to true },
                    onFailure = { (it.message ?: saveErrorMsg) to false }
                )
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.restoreBackup(uri) { result ->
                statusBanner = result.fold(
                    onSuccess = { summary ->
                        res.getString(
                            R.string.storage_restore_success,
                            summary.restoredPrinters,
                            summary.restoredJobs
                        ) to true
                    },
                    onFailure = { (it.message ?: saveErrorMsg) to false }
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshStorageStats()
    }

    Scaffold(
        topBar = {
            YaseenTopBar(
                title = appStr(R.string.storage_title),
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                CenteredPageContainer {
                    statusBanner?.let { (msg, ok) ->
                        StatusPill(
                            text = msg,
                            containerColor = if (ok) sc.successBg else sc.errorBg,
                            contentColor = if (ok) sc.success else sc.error
                        )
                    }

                    SectionTitle(title = appStr(R.string.storage_usage_section), icon = Icons.Rounded.Storage)
                    EditorialCard {
                        KeyValueRow(label = appStr(R.string.storage_temp_cache), value = formatBytes(stats.tempCacheBytes))
                        KeyValueRow(label = appStr(R.string.storage_db_size), value = formatBytes(stats.databaseBytes))
                        KeyValueRow(label = appStr(R.string.home_saved_printers_count), value = printerCount.toString())
                        KeyValueRow(label = appStr(R.string.home_print_jobs_count), value = jobCount.toString())

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    viewModel.clearTempCache {
                                        statusBanner = cacheClearedMsg to true
                                    }
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("storage_clear_cache_btn")
                            ) {
                                Icon(Icons.Rounded.CleaningServices, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(appStr(R.string.storage_clear_cache))
                            }
                            OutlinedButton(
                                onClick = { viewModel.clearDiagnosticLogs() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("storage_clear_logs_btn")
                            ) {
                                Text(appStr(R.string.storage_clear_logs))
                            }
                        }
                    }

                    SectionTitle(title = appStr(R.string.storage_backup_section), icon = Icons.Rounded.Backup)
                    EditorialCard {
                        Text(
                            text = appStr(R.string.storage_backup_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { exportLauncher.launch("yaseen_print_backup.json") },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("storage_export_backup_btn")
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(appStr(R.string.storage_export_btn))
                            }
                            FilledTonalButton(
                                onClick = { restoreLauncher.launch(arrayOf("application/json")) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("storage_restore_backup_btn")
                            ) {
                                Icon(Icons.Rounded.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(appStr(R.string.storage_restore_btn))
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

// Screen 14: About App Screen
@Composable
fun AboutScreen(onBack: () -> Unit) {
    Scaffold(
        topBar = {
            YaseenTopBar(
                title = appStr(R.string.about_title),
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                CenteredPageContainer {
                    EditorialCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.size(64.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.img_launcher_foreground),
                                    contentDescription = appStr(R.string.app_name),
                                    contentScale = ContentScale.Crop
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column {
                                Text(appStr(R.string.app_full_title), style = MaterialTheme.typography.titleLarge)
                                Text(appStr(R.string.app_subtitle_en), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    appStr(R.string.about_version),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    SectionTitle(title = appStr(R.string.about_privacy_title), icon = Icons.Rounded.Security)
                    EditorialCard {
                        Text(
                            text = appStr(R.string.about_privacy_body),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    SectionTitle(title = appStr(R.string.about_protocols_title), icon = Icons.Rounded.Print)
                    EditorialCard {
                        Text(
                            text = appStr(R.string.about_protocols_supported),
                            style = MaterialTheme.typography.bodyMedium
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = appStr(R.string.about_protocols_unsupported),
                            style = MaterialTheme.typography.bodyMedium,
                            color = LocalStatusColors.current.warn
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

// Screen 15: Help & Diagnostics Screen
@Composable
fun DiagnosticsScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val readiness by viewModel.systemReadiness.collectAsStateWithLifecycle()
    val logs by viewModel.recentLogs.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val sc = LocalStatusColors.current

    var exportMsg by remember { mutableStateOf<String?>(null) }
    val exportReportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            viewModel.exportDiagnosticsReport(uri) { res ->
                exportMsg = if (res.isSuccess) "OK" else res.exceptionOrNull()?.message
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshSystemReadiness()
    }

    Scaffold(
        topBar = {
            YaseenTopBar(
                title = appStr(R.string.diagnostics_title),
                onBack = onBack
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                CenteredPageContainer {
                    SectionTitle(title = appStr(R.string.diagnostics_live_checks), icon = Icons.Rounded.Build)
                    EditorialCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (readiness.printFrameworkAvailable) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = if (readiness.printFrameworkAvailable) sc.success else sc.error,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (readiness.printFrameworkAvailable) {
                                    appStr(R.string.home_print_framework_ready)
                                } else {
                                    appStr(R.string.home_print_framework_unavailable)
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (readiness.localNetworkConnected) Icons.Rounded.Wifi else Icons.Rounded.WifiOff,
                                contentDescription = null,
                                tint = if (readiness.localNetworkConnected) sc.info else sc.warn,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (readiness.localNetworkConnected) {
                                    appStr(R.string.home_wifi_connected)
                                } else {
                                    appStr(R.string.home_wifi_disconnected)
                                },
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                        OutlinedButton(
                            onClick = { exportReportLauncher.launch("yaseen_diagnostics_report.txt") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("diagnostics_export_btn")
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(appStr(R.string.diagnostics_export_logs))
                        }
                        if (exportMsg != null) {
                            Text(
                                text = exportMsg!!,
                                style = MaterialTheme.typography.labelSmall,
                                color = sc.info
                            )
                        }
                    }

                    // Target Printer UTAX TA 2506ci Guide (Section 18)
                    SectionTitle(title = appStr(R.string.diagnostics_utax_title), icon = Icons.Rounded.Print)
                    EditorialCard {
                        Text(
                            text = appStr(R.string.diagnostics_utax_body),
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }

                    SectionTitle(title = appStr(R.string.diagnostics_logs_title, logs.size))
                    if (logs.isEmpty()) {
                        EditorialCard {
                            Text(
                                text = appStr(R.string.diagnostics_no_logs),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(logs, key = { it.id }) { log ->
                CenteredPageContainer(modifier = Modifier.padding(top = 8.dp)) {
                    EditorialCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(
                                text = "${log.level.name} • ${log.category.name}",
                                containerColor = when (log.level) {
                                    LogLevel.ERROR -> sc.errorBg
                                    LogLevel.WARN -> sc.warnBg
                                    LogLevel.INFO -> sc.infoBg
                                },
                                contentColor = when (log.level) {
                                    LogLevel.ERROR -> sc.error
                                    LogLevel.WARN -> sc.warn
                                    LogLevel.INFO -> sc.info
                                }
                            )
                            Text(
                                text = formatTimestamp(log.timestamp, language),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = log.message,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium
                        )
                        if (!log.technicalDetails.isNullOrBlank()) {
                            Text(
                                text = log.technicalDetails,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}
