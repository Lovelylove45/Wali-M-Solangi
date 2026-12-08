package com.example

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
import com.example.data.repository.StoreBackupPayload
import com.example.domain.accounting.StoreAccounting
import com.example.domain.export.ReportExporter
import com.example.domain.export.ReportType
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream

class StoreAccountingUnitTest {

    @Test
    fun `khata balance and profit calculations avoid double counting credit sales`() {
        val now = 1_765_200_000_000L // fixed timestamp
        val twoDaysAgo = now - 2 * 24 * 60 * 60 * 1000L

        val products = listOf(
            ProductEntity(
                id = 1L,
                name = "Sugar 1kg",
                category = "Grocery",
                purchasePrice = 120.0,
                sellingPrice = 150.0,
                stockQuantity = 26,
                lowStockThreshold = 5,
                unit = "kg",
                updatedAt = now
            ),
            ProductEntity(
                id = 2L,
                name = "Cooking Oil 1L",
                category = "Grocery",
                purchasePrice = 480.0,
                sellingPrice = 540.0,
                stockQuantity = 3,
                lowStockThreshold = 5,
                unit = "ltr",
                updatedAt = now
            )
        )

        val customers = listOf(
            CustomerEntity(
                id = 1L,
                name = "Ali Raza",
                phone = "03001234567",
                openingBalance = 500.0,
                createdAt = twoDaysAgo
            )
        )

        val sales = listOf(
            // Today credit sale: 4kg sugar = 600 revenue, 480 cost, 120 profit; 100 paid, 500 added to Khata
            SaleEntity(
                id = 1L,
                receiptNumber = "INV-1001",
                totalAmount = 600.0,
                totalCost = 480.0,
                totalProfit = 120.0,
                paidAmount = 100.0,
                creditAmount = 500.0,
                paymentType = SalePaymentType.CREDIT.name,
                customerId = 1L,
                customerName = "Ali Raza",
                timestamp = now
            ),
            // 2 days ago cash sale: 2 oil = 1080 revenue, 960 cost, 120 profit
            SaleEntity(
                id = 2L,
                receiptNumber = "INV-1000",
                totalAmount = 1080.0,
                totalCost = 960.0,
                totalProfit = 120.0,
                paidAmount = 1080.0,
                creditAmount = 0.0,
                paymentType = SalePaymentType.CASH.name,
                timestamp = twoDaysAgo
            )
        )

        val khataTx = listOf(
            KhataTransactionEntity(
                id = 1L,
                customerId = 1L,
                type = KhataTransactionType.CREDIT.name,
                amount = 500.0,
                note = "Sale Receipt #INV-1001",
                saleId = 1L,
                timestamp = now
            ),
            KhataTransactionEntity(
                id = 2L,
                customerId = 1L,
                type = KhataTransactionType.PAYMENT.name,
                amount = 350.0,
                note = "Cash received",
                saleId = null,
                timestamp = now
            )
        )

        val purchases = listOf(
            PurchaseEntity(
                id = 1L,
                productId = 1L,
                productName = "Sugar 1kg",
                supplierName = "Lahore Wholesale",
                quantity = 20,
                unitPurchasePrice = 120.0,
                totalCost = 2400.0,
                timestamp = twoDaysAgo
            )
        )

        val expenses = listOf(
            ExpenseEntity(
                id = 1L,
                category = ExpenseCategory.ELECTRICITY.key,
                title = "Shop Electricity Bill",
                amount = 50.0,
                timestamp = now
            )
        )

        val summaries = StoreAccounting.buildCustomerSummaries(customers, khataTx)
        assertEquals(1, summaries.size)
        // Remaining Balance = Previous(500) + New Credit(500) - Payments(350) = 650
        assertEquals(650.0, summaries[0].remainingBalance, 0.01)

        val dashboard = StoreAccounting.calculateDashboardMetrics(
            products = products,
            sales = sales,
            purchases = purchases,
            expenses = expenses,
            customerSummaries = summaries,
            nowMillis = now
        )
        assertEquals(1680.0, dashboard.totalSales, 0.01)
        assertEquals(2400.0, dashboard.totalPurchases, 0.01)
        assertEquals(50.0, dashboard.totalExpenses, 0.01)
        assertEquals(240.0, dashboard.totalGrossProfit, 0.01)
        assertEquals(190.0, dashboard.totalNetProfit, 0.01)
        assertEquals(29, dashboard.availableStockUnits)
        assertEquals(1, dashboard.lowStockCount)
        assertEquals(650.0, dashboard.totalCustomerCredit, 0.01)
        assertEquals(600.0, dashboard.todaySales, 0.01)
        assertEquals(120.0, dashboard.todayGrossProfit, 0.01)

        val pnl = StoreAccounting.calculateProfitAndLoss(
            sales = sales,
            expenses = expenses,
            khataTransactions = khataTx,
            customerSummaries = summaries,
            nowMillis = now
        )
        // Verify Khata payment of 350 is NOT counted as sales or profit
        assertEquals(1680.0, pnl.allTimeSalesRevenue, 0.01)
        assertEquals(240.0, pnl.allTimeGrossProfit, 0.01)
        assertEquals(190.0, pnl.allTimeNetProfit, 0.01)
        assertEquals(120.0, pnl.dailyGrossProfit, 0.01)
        assertEquals(70.0, pnl.dailyNetProfit, 0.01)
        assertEquals(240.0, pnl.weeklyGrossProfit, 0.01)
        assertEquals(190.0, pnl.weeklyNetProfit, 0.01)
        assertEquals(350.0, pnl.totalKhataPaymentsCollected, 0.01)
        assertEquals(650.0, pnl.outstandingCustomerCredit, 0.01)

        // Verify CSV report export contains UTF-8 BOM and expected figures
        val reportTable = ReportExporter.buildReportTable(
            type = ReportType.PROFIT_AND_LOSS,
            storeName = "Test General Store",
            products = products,
            sales = sales,
            purchases = purchases,
            expenses = expenses,
            khataSummaries = summaries,
            pnl = pnl,
            todayStartMillis = StoreAccounting.startOfTodayMillis(now),
            monthStartMillis = StoreAccounting.startOfMonthMillis(now)
        )
        val csvBytes = ByteArrayOutputStream().also { out ->
            ReportExporter.writeCsvToStream(reportTable, out)
        }.toString(Charsets.UTF_8.name())
        assertTrue(csvBytes.startsWith("\uFEFF"))
        assertTrue(csvBytes.contains("Profit & Loss Statement"))
        assertTrue(csvBytes.contains("Rs. 190"))
    }

    @Test
    fun `backup json serialization preserves all store records`() {
        val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
        val adapter = moshi.adapter(StoreBackupPayload::class.java)

        val payload = StoreBackupPayload(
            schemaVersion = 1,
            exportedAt = 123456789L,
            products = listOf(ProductEntity(1L, "Tea Pack", "Grocery", 200.0, 240.0, 15, 5, "pack")),
            customers = listOf(CustomerEntity(1L, "Bilal", "03111234567", 100.0)),
            saleItems = listOf(SaleItemEntity(1L, 1L, 1L, "Tea Pack", 2, 200.0, 240.0, 480.0, 80.0))
        )

        val json = adapter.toJson(payload)
        val decoded = adapter.fromJson(json)!!
        assertEquals(payload.products, decoded.products)
        assertEquals(payload.customers, decoded.customers)
        assertEquals(payload.saleItems, decoded.saleItems)
    }
}
