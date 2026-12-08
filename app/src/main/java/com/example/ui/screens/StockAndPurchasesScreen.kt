package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.example.domain.export.ReportExporter
import com.example.ui.StoreUiState
import com.example.ui.components.EmptyStateCard
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerContainer
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessContainer
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningContainer

@Composable
fun StockAndPurchasesScreen(
    state: StoreUiState,
    initialTab: Int = 0,
    onSaveProduct: (
        id: Long,
        name: String,
        category: String,
        purchasePrice: Double,
        sellingPrice: Double,
        stockQuantity: Int,
        lowStockThreshold: Int,
        unit: String
    ) -> Unit,
    onDeleteProduct: (ProductEntity) -> Unit,
    onRecordPurchase: (
        productId: Long,
        supplierName: String,
        quantity: Int,
        unitPurchasePrice: Double,
        updateCostPrice: Boolean,
        note: String
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedTab by remember { mutableIntStateOf(initialTab) }
    LaunchedEffect(initialTab) {
        selectedTab = initialTab
    }

    var showProductDialog by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var deletingProduct by remember { mutableStateOf<ProductEntity?>(null) }
    var showPurchaseDialog by remember { mutableStateOf(false) }

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (selectedTab == 0) {
                        editingProduct = null
                        showProductDialog = true
                    } else {
                        showPurchaseDialog = true
                    }
                },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag(
                    if (selectedTab == 0) "fab_add_product" else "fab_add_purchase"
                )
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = if (selectedTab == 0) strings.addProductTitle else strings.recordPurchaseTitle
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            SingleChoiceSegmentedButtonRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("tab_products")
                ) {
                    Text(strings.productsTab)
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("tab_purchases")
                ) {
                    Text(strings.purchasesTab)
                }
            }

            if (selectedTab == 0) {
                ProductsListView(
                    products = state.products,
                    onEdit = {
                        editingProduct = it
                        showProductDialog = true
                    },
                    onDelete = { deletingProduct = it }
                )
            } else {
                PurchasesHistoryView(state = state)
            }
        }
    }

    if (showProductDialog) {
        ProductFormDialog(
            initial = editingProduct,
            onDismiss = { showProductDialog = false },
            onConfirm = { name, cat, cost, price, qty, threshold, unit ->
                onSaveProduct(
                    editingProduct?.id ?: 0L,
                    name,
                    cat,
                    cost,
                    price,
                    qty,
                    threshold,
                    unit
                )
                showProductDialog = false
            }
        )
    }

    deletingProduct?.let { product ->
        AlertDialog(
            onDismissRequest = { deletingProduct = null },
            title = { Text(strings.deleteLabel) },
            text = { Text("${strings.confirmDeleteProduct}\n\n${product.name}") },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteProduct(product)
                        deletingProduct = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
                ) {
                    Text(strings.deleteLabel)
                }
            },
            dismissButton = {
                TextButton(onClick = { deletingProduct = null }) {
                    Text(strings.cancelLabel)
                }
            }
        )
    }

    if (showPurchaseDialog) {
        RecordPurchaseDialog(
            products = state.products,
            onDismiss = { showPurchaseDialog = false },
            onConfirm = { prodId, supplier, qty, unitCost, updateCost, note ->
                onRecordPurchase(prodId, supplier, qty, unitCost, updateCost, note)
                showPurchaseDialog = false
            }
        )
    }
}

