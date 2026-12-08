package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val category: String,
    val purchasePrice: Double,
    val sellingPrice: Double,
    val stockQuantity: Int,
    val lowStockThreshold: Int = 5,
    val unit: String = "pcs",
    val updatedAt: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "customers")
data class CustomerEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val phone: String,
    val openingBalance: Double = 0.0,
    val createdAt: Long = System.currentTimeMillis()
)

enum class KhataTransactionType {
    CREDIT,
    PAYMENT
}

@JsonClass(generateAdapter = true)
@Entity(tableName = "khata_transactions")
data class KhataTransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val customerId: Long,
    val type: String, // "CREDIT" or "PAYMENT"
    val amount: Double,
    val note: String = "",
    val saleId: Long? = null,
    val timestamp: Long = System.currentTimeMillis()
)

enum class SalePaymentType {
    CASH,
    CREDIT
}

@JsonClass(generateAdapter = true)
@Entity(tableName = "sales")
data class SaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val receiptNumber: String,
    val totalAmount: Double,
    val totalCost: Double,
    val totalProfit: Double,
    val paidAmount: Double,
    val creditAmount: Double,
    val paymentType: String, // "CASH" or "CREDIT"
    val customerId: Long? = null,
    val customerName: String? = null,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "sale_items")
data class SaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val saleId: Long,
    val productId: Long,
    val productName: String,
    val quantity: Int,
    val unitPurchasePrice: Double,
    val unitSellingPrice: Double,
    val lineTotal: Double,
    val lineProfit: Double
)

@JsonClass(generateAdapter = true)
@Entity(tableName = "purchases")
data class PurchaseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val productId: Long,
    val productName: String,
    val supplierName: String,
    val quantity: Int,
    val unitPurchasePrice: Double,
    val totalCost: Double,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

enum class ExpenseCategory(val key: String) {
    ELECTRICITY("ELECTRICITY"),
    RENT("RENT"),
    TRANSPORT("TRANSPORT"),
    SALARIES("SALARIES"),
    OTHER("OTHER");

    companion object {
        fun fromKey(key: String): ExpenseCategory =
            entries.firstOrNull { it.key == key } ?: OTHER
    }
}

@JsonClass(generateAdapter = true)
@Entity(tableName = "expenses")
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val category: String,
    val title: String,
    val amount: Double,
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
)
