package com.example.ui.screens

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.model.ConnectionStatus
import com.example.domain.model.ConnectionTestResult
import com.example.domain.model.PrintPath
import com.example.domain.model.PrinterProtocol
import com.example.ui.components.CenteredPageContainer
import com.example.ui.components.ConnectionStatusBadge
import com.example.ui.components.EditorialCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionTitle
import com.example.ui.components.YaseenTopBar
import com.example.ui.i18n.appStr
import com.example.ui.i18n.connectionStatusRes
import com.example.ui.i18n.formatTimestamp
import com.example.ui.theme.LocalStatusColors
import com.example.ui.viewmodel.MainViewModel
import kotlinx.coroutines.launch

// Screen 7: Add / Edit Printer Manually
@Composable
fun AddEditPrinterScreen(
    existingPrinterId: String?,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onSaved: (String) -> Unit
) {
    val printers by viewModel.savedPrinters.collectAsStateWithLifecycle()
    val existing = remember(existingPrinterId, printers) {
        existingPrinterId?.let { id -> printers.firstOrNull { it.id == id } }
    }

    var name by remember { mutableStateOf("") }
    var host by remember { mutableStateOf("") }
    var portText by remember { mutableStateOf("631") }
    var protocol by remember { mutableStateOf(PrinterProtocol.IPP) }
    var resourcePath by remember { mutableStateOf("/ipp/print") }
    var manufacturer by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var username by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var setAsDefault by remember { mutableStateOf(false) }

    var loadedExisting by remember { mutableStateOf(false) }
    LaunchedEffect(existing) {
        if (existing != null && !loadedExisting) {
            name = existing.name
            host = existing.host
            portText = existing.port.toString()
            protocol = existing.protocol
            resourcePath = existing.resourcePath
            manufacturer = existing.manufacturer.orEmpty()
            model = existing.model.orEmpty()
            setAsDefault = existing.isDefault
            loadedExisting = true
        }
    }

    var nameError by remember { mutableStateOf<String?>(null) }
    var hostError by remember { mutableStateOf<String?>(null) }
    var portError by remember { mutableStateOf<String?>(null) }

    var isTesting by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<ConnectionTestResult?>(null) }
    val scope = rememberCoroutineScope()
    val sc = LocalStatusColors.current

    val errNameMsg = appStr(R.string.validation_name_required)
    val errHostMsg = appStr(R.string.validation_host_invalid)
    val errPortMsg = appStr(R.string.validation_port_invalid)

    fun validateInputs(requireName: Boolean): Boolean {
        var valid = true
        if (requireName && name.isBlank()) {
            nameError = errNameMsg
            valid = false
        } else {
            nameError = null
        }
        val cleanHost = host.trim()
        val hostOk = cleanHost.isNotEmpty() && !cleanHost.contains(" ") && !cleanHost.contains("/")
        if (!hostOk) {
            hostError = errHostMsg
            valid = false
        } else {
            hostError = null
        }
        val port = portText.trim().toIntOrNull()
        if (port == null || port !in 1..65535) {
            portError = errPortMsg
            valid = false
        } else {
            portError = null
        }
        return valid
    }

    Scaffold(
        topBar = {
            YaseenTopBar(
                title = if (existingPrinterId == null) {
                    appStr(R.string.add_printer_title)
                } else {
                    appStr(R.string.edit_printer_title)
                },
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
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it; nameError = null },
                            label = { Text(appStr(R.string.field_printer_name)) },
                            isError = nameError != null,
                            supportingText = nameError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_printer_name")
                        )
                        OutlinedTextField(
                            value = host,
                            onValueChange = { host = it; hostError = null },
                            label = { Text(appStr(R.string.field_host)) },
                            placeholder = { Text("192.168.1.50") },
                            isError = hostError != null,
                            supportingText = hostError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_printer_host")
                        )
                        OutlinedTextField(
                            value = portText,
                            onValueChange = { portText = it; portError = null },
                            label = { Text(appStr(R.string.field_port)) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            isError = portError != null,
                            supportingText = portError?.let { msg -> { Text(msg) } },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_printer_port")
                        )

                        Text(appStr(R.string.field_protocol), style = MaterialTheme.typography.titleSmall)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PrinterProtocol.entries.forEach { proto ->
                                FilterChip(
                                    selected = protocol == proto,
                                    onClick = {
                                        protocol = proto
                                        if (proto == PrinterProtocol.RAW_SOCKET) {
                                            portText = "9100"
                                        } else if (portText == "9100" || portText.isBlank()) {
                                            portText = "631"
                                        }
                                    },
                                    label = { Text(proto.name) },
                                    modifier = Modifier.testTag("proto_chip_${proto.name}")
                                )
                            }
                        }

                        if (protocol == PrinterProtocol.RAW_SOCKET) {
                            Text(
                                text = appStr(R.string.raw_socket_warning),
                                style = MaterialTheme.typography.bodySmall,
                                color = sc.warn
                            )
                        } else {
                            OutlinedTextField(
                                value = resourcePath,
                                onValueChange = { resourcePath = it },
                                label = { Text(appStr(R.string.field_resource_path)) },
                                placeholder = { Text("/ipp/print") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("input_resource_path")
                            )
                        }

                        OutlinedTextField(
                            value = manufacturer,
                            onValueChange = { manufacturer = it },
                            label = { Text(appStr(R.string.field_manufacturer)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = model,
                            onValueChange = { model = it },
                            label = { Text(appStr(R.string.field_model)) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (protocol != PrinterProtocol.RAW_SOCKET) {
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text(appStr(R.string.field_auth_username)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = password,
                                onValueChange = { password = it },
                                label = { Text(appStr(R.string.field_auth_password)) },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = setAsDefault,
                                onCheckedChange = { setAsDefault = it },
                                modifier = Modifier.testTag("checkbox_set_default")
                            )
                            Text(appStr(R.string.printers_set_default), style = MaterialTheme.typography.bodyMedium)
                        }
                    }

                    // Live Connection Test Section
                    OutlinedButton(
                        onClick = {
                            if (validateInputs(requireName = false)) {
                                isTesting = true
                                scope.launch {
                                    val res = viewModel.testManualConnection(
                                        host = host.trim(),
                                        port = portText.trim().toInt(),
                                        protocol = protocol,
                                        resourcePath = resourcePath,
                                        username = username.takeIf { it.isNotBlank() },
                                        password = password.takeIf { it.isNotBlank() }
                                    )
                                    testResult = res
                                    if (name.isBlank() && !res.detectedName.isNullOrBlank()) {
                                        name = res.detectedName
                                    }
                                    if (manufacturer.isBlank() && !res.detectedManufacturer.isNullOrBlank()) {
                                        manufacturer = res.detectedManufacturer
                                    }
                                    if (model.isBlank() && !res.detectedModel.isNullOrBlank()) {
                                        model = res.detectedModel
                                    }
                                    isTesting = false
                                }
                            }
                        },
                        enabled = !isTesting,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("manual_test_connection_btn")
                    ) {
                        if (isTesting) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.NetworkCheck, contentDescription = null)
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(appStr(R.string.test_connection_btn))
                    }

                    testResult?.let { res ->
                        EditorialCard(modifier = Modifier.testTag("manual_test_result_card")) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(appStr(R.string.test_result_title), style = MaterialTheme.typography.titleSmall)
                                ConnectionStatusBadge(
                                    status = res.status,
                                    text = appStr(connectionStatusRes(res.status))
                                )
                            }
                            TestStepRow(appStr(R.string.test_step_host), res.hostReachable, res.hostDetail)
                            TestStepRow(appStr(R.string.test_step_service), res.serviceResponded, res.serviceDetail)
                            TestStepRow(appStr(R.string.test_step_ready), res.printPathReady, res.readyDetail)
                        }
                    }

                    Button(
                        onClick = {
                            if (validateInputs(requireName = true)) {
                                viewModel.saveManualPrinter(
                                    existingId = existingPrinterId,
                                    name = name,
                                    host = host,
                                    port = portText.trim().toInt(),
                                    protocol = protocol,
                                    resourcePath = resourcePath,
                                    manufacturer = manufacturer,
                                    model = model,
                                    username = username,
                                    password = password,
                                    lastTestResult = testResult,
                                    setAsDefault = setAsDefault,
                                    onSaved = onSaved
                                )
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_printer_button")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(appStr(R.string.save_printer_btn))
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun TestStepRow(title: String, ok: Boolean, detail: String) {
    val sc = LocalStatusColors.current
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        Icon(
            imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (ok) sc.success else sc.warn,
            modifier = Modifier.size(18.dp).padding(top = 2.dp)
        )
        Spacer(Modifier.width(8.dp))
        Column {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(detail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// Screen 8: Printer Details Screen
@Composable
fun PrinterDetailsScreen(
    printerId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onOpenPrintSettings: () -> Unit,
    onPrintWithPrinter: () -> Unit
) {
    val printers by viewModel.savedPrinters.collectAsStateWithLifecycle()
    val testingIds by viewModel.testingPrinterIds.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val printer = printers.firstOrNull { it.id == printerId }

    Scaffold(
        topBar = {
            YaseenTopBar(
                title = printer?.name ?: appStr(R.string.printer_details_title),
                onBack = onBack,
                actions = {
                    if (printer != null) {
                        IconButton(onClick = onEdit, modifier = Modifier.testTag("details_edit_btn")) {
                            Icon(Icons.Rounded.Edit, contentDescription = appStr(R.string.edit))
                        }
                    }
                }
            )
        }
    ) { padding ->
        if (printer == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(appStr(R.string.not_available))
            }
            return@Scaffold
        }

        val isTesting = testingIds.contains(printer.id)
        val caps = remember(printer.capabilitiesJson) {
            viewModel.parseCapabilities(printer.capabilitiesJson)
        }
        val na = appStr(R.string.not_available)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                CenteredPageContainer {
                    // Info Section
                    SectionTitle(title = appStr(R.string.printer_info_section), icon = Icons.Rounded.Print)
                    EditorialCard {
                        KeyValueRow(label = appStr(R.string.field_printer_name), value = printer.name)
                        KeyValueRow(label = appStr(R.string.field_manufacturer), value = printer.manufacturer ?: na)
                        KeyValueRow(label = appStr(R.string.field_model), value = printer.model ?: na)
                        KeyValueRow(label = appStr(R.string.discover_source), value = printer.discoverySource.name)
                        KeyValueRow(label = appStr(R.string.printer_added_date), value = formatTimestamp(printer.addedAt, language))
                    }

                    // Network & Protocol
                    SectionTitle(title = appStr(R.string.printer_network_section))
                    EditorialCard {
                        KeyValueRow(label = appStr(R.string.discover_host), value = "${printer.host}:${printer.port}", monospaceValue = true)
                        KeyValueRow(label = appStr(R.string.field_protocol), value = printer.protocol.name)
                        KeyValueRow(label = appStr(R.string.field_resource_path), value = printer.resourcePath.ifBlank { na }, monospaceValue = true)
                    }

                    // Connection Status
                    SectionTitle(title = appStr(R.string.printer_connection_section))
                    EditorialCard {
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
                            OutlinedButton(
                                onClick = { viewModel.retestSavedPrinter(printer.id) },
                                enabled = !isTesting,
                                modifier = Modifier.testTag("details_refresh_caps_btn")
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text(appStr(R.string.printer_refresh_caps))
                            }
                        }
                        KeyValueRow(
                            label = appStr(R.string.printer_last_success),
                            value = formatTimestamp(printer.lastSuccessfulConnectionAt, language)
                        )
                        printer.lastStatusDetail?.let { detail ->
                            Text(
                                text = detail,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Live Queried Capabilities (NEVER fabricated!)
                    SectionTitle(title = appStr(R.string.printer_capabilities_section))
                    EditorialCard {
                        if (caps == null) {
                            Text(
                                text = appStr(R.string.printer_no_caps_yet),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            KeyValueRow(
                                label = appStr(R.string.printer_supported_formats),
                                value = caps.supportedDocumentFormats.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: na,
                                monospaceValue = true
                            )
                            KeyValueRow(
                                label = appStr(R.string.printer_supported_media),
                                value = caps.supportedPaperSizes.takeIf { it.isNotEmpty() }?.joinToString(", ")
                                    ?: caps.supportedMediaRaw.take(6).takeIf { it.isNotEmpty() }?.joinToString(", ")
                                    ?: na
                            )
                            KeyValueRow(
                                label = appStr(R.string.printer_color_support),
                                value = when (caps.supportsColor) {
                                    true -> appStr(R.string.yes)
                                    false -> appStr(R.string.no)
                                    null -> na
                                }
                            )
                            KeyValueRow(
                                label = appStr(R.string.printer_duplex_support),
                                value = caps.supportedSides.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: na
                            )
                            KeyValueRow(
                                label = appStr(R.string.printer_trays_support),
                                value = caps.supportedTrays.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: na
                            )
                            KeyValueRow(
                                label = appStr(R.string.printer_hardware_state),
                                value = caps.printerStateReasons.takeIf { it.isNotEmpty() }?.joinToString(", ") ?: na
                            )
                            val markersText = if (caps.markerNames.isNotEmpty()) {
                                caps.markerNames.mapIndexed { idx, mName ->
                                    val lvl = caps.markerLevels.getOrNull(idx)
                                    if (lvl != null && lvl >= 0) "$mName ($lvl%)" else mName
                                }.joinToString(", ")
                            } else {
                                na
                            }
                            KeyValueRow(label = appStr(R.string.printer_markers), value = markersText)
                        }
                    }

                    // Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (!printer.isDefault) {
                            OutlinedButton(
                                onClick = { viewModel.setDefaultPrinter(printer.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Star, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(appStr(R.string.printers_set_default))
                            }
                        }
                        FilledTonalButton(
                            onClick = onOpenPrintSettings,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(appStr(R.string.files_print_settings))
                        }
                    }

                    if (printer.protocol != PrinterProtocol.RAW_SOCKET) {
                        Button(
                            onClick = {
                                viewModel.selectPrintPath(PrintPath.DIRECT_IPP)
                                viewModel.selectTargetPrinter(printer.id)
                                onPrintWithPrinter()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("details_print_with_printer_btn")
                        ) {
                            Icon(Icons.Rounded.Print, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(appStr(R.string.printer_print_with_this))
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}
