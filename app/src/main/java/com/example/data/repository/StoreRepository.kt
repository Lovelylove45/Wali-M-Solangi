package com.example.data.repository

import androidx.room.withTransaction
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
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.flow.Flow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CartLineRequest(
    val product: ProductEntity,
    val quantity: Int,
    val unitSellingPrice: Double = product.sellingPrice
)

data class SaleWithItems(
    val sale: SaleEntity,
    val items: List<SaleItemEntity>
)

@JsonClass(generateAdapter = true)
data class StoreBackupPayload(
    val schemaVersion: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val products: List<ProductEntity> = emptyList(),
    val customers: List<CustomerEntity> = emptyList(),
    val khataTransactions: List<KhataTransactionEntity> = emptyList(),
    val sales: List<SaleEntity> = emptyList(),
    val saleItems: List<SaleItemEntity> = emptyList(),
    val purchases: List<PurchaseEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList()
)

class StoreRepository(private val db: StoreDatabase) {

    private val productDao = db.productDao()
    private val customerDao = db.customerDao()
    private val khataDao = db.khataTransactionDao()
    private val saleDao = db.saleDao()
    private val purchaseDao = db.purchaseDao()
    private val expenseDao = db.expenseDao()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()
    private val backupAdapter = moshi.adapter(StoreBackupPayload::class.java).indent("  ")

    val productsFlow: Flow<List<ProductEntity>> = productDao.observeAll()
    val customersFlow: Flow<List<CustomerEntity>> = customerDao.observeAll()
    val khataTransactionsFlow: Flow<List<KhataTransactionEntity>> = khataDao.observeAll()
    val salesFlow: Flow<List<SaleEntity>> = saleDao.observeAllSales()
    val saleItemsFlow: Flow<List<SaleItemEntity>> = saleDao.observeAllSaleItems()
    val purchasesFlow: Flow<List<PurchaseEntity>> = purchaseDao.observeAll()
    val expensesFlow: Flow<List<ExpenseEntity>> = expenseDao.observeAll()

    suspend fun saveProduct(
        id: Long = 0L,
        name: String,
        category: String,
        purchasePrice: Double,
        sellingPrice: Double,
        stockQuantity: Int,
        lowStockThreshold: Int = 5,
        unit: String = "pcs"
    ): Result<Long> = runCatching {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Product name cannot be empty." }
        require(purchasePrice >= 0.0) { "Purchase price cannot be negative." }
        require(sellingPrice >= 0.0) { "Selling price cannot be negative." }
        require(stockQuantity >= 0) { "Stock quantity cannot be negative." }
        require(lowStockThreshold >= 0) { "Low-stock alert threshold cannot be negative." }

        val entity = ProductEntity(
            id = id,
            name = cleanName,
            category = category.trim().ifBlank { "General" },
            purchasePrice = purchasePrice,
            sellingPrice = sellingPrice,
            stockQuantity = stockQuantity,
            lowStockThreshold = lowStockThreshold,
            unit = unit.trim().ifBlank { "pcs" },
            updatedAt = System.currentTimeMillis()
        )
        if (id == 0L) {
            productDao.insert(entity)
        } else {
            productDao.update(entity)
            id
        }
    }

    suspend fun deleteProduct(product: ProductEntity): Result<Unit> = runCatching {
        productDao.delete(product)
    }

    suspend fun recordPurchase(
        productId: Long,
        supplierName: String,
        quantity: Int,
        unitPurchasePrice: Double,
        updateProductCostPrice: Boolean = true,
        note: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): Result<Long> = runCatching {
        val cleanSupplier = supplierName.trim()
        require(cleanSupplier.isNotEmpty()) { "Supplier name is required." }
        require(quantity > 0) { "Purchase quantity must be greater than zero." }
        require(unitPurchasePrice >= 0.0) { "Purchase price cannot be negative." }

        db.withTransaction {
            val product = productDao.getById(productId)
                ?: error("Selected product no longer exists.")
            val totalCost = quantity * unitPurchasePrice
            val purchaseId = purchaseDao.insert(
                PurchaseEntity(
                    productId = product.id,
                    productName = product.name,
                    supplierName = cleanSupplier,
                    quantity = quantity,
                    unitPurchasePrice = unitPurchasePrice,
                    totalCost = totalCost,
                    note = note.trim(),
                    timestamp = timestamp
                )
            )
            if (updateProductCostPrice) {
                productDao.increaseStockAndCost(product.id, quantity, unitPurchasePrice, timestamp)
            } else {
                productDao.adjustStock(product.id, quantity, timestamp)
            }
            purchaseId
        }
    }

