package com.example.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddCircleOutline
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.ui.components.CenteredPageContainer
import com.example.ui.components.ConnectionStatusBadge
import com.example.ui.components.EditorialCard
import com.example.ui.components.JobStatusBadge
import com.example.ui.components.SectionTitle
import com.example.ui.components.StatusPill
import com.example.ui.i18n.appStr
import com.example.ui.i18n.connectionStatusRes
import com.example.ui.i18n.formatTimestamp
import com.example.ui.i18n.jobStatusRes
import com.example.ui.theme.LocalStatusColors
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.delay

// Screen 1: Splash Screen
@Composable
fun SplashScreen(
    onFinished: () -> Unit
) {
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        alpha.animateTo(1f, animationSpec = tween(350))
        delay(650)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.primary,
                        MaterialTheme.colorScheme.primaryContainer
                    )
                )
            )
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.alpha(alpha.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 6.dp,
                modifier = Modifier.size(104.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_launcher_foreground),
                    contentDescription = appStr(R.string.app_name),
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = appStr(R.string.app_full_title),
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onPrimary
            )
            Text(
                text = appStr(R.string.app_subtitle_en),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
            )
            Text(
                text = appStr(R.string.splash_tagline),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f)
            )
        }
    }
}

// Screen 2: Home Dashboard
@Composable
fun HomeScreen(
    viewModel: MainViewModel,
    onNavigateDiscover: () -> Unit,
    onNavigateFiles: () -> Unit,
    onNavigateSavedPrinters: () -> Unit,
    onNavigateAddPrinter: () -> Unit,
    onNavigateHistory: () -> Unit,
    onNavigateSettings: () -> Unit,
    onNavigateDiagnostics: () -> Unit,
    onNavigatePrinterDetails: (String) -> Unit,
    onNavigateJobTracking: (String) -> Unit
) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val readiness by viewModel.systemReadiness.collectAsStateWithLifecycle()
    val printerCount by viewModel.printerCount.collectAsStateWithLifecycle()
    val jobCount by viewModel.jobCount.collectAsStateWithLifecycle()
    val defaultPrinter by viewModel.defaultPrinter.collectAsStateWithLifecycle()
    val recentJobs by viewModel.recentJobs.collectAsStateWithLifecycle()
    val testingIds by viewModel.testingPrinterIds.collectAsStateWithLifecycle()
    val sc = LocalStatusColors.current

    LaunchedEffect(Unit) {
        viewModel.refreshSystemReadiness()
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            CenteredPageContainer {
                // Header Brand Banner
                EditorialCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = appStr(R.string.app_full_title),
                                style = MaterialTheme.typography.headlineSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = appStr(R.string.app_subtitle_en),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    viewModel.setLanguage(
                                        if (language == AppLanguage.ARABIC) AppLanguage.ENGLISH else AppLanguage.ARABIC
                                    )
                                },
                                modifier = Modifier.testTag("home_toggle_language_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = appStr(R.string.settings_language),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = onNavigateDiagnostics,
                                modifier = Modifier.testTag("home_diagnostics_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Build,
                                    contentDescription = appStr(R.string.shortcut_diagnostics),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusPill(
                            text = appStr(R.string.home_offline_badge),
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Live System & Print Service Readiness
                EditorialCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SectionTitle(
                            title = appStr(R.string.home_system_status_title),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = { viewModel.refreshSystemReadiness() },
                            modifier = Modifier.testTag("home_refresh_readiness_button")
                        ) {
                            Text(appStr(R.string.refresh))
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = if (readiness.printFrameworkAvailable) {
                                Icons.Rounded.CheckCircle
                            } else {
                                Icons.Rounded.WarningAmber
                            },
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
                            imageVector = if (readiness.localNetworkConnected) {
                                Icons.Rounded.Wifi
                            } else {
                                Icons.Rounded.WifiOff
                            },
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
                }

                // Counts Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    EditorialCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_printers_count_card"),
                        onClick = onNavigateSavedPrinters
                    ) {
                        Text(
                            text = printerCount.toString(),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = appStr(R.string.home_saved_printers_count),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    EditorialCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_jobs_count_card"),
                        onClick = onNavigateHistory
                    ) {
                        Text(
                            text = jobCount.toString(),
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        Text(
                            text = appStr(R.string.home_print_jobs_count),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Default Printer Card (NEVER fabricated!)
                SectionTitle(title = appStr(R.string.home_default_printer), icon = Icons.Rounded.Print)
                val defPrinter = defaultPrinter
                if (defPrinter == null) {
                    EditorialCard {
                        Text(
                            text = appStr(R.string.home_no_default_printer),
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = appStr(R.string.home_no_default_printer_hint),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = onNavigateDiscover,
                                modifier = Modifier.testTag("home_empty_discover_btn")
                            ) {
                                Text(appStr(R.string.shortcut_discover))
                            }
                            OutlinedButton(
                                onClick = onNavigateAddPrinter,
                                modifier = Modifier.testTag("home_empty_add_btn")
                            ) {
                                Text(appStr(R.string.shortcut_add_printer))
                            }
                        }
                    }
                } else {
                    val isTesting = testingIds.contains(defPrinter.id)
                    EditorialCard(
                        onClick = { onNavigatePrinterDetails(defPrinter.id) },
                        modifier = Modifier.testTag("home_default_printer_card")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = defPrinter.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${defPrinter.protocol.name} • ${defPrinter.host}:${defPrinter.port}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            ConnectionStatusBadge(
                                status = if (isTesting) com.example.domain.model.ConnectionStatus.TESTING else defPrinter.lastConnectionStatus,
                                text = if (isTesting) {
                                    appStr(R.string.conn_testing)
                                } else {
                                    appStr(connectionStatusRes(defPrinter.lastConnectionStatus))
                                }
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (defPrinter.lastVerifiedAt != null) {
                                    appStr(R.string.printers_last_verified, formatTimestamp(defPrinter.lastVerifiedAt, language))
                                } else {
                                    appStr(R.string.printers_never_tested)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TextButton(
                                onClick = { viewModel.retestSavedPrinter(defPrinter.id) },
                                enabled = !isTesting,
                                modifier = Modifier.testTag("home_test_default_printer_btn")
                            ) {
                                Text(appStr(R.string.home_test_now))
                            }
                        }
                    }
                }

                // Shortcuts Grid (6 main shortcuts per SRS Section 5)
                SectionTitle(title = appStr(R.string.home_shortcuts))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ShortcutTile(
                            title = appStr(R.string.shortcut_files_print),
                            icon = Icons.Rounded.Description,
                            tag = "shortcut_files",
                            onClick = onNavigateFiles,
                            modifier = Modifier.weight(1f)
                        )
                        ShortcutTile(
                            title = appStr(R.string.shortcut_discover),
                            icon = Icons.Rounded.Radar,
                            tag = "shortcut_discover",
                            onClick = onNavigateDiscover,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ShortcutTile(
                            title = appStr(R.string.shortcut_saved_printers),
                            icon = Icons.Rounded.Print,
                            tag = "shortcut_printers",
                            onClick = onNavigateSavedPrinters,
                            modifier = Modifier.weight(1f)
                        )
                        ShortcutTile(
                            title = appStr(R.string.shortcut_add_printer),
                            icon = Icons.Rounded.AddCircleOutline,
                            tag = "shortcut_add_printer",
                            onClick = onNavigateAddPrinter,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ShortcutTile(
                            title = appStr(R.string.shortcut_history),
                            icon = Icons.Rounded.History,
                            tag = "shortcut_history",
                            onClick = onNavigateHistory,
                            modifier = Modifier.weight(1f)
                        )
                        ShortcutTile(
                            title = appStr(R.string.shortcut_settings),
                            icon = Icons.Rounded.Settings,
                            tag = "shortcut_settings",
                            onClick = onNavigateSettings,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                // Recent Print Jobs
                SectionTitle(title = appStr(R.string.home_recent_jobs), icon = Icons.Rounded.History)
                if (recentJobs.isEmpty()) {
                    EditorialCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_studio_empty_state),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(72.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Text(
                                text = appStr(R.string.home_no_recent_jobs),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                } else {
                    recentJobs.forEach { job ->
                        EditorialCard(
                            onClick = { onNavigateJobTracking(job.id) },
                            modifier = Modifier.testTag("home_recent_job_${job.id}")
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = job.fileName,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${job.printerName} • ${formatTimestamp(job.createdAt, language)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(8.dp))
                                JobStatusBadge(
                                    status = job.status,
                                    text = appStr(jobStatusRes(job.status))
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ShortcutTile(
    title: String,
    icon: ImageVector,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    EditorialCard(
        onClick = onClick,
        modifier = modifier.testTag(tag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
