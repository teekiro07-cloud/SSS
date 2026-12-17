package com.example.ui.screens

import android.app.Activity
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.ZoomOutMap
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.YaseenPrintApp
import com.example.domain.model.PageRangeMode
import com.example.domain.model.PrintPath
import com.example.domain.model.PrinterProtocol
import com.example.domain.model.SelectedDocument
import com.example.domain.print.PageRangeParser
import com.example.domain.print.PageRangeResult
import com.example.ui.components.CenteredPageContainer
import com.example.ui.components.ConnectionStatusBadge
import com.example.ui.components.EditorialCard
import com.example.ui.components.KeyValueRow
import com.example.ui.components.SectionTitle
import com.example.ui.components.StatusPill
import com.example.ui.components.YaseenTopBar
import com.example.ui.i18n.appStr
import com.example.ui.i18n.connectionStatusRes
import com.example.ui.i18n.formatBytes
import com.example.ui.theme.LocalStatusColors
import com.example.ui.viewmodel.MainViewModel

// Screen 3: Files & Print Screen
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FilesAndPrintScreen(
    viewModel: MainViewModel,
    onNavigatePreview: (String) -> Unit,
    onNavigatePrintSettings: (String?) -> Unit,
    onNavigateDiscover: () -> Unit,
    onNavigateAddPrinter: () -> Unit,
    onNavigateJobTracking: (String) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val docs by viewModel.selectedDocuments.collectAsStateWithLifecycle()
    val printPath by viewModel.selectedPrintPath.collectAsStateWithLifecycle()
    val targetPrinterId by viewModel.selectedTargetPrinterId.collectAsStateWithLifecycle()
    val savedPrinters by viewModel.savedPrinters.collectAsStateWithLifecycle()
    val settings by viewModel.activePrintSettings.collectAsStateWithLifecycle()
    val isSending by viewModel.isSendingJob.collectAsStateWithLifecycle()
    val sc = LocalStatusColors.current

    var replaceTargetDocId by remember { mutableStateOf<String?>(null) }
    var infoDialogDoc by remember { mutableStateOf<SelectedDocument?>(null) }
    var showConfirmSummary by remember { mutableStateOf(false) }
    var printerDropdownExpanded by remember { mutableStateOf(false) }

    val ippPrinters = remember(savedPrinters) {
        savedPrinters.filter { it.protocol != PrinterProtocol.RAW_SOCKET }
    }
    val selectedPrinter = remember(ippPrinters, targetPrinterId) {
        ippPrinters.firstOrNull { it.id == targetPrinterId }
    }
    val selectedPrinterCaps = remember(selectedPrinter) {
        selectedPrinter?.let { viewModel.parseCapabilities(it.capabilitiesJson) }
    }

    val openMultipleDocsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        viewModel.addPickedUris(uris)
    }

    val pickImagesLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia()
    ) { uris ->
        viewModel.addPickedUris(uris)
    }

    val replaceDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val targetId = replaceTargetDocId
        replaceTargetDocId = null
        if (uri != null && targetId != null) {
            viewModel.replaceDocument(targetId, uri)
        }
    }

    val validDocs = docs.filter { it.isValid }
    val primaryDoc = validDocs.firstOrNull()

    // Check PDF range validity
    val pageRangeError = remember(primaryDoc, settings) {
        if (primaryDoc != null && primaryDoc.isPdf) {
            val res = PageRangeParser.resolvePages(
                mode = settings.pageRangeMode,
                singlePage = settings.singlePageNumber,
                customRangeText = settings.customPageRangeText,
                totalPages = primaryDoc.pageCount ?: 1
            )
            (res as? PageRangeResult.Invalid)?.reason
        } else {
            null
        }
    }

    // Check printer format compatibility for IPP
    val ippFormatMismatch: String? = remember(printPath, validDocs, selectedPrinterCaps) {
        if (printPath == PrintPath.DIRECT_IPP && selectedPrinterCaps != null &&
            selectedPrinterCaps.supportedDocumentFormats.isNotEmpty()
        ) {
            val formats = selectedPrinterCaps.supportedDocumentFormats.map { it.lowercase() }
            val acceptsAll = "application/octet-stream" in formats
            if (!acceptsAll) {
                val incompatible = validDocs.firstOrNull { doc ->
                    if (doc.isPdf) {
                        "application/pdf" !in formats
                    } else {
                        doc.mimeType.lowercase() !in formats &&
                            "image/png" !in formats &&
                            "application/pdf" !in formats
                    }
                }
                incompatible?.mimeType
            } else null
        } else null
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp)
    ) {
        item {
            CenteredPageContainer {
                Text(
                    text = appStr(R.string.files_title),
                    style = MaterialTheme.typography.headlineSmall
                )

                // File Picker Actions
                EditorialCard {
                    Text(
                        text = appStr(R.string.files_supported_formats),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                openMultipleDocsLauncher.launch(
                                    arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_documents_button")
                        ) {
                            Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(appStr(R.string.files_pick_documents), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        FilledTonalButton(
                            onClick = {
                                pickImagesLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pick_images_button")
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(appStr(R.string.files_pick_images), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }

                // Selected Files Section
                if (docs.isEmpty()) {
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
                            Text(
                                text = appStr(R.string.files_empty_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                text = appStr(R.string.files_empty_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else {
                    SectionTitle(
                        title = appStr(R.string.files_selected_list, docs.size),
                        icon = Icons.Rounded.Description
                    )
                    Text(
                        text = appStr(R.string.files_remove_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        items(docs, key = { it.id }) { doc ->
            CenteredPageContainer(modifier = Modifier.padding(top = 8.dp)) {
                EditorialCard(modifier = Modifier.testTag("selected_doc_card_${doc.id}")) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (doc.isValid) MaterialTheme.colorScheme.primaryContainer else sc.errorBg,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when {
                                        !doc.isValid -> Icons.Rounded.ErrorOutline
                                        doc.isPdf -> Icons.Rounded.PictureAsPdf
                                        else -> Icons.Rounded.Image
                                    },
                                    contentDescription = null,
                                    tint = if (doc.isValid) MaterialTheme.colorScheme.onPrimaryContainer else sc.error
                                )
                            }
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = doc.displayName,
                                style = MaterialTheme.typography.titleSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            val meta = buildString {
                                append(doc.extension.uppercase().ifBlank { doc.mimeType })
                                append(" • ")
                                append(formatBytes(doc.fileSizeBytes))
                                if (doc.pageCount != null) {
                                    append(" • ")
                                    append(appStr(R.string.files_pages_count, doc.pageCount))
                                } else if (doc.imageWidth != null && doc.imageHeight != null) {
                                    append(" • ")
                                    append(appStr(R.string.files_dimensions, doc.imageWidth, doc.imageHeight))
                                }
                            }
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(
                            onClick = { infoDialogDoc = doc },
                            modifier = Modifier.testTag("doc_info_btn_${doc.id}")
                        ) {
                            Icon(Icons.Rounded.Info, contentDescription = appStr(R.string.files_info))
                        }
                        IconButton(
                            onClick = { viewModel.removeDocumentFromJob(doc.id) },
                            modifier = Modifier.testTag("doc_remove_btn_${doc.id}")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = appStr(R.string.files_remove_from_job))
                        }
                    }

                    if (!doc.isValid) {
                        StatusPill(
                            text = doc.errorResId?.let { appStr(it) } ?: appStr(R.string.err_file_corrupt),
                            containerColor = sc.errorBg,
                            contentColor = sc.error
                        )
                    } else if (doc.extension.equals("webp", ignoreCase = true) && printPath == PrintPath.DIRECT_IPP) {
                        Text(
                            text = appStr(R.string.files_webp_conversion_notice),
                            style = MaterialTheme.typography.bodySmall,
                            color = sc.warn
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (doc.isValid) {
                            FilledTonalButton(
                                onClick = { onNavigatePreview(doc.id) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("doc_preview_btn_${doc.id}")
                            ) {
                                Icon(Icons.Rounded.Visibility, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(appStr(R.string.files_preview))
                            }
                        } else {
                            FilledTonalButton(
                                onClick = { viewModel.revalidateDocument(doc.id) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(appStr(R.string.retry))
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                replaceTargetDocId = doc.id
                                replaceDocLauncher.launch(
                                    arrayOf("application/pdf", "image/jpeg", "image/png", "image/webp")
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("doc_replace_btn_${doc.id}")
                        ) {
                            Icon(Icons.Rounded.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(appStr(R.string.files_replace))
                        }
                    }
                }
            }
        }

        // Print Path & Target Printer & Settings
        item {
            CenteredPageContainer(modifier = Modifier.padding(top = 12.dp)) {
                SectionTitle(title = appStr(R.string.files_print_path_section), icon = Icons.Rounded.Print)
                EditorialCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        RadioButton(
                            selected = printPath == PrintPath.ANDROID_PRINT_FRAMEWORK,
                            onClick = { viewModel.selectPrintPath(PrintPath.ANDROID_PRINT_FRAMEWORK) },
                            modifier = Modifier.testTag("path_android_radio")
                        )
                        Column(modifier = Modifier.weight(1f).padding(top = 10.dp)) {
                            Text(appStr(R.string.path_android_framework), style = MaterialTheme.typography.titleSmall)
                            Text(
                                appStr(R.string.path_android_framework_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        RadioButton(
                            selected = printPath == PrintPath.DIRECT_IPP,
                            onClick = { viewModel.selectPrintPath(PrintPath.DIRECT_IPP) },
                            modifier = Modifier.testTag("path_ipp_radio")
                        )
                        Column(modifier = Modifier.weight(1f).padding(top = 10.dp)) {
                            Text(appStr(R.string.path_direct_ipp), style = MaterialTheme.typography.titleSmall)
                            Text(
                                appStr(R.string.path_direct_ipp_desc),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    if (printPath == PrintPath.DIRECT_IPP) {
                        if (ippPrinters.isEmpty()) {
                            Text(
                                text = appStr(R.string.files_no_ipp_printers),
                                style = MaterialTheme.typography.bodyMedium,
                                color = sc.warn
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                FilledTonalButton(onClick = onNavigateDiscover) {
                                    Text(appStr(R.string.shortcut_discover))
                                }
                                OutlinedButton(onClick = onNavigateAddPrinter) {
                                    Text(appStr(R.string.shortcut_add_printer))
                                }
                            }
                        } else {
                            ExposedDropdownMenuBox(
                                expanded = printerDropdownExpanded,
                                onExpandedChange = { printerDropdownExpanded = !printerDropdownExpanded }
                            ) {
                                OutlinedTextField(
                                    value = selectedPrinter?.let { "${it.name} (${it.host}:${it.port})" }
                                        ?: appStr(R.string.files_select_printer),
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text(appStr(R.string.files_target_printer)) },
                                    trailingIcon = {
                                        ExposedDropdownMenuDefaults.TrailingIcon(expanded = printerDropdownExpanded)
                                    },
                                    modifier = Modifier
                                        .menuAnchor()
                                        .fillMaxWidth()
                                        .testTag("target_printer_dropdown")
                                )
                                ExposedDropdownMenu(
                                    expanded = printerDropdownExpanded,
                                    onDismissRequest = { printerDropdownExpanded = false }
                                ) {
                                    ippPrinters.forEach { p ->
                                        DropdownMenuItem(
                                            text = { Text("${p.name} (${p.protocol.name} ${p.host})") },
                                            onClick = {
                                                viewModel.selectTargetPrinter(p.id)
                                                printerDropdownExpanded = false
                                            }
                                        )
                                    }
                                }
                            }
                            if (selectedPrinter != null) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    ConnectionStatusBadge(
                                        status = selectedPrinter.lastConnectionStatus,
                                        text = appStr(connectionStatusRes(selectedPrinter.lastConnectionStatus))
                                    )
                                }
                            }
                        }
                    }
                }

                // Print Settings Summary Card
                EditorialCard(
                    onClick = {
                        val pid = if (printPath == PrintPath.DIRECT_IPP) targetPrinterId else null
                        onNavigatePrintSettings(pid)
                    },
                    modifier = Modifier.testTag("files_open_settings_card")
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(appStr(R.string.files_print_settings), style = MaterialTheme.typography.titleSmall)
                                Text(
                                    text = "${settings.paperSize.displayLabel} • ${settings.orientation.name} • ${settings.colorMode.name} • x${settings.copies}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = null)
                    }
                }

                if (docs.size > 1) {
                    Text(
                        text = appStr(R.string.files_multi_image_note),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (pageRangeError != null) {
                    StatusPill(
                        text = appStr(R.string.range_invalid, primaryDoc?.pageCount ?: 1),
                        containerColor = sc.errorBg,
                        contentColor = sc.error
                    )
                }
                if (ippFormatMismatch != null && selectedPrinterCaps != null) {
                    StatusPill(
                        text = appStr(
                            R.string.files_format_not_accepted_by_printer,
                            ippFormatMismatch,
                            selectedPrinterCaps.supportedDocumentFormats.joinToString()
                        ),
                        containerColor = sc.errorBg,
                        contentColor = sc.error
                    )
                }

                val canPrint = primaryDoc != null &&
                    pageRangeError == null &&
                    !isSending &&
                    (printPath == PrintPath.ANDROID_PRINT_FRAMEWORK || (selectedPrinter != null && ippFormatMismatch == null))

                Button(
                    onClick = { showConfirmSummary = true },
                    enabled = canPrint,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("review_and_print_button")
                ) {
                    if (isSending) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Rounded.Print, contentDescription = null)
                    }
                    Spacer(Modifier.width(8.dp))
                    Text(appStr(R.string.files_review_and_print))
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    // File Info Dialog
    infoDialogDoc?.let { doc ->
        AlertDialog(
            onDismissRequest = { infoDialogDoc = null },
            title = { Text(appStr(R.string.files_info)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    KeyValueRow(label = "Name", value = doc.displayName)
                    KeyValueRow(label = "MIME", value = doc.mimeType, monospaceValue = true)
                    KeyValueRow(label = "Size", value = formatBytes(doc.fileSizeBytes))
                    doc.pageCount?.let { KeyValueRow(label = "Pages", value = it.toString()) }
                    if (doc.imageWidth != null && doc.imageHeight != null) {
                        KeyValueRow(label = "Dimensions", value = "${doc.imageWidth} × ${doc.imageHeight} px")
                    }
                    KeyValueRow(
                        label = "Status",
                        value = if (doc.isValid) appStr(R.string.files_valid)
                        else doc.errorResId?.let { appStr(it) } ?: appStr(R.string.err_file_corrupt)
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { infoDialogDoc = null }) { Text(appStr(R.string.ok)) }
            }
        )
    }

    // Job Summary Confirmation Dialog (Section 13.1 #6-7)
    if (showConfirmSummary && primaryDoc != null) {
        AlertDialog(
            onDismissRequest = { showConfirmSummary = false },
            title = { Text(appStr(R.string.files_job_summary_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    KeyValueRow(label = appStr(R.string.nav_files), value = "${validDocs.size} (${primaryDoc.displayName})")
                    KeyValueRow(
                        label = appStr(R.string.files_print_path_section),
                        value = if (printPath == PrintPath.ANDROID_PRINT_FRAMEWORK) {
                            appStr(R.string.path_android_framework)
                        } else {
                            selectedPrinter?.name ?: "IPP"
                        }
                    )
                    KeyValueRow(label = appStr(R.string.setting_paper_size), value = settings.paperSize.displayLabel)
                    KeyValueRow(label = appStr(R.string.setting_orientation), value = settings.orientation.name)
                    KeyValueRow(label = appStr(R.string.setting_color_mode), value = settings.colorMode.name)
                    KeyValueRow(label = appStr(R.string.setting_copies), value = settings.copies.toString())
                    if (primaryDoc.isPdf) {
                        KeyValueRow(
                            label = appStr(R.string.setting_page_range),
                            value = when (settings.pageRangeMode) {
                                PageRangeMode.ALL -> appStr(R.string.range_all)
                                PageRangeMode.SINGLE -> "${settings.singlePageNumber}"
                                PageRangeMode.CUSTOM -> settings.customPageRangeText
                            }
                        )
                    }
                    KeyValueRow(label = appStr(R.string.setting_duplex), value = settings.duplexMode.name)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmSummary = false
                        if (activity != null) {
                            // If multiple files, send primary or sequentially
                            viewModel.sendPrintJob(activity, primaryDoc) { jobId ->
                                onNavigateJobTracking(jobId)
                            }
                        }
                    },
                    modifier = Modifier.testTag("confirm_send_print_job_button")
                ) {
                    Text(appStr(R.string.files_confirm_send))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmSummary = false }) {
                    Text(appStr(R.string.cancel))
                }
            }
        )
    }
}

// Screen 4: Document Preview Screen
@Composable
fun DocumentPreviewScreen(
    docId: String,
    viewModel: MainViewModel,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as YaseenPrintApp
    val docs by viewModel.selectedDocuments.collectAsStateWithLifecycle()
    val doc = docs.firstOrNull { it.id == docId }
    val sc = LocalStatusColors.current

    var currentPageIndex by remember { mutableIntStateOf(0) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var fitToWidth by remember { mutableStateOf(true) }
    var bitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var loadError by remember { mutableStateOf<String?>(null) }
    var showJumpDialog by remember { mutableStateOf(false) }

    val density = LocalDensity.current

    Scaffold(
        topBar = {
            YaseenTopBar(
                title = doc?.displayName ?: appStr(R.string.preview_title),
                onBack = onBack,
                actions = {
                    if (doc != null && doc.isImage) {
                        IconButton(
                            onClick = { viewModel.rotateImagePreview(doc.id) },
                            modifier = Modifier.testTag("preview_rotate_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.RotateRight,
                                contentDescription = appStr(R.string.preview_rotate_90)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            fitToWidth = !fitToWidth
                            scale = 1f
                            offset = Offset.Zero
                        },
                        modifier = Modifier.testTag("preview_fit_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FitScreen,
                            contentDescription = appStr(R.string.preview_fit_width)
                        )
                    }
                    IconButton(
                        onClick = {
                            scale = 1f
                            offset = Offset.Zero
                        },
                        modifier = Modifier.testTag("preview_reset_zoom_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ZoomOutMap,
                            contentDescription = appStr(R.string.preview_reset_zoom)
                        )
                    }
                }
            )
        }
    ) { padding ->
        if (doc == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(appStr(R.string.err_load_doc))
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
        ) {
            // Honest disclaimer banner (Section 7.3)
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Text(
                        text = appStr(R.string.preview_disclaimer),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (doc.isImage) {
                        val dims = if (doc.imageWidth != null && doc.imageHeight != null) {
                            appStr(R.string.preview_image_dimensions, doc.imageWidth, doc.imageHeight)
                        } else ""
                        Text(
                            text = "$dims • ${appStr(R.string.preview_rotation_note)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Viewport
            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background)
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val newScale = (scale * zoom).coerceIn(1f, 5f)
                            scale = newScale
                            offset = if (newScale > 1f) offset + pan else Offset.Zero
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                val targetWidthPx = with(density) { maxWidth.toPx().toInt().coerceIn(600, 1800) }

                LaunchedEffect(doc.uriString, currentPageIndex, targetWidthPx) {
                    isLoading = true
                    loadError = null
                    val uri = Uri.parse(doc.uriString)
                    val res = if (doc.isPdf) {
                        app.documentManager.renderPdfPage(uri, currentPageIndex, targetWidthPx)
                    } else {
                        app.documentManager.loadSampledImage(uri, maxDimensionPx = 1800)
                    }
                    res.fold(
                        onSuccess = { bmp ->
                            bitmap = bmp
                            isLoading = false
                        },
                        onFailure = { err ->
                            loadError = err.message
                            isLoading = false
                        }
                    )
                }

                when {
                    isLoading -> {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator()
                            Spacer(Modifier.height(8.dp))
                            Text(appStr(R.string.preview_loading), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                    loadError != null -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(24.dp)
                        ) {
                            Icon(Icons.Rounded.ErrorOutline, contentDescription = null, tint = sc.error, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(8.dp))
                            Text(appStr(R.string.err_preview_failed), color = sc.error)
                        }
                    }
                    bitmap != null -> {
                        Image(
                            bitmap = bitmap!!.asImageBitmap(),
                            contentDescription = doc.displayName,
                            contentScale = if (fitToWidth) ContentScale.FillWidth else ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .graphicsLayer(
                                    scaleX = scale,
                                    scaleY = scale,
                                    translationX = offset.x,
                                    translationY = offset.y,
                                    rotationZ = if (doc.isImage) doc.previewRotationDegrees.toFloat() else 0f
                                )
                        )
                    }
                }
            }

            // PDF Multi-page Footer
            if (doc.isPdf && (doc.pageCount ?: 0) > 0) {
                val total = doc.pageCount!!
                Surface(
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                if (currentPageIndex > 0) {
                                    currentPageIndex--
                                    scale = 1f
                                    offset = Offset.Zero
                                }
                            },
                            enabled = currentPageIndex > 0,
                            modifier = Modifier.testTag("preview_prev_page_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = appStr(R.string.preview_prev_page))
                        }
                        TextButton(
                            onClick = { showJumpDialog = true },
                            modifier = Modifier.testTag("preview_page_indicator_btn")
                        ) {
                            Text(appStr(R.string.preview_page_indicator, currentPageIndex + 1, total))
                        }
                        IconButton(
                            onClick = {
                                if (currentPageIndex < total - 1) {
                                    currentPageIndex++
                                    scale = 1f
                                    offset = Offset.Zero
                                }
                            },
                            enabled = currentPageIndex < total - 1,
                            modifier = Modifier.testTag("preview_next_page_btn")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = appStr(R.string.preview_next_page))
                        }
                    }
                }

                if (showJumpDialog) {
                    var pageInput by remember { mutableStateOf((currentPageIndex + 1).toString()) }
                    var inputErr by remember { mutableStateOf(false) }
                    AlertDialog(
                        onDismissRequest = { showJumpDialog = false },
                        title = { Text(appStr(R.string.preview_jump_to_page)) },
                        text = {
                            OutlinedTextField(
                                value = pageInput,
                                onValueChange = {
                                    pageInput = it
                                    inputErr = false
                                },
                                label = { Text(appStr(R.string.preview_page_number_hint, total)) },
                                isError = inputErr,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true
                            )
                        },
                        confirmButton = {
                            TextButton(onClick = {
                                val target = pageInput.trim().toIntOrNull()
                                if (target != null && target in 1..total) {
                                    currentPageIndex = target - 1
                                    scale = 1f
                                    offset = Offset.Zero
                                    showJumpDialog = false
                                } else {
                                    inputErr = true
                                }
                            }) {
                                Text(appStr(R.string.ok))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { showJumpDialog = false }) { Text(appStr(R.string.cancel)) }
                        }
                    )
                }
            }
        }
    }
}
