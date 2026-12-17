package com.example.ui.screens

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.local.db.PrintJobEntity
import com.example.domain.model.ColorModeOption
import com.example.domain.model.DuplexModeOption
import com.example.domain.model.PageOrientationOption
import com.example.domain.model.PageRangeMode
import com.example.domain.model.PaperSizeOption
import com.example.domain.model.PrintJobStatus
import com.example.domain.model.PrintQualityOption
import com.example.domain.model.PrintSettings
import com.example.domain.print.PageRangeParser
import com.example.domain.print.PageRangeResult
import com.example.ui.components.CenteredPageContainer
import com.example.ui.components.ConfirmActionDialog
import com.example.ui.components.EditorialCard
import com.example.ui.components.JobStatusBadge
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionTitle
import com.example.ui.components.YaseenTopBar
import com.example.ui.i18n.appStr
import com.example.ui.i18n.formatBytes
import com.example.ui.i18n.formatTimestamp
import com.example.ui.i18n.jobStatusRes
import com.example.ui.theme.LocalStatusColors
import com.example.ui.viewmodel.MainViewModel

// Screen 9: Print Settings Screen
@Composable
fun PrintSettingsScreen(
    printerId: String?,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val printers by viewModel.savedPrinters.collectAsStateWithLifecycle()
    val globalDefaults by viewModel.globalPrintSettings.collectAsStateWithLifecycle()
    val activeDocs by viewModel.selectedDocuments.collectAsStateWithLifecycle()

    val printer = remember(printerId, printers) {
        printerId?.let { id -> printers.firstOrNull { it.id == id } }
    }
    val caps = remember(printer) {
        printer?.let { viewModel.parseCapabilities(it.capabilitiesJson) }
    }

    var draft by remember { mutableStateOf(globalDefaults) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(printer, globalDefaults) {
        if (!initialized) {
            val custom = viewModel.parsePrinterSettings(printer?.customSettingsJson)
            draft = custom ?: globalDefaults
            initialized = true
        }
    }

    val primaryPdf = activeDocs.firstOrNull { it.isValid && it.isPdf }
    val pageRangeError = remember(draft, primaryPdf) {
        if (primaryPdf != null && (primaryPdf.pageCount ?: 0) > 0) {
            val res = PageRangeParser.resolvePages(
                mode = draft.pageRangeMode,
                singlePage = draft.singlePageNumber,
                customRangeText = draft.customPageRangeText,
                totalPages = primaryPdf.pageCount!!
            )
            (res as? PageRangeResult.Invalid)?.reason
        } else null
    }

    val maxCopies = caps?.maxCopies ?: 99
    val minCopies = caps?.minCopies ?: 1

    Scaffold(
        topBar = {
            YaseenTopBar(
                title = appStr(R.string.print_settings_title),
                onBack = onBack,
                actions = {
                    IconButton(
                        onClick = {
                            viewModel.resetPrintSettings(printerId)
                            draft = PrintSettings()
                        },
                        modifier = Modifier.testTag("print_settings_reset_btn")
                    ) {
                        Icon(Icons.Rounded.RestartAlt, contentDescription = appStr(R.string.setting_reset_defaults))
                    }
                }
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
                            text = if (printer != null) {
                                appStr(R.string.settings_scope_printer, printer.name)
                            } else {
                                appStr(R.string.settings_scope_global)
                            },
                            style = MaterialTheme.typography.titleSmall
                        )
                        Text(
                            text = appStr(R.string.settings_path_difference_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = appStr(R.string.settings_verified_only_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Paper Size
                    SectionTitle(title = appStr(R.string.setting_paper_size))
                    EditorialCard {
                        val verifiedMedia = caps?.supportedPaperSizes.orEmpty()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PaperSizeOption.entries.forEach { size ->
                                val supportedByPrinter = verifiedMedia.isEmpty() || size.name in verifiedMedia
                                FilterChip(
                                    selected = draft.paperSize == size,
                                    onClick = { draft = draft.copy(paperSize = size) },
                                    enabled = supportedByPrinter,
                                    label = { Text(size.displayLabel) },
                                    modifier = Modifier.testTag("paper_chip_${size.name}")
                                )
                            }
                        }
                    }

                    // Orientation
                    SectionTitle(title = appStr(R.string.setting_orientation))
                    EditorialCard {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = draft.orientation == PageOrientationOption.PORTRAIT,
                                onClick = { draft = draft.copy(orientation = PageOrientationOption.PORTRAIT) },
                                label = { Text(appStr(R.string.orientation_portrait)) },
                                modifier = Modifier.testTag("orientation_portrait_chip")
                            )
                            FilterChip(
                                selected = draft.orientation == PageOrientationOption.LANDSCAPE,
                                onClick = { draft = draft.copy(orientation = PageOrientationOption.LANDSCAPE) },
                                label = { Text(appStr(R.string.orientation_landscape)) },
                                modifier = Modifier.testTag("orientation_landscape_chip")
                            )
                        }
                    }

                    // Color Mode
                    SectionTitle(title = appStr(R.string.setting_color_mode))
                    EditorialCard {
                        val allowColor = caps?.supportsColor != false
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = draft.colorMode == ColorModeOption.COLOR,
                                onClick = { draft = draft.copy(colorMode = ColorModeOption.COLOR) },
                                enabled = allowColor,
                                label = { Text(appStr(R.string.color_color)) },
                                modifier = Modifier.testTag("color_mode_color_chip")
                            )
                            FilterChip(
                                selected = draft.colorMode == ColorModeOption.MONOCHROME,
                                onClick = { draft = draft.copy(colorMode = ColorModeOption.MONOCHROME) },
                                label = { Text(appStr(R.string.color_monochrome)) },
                                modifier = Modifier.testTag("color_mode_mono_chip")
                            )
                        }
                    }

                    // Copies
                    SectionTitle(title = appStr(R.string.setting_copies))
                    EditorialCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${appStr(R.string.setting_copies)} ($minCopies - $maxCopies)",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        if (draft.copies > minCopies) {
                                            draft = draft.copy(copies = draft.copies - 1)
                                        }
                                    },
                                    enabled = draft.copies > minCopies,
                                    modifier = Modifier.testTag("copies_decrease_btn")
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "-")
                                }
                                Text(
                                    text = draft.copies.toString(),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp)
                                )
                                IconButton(
                                    onClick = {
                                        if (draft.copies < maxCopies) {
                                            draft = draft.copy(copies = draft.copies + 1)
                                        }
                                    },
                                    enabled = draft.copies < maxCopies,
                                    modifier = Modifier.testTag("copies_increase_btn")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "+")
                                }
                            }
                        }
                    }

                    // Page Range
                    SectionTitle(title = appStr(R.string.setting_page_range))
                    EditorialCard {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = draft.pageRangeMode == PageRangeMode.ALL,
                                onClick = { draft = draft.copy(pageRangeMode = PageRangeMode.ALL) },
                                label = { Text(appStr(R.string.range_all)) }
                            )
                            FilterChip(
                                selected = draft.pageRangeMode == PageRangeMode.SINGLE,
                                onClick = { draft = draft.copy(pageRangeMode = PageRangeMode.SINGLE) },
                                label = { Text(appStr(R.string.range_single)) }
                            )
                            FilterChip(
                                selected = draft.pageRangeMode == PageRangeMode.CUSTOM,
                                onClick = { draft = draft.copy(pageRangeMode = PageRangeMode.CUSTOM) },
                                label = { Text(appStr(R.string.range_custom)) }
                            )
                        }
                        if (draft.pageRangeMode == PageRangeMode.SINGLE) {
                            OutlinedTextField(
                                value = draft.singlePageNumber.toString(),
                                onValueChange = { txt ->
                                    val v = txt.toIntOrNull() ?: 1
                                    draft = draft.copy(singlePageNumber = v.coerceAtLeast(1))
                                },
                                label = { Text(appStr(R.string.range_single)) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        } else if (draft.pageRangeMode == PageRangeMode.CUSTOM) {
                            OutlinedTextField(
                                value = draft.customPageRangeText,
                                onValueChange = { draft = draft.copy(customPageRangeText = it) },
                                label = { Text(appStr(R.string.range_custom_hint)) },
                                isError = pageRangeError != null,
                                supportingText = pageRangeError?.let { { Text(it) } },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("custom_range_input")
                            )
                        }
                    }

                    // Duplex (shown only if printer reports duplex OR if global/Android Print Framework)
                    val showDuplex = caps == null || caps.supportsDuplex()
                    if (showDuplex) {
                        SectionTitle(title = appStr(R.string.setting_duplex))
                        EditorialCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = draft.duplexMode == DuplexModeOption.NONE,
                                    onClick = { draft = draft.copy(duplexMode = DuplexModeOption.NONE) },
                                    label = { Text(appStr(R.string.duplex_none)) }
                                )
                                if (caps == null || caps.supportsLongEdgeDuplex()) {
                                    FilterChip(
                                        selected = draft.duplexMode == DuplexModeOption.LONG_EDGE,
                                        onClick = { draft = draft.copy(duplexMode = DuplexModeOption.LONG_EDGE) },
                                        label = { Text(appStr(R.string.duplex_long_edge)) }
                                    )
                                }
                                if (caps == null || caps.supportsShortEdgeDuplex()) {
                                    FilterChip(
                                        selected = draft.duplexMode == DuplexModeOption.SHORT_EDGE,
                                        onClick = { draft = draft.copy(duplexMode = DuplexModeOption.SHORT_EDGE) },
                                        label = { Text(appStr(R.string.duplex_short_edge)) }
                                    )
                                }
                            }
                        }
                    }

                    // Paper Tray — ONLY shown when printer actually returned media-source-supported (Section 12.7)
                    if (caps != null && caps.supportedTrays.isNotEmpty()) {
                        SectionTitle(title = appStr(R.string.setting_tray))
                        EditorialCard {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                FilterChip(
                                    selected = draft.selectedTray == null,
                                    onClick = { draft = draft.copy(selectedTray = null) },
                                    label = { Text(appStr(R.string.tray_auto)) }
                                )
                                caps.supportedTrays.forEach { tray ->
                                    FilterChip(
                                        selected = draft.selectedTray == tray,
                                        onClick = { draft = draft.copy(selectedTray = tray) },
                                        label = { Text(tray) }
                                    )
                                }
                            }
                        }
                    }

                    // Print Quality
                    SectionTitle(title = appStr(R.string.setting_quality))
                    EditorialCard {
                        val supportedQ = caps?.supportedQualities.orEmpty()
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PrintQualityOption.entries.forEach { q ->
                                val enabled = supportedQ.isEmpty() || q.ippQuality in supportedQ
                                FilterChip(
                                    selected = draft.quality == q,
                                    onClick = { draft = draft.copy(quality = q) },
                                    enabled = enabled,
                                    label = {
                                        Text(
                                            when (q) {
                                                PrintQualityOption.DRAFT -> appStr(R.string.quality_draft)
                                                PrintQualityOption.NORMAL -> appStr(R.string.quality_normal)
                                                PrintQualityOption.HIGH -> appStr(R.string.quality_high)
                                            }
                                        )
                                    }
                                )
                            }
                        }
                    }

                    Button(
                        onClick = {
                            viewModel.savePrintSettings(printerId, draft) {
                                onBack()
                            }
                        },
                        enabled = pageRangeError == null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_print_settings_btn")
                    ) {
                        Icon(Icons.Rounded.Save, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(appStr(R.string.save))
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

// Screen 10: Print Job Tracking Screen
@Composable
fun PrintJobTrackingScreen(
    jobId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val jobs by viewModel.allJobs.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val job = jobs.firstOrNull { it.id == jobId }
    val sc = LocalStatusColors.current

    Scaffold(
        topBar = {
            YaseenTopBar(
                title = appStr(R.string.job_tracking_title),
                onBack = onBack
            )
        }
    ) { padding ->
        if (job == null) {
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(appStr(R.string.not_available))
            }
            return@Scaffold
        }

        val isTerminal = job.status in listOf(
            PrintJobStatus.COMPLETED,
            PrintJobStatus.FAILED,
            PrintJobStatus.CANCELLED
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            item {
                CenteredPageContainer {
                    EditorialCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = job.fileName,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            JobStatusBadge(
                                status = job.status,
                                text = appStr(jobStatusRes(job.status))
                            )
                        }

                        // Honest Status Explanation (Section 14)
                        val honestyNote = when (job.status) {
                            PrintJobStatus.ACCEPTED, PrintJobStatus.PROCESSING -> appStr(R.string.job_honesty_accepted)
                            PrintJobStatus.COMPLETED -> appStr(R.string.job_honesty_completed)
                            PrintJobStatus.UNKNOWN -> appStr(R.string.job_honesty_unknown)
                            else -> job.statusDetail
                        }
                        if (!honestyNote.isNullOrBlank()) {
                            Text(
                                text = honestyNote,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    EditorialCard {
                        KeyValueRow(label = "Job ID", value = job.id.take(12), monospaceValue = true)
                        KeyValueRow(
                            label = appStr(R.string.job_external_id),
                            value = job.externalJobId ?: appStr(R.string.not_available),
                            monospaceValue = true
                        )
                        KeyValueRow(label = appStr(R.string.history_filter_printer), value = job.printerName)
                        KeyValueRow(label = appStr(R.string.files_print_path_section), value = job.printPath.name)
                        KeyValueRow(label = appStr(R.string.setting_copies), value = job.copies.toString())
                        KeyValueRow(label = appStr(R.string.files_print_settings), value = job.settingsSummary)
                        KeyValueRow(label = "Size", value = formatBytes(job.fileSizeBytes))
                        KeyValueRow(label = "Created", value = formatTimestamp(job.createdAt, language))
                        KeyValueRow(label = "Updated", value = formatTimestamp(job.updatedAt, language))
                    }

                    if (!job.errorMessage.isNullOrBlank()) {
                        EditorialCard(containerColor = sc.errorBg) {
                            Text(
                                text = appStr(R.string.job_error_details),
                                style = MaterialTheme.typography.titleSmall,
                                color = sc.error
                            )
                            Text(
                                text = job.errorMessage,
                                style = MaterialTheme.typography.bodyMedium,
                                color = sc.error
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { viewModel.refreshPrintJobStatus(job.id) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("job_refresh_status_btn")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(appStr(R.string.job_refresh_status))
                        }
                        if (!isTerminal && !job.externalJobId.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { viewModel.cancelPrintJob(job.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("job_cancel_btn")
                            ) {
                                Icon(Icons.Rounded.Cancel, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(appStr(R.string.job_cancel_btn))
                            }
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
    }
}

// Screen 11: Print History Screen
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrintHistoryScreen(
    viewModel: MainViewModel,
    onOpenJobDetails: (String) -> Unit
) {
    val allJobs by viewModel.allJobs.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()

    var searchQuery by remember { mutableStateOf("") }
    var selectedStatus by remember { mutableStateOf<PrintJobStatus?>(null) }
    var selectedPrinterName by remember { mutableStateOf<String?>(null) }
    var dateRangeDays by remember { mutableStateOf<Int?>(null) } // null = all, 1 = today, 7, 30
    var printerFilterExpanded by remember { mutableStateOf(false) }

    var showClearAllDialog by remember { mutableStateOf(false) }
    var deleteJobCandidate by remember { mutableStateOf<PrintJobEntity?>(null) }

    val distinctPrinterNames = remember(allJobs) {
        allJobs.map { it.printerName }.distinct().sorted()
    }

    val filteredJobs = remember(allJobs, searchQuery, selectedStatus, selectedPrinterName, dateRangeDays) {
        val now = System.currentTimeMillis()
        allJobs.filter { job ->
            val matchQuery = searchQuery.isBlank() ||
                job.fileName.contains(searchQuery.trim(), ignoreCase = true)
            val matchStatus = selectedStatus == null || job.status == selectedStatus
            val matchPrinter = selectedPrinterName == null || job.printerName == selectedPrinterName
            val matchDate = when (dateRangeDays) {
                null -> true
                1 -> (now - job.createdAt) <= 24L * 60 * 60 * 1000
                else -> (now - job.createdAt) <= dateRangeDays!! * 24L * 60 * 60 * 1000
            }
            matchQuery && matchStatus && matchPrinter && matchDate
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            CenteredPageContainer {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = appStr(R.string.history_title),
                        style = MaterialTheme.typography.headlineSmall
                    )
                    if (allJobs.isNotEmpty()) {
                        TextButton(
                            onClick = { showClearAllDialog = true },
                            modifier = Modifier.testTag("history_clear_all_btn")
                        ) {
                            Icon(Icons.Rounded.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(appStr(R.string.history_clear_all))
                        }
                    }
                }

                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text(appStr(R.string.history_search_hint)) },
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input")
                )

                // Status Filter Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedStatus == null,
                        onClick = { selectedStatus = null },
                        label = { Text(appStr(R.string.all)) }
                    )
                    listOf(
                        PrintJobStatus.COMPLETED,
                        PrintJobStatus.ACCEPTED,
                        PrintJobStatus.FAILED,
                        PrintJobStatus.CANCELLED
                    ).forEach { status ->
                        FilterChip(
                            selected = selectedStatus == status,
                            onClick = {
                                selectedStatus = if (selectedStatus == status) null else status
                            },
                            label = { Text(appStr(jobStatusRes(status))) }
                        )
                    }
                }

                // Date Range Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = dateRangeDays == null,
                        onClick = { dateRangeDays = null },
                        label = { Text(appStr(R.string.date_all)) }
                    )
                    FilterChip(
                        selected = dateRangeDays == 1,
                        onClick = { dateRangeDays = 1 },
                        label = { Text(appStr(R.string.date_today)) }
                    )
                    FilterChip(
                        selected = dateRangeDays == 7,
                        onClick = { dateRangeDays = 7 },
                        label = { Text(appStr(R.string.date_7_days)) }
                    )
                    FilterChip(
                        selected = dateRangeDays == 30,
                        onClick = { dateRangeDays = 30 },
                        label = { Text(appStr(R.string.date_30_days)) }
                    )
                }

                // Printer Filter Dropdown
                if (distinctPrinterNames.isNotEmpty()) {
                    ExposedDropdownMenuBox(
                        expanded = printerFilterExpanded,
                        onExpandedChange = { printerFilterExpanded = !printerFilterExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedPrinterName ?: appStr(R.string.all),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(appStr(R.string.history_filter_printer)) },
                            trailingIcon = {
                                ExposedDropdownMenuDefaults.TrailingIcon(expanded = printerFilterExpanded)
                            },
                            modifier = Modifier
                                .menuAnchor()
                                .fillMaxWidth()
                        )
                        ExposedDropdownMenu(
                            expanded = printerFilterExpanded,
                            onDismissRequest = { printerFilterExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text(appStr(R.string.all)) },
                                onClick = {
                                    selectedPrinterName = null
                                    printerFilterExpanded = false
                                }
                            )
                            distinctPrinterNames.forEach { pName ->
                                DropdownMenuItem(
                                    text = { Text(pName) },
                                    onClick = {
                                        selectedPrinterName = pName
                                        printerFilterExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                if (filteredJobs.isEmpty()) {
                    EditorialCard {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.History, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = appStr(R.string.history_empty),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        items(filteredJobs, key = { it.id }) { job ->
            CenteredPageContainer(modifier = Modifier.padding(top = 8.dp)) {
                EditorialCard(
                    onClick = { onOpenJobDetails(job.id) },
                    modifier = Modifier.testTag("history_job_card_${job.id}")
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
                                text = "${job.printerName} • ${job.printPath.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${formatTimestamp(job.createdAt, language)} • ${formatBytes(job.fileSizeBytes)} • x${job.copies}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        JobStatusBadge(
                            status = job.status,
                            text = appStr(jobStatusRes(job.status))
                        )
                        IconButton(
                            onClick = { deleteJobCandidate = job },
                            modifier = Modifier.testTag("delete_history_${job.id}")
                        ) {
                            Icon(Icons.Rounded.Delete, contentDescription = appStr(R.string.delete))
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showClearAllDialog) {
        ConfirmActionDialog(
            title = appStr(R.string.history_clear_confirm_title),
            message = appStr(R.string.history_clear_confirm_msg),
            confirmLabel = appStr(R.string.history_clear_all),
            isDestructive = true,
            onConfirm = {
                viewModel.clearAllJobHistory()
                showClearAllDialog = false
            },
            onDismiss = { showClearAllDialog = false }
        )
    }

    deleteJobCandidate?.let { candidate ->
        ConfirmActionDialog(
            title = appStr(R.string.delete),
            message = appStr(R.string.history_delete_item_msg),
            confirmLabel = appStr(R.string.delete),
            isDestructive = true,
            onConfirm = {
                viewModel.deleteJobRecord(candidate.id)
                deleteJobCandidate = null
            },
            onDismiss = { deleteJobCandidate = null }
        )
    }
}