@Composable
private fun ProductsListView(
    products: List<ProductEntity>,
    onEdit: (ProductEntity) -> Unit,
    onDelete: (ProductEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var lowStockOnly by remember { mutableStateOf(false) }

    val categories = remember(products) {
        products.map { it.category }.distinct().sorted()
    }

    val filtered = remember(products, searchQuery, selectedCategory, lowStockOnly) {
        val q = searchQuery.trim()
        products.filter { prod ->
            val matchesQuery = q.isEmpty() || prod.name.contains(q, ignoreCase = true)
            val matchesCat = selectedCategory == null || prod.category == selectedCategory
            val matchesLow = !lowStockOnly || prod.stockQuantity <= prod.lowStockThreshold
            matchesQuery && matchesCat && matchesLow
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchProductsHint) },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("product_search_input")
            )
        }

        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedCategory == null && !lowStockOnly,
                        onClick = {
                            selectedCategory = null
                            lowStockOnly = false
                        },
                        label = { Text(strings.allCategories) }
                    )
                }
                item {
                    FilterChip(
                        selected = lowStockOnly,
                        onClick = { lowStockOnly = !lowStockOnly },
                        leadingIcon = {
                            Icon(
                                Icons.Default.WarningAmber,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(strings.lowStockOnly) }
                    )
                }
                items(categories) { category ->
                    FilterChip(
                        selected = selectedCategory == category,
                        onClick = {
                            selectedCategory = if (selectedCategory == category) null else category
                        },
                        label = { Text(category) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.Inventory2,
                    message = strings.noProductsFound
                )
            }
        } else {
            items(filtered, key = { it.id }) { product ->
                val isOut = product.stockQuantity <= 0
                val isLow = product.stockQuantity in 1..product.lowStockThreshold
                val badgeBg = when {
                    isOut -> StatusDangerContainer
                    isLow -> StatusWarningContainer
                    else -> StatusSuccessContainer
                }
                val badgeFg = when {
                    isOut -> StatusDanger
                    isLow -> StatusWarning
                    else -> StatusSuccess
                }
                val badgeLabel = when {
                    isOut -> strings.outOfStockBadge
                    isLow -> strings.lowStockBadge
                    else -> strings.inStockBadge
                }

                Card(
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
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = product.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = product.category,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = badgeBg
                            ) {
                                Text(
                                    text = "$badgeLabel • ${product.stockQuantity} ${product.unit}",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = badgeFg
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(
                                    text = "${strings.purchasePriceLabel}: ${ReportExporter.formatPkr(product.purchasePrice)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${strings.sellingPriceLabel}: ${ReportExporter.formatPkr(product.sellingPrice)}",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Row {
                                IconButton(onClick = { onEdit(product) }) {
                                    Icon(Icons.Default.Edit, contentDescription = strings.editLabel)
                                }
                                IconButton(onClick = { onDelete(product) }) {
                                    Icon(
                                        Icons.Default.DeleteOutline,
                                        contentDescription = strings.deleteLabel,
                                        tint = StatusDanger
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PurchasesHistoryView(state: StoreUiState) {
    val strings = LocalAppStrings.current
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 88.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (state.purchases.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Default.LocalShipping,
                    message = strings.noPurchasesYet
                )
            }
        } else {
            items(state.purchases, key = { it.id }) { purchase ->
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(purchase.productName, style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${strings.supplierNameLabel}: ${purchase.supplierName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "${purchase.quantity} × ${ReportExporter.formatPkr(purchase.unitPurchasePrice)} • ${ReportExporter.formatDateTime(purchase.timestamp)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = ReportExporter.formatPkr(purchase.totalCost),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ProductFormDialog(
    initial: ProductEntity?,
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        category: String,
        purchasePrice: Double,
        sellingPrice: Double,
        stockQuantity: Int,
        lowStockThreshold: Int,
        unit: String
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var category by remember { mutableStateOf(initial?.category ?: strings.productCategories.first()) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var purchasePriceText by remember { mutableStateOf(initial?.purchasePrice?.toBigDecimal()?.stripTrailingZeros()?.toPlainString() ?: "") }
    var sellingPriceText by remember { mutableStateOf(initial?.sellingPrice?.toBigDecimal()?.stripTrailingZeros()?.toPlainString() ?: "") }
    var quantityText by remember { mutableStateOf(initial?.stockQuantity?.toString() ?: "") }
    var thresholdText by remember { mutableStateOf(initial?.lowStockThreshold?.toString() ?: "5") }
    var unitText by remember { mutableStateOf(initial?.unit ?: "pcs") }

    val purchasePrice = purchasePriceText.toDoubleOrNull()
    val sellingPrice = sellingPriceText.toDoubleOrNull()
    val quantity = quantityText.toIntOrNull()
    val threshold = thresholdText.toIntOrNull() ?: 5
    val isValid = name.isNotBlank() &&
        purchasePrice != null && purchasePrice >= 0.0 &&
        sellingPrice != null && sellingPrice >= 0.0 &&
        quantity != null && quantity >= 0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (initial == null) strings.addProductTitle else strings.editProductTitle) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(strings.productNameLabel) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("product_name_input")
                )

                ExposedDropdownMenuBox(
                    expanded = categoryExpanded,
                    onExpandedChange = { categoryExpanded = !categoryExpanded }
                ) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text(strings.categoryLabel) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = categoryExpanded) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .menuAnchor(MenuAnchorType.PrimaryEditable)
                    )
                    ExposedDropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        strings.productCategories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = purchasePriceText,
                        onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) purchasePriceText = it },
                        label = { Text(strings.purchasePriceLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_cost_input")
                    )
                    OutlinedTextField(
                        value = sellingPriceText,
                        onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) sellingPriceText = it },
                        label = { Text(strings.sellingPriceLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_price_input")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { if (it.all(Char::isDigit)) quantityText = it },
                        label = { Text(strings.quantityLabel) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("product_qty_input")
                    )
                    OutlinedTextField(
                        value = unitText,
                        onValueChange = { unitText = it },
                        label = { Text(strings.unitLabel) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = thresholdText,
                    onValueChange = { if (it.all(Char::isDigit)) thresholdText = it },
                    label = { Text(strings.lowStockThresholdLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (isValid && purchasePrice != null && sellingPrice != null && quantity != null) {
                        onConfirm(name, category, purchasePrice, sellingPrice, quantity, threshold, unitText)
                    }
                },
                enabled = isValid,
                modifier = Modifier.testTag("save_product_button")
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RecordPurchaseDialog(
    products: List<ProductEntity>,
    onDismiss: () -> Unit,
    onConfirm: (
        productId: Long,
        supplierName: String,
        quantity: Int,
        unitPurchasePrice: Double,
        updateCostPrice: Boolean,
        note: String
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedProduct by remember { mutableStateOf(products.firstOrNull()) }
    var productExpanded by remember { mutableStateOf(false) }
    var supplierName by remember { mutableStateOf("") }
    var quantityText by remember { mutableStateOf("") }
    var unitCostText by remember {
        mutableStateOf(
            selectedProduct?.purchasePrice?.toBigDecimal()?.stripTrailingZeros()?.toPlainString() ?: ""
        )
    }
    var updateCostPrice by remember { mutableStateOf(true) }
    var note by remember { mutableStateOf("") }

    val qty = quantityText.toIntOrNull()
    val unitCost = unitCostText.toDoubleOrNull()
    val totalCost = (qty ?: 0) * (unitCost ?: 0.0)
    val isValid = selectedProduct != null &&
        supplierName.isNotBlank() &&
        qty != null && qty > 0 &&
        unitCost != null && unitCost >= 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.recordPurchaseTitle) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (products.isEmpty()) {
                    Text(strings.noProductsFound, color = MaterialTheme.colorScheme.error)
                } else {
                    ExposedDropdownMenuBox(
                        expanded = productExpanded,
                        onExpandedChange = { productExpanded = !productExpanded }
                    ) {
                        OutlinedTextField(
                            value = selectedProduct?.name ?: "",
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(strings.selectProductLabel) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = productExpanded) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(
                            expanded = productExpanded,
                            onDismissRequest = { productExpanded = false }
                        ) {
                            products.forEach { prod ->
                                DropdownMenuItem(
                                    text = { Text("${prod.name} (${prod.stockQuantity} ${prod.unit})") },
                                    onClick = {
                                        selectedProduct = prod
                                        unitCostText = prod.purchasePrice.toBigDecimal().stripTrailingZeros().toPlainString()
                                        productExpanded = false
                                    }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = supplierName,
                        onValueChange = { supplierName = it },
                        label = { Text(strings.supplierNameLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = quantityText,
                            onValueChange = { if (it.all(Char::isDigit)) quantityText = it },
                            label = { Text(strings.quantityLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = unitCostText,
                            onValueChange = { if (it.isEmpty() || it.matches(Regex("^\\d*\\.?\\d*$"))) unitCostText = it },
                            label = { Text(strings.unitCostPriceLabel) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(strings.totalPurchaseCostLabel, style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = ReportExporter.formatPkr(totalCost),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Checkbox(
                            checked = updateCostPrice,
                            onCheckedChange = { updateCostPrice = it }
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(strings.updateCostPriceToggle, style = MaterialTheme.typography.bodySmall)
                    }

                    OutlinedTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = { Text(strings.noteOptionalLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val prod = selectedProduct
                    if (isValid && prod != null && qty != null && unitCost != null) {
                        onConfirm(prod.id, supplierName, qty, unitCost, updateCostPrice, note)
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