    suspend fun recordSale(
        items: List<CartLineRequest>,
        paymentType: SalePaymentType,
        customerId: Long? = null,
        paidAmountInput: Double? = null,
        note: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): Result<SaleWithItems> = runCatching {
        require(items.isNotEmpty()) { "Add at least one product to record a sale." }
        if (paymentType == SalePaymentType.CREDIT) {
            require(customerId != null) { "Please select a customer for Khata credit sale." }
        }

        db.withTransaction {
            var totalAmount = 0.0
            var totalCost = 0.0
            val verifiedLines = mutableListOf<SaleItemEntity>()

            for (line in items) {
                require(line.quantity > 0) { "Quantity for ${line.product.name} must be positive." }
                require(line.unitSellingPrice >= 0.0) { "Price for ${line.product.name} cannot be negative." }
                val latestProduct = productDao.getById(line.product.id)
                    ?: error("Product ${line.product.name} was not found.")
                require(latestProduct.stockQuantity >= line.quantity) {
                    "Insufficient stock for ${latestProduct.name} (available: ${latestProduct.stockQuantity})."
                }

                val lineTotal = line.quantity * line.unitSellingPrice
                val lineCost = line.quantity * latestProduct.purchasePrice
                val lineProfit = lineTotal - lineCost
                totalAmount += lineTotal
                totalCost += lineCost

                verifiedLines += SaleItemEntity(
                    saleId = 0L,
                    productId = latestProduct.id,
                    productName = latestProduct.name,
                    quantity = line.quantity,
                    unitPurchasePrice = latestProduct.purchasePrice,
                    unitSellingPrice = line.unitSellingPrice,
                    lineTotal = lineTotal,
                    lineProfit = lineProfit
                )
            }

            val customer = customerId?.let {
                customerDao.getById(it) ?: error("Selected customer was not found.")
            }

            val paidAmount: Double
            val creditAmount: Double
            if (paymentType == SalePaymentType.CASH) {
                paidAmount = totalAmount
                creditAmount = 0.0
            } else {
                val paid = (paidAmountInput ?: 0.0).coerceIn(0.0, totalAmount)
                paidAmount = paid
                creditAmount = totalAmount - paid
                require(creditAmount > 0.0 || paidAmount > 0.0) { "Sale amount must be valid." }
            }

            val receiptNo = generateReceiptNumber(timestamp)
            val sale = SaleEntity(
                receiptNumber = receiptNo,
                totalAmount = totalAmount,
                totalCost = totalCost,
                totalProfit = totalAmount - totalCost,
                paidAmount = paidAmount,
                creditAmount = creditAmount,
                paymentType = paymentType.name,
                customerId = customer?.id,
                customerName = customer?.name,
                note = note.trim(),
                timestamp = timestamp
            )
            val saleId = saleDao.insertSale(sale)
            val persistedSale = sale.copy(id = saleId)

            val itemsWithSaleId = verifiedLines.map { it.copy(saleId = saleId) }
            saleDao.insertSaleItems(itemsWithSaleId)

            for (line in verifiedLines) {
                productDao.adjustStock(line.productId, -line.quantity, timestamp)
            }

            if (creditAmount > 0.0 && customer != null) {
                khataDao.insert(
                    KhataTransactionEntity(
                        customerId = customer.id,
                        type = KhataTransactionType.CREDIT.name,
                        amount = creditAmount,
                        note = if (note.isBlank()) "Sale Receipt #$receiptNo" else "Receipt #$receiptNo - ${note.trim()}",
                        saleId = saleId,
                        timestamp = timestamp
                    )
                )
            }

            SaleWithItems(persistedSale, itemsWithSaleId)
        }
    }

