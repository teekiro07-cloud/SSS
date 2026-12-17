package com.example.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.BookmarkAdded
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.db.SavedPrinterEntity
import com.example.data.network.nsd.DiscoveryState
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.PrinterProtocol
import com.example.ui.components.CenteredPageContainer
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.ConnectionStatusBadge
import com.example.ui.components.EditorialCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.StatusPill
import com.example.ui.components.YaseenTopBar
import com.example.ui.i18n.appStr
import com.example.ui.i18n.connectionStatusRes
import com.example.ui.i18n.formatTimestamp
import com.example.ui.theme.LocalStatusColors
import com.example.ui.viewmodel.MainViewModel

// Screen 5: Discover Printers Screen (Real NSD)
@Composable
fun DiscoverPrintersScreen(
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onNavigateAddManual: () -> Unit,
    onSavedToPrinters: (String) -> Unit
) {
    val snapshot by viewModel.discoverySnapshot.collectAsStateWithLifecycle()
    val savedPrinters by viewModel.savedPrinters.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val sc = LocalStatusColors.current

    DisposableEffect(Unit) {
        onDispose {
            viewModel.stopDiscovery()
        }
    }

    Scaffold(
        topBar = {
            YaseenTopBar(
                title = appStr(R.string.discover_title),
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
                    EditorialCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                        Text(
                            text = appStr(R.string.discover_note_banner),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    EditorialCard {
                        val statusText = when (snapshot.state) {
                            DiscoveryState.IDLE -> appStr(R.string.discover_status_idle)
                            DiscoveryState.SEARCHING -> appStr(R.string.discover_status_searching)
                            DiscoveryState.FINISHED_WITH_RESULTS ->
                                appStr(R.string.discover_status_found, snapshot.services.size)
                            DiscoveryState.FINISHED_EMPTY -> appStr(R.string.discover_status_empty)
                            DiscoveryState.NO_NETWORK -> appStr(R.string.discover_status_no_network)
                            DiscoveryState.FAILED ->
                                appStr(R.string.discover_status_failed, snapshot.errorDetail ?: "")
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (snapshot.state == DiscoveryState.NO_NETWORK) {
                                    Icons.Rounded.WifiOff
                                } else {
                                    Icons.Rounded.Radar
                                },
                                contentDescription = null,
                                tint = if (snapshot.state == DiscoveryState.NO_NETWORK || snapshot.state == DiscoveryState.FAILED) {
                                    sc.error
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.bodyMedium,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (snapshot.state == DiscoveryState.SEARCHING) {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (snapshot.state == DiscoveryState.SEARCHING) {
                                FilledTonalButton(
                                    onClick = { viewModel.stopDiscovery() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("discover_stop_btn")
                                ) {
                                    Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(appStr(R.string.discover_stop))
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.startDiscovery() },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("discover_start_btn")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (snapshot.state == DiscoveryState.IDLE) {
                                            appStr(R.string.discover_start)
                                        } else {
                                            appStr(R.string.discover_rescan)
                                        }
                                    )
                                }
                            }
                            OutlinedButton(
                                onClick = onNavigateAddManual,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("discover_manual_add_btn")
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(appStr(R.string.printers_add_manual))
                            }
                        }
                    }
                }
            }

            items(snapshot.services, key = { it.serviceKey }) { service ->
                val targetHost = service.ipAddress ?: service.hostName ?: ""
                val alreadySaved = savedPrinters.any {
                    it.host.equals(targetHost, ignoreCase = true) && it.port == service.port
                }

                CenteredPageContainer(modifier = Modifier.padding(top = 10.dp)) {
                    EditorialCard(modifier = Modifier.testTag("discovered_service_${service.serviceKey}")) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = service.serviceName,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${service.protocol.name} • ${service.serviceType}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (alreadySaved) {
                                StatusPill(
                                    text = appStr(R.string.discover_saved_badge),
                                    containerColor = sc.successBg,
                                    contentColor = sc.success
                                )
                            }
                        }

                        KeyValueRow(
                            label = appStr(R.string.discover_printer_name),
                            value = service.printerName ?: appStr(R.string.not_available)
                        )
                        KeyValueRow(
                            label = appStr(R.string.discover_host),
                            value = service.hostName ?: appStr(R.string.not_available),
                            monospaceValue = true
                        )
                        KeyValueRow(
                            label = appStr(R.string.discover_ip),
                            value = service.ipAddress ?: appStr(R.string.not_available),
                            monospaceValue = true
                        )
                        KeyValueRow(
                            label = appStr(R.string.discover_port),
                            value = service.port.toString(),
                            monospaceValue = true
                        )
                        KeyValueRow(
                            label = appStr(R.string.discover_time),
                            value = formatTimestamp(service.discoveredAt, language)
                        )
                        KeyValueRow(
                            label = appStr(R.string.discover_source),
                            value = "DNS-SD / NSD"
                        )

                        if (service.protocol == PrinterProtocol.RAW_SOCKET) {
                            Text(
                                text = appStr(R.string.discover_raw_unsupported_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = sc.warn
                            )
                        }

                        service.testResult?.let { res ->
                            ConnectionStatusBadge(
                                status = res.status,
                                text = appStr(connectionStatusRes(res.status))
                            )
                            Text(
                                text = res.readyDetail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { viewModel.testDiscoveredService(service) },
                                enabled = !service.isTesting,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("test_discovered_${service.serviceKey}")
                            ) {
                                if (service.isTesting) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.NetworkCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(appStr(R.string.discover_test_connection))
                            }
                            Button(
                                onClick = {
                                    viewModel.saveDiscoveredPrinter(service) { saved ->
                                        onSavedToPrinters(saved.id)
                                    }
                                },
                                enabled = !alreadySaved,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("save_discovered_${service.serviceKey}")
                            ) {
                                Icon(Icons.Rounded.BookmarkAdded, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(appStr(R.string.discover_save_printer))
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

// Screen 6: Saved Printers Screen
@Composable
fun SavedPrintersScreen(
    viewModel: MainViewModel,
    onNavigateDiscover: () -> Unit,
    onNavigateAddManual: () -> Unit,
    onNavigateEditPrinter: (String) -> Unit,
    onNavigatePrinterDetails: (String) -> Unit
) {
    val printers by viewModel.savedPrinters.collectAsStateWithLifecycle()
    val testingIds by viewModel.testingPrinterIds.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    var deleteCandidate by remember { mutableStateOf<SavedPrinterEntity?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            CenteredPageContainer {
                Text(
                    text = appStr(R.string.printers_title),
                    style = MaterialTheme.typography.headlineSmall
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onNavigateDiscover,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("printers_discover_btn")
                    ) {
                        Icon(Icons.Rounded.Radar, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(appStr(R.string.printers_discover))
                    }
                    FilledTonalButton(
                        onClick = onNavigateAddManual,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("printers_add_manual_btn")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(appStr(R.string.printers_add_manual))
                    }
                }

                if (printers.isEmpty()) {
                    EditorialCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_studio_empty_state),
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                            Text(appStr(R.string.printers_empty_title), style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = appStr(R.string.printers_empty_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        items(printers, key = { it.id }) { printer ->
            val isTesting = testingIds.contains(printer.id)
            CenteredPageContainer(modifier = Modifier.padding(top = 10.dp)) {
                EditorialCard(
                    onClick = { onNavigatePrinterDetails(printer.id) },
                    modifier = Modifier.testTag("saved_printer_card_${printer.id}")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = printer.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${printer.protocol.name} • ${printer.host}:${printer.port}${printer.resourcePath}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (printer.isDefault) {
                            StatusPill(
                                text = appStr(R.string.printers_default_badge),
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ConnectionStatusBadge(
                            status = if (isTesting) ConnectionStatus.TESTING else printer.lastConnectionStatus,
                            text = if (isTesting) {
                                appStr(R.string.conn_testing)
                            } else {
                                appStr(connectionStatusRes(printer.lastConnectionStatus))
                            }
                        )
                        Text(
                            text = if (printer.lastVerifiedAt != null) {
                                appStr(R.string.printers_last_verified, formatTimestamp(printer.lastVerifiedAt, language))
                            } else {
                                appStr(R.string.printers_never_tested)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.retestSavedPrinter(printer.id) },
                            enabled = !isTesting,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("retest_printer_${printer.id}")
                        ) {
                            Text(appStr(R.string.printers_retest), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (!printer.isDefault) {
                            IconButton(
                                onClick = { viewModel.setDefaultPrinter(printer.id) },
                                modifier = Modifier.testTag("set_default_${printer.id}")
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = appStr(R.string.printers_set_default))
                            }
                        }
                        IconButton(
                            onClick = { onNavigatePrinterDetails(printer.id) },
                            modifier = Modifier.testTag("details_printer_${printer.id}")
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = appStr(R.string.printers_details))
                        }
                        IconButton(
                            onClick = { onNavigateEditPrinter(printer.id) },
                            modifier = Modifier.testTag("edit_printer_${printer.id}")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = appStr(R.string.edit))
                        }
                        IconButton(
                            onClick = { deleteCandidate = printer },
                            modifier = Modifier.testTag("delete_printer_${printer.id}")
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = appStr(R.string.delete))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    deleteCandidate?.let { candidate ->
        ConfirmActionDialog(
            title = appStr(R.string.printers_delete_confirm_title),
            message = appStr(R.string.printers_delete_confirm_msg, candidate.name),
            confirmLabel = appStr(R.string.delete),
            isDestructive = true,
            onConfirm = {
                viewModel.deletePrinter(candidate.id)
                deleteCandidate = null
            },
            onDismiss = { deleteCandidate = null }
        )
    }
}
