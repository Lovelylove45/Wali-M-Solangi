package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddCard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.KhataTransactionEntity
import com.example.data.local.entity.KhataTransactionType
import com.example.domain.accounting.CustomerAccountSummary
import com.example.domain.export.ReportExporter
import com.example.ui.StoreUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer

@Composable
fun KhataScreen(
    state: StoreUiState,
    onSaveCustomer: (id: Long, name: String, phone: String, openingBalance: Double) -> Unit,
    onDeleteCustomer: (CustomerEntity) -> Unit,
    onAddKhataTransaction: (customerId: Long, type: KhataTransactionType, amount: Double, note: String) -> Unit,
    onDeleteKhataTransaction: (KhataTransactionEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedCustomerId by remember { mutableStateOf<Long?>(null) }
    var showCustomerDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }
    var deletingCustomer by remember { mutableStateOf<CustomerEntity?>(null) }

    val selectedSummary = state.customerSummaries.firstOrNull { it.customer.id == selectedCustomerId }

    if (selectedSummary != null) {
        BackHandler { selectedCustomerId = null }
        CustomerKhataDetailScreen(
            summary = selectedSummary,
            onBack = { selectedCustomerId = null },
            onEditCustomer = {
                editingCustomer = selectedSummary.customer
                showCustomerDialog = true
            },
            onDeleteCustomer = { deletingCustomer = selectedSummary.customer },
            onAddTransaction = { type, amount, note ->
                onAddKhataTransaction(selectedSummary.customer.id, type, amount, note)
            },
            onDeleteTransaction = onDeleteKhataTransaction
        )
    } else {
        var searchQuery by remember { mutableStateOf("") }
        val filtered = remember(state.customerSummaries, searchQuery) {
            val q = searchQuery.trim()
            state.customerSummaries.filter {
                q.isEmpty() ||
                    it.customer.name.contains(q, ignoreCase = true) ||
                    it.customer.phone.contains(q, ignoreCase = true)
            }
        }

        Scaffold(
            floatingActionButton = {
                FloatingActionButton(
                    onClick = {
                        editingCustomer = null
                        showCustomerDialog = true
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("fab_add_customer")
                ) {
                    Icon(Icons.Default.Add, contentDescription = strings.addCustomerTitle)
                }
            }
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = strings.totalCustomerCredit,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f)
                                )
                                Text(
                                    text = ReportExporter.formatPkr(state.dashboardMetrics.totalCustomerCredit),
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }

                item {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchCustomerHint) },
                        leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (filtered.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Default.Person,
                            message = strings.noCustomersYet
                        )
                    }
                } else {
                    items(filtered, key = { it.customer.id }) { summary ->
                        CustomerKhataListItem(
                            summary = summary,
                            onClick = { selectedCustomerId = summary.customer.id }
                        )
                    }
                }
            }
        }
    }

    if (showCustomerDialog) {
        CustomerFormDialog(
            initial = editingCustomer,
            onDismiss = { showCustomerDialog = false },
            onConfirm = { name, phone, openingBalance ->
                onSaveCustomer(editingCustomer?.id ?: 0L, name, phone, openingBalance)
                showCustomerDialog = false
            }
        )
    }

    deletingCustomer?.let { customer ->
        AlertDialog(
            onDismissRequest = { deletingCustomer = null },
            title = { Text(strings.deleteLabel) },
            text = { Text("${strings.confirmDeleteCustomer}\n\n${customer.name}") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteCustomer(customer)
                        deletingCustomer = null
                        selectedCustomerId = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
                ) {
                    Text(strings.deleteLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingCustomer = null }) {
                    Text(strings.cancelLabel)
                }
            }
        )
    }
}

@Composable
private fun CustomerKhataListItem(
    summary: CustomerAccountSummary,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val balanceColor = if (summary.remainingBalance > 0.0) StatusDanger else StatusSuccess

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .testTag("customer_card_${summary.customer.id}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = summary.customer.name,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (summary.customer.phone.isNotBlank()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                Icons.Default.Phone,
                                contentDescription = null,
                                modifier = Modifier.size(13.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = summary.customer.phone,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = strings.remainingBalanceLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = ReportExporter.formatPkr(summary.remainingBalance),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = balanceColor
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "${strings.previousBalanceLabel}: ${ReportExporter.formatPkr(summary.previousBalance)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${strings.newCreditPurchasesLabel}: ${ReportExporter.formatPkr(summary.newCreditPurchases)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusDanger
                )
                Text(
                    text = "${strings.paymentsReceivedLabel}: ${ReportExporter.formatPkr(summary.paymentsReceived)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = StatusSuccess
                )
            }
        }
    }
}

