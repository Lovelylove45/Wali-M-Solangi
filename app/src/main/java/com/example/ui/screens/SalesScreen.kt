package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SalePaymentType
import com.example.data.repository.CartLineRequest
import com.example.domain.accounting.StoreAccounting
import com.example.domain.export.ReportExporter
import com.example.ui.StoreUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer

enum class SalesPeriodFilter {
    TODAY, WEEK, MONTH, ALL
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SalesScreen(
    state: StoreUiState,
    initialTab: Int = 0,
    onRecordSale: (
        items: List<CartLineRequest>,
        paymentType: SalePaymentType,
        customerId: Long?,
        paidAmountInput: Double?,
        note: String,
        onCompleted: () -> Unit
    ) -> Unit,
    onViewReceipt: (SaleEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    LaunchedEffect(initialTab) {
        selectedTab = initialTab
    }

    Column(modifier = Modifier.fillMaxSize()) {
        SingleChoiceSegmentedButtonRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            SegmentedButton(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                shape = SegmentedButtonDefaults.itemShape(0, 2),
                modifier = Modifier.testTag("tab_new_sale")
            ) {
                Text(strings.newBillTitle)
            }
            SegmentedButton(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                shape = SegmentedButtonDefaults.itemShape(1, 2),
                modifier = Modifier.testTag("tab_sales_history")
            ) {
                Text(strings.salesHistoryTitle)
            }
        }

        if (selectedTab == 0) {
            NewSaleBuilder(
                state = state,
                onRecordSale = onRecordSale
            )
        } else {
            SalesHistoryList(
                state = state,
                onViewReceipt = onViewReceipt
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NewSaleBuilder(
    state: StoreUiState,
    onRecordSale: (
        items: List<CartLineRequest>,
        paymentType: SalePaymentType,
        customerId: Long?,
        paidAmountInput: Double?,
        note: String,
        onCompleted: () -> Unit
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    val cartQuantities = remember { mutableStateMapOf<Long, Int>() }
    var paymentType by remember { mutableStateOf(SalePaymentType.CASH) }
    var selectedCustomerId by remember { mutableStateOf<Long?>(null) }
    var customerDropdownOpen by remember { mutableStateOf(false) }
    var paidNowText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }

    val productsById = remember(state.products) { state.products.associateBy { it.id } }
    val cartLines = cartQuantities.entries.mapNotNull { (productId, qty) ->
        val prod = productsById[productId]
        if (prod != null && qty > 0) CartLineRequest(prod, qty.coerceAtMost(prod.stockQuantity)) else null
    }
    val totalBill = cartLines.sumOf { it.quantity * it.unitSellingPrice }
    val totalProfit = cartLines.sumOf { it.quantity * (it.unitSellingPrice - it.product.purchasePrice) }
    val paidNow = paidNowText.toDoubleOrNull()?.coerceIn(0.0, totalBill) ?: 0.0
    val creditAmount = if (paymentType == SalePaymentType.CREDIT) (totalBill - paidNow).coerceAtLeast(0.0) else 0.0

    val filteredProducts = remember(state.products, searchQuery) {
        val q = searchQuery.trim()
        state.products.filter { prod ->
            prod.stockQuantity > 0 && (q.isEmpty() || prod.name.contains(q, ignoreCase = true))
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Cart Summary Card
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (cartLines.isEmpty()) {
                        Text(
                            text = strings.cartEmptyHint,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        cartLines.forEach { line ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = line.product.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${ReportExporter.formatPkr(line.unitSellingPrice)} × ${line.quantity}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            val next = line.quantity - 1
                                            if (next <= 0) cartQuantities.remove(line.product.id)
                                            else cartQuantities[line.product.id] = next
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.Remove, contentDescription = "Decrease")
                                    }
                                    Text(
                                        text = line.quantity.toString(),
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        modifier = Modifier.padding(horizontal = 6.dp)
                                    )
                                    IconButton(
                                        onClick = {
                                            if (line.quantity < line.product.stockQuantity) {
                                                cartQuantities[line.product.id] = line.quantity + 1
                                            }
                                        },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = "Increase")
                                    }
                                    IconButton(
                                        onClick = { cartQuantities.remove(line.product.id) },
                                        modifier = Modifier.size(36.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.DeleteOutline,
                                            contentDescription = "Remove",
                                            tint = StatusDanger
                                        )
                                    }
                                }
                            }
                        }

                        HorizontalDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(strings.totalBill, style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = ReportExporter.formatPkr(totalBill),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(strings.estimatedProfit, style = MaterialTheme.typography.bodySmall)
                            Text(
                                text = ReportExporter.formatPkr(totalProfit),
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = StatusSuccess
                            )
                        }

                        // Payment Type Selector
                        Text(strings.paymentMethod, style = MaterialTheme.typography.labelLarge)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            SegmentedButton(
                                selected = paymentType == SalePaymentType.CASH,
                                onClick = { paymentType = SalePaymentType.CASH },
                                shape = SegmentedButtonDefaults.itemShape(0, 2)
                            ) {
                                Text(strings.cashSale)
                            }
                            SegmentedButton(
                                selected = paymentType == SalePaymentType.CREDIT,
                                onClick = { paymentType = SalePaymentType.CREDIT },
                                shape = SegmentedButtonDefaults.itemShape(1, 2)
                            ) {
                                Text(strings.creditKhataSale)
                            }
                        }

                        if (paymentType == SalePaymentType.CREDIT) {
                            val selectedSummary = state.customerSummaries.firstOrNull { it.customer.id == selectedCustomerId }
                            ExposedDropdownMenuBox(
                                expanded = customerDropdownOpen,
                                onExpandedChange = { customerDropdownOpen = !customerDropdownOpen }
                            ) {
                                OutlinedTextField(
                                    value = selectedSummary?.let {
                                        "${it.customer.name} (${ReportExporter.formatPkr(it.remainingBalance)})"
                                    } ?: "",
                                    onValueChange = {},
                                    readOnly = true,
                                    label = { Text(strings.selectCustomer) },
                                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = customerDropdownOpen) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                                )
                                ExposedDropdownMenu(
                                    expanded = customerDropdownOpen,
                                    onDismissRequest = { customerDropdownOpen = false }
                                ) {
                                    state.customerSummaries.forEach { summary ->
                                        DropdownMenuItem(
                                            text = {
                                                Text("${summary.customer.name} • ${summary.customer.phone}")
                                            },
                                            onClick = {
                                                selectedCustomerId = summary.customer.id
                                                customerDropdownOpen = false
                                            }
                                        )
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = paidNowText,
                                onValueChange = { input ->
                                    if (input.isEmpty() || input.matches(Regex("^\\d*\\.?\\d*$"))) {
                                        paidNowText = input
                                    }
                                },
                                label = { Text(strings.paidNowOptional) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                text = "${strings.addedToKhataAmount}: ${ReportExporter.formatPkr(creditAmount)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = StatusDanger
                            )
                        }

                        OutlinedTextField(
                            value = noteText,
                            onValueChange = { noteText = it },
                            label = { Text(strings.noteOptionalLabel) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )

                        Button(
                            onClick = {
                                onRecordSale(
                                    cartLines,
                                    paymentType,
                                    if (paymentType == SalePaymentType.CREDIT) selectedCustomerId else null,
                                    if (paymentType == SalePaymentType.CREDIT) paidNow else totalBill,
                                    noteText
                                ) {
                                    cartQuantities.clear()
                                    paidNowText = ""
                                    noteText = ""
                                    paymentType = SalePaymentType.CASH
                                }
                            },
                            enabled = cartLines.isNotEmpty() &&
                                (paymentType == SalePaymentType.CASH || selectedCustomerId != null),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("complete_sale_button")
                        ) {
                            Icon(Icons.Default.ReceiptLong, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(strings.completeSale)
                        }
                    }
                }
            }
        }

        // Product Search & Selection List
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchProductsHint) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (filteredProducts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.AddShoppingCart,
                    message = strings.noProductsFound
                )
            }
        } else {
            items(filteredProducts, key = { it.id }) { product ->
                val qtyInCart = cartQuantities[product.id] ?: 0
                ProductSalePickerRow(
                    product = product,
                    qtyInCart = qtyInCart,
                    onAdd = {
                        if (qtyInCart < product.stockQuantity) {
                            cartQuantities[product.id] = qtyInCart + 1
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ProductSalePickerRow(
    product: ProductEntity,
    qtyInCart: Int,
    onAdd: () -> Unit
) {
    val strings = LocalAppStrings.current
    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${product.category} • ${product.stockQuantity} ${product.unit}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = ReportExporter.formatPkr(product.sellingPrice),
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Button(
                    onClick = onAdd,
                    enabled = qtyInCart < product.stockQuantity,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(40.dp)
                ) {
                    Text(if (qtyInCart > 0) "${strings.addToCart} ($qtyInCart)" else strings.addToCart)
                }
            }
        }
    }
}

@Composable
private fun SalesHistoryList(
    state: StoreUiState,
    onViewReceipt: (SaleEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    var filter by remember { mutableStateOf(SalesPeriodFilter.TODAY) }
    val now = System.currentTimeMillis()
    val filteredSales = remember(state.sales, filter, now) {
        val cutoff = when (filter) {
            SalesPeriodFilter.TODAY -> StoreAccounting.startOfTodayMillis(now)
            SalesPeriodFilter.WEEK -> StoreAccounting.startOfWeekMillis(now)
            SalesPeriodFilter.MONTH -> StoreAccounting.startOfMonthMillis(now)
            SalesPeriodFilter.ALL -> 0L
        }
        state.sales.filter { it.timestamp >= cutoff }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val options = listOf(
                    SalesPeriodFilter.TODAY to strings.filterToday,
                    SalesPeriodFilter.WEEK to strings.filterWeek,
                    SalesPeriodFilter.MONTH to strings.filterMonth,
                    SalesPeriodFilter.ALL to strings.filterAll
                )
                items(options) { (period, label) ->
                    FilterChip(
                        selected = filter == period,
                        onClick = { filter = period },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filteredSales.isNotEmpty()) {
            item {
                val sumRevenue = filteredSales.sumOf { it.totalAmount }
                val sumProfit = filteredSales.sumOf { it.totalProfit }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(strings.totalSales, style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = ReportExporter.formatPkr(sumRevenue),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(strings.profitLabel, style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = ReportExporter.formatPkr(sumProfit),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = StatusSuccess
                            )
                        }
                    }
                }
            }
        }

        if (filteredSales.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.PointOfSale,
                    message = strings.noSalesInPeriod
                )
            }
        } else {
            items(filteredSales, key = { it.id }) { sale ->
                val itemCount = state.saleItemsBySaleId[sale.id]?.sumOf { it.quantity } ?: 0
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onViewReceipt(sale) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = "#${sale.receiptNumber}",
                                style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                            )
                            Text(
                                text = ReportExporter.formatDateTime(sale.timestamp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (sale.creditAmount > 0.0) StatusDangerContainer else StatusSuccessContainer
                                ) {
                                    Text(
                                        text = if (sale.creditAmount > 0.0) {
                                            sale.customerName ?: strings.creditKhataSale
                                        } else {
                                            strings.cashSale
                                        },
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (sale.creditAmount > 0.0) StatusDanger else StatusSuccess
                                    )
                                }
                                Text(
                                    text = "$itemCount ${strings.billItemsCount}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = ReportExporter.formatPkr(sale.totalAmount),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "+${ReportExporter.formatPkr(sale.totalProfit)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = StatusSuccess
                            )
                        }
                    }
                }
            }
        }
    }
}