    suspend fun saveCustomer(
        id: Long = 0L,
        name: String,
        phone: String,
        openingBalance: Double = 0.0
    ): Result<Long> = runCatching {
        val cleanName = name.trim()
        require(cleanName.isNotEmpty()) { "Customer name is required." }
        require(openingBalance >= 0.0) { "Previous balance cannot be negative." }

        val entity = CustomerEntity(
            id = id,
            name = cleanName,
            phone = phone.trim(),
            openingBalance = openingBalance,
            createdAt = System.currentTimeMillis()
        )
        if (id == 0L) {
            customerDao.insert(entity)
        } else {
            val existing = customerDao.getById(id)
            customerDao.update(
                entity.copy(createdAt = existing?.createdAt ?: entity.createdAt)
            )
            id
        }
    }

    suspend fun deleteCustomer(customer: CustomerEntity): Result<Unit> = runCatching {
        db.withTransaction {
            khataDao.deleteByCustomerId(customer.id)
            customerDao.delete(customer)
        }
    }

    suspend fun addKhataTransaction(
        customerId: Long,
        type: KhataTransactionType,
        amount: Double,
        note: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): Result<Long> = runCatching {
        require(amount > 0.0) { "Amount must be greater than zero." }
        customerDao.getById(customerId) ?: error("Customer not found.")
        khataDao.insert(
            KhataTransactionEntity(
                customerId = customerId,
                type = type.name,
                amount = amount,
                note = note.trim(),
                saleId = null,
                timestamp = timestamp
            )
        )
    }

    suspend fun deleteKhataTransaction(transaction: KhataTransactionEntity): Result<Unit> = runCatching {
        khataDao.delete(transaction)
    }

    suspend fun addExpense(
        category: ExpenseCategory,
        title: String,
        amount: Double,
        note: String = "",
        timestamp: Long = System.currentTimeMillis()
    ): Result<Long> = runCatching {
        val cleanTitle = title.trim()
        require(cleanTitle.isNotEmpty()) { "Expense description is required." }
        require(amount > 0.0) { "Expense amount must be greater than zero." }
        expenseDao.insert(
            ExpenseEntity(
                category = category.key,
                title = cleanTitle,
                amount = amount,
                note = note.trim(),
                timestamp = timestamp
            )
        )
    }

    suspend fun deleteExpense(expense: ExpenseEntity): Result<Unit> = runCatching {
        expenseDao.delete(expense)
    }

    suspend fun exportBackupJson(): Result<String> = runCatching {
        val payload = StoreBackupPayload(
            schemaVersion = 1,
            exportedAt = System.currentTimeMillis(),
            products = productDao.getAllSnapshot(),
            customers = customerDao.getAllSnapshot(),
            khataTransactions = khataDao.getAllSnapshot(),
            sales = saleDao.getAllSalesSnapshot(),
            saleItems = saleDao.getAllSaleItemsSnapshot(),
            purchases = purchaseDao.getAllSnapshot(),
            expenses = expenseDao.getAllSnapshot()
        )
        backupAdapter.toJson(payload)
    }

    suspend fun restoreFromBackupJson(json: String): Result<StoreBackupPayload> = runCatching {
        val payload = backupAdapter.fromJson(json)
            ?: error("Invalid backup file format.")
        require(payload.schemaVersion >= 1) { "Unsupported backup file version." }

        db.withTransaction {
            db.clearAllTables()
            if (payload.products.isNotEmpty()) productDao.insertAll(payload.products)
            if (payload.customers.isNotEmpty()) customerDao.insertAll(payload.customers)
            if (payload.sales.isNotEmpty()) saleDao.insertSales(payload.sales)
            if (payload.saleItems.isNotEmpty()) saleDao.insertSaleItems(payload.saleItems)
            if (payload.khataTransactions.isNotEmpty()) khataDao.insertAll(payload.khataTransactions)
            if (payload.purchases.isNotEmpty()) purchaseDao.insertAll(payload.purchases)
            if (payload.expenses.isNotEmpty()) expenseDao.insertAll(payload.expenses)
        }
        payload
    }

    private fun generateReceiptNumber(timestamp: Long): String {
        val fmt = SimpleDateFormat("yyMMdd-HHmmss", Locale.US)
        val suffix = (timestamp % 1000).toString().padStart(3, '0')
        return "INV-${fmt.format(Date(timestamp))}-$suffix"
    }
}
