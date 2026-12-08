package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.StoreDatabase
import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.ExpenseCategory
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.KhataTransactionEntity
import com.example.data.local.entity.KhataTransactionType
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SaleItemEntity
import com.example.data.local.entity.SalePaymentType
import com.example.data.preferences.AppLanguage
import com.example.data.preferences.StorePreferences
import com.example.data.preferences.StoreSettings
import com.example.data.repository.CartLineRequest
import com.example.data.repository.SaleWithItems
import com.example.data.repository.StoreRepository
import com.example.domain.accounting.CustomerAccountSummary
import com.example.domain.accounting.DashboardMetrics
import com.example.domain.accounting.ProfitAndLossSummary
import com.example.domain.accounting.StoreAccounting
import com.example.domain.export.ReportExporter
import com.example.domain.export.ReportTable
import com.example.domain.export.ReportType
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class StoreUiState(
    val isLoading: Boolean = true,
    val settings: StoreSettings = StoreSettings(),
    val products: List<ProductEntity> = emptyList(),
    val sales: List<SaleEntity> = emptyList(),
    val saleItemsBySaleId: Map<Long, List<SaleItemEntity>> = emptyMap(),
    val purchases: List<PurchaseEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val customerSummaries: List<CustomerAccountSummary> = emptyList(),
    val dashboardMetrics: DashboardMetrics = DashboardMetrics(
        totalSales = 0.0,
        totalPurchases = 0.0,
        totalExpenses = 0.0,
        totalGrossProfit = 0.0,
        totalNetProfit = 0.0,
        availableStockUnits = 0,
        availableStockValue = 0.0,
        lowStockCount = 0,
        totalCustomerCredit = 0.0,
        todaySales = 0.0,
        todayGrossProfit = 0.0,
        todayNetProfit = 0.0
    ),
    val profitAndLoss: ProfitAndLossSummary = ProfitAndLossSummary(
        0.0, 0.0, 0.0, 0.0,
        0.0, 0.0, 0.0, 0.0,
        0.0, 0.0, 0.0, 0.0,
        0.0, 0.0, 0.0, 0.0,
        0.0, 0.0, 0.0, 0.0
    )
)

class StoreViewModel(application: Application) : AndroidViewModel(application) {

    private val database = StoreDatabase.getInstance(application)
    private val repository = StoreRepository(database)
    private val preferences = StorePreferences(application)

    private val _isLocked = MutableStateFlow(false)
    val isLocked: StateFlow<Boolean> = _isLocked.asStateFlow()

    private val _pinError = MutableStateFlow(false)
    val pinError: StateFlow<Boolean> = _pinError.asStateFlow()

    private val _events = MutableSharedFlow<String>()
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _activeReceipt = MutableStateFlow<SaleWithItems?>(null)
    val activeReceipt: StateFlow<SaleWithItems?> = _activeReceipt.asStateFlow()

    private var initialPinChecked = false

    private val baseDataFlow = combine(
        repository.productsFlow,
        repository.salesFlow,
        repository.saleItemsFlow,
        repository.purchasesFlow,
        repository.expensesFlow
    ) { products, sales, saleItems, purchases, expenses ->
        BaseDataBundle(products, sales, saleItems, purchases, expenses)
    }

    val uiState: StateFlow<StoreUiState> = combine(
        baseDataFlow,
        repository.customersFlow,
        repository.khataTransactionsFlow,
        preferences.settingsFlow
    ) { base, customers, khataTx, settings ->
        if (!initialPinChecked) {
            initialPinChecked = true
            if (settings.isPinEnabled) {
                _isLocked.value = true
            }
        }
        val summaries = StoreAccounting.buildCustomerSummaries(customers, khataTx)
        val now = System.currentTimeMillis()
        val dashboard = StoreAccounting.calculateDashboardMetrics(
            products = base.products,
            sales = base.sales,
            purchases = base.purchases,
            expenses = base.expenses,
            customerSummaries = summaries,
            nowMillis = now
        )
        val pnl = StoreAccounting.calculateProfitAndLoss(
            sales = base.sales,
            expenses = base.expenses,
            khataTransactions = khataTx,
            customerSummaries = summaries,
            nowMillis = now
        )
        StoreUiState(
            isLoading = false,
            settings = settings,
            products = base.products,
            sales = base.sales,
            saleItemsBySaleId = base.saleItems.groupBy { it.saleId },
            purchases = base.purchases,
            expenses = base.expenses,
            customerSummaries = summaries,
            dashboardMetrics = dashboard,
            profitAndLoss = pnl
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = StoreUiState()
    )

    fun saveProduct(
        id: Long = 0L,
        name: String,
        category: String,
        purchasePrice: Double,
        sellingPrice: Double,
        stockQuantity: Int,
        lowStockThreshold: Int,
        unit: String
    ) {
        viewModelScope.launch {
            repository.saveProduct(
                id = id,
                name = name,
                category = category,
                purchasePrice = purchasePrice,
                sellingPrice = sellingPrice,
                stockQuantity = stockQuantity,
                lowStockThreshold = lowStockThreshold,
                unit = unit
            ).onSuccess {
                _events.emit("Product saved")
            }.onFailure { err ->
                _events.emit(err.message ?: "Could not save product")
            }
        }
    }

    fun deleteProduct(product: ProductEntity) {
        viewModelScope.launch {
            repository.deleteProduct(product)
                .onSuccess { _events.emit("Product deleted") }
                .onFailure { _events.emit(it.message ?: "Could not delete product") }
        }
    }

    fun recordPurchase(
        productId: Long,
        supplierName: String,
        quantity: Int,
        unitPurchasePrice: Double,
        updateCostPrice: Boolean,
        note: String
    ) {
        viewModelScope.launch {
            repository.recordPurchase(
                productId = productId,
                supplierName = supplierName,
                quantity = quantity,
                unitPurchasePrice = unitPurchasePrice,
                updateProductCostPrice = updateCostPrice,
                note = note
            ).onSuccess {
                _events.emit("Purchase recorded & stock updated")
            }.onFailure {
                _events.emit(it.message ?: "Could not record purchase")
            }
        }
    }

    fun recordSale(
        items: List<CartLineRequest>,
        paymentType: SalePaymentType,
        customerId: Long?,
        paidAmountInput: Double?,
        note: String,
        onCompleted: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.recordSale(
                items = items,
                paymentType = paymentType,
                customerId = customerId,
                paidAmountInput = paidAmountInput,
                note = note
            ).onSuccess { saleWithItems ->
                _activeReceipt.value = saleWithItems
                onCompleted()
            }.onFailure {
                _events.emit(it.message ?: "Could not complete sale")
            }
        }
    }

