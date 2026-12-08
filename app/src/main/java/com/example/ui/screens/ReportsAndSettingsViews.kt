package com.example.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.TableChart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.preferences.AppLanguage
import com.example.domain.export.ReportExporter
import com.example.domain.export.ReportTable
import com.example.domain.export.ReportType
import com.example.ui.StoreUiState
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.StatusDanger
import kotlinx.coroutines.launch

@Composable
fun ReportsView(
    buildReportTable: (ReportType) -> ReportTable,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var pendingSaveReport by remember { mutableStateOf<Pair<ReportTable, Boolean>?>(null) }
    var previewTable by remember { mutableStateOf<ReportTable?>(null) }

    val saveDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("*/*")
    ) { uri ->
        val pending = pendingSaveReport
        pendingSaveReport = null
        if (uri != null && pending != null) {
            val (table, isPdf) = pending
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    if (isPdf) ReportExporter.writePdfToStream(table, out)
                    else ReportExporter.writeCsvToStream(table, out)
                }
            }.onSuccess {
                onNotify(if (isPdf) "PDF saved" else "Excel CSV saved")
            }.onFailure {
                onNotify(it.message ?: "Export failed")
            }
        }
    }

    val reportItems = listOf(
        ReportType.DAILY_SALES to strings.reportDailySales,
        ReportType.MONTHLY_SALES to strings.reportMonthlySales,
        ReportType.PRODUCT_STOCK to strings.reportProductStock,
        ReportType.CUSTOMER_KHATA to strings.reportCustomerKhata,
        ReportType.PURCHASES to strings.reportPurchases,
        ReportType.EXPENSES to strings.reportExpenses,
        ReportType.PROFIT_AND_LOSS to strings.reportProfitLoss
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(reportItems) { (type, title) ->
            val slug = type.name.lowercase()
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { previewTable = buildReportTable(type) }) {
                            Icon(Icons.Default.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.previewReportBtn)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                val table = buildReportTable(type)
                                pendingSaveReport = table to true
                                saveDocumentLauncher.launch("${slug}_report.pdf")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_pdf_$slug")
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.exportPdfBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                val table = buildReportTable(type)
                                pendingSaveReport = table to false
                                saveDocumentLauncher.launch("${slug}_report.csv")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_csv_$slug")
                        ) {
                            Icon(Icons.Default.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.exportExcelCsvBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val table = buildReportTable(type)
                                runCatching {
                                    val intent = ReportExporter.createShareFileIntent(
                                        context = context,
                                        fileName = "${slug}_report.pdf",
                                        mimeType = "application/pdf"
                                    ) { out -> ReportExporter.writePdfToStream(table, out) }
                                    context.startActivity(Intent.createChooser(intent, strings.sharePdfBtn))
                                }.onFailure { onNotify(it.message ?: "Share failed") }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.sharePdfBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Button(
                            onClick = {
                                val table = buildReportTable(type)
                                runCatching {
                                    val intent = ReportExporter.createShareFileIntent(
                                        context = context,
                                        fileName = "${slug}_report.csv",
                                        mimeType = "text/csv"
                                    ) { out -> ReportExporter.writeCsvToStream(table, out) }
                                    context.startActivity(Intent.createChooser(intent, strings.shareCsvBtn))
                                }.onFailure { onNotify(it.message ?: "Share failed") }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.shareCsvBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    previewTable?.let { table ->
        AlertDialog(
            onDismissRequest = { previewTable = null },
            title = { Text(table.title, style = MaterialTheme.typography.titleMedium) },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(table.subtitle, style = MaterialTheme.typography.labelSmall)
                    HorizontalDivider()
                    Text(
                        text = table.headers.joinToString(" | "),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    if (table.rows.isEmpty()) {
                        Text("—", style = MaterialTheme.typography.bodySmall)
                    } else {
                        table.rows.take(30).forEach { row ->
                            Text(
                                text = row.joinToString(" | "),
                                style = MaterialTheme.typography.bodySmall
                            )
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        }
                    }
                    if (table.summaryLines.isNotEmpty()) {
                        HorizontalDivider()
                        table.summaryLines.forEach { line ->
                            Text(
                                text = line,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { previewTable = null }) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
fun SettingsView(
    state: StoreUiState,
    onLanguageSelected: (AppLanguage) -> Unit,
    onUpdateStoreProfile: (String, String, String) -> Unit,
    onSetPin: (String) -> Unit,
    onRemovePin: () -> Unit,
    onLockNow: () -> Unit,
    onExportBackupJson: suspend () -> Result<String>,
    onRestoreBackupJson: (String, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var storeName by remember(state.settings.storeName) { mutableStateOf(state.settings.storeName) }
    var storePhone by remember(state.settings.storePhone) { mutableStateOf(state.settings.storePhone) }
    var storeAddress by remember(state.settings.storeAddress) { mutableStateOf(state.settings.storeAddress) }

    var showPinDialog by remember { mutableStateOf(false) }
    var pendingRestoreJson by remember { mutableStateOf<String?>(null) }

    val saveBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onExportBackupJson().onSuccess { json ->
                    runCatching {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        }
                    }.onSuccess {
                        onNotify(strings.backupSuccessMsg)
                    }.onFailure {
                        onNotify(it.message ?: "Backup failed")
                    }
                }.onFailure {
                    onNotify(it.message ?: "Backup failed")
                }
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            }.onSuccess { json ->
                if (!json.isNullOrBlank()) {
                    pendingRestoreJson = json
                }
            }.onFailure {
                onNotify(it.message ?: "Unable to read backup file")
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Language Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Language, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.languageTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = state.settings.language == AppLanguage.ENGLISH,
                            onClick = { onLanguageSelected(AppLanguage.ENGLISH) },
                            shape = SegmentedButtonDefaults.itemShape(0, 2),
                            modifier = Modifier.testTag("lang_english_button")
                        ) {
                            Text(strings.englishLabel)
                        }
                        SegmentedButton(
                            selected = state.settings.language == AppLanguage.URDU,
                            onClick = { onLanguageSelected(AppLanguage.URDU) },
                            shape = SegmentedButtonDefaults.itemShape(1, 2),
                            modifier = Modifier.testTag("lang_urdu_button")
                        ) {
                            Text(strings.urduLabel)
                        }
                    }
                }
            }
        }

        // Security PIN Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column {
                            Text(strings.securityPinTitle, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = if (state.settings.isPinEnabled) strings.pinStatusEnabled else strings.pinStatusDisabled,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { showPinDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("set_pin_button")
                        ) {
                            Text(
                                if (state.settings.isPinEnabled) strings.changePinBtn else strings.setPinBtn,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (state.settings.isPinEnabled) {
                            OutlinedButton(
                                onClick = onRemovePin,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(strings.disablePinBtn, color = StatusDanger, maxLines = 1)
                            }
                        }
                    }
                    if (state.settings.isPinEnabled) {
                        OutlinedButton(
                            onClick = onLockNow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.lockNowBtn)
                        }
                    }
                }
            }
        }

        // Backup & Restore Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.backupRestoreTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { saveBackupLauncher.launch("general_store_backup.json") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_backup_button")
                        ) {
                            Icon(Icons.Default.Backup, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.backupDataBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    onExportBackupJson().onSuccess { json ->
                                        runCatching {
                                            val intent = ReportExporter.createShareFileIntent(
                                                context = context,
                                                fileName = "general_store_backup.json",
                                                mimeType = "application/json"
                                            ) { out -> out.write(json.toByteArray(Charsets.UTF_8)) }
                                            context.startActivity(Intent.createChooser(intent, strings.shareBackupBtn))
                                        }.onFailure { onNotify(it.message ?: "Share failed") }
                                    }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.shareBackupBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    OutlinedButton(
                        onClick = { openBackupLauncher.launch(arrayOf("application/json", "*/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("restore_backup_button")
                    ) {
                        Icon(Icons.Default.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.restoreDataBtn)
                    }
                }
            }
        }

        // Store Profile Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Default.Store, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.storeProfileTitle, style = MaterialTheme.typography.titleMedium)
                    }
                    OutlinedTextField(
                        value = storeName,
                        onValueChange = { storeName = it },
                        label = { Text(strings.storeNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = storePhone,
                        onValueChange = { storePhone = it },
                        label = { Text(strings.storePhoneLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = storeAddress,
                        onValueChange = { storeAddress = it },
                        label = { Text(strings.storeAddressLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = { onUpdateStoreProfile(storeName, storePhone, storeAddress) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(strings.saveLabel)
                    }
                }
            }
        }
    }

    if (showPinDialog) {
        SetPinDialog(
            onDismiss = { showPinDialog = false },
            onConfirm = { pin ->
                onSetPin(pin)
                showPinDialog = false
            }
        )
    }

    pendingRestoreJson?.let { json ->
        AlertDialog(
            onDismissRequest = { pendingRestoreJson = null },
            title = { Text(strings.restoreDataBtn) },
            text = { Text(strings.restoreConfirmMsg) },
            confirmButton = {
                Button(
                    onClick = {
                        onRestoreBackupJson(json, strings.restoreSuccessMsg)
                        pendingRestoreJson = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Text(strings.confirmLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRestoreJson = null }) {
                    Text(strings.cancelLabel)
                }
            }
        )
    }
}

@Composable
private fun SetPinDialog(
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var pin1 by remember { mutableStateOf("") }
    var pin2 by remember { mutableStateOf("") }
    var showError by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.securityPinTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = pin1,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin1 = it },
                    label = { Text(strings.createPinPrompt) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = pin2,
                    onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) pin2 = it },
                    label = { Text(strings.confirmPinPrompt) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (showError) {
                    Text(
                        text = strings.pinMismatchError,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (pin1.length == 4 && pin1 == pin2) {
                        onConfirm(pin1)
                    } else {
                        showError = true
                    }
                }
            ) {
                Text(strings.saveLabel)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelLabel)
            }
        }
    )
}