@Composable
private fun CustomerKhataDetailScreen(
    summary: CustomerAccountSummary,
    onBack: () -> Unit,
    onEditCustomer: () -> Unit,
    onDeleteCustomer: () -> Unit,
    onAddTransaction: (KhataTransactionType, Double, String) -> Unit,
    onDeleteTransaction: (KhataTransactionEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    var transactionDialogType by remember { mutableStateOf<KhataTransactionType?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    Column {
                        Text(
                            text = summary.customer.name,
                            style = MaterialTheme.typography.titleLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (summary.customer.phone.isNotBlank()) {
                            Text(
                                text = summary.customer.phone,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
                Row {
                    IconButton(onClick = onEditCustomer) {
                        Icon(Icons.Default.Edit, contentDescription = strings.editLabel)
                    }
                    IconButton(onClick = onDeleteCustomer) {
                        Icon(Icons.Default.DeleteOutline, contentDescription = strings.deleteLabel, tint = StatusDanger)
                    }
                }
            }
        }

        // Balance Formula Card: Remaining Balance = Previous Balance + New Credit - Payments Received
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BalanceFormulaRow(strings.previousBalanceLabel, summary.previousBalance)
                    BalanceFormulaRow("+ ${strings.newCreditPurchasesLabel}", summary.newCreditPurchases, StatusDanger)
                    BalanceFormulaRow("- ${strings.paymentsReceivedLabel}", summary.paymentsReceived, StatusSuccess)
                    HorizontalDivider()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.remainingBalanceLabel,
                            style = MaterialTheme.typography.titleMedium
                        )
                        Text(
                            text = ReportExporter.formatPkr(summary.remainingBalance),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = if (summary.remainingBalance > 0.0) StatusDanger else StatusSuccess
                        )
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { transactionDialogType = KhataTransactionType.CREDIT },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("khata_add_credit_button")
                ) {
                    Icon(Icons.Default.AddCard, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.addCreditBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Button(
                    onClick = { transactionDialogType = KhataTransactionType.PAYMENT },
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("khata_receive_payment_button")
                ) {
                    Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.receivePaymentBtn, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        item {
            Text(
                text = strings.transactionHistoryTitle,
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (summary.transactions.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AccountBalanceWallet,
                    message = strings.noTransactionsYet
                )
            }
        } else {
            items(summary.transactions, key = { it.id }) { tx ->
                val isCredit = tx.type == KhataTransactionType.CREDIT.name
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isCredit) StatusDangerContainer else StatusSuccessContainer
                            ) {
                                Text(
                                    text = if (isCredit) strings.creditEntryTag else strings.paymentEntryTag,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCredit) StatusDanger else StatusSuccess
                                )
                            }
                            if (tx.note.isNotBlank()) {
                                Text(tx.note, style = MaterialTheme.typography.bodySmall)
                            }
                            Text(
                                text = ReportExporter.formatDateTime(tx.timestamp),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = (if (isCredit) "+ " else "- ") + ReportExporter.formatPkr(tx.amount),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (isCredit) StatusDanger else StatusSuccess
                            )
                            if (tx.saleId == null) {
                                IconButton(onClick = { onDeleteTransaction(tx) }) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = strings.deleteLabel,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    transactionDialogType?.let { type ->
        KhataTransactionDialog(
            type = type,
            onDismiss = { transactionDialogType = null },
            onConfirm = { amount, note ->
                onAddTransaction(type, amount, note)
                transactionDialogType = null
            }
        )
    }
}

@Composable
private fun BalanceFormulaRow(
    label: String,
    amount: Double,
    color: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = ReportExporter.formatPkr(amount),
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = color
        )
    }
}

@Composable
private fun CustomerFormDialog(
    initial: CustomerEntity?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, phone: String, openingBalance: Double) -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var phone by remember { mutableStateOf(initial?.phone ?: "") }
    var openingBalanceText by remember {
        mutableStateOf(
            initial?.openingBalance?.toBigDecimal()?.stripTrailingZeros()?.toPlainString() ?: "0"
        )
    }

    val openingBalance = openingBalanceText.toDoubleOrNull()
    val isValid = name.isNotBlank() && openingBalance != null && openingBalance >= 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addCustomerTitle else strings.editCustomerTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.customerNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(strings.mobileNumberLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = openingBalanceText,
                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) openingBalanceText = it },
                    label = { Text(strings.previousBalanceLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid && openingBalance != null) {
                        onConfirm(name, phone, openingBalance)
                    }
                },
                enabled = isValid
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

@Composable
private fun KhataTransactionDialog(
    type: KhataTransactionType,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, note: String) -> Unit
) {
    val strings = LocalAppStrings.current
    var amountText by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val amount = amountText.toDoubleOrNull()
    val isValid = amount != null && amount > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (type == KhataTransactionType.CREDIT) strings.addCreditBtn
                else strings.receivePaymentBtn
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) amountText = it },
                    label = { Text(strings.amountLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(strings.noteOptionalLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (isValid && amount != null) onConfirm(amount, note) },
                enabled = isValid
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