    fun openReceipt(sale: SaleEntity) {
        val items = uiState.value.saleItemsBySaleId[sale.id].orEmpty()
        _activeReceipt.value = SaleWithItems(sale, items)
    }

    fun dismissReceipt() {
        _activeReceipt.value = null
    }

    fun saveCustomer(
        id: Long = 0L,
        name: String,
        phone: String,
        openingBalance: Double
    ) {
        viewModelScope.launch {
            repository.saveCustomer(id, name, phone, openingBalance)
                .onSuccess { _events.emit("Customer account saved") }
                .onFailure { _events.emit(it.message ?: "Could not save customer") }
        }
    }

    fun deleteCustomer(customer: CustomerEntity) {
        viewModelScope.launch {
            repository.deleteCustomer(customer)
                .onSuccess { _events.emit("Customer deleted") }
                .onFailure { _events.emit(it.message ?: "Could not delete customer") }
        }
    }

    fun addKhataTransaction(
        customerId: Long,
        type: KhataTransactionType,
        amount: Double,
        note: String
    ) {
        viewModelScope.launch {
            repository.addKhataTransaction(customerId, type, amount, note)
                .onSuccess {
                    val label = if (type == KhataTransactionType.CREDIT) "Credit added" else "Payment received"
                    _events.emit(label)
                }
                .onFailure { _events.emit(it.message ?: "Could not record Khata entry") }
        }
    }

    fun deleteKhataTransaction(transaction: KhataTransactionEntity) {
        viewModelScope.launch {
            repository.deleteKhataTransaction(transaction)
                .onSuccess { _events.emit("Transaction removed") }
                .onFailure { _events.emit(it.message ?: "Could not remove transaction") }
        }
    }

    fun addExpense(
        category: ExpenseCategory,
        title: String,
        amount: Double,
        note: String
    ) {
        viewModelScope.launch {
            repository.addExpense(category, title, amount, note)
                .onSuccess { _events.emit("Expense recorded") }
                .onFailure { _events.emit(it.message ?: "Could not record expense") }
        }
    }

    fun deleteExpense(expense: ExpenseEntity) {
        viewModelScope.launch {
            repository.deleteExpense(expense)
                .onSuccess { _events.emit("Expense deleted") }
                .onFailure { _events.emit(it.message ?: "Could not delete expense") }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch {
            preferences.setLanguage(language)
        }
    }

    fun updateStoreProfile(name: String, phone: String, address: String) {
        viewModelScope.launch {
            preferences.updateStoreProfile(name, phone, address)
            _events.emit("Store profile updated")
        }
    }

    fun setOwnerPin(pin: String) {
        viewModelScope.launch {
            preferences.setPin(pin)
            _events.emit("Owner PIN enabled")
        }
    }

    fun removeOwnerPin() {
        viewModelScope.launch {
            preferences.clearPin()
            _isLocked.value = false
            _events.emit("Owner PIN removed")
        }
    }

    fun unlockWithPin(pin: String) {
        val stored = uiState.value.settings.pinSaltHash
        if (preferences.verifyPin(pin, stored)) {
            _pinError.value = false
            _isLocked.value = false
        } else {
            _pinError.value = true
        }
    }

    fun clearPinError() {
        _pinError.value = false
    }

    fun lockApp() {
        if (uiState.value.settings.isPinEnabled) {
            _pinError.value = false
            _isLocked.value = true
        }
    }

    suspend fun exportBackupJson(): Result<String> = repository.exportBackupJson()

    fun restoreBackupJson(json: String, successMessage: String) {
        viewModelScope.launch {
            repository.restoreFromBackupJson(json)
                .onSuccess { _events.emit(successMessage) }
                .onFailure { _events.emit(it.message ?: "Invalid backup file") }
        }
    }

    fun notifyMessage(msg: String) {
        viewModelScope.launch {
            _events.emit(msg)
        }
    }

    fun buildReportTable(type: ReportType): ReportTable {
        val state = uiState.value
        val now = System.currentTimeMillis()
        return ReportExporter.buildReportTable(
            type = type,
            storeName = state.settings.storeName,
            products = state.products,
            sales = state.sales,
            purchases = state.purchases,
            expenses = state.expenses,
            khataSummaries = state.customerSummaries,
            pnl = state.profitAndLoss,
            todayStartMillis = StoreAccounting.startOfTodayMillis(now),
            monthStartMillis = StoreAccounting.startOfMonthMillis(now)
        )
    }

    private data class BaseDataBundle(
        val products: List<ProductEntity>,
        val sales: List<SaleEntity>,
        val saleItems: List<SaleItemEntity>,
        val purchases: List<PurchaseEntity>,
        val expenses: List<ExpenseEntity>
    )
}
