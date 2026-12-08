package com.example.domain.accounting

import com.example.data.local.entity.CustomerEntity
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.KhataTransactionEntity
import com.example.data.local.entity.KhataTransactionType
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SalePaymentType
import java.util.Calendar
import kotlin.math.max

data class CustomerAccountSummary(
    val customer: CustomerEntity,
    val previousBalance: Double,
    val newCreditPurchases: Double,
    val paymentsReceived: Double,
    val remainingBalance: Double,
    val transactions: List<KhataTransactionEntity>
)

data class DashboardMetrics(
    val totalSales: Double,
    val totalPurchases: Double,
    val totalExpenses: Double,
    val totalGrossProfit: Double,
    val totalNetProfit: Double,
    val availableStockUnits: Int,
    val availableStockValue: Double,
    val lowStockCount: Int,
    val totalCustomerCredit: Double,
    val todaySales: Double,
    val todayGrossProfit: Double,
    val todayNetProfit: Double
)

data class ProfitAndLossSummary(
    val dailySalesRevenue: Double,
    val dailyGrossProfit: Double,
    val dailyExpenses: Double,
    val dailyNetProfit: Double,
    val weeklySalesRevenue: Double,
    val weeklyGrossProfit: Double,
    val weeklyExpenses: Double,
    val weeklyNetProfit: Double,
    val monthlySalesRevenue: Double,
    val monthlyGrossProfit: Double,
    val monthlyExpenses: Double,
    val monthlyNetProfit: Double,
    val allTimeSalesRevenue: Double,
    val allTimeGrossProfit: Double,
    val allTimeExpenses: Double,
    val allTimeNetProfit: Double,
    val totalCashSalesRevenue: Double,
    val totalCreditSalesRevenue: Double,
    val totalKhataPaymentsCollected: Double,
    val outstandingCustomerCredit: Double
)

object StoreAccounting {

    fun startOfTodayMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun startOfWeekMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = startOfTodayMillis(nowMillis)
            add(Calendar.DAY_OF_YEAR, -6)
        }
        return cal.timeInMillis
    }

    fun startOfMonthMillis(nowMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun buildCustomerSummaries(
        customers: List<CustomerEntity>,
        transactions: List<KhataTransactionEntity>
    ): List<CustomerAccountSummary> {
        val txByCustomer = transactions.groupBy { it.customerId }
        return customers.map { customer ->
            val customerTx = txByCustomer[customer.id].orEmpty()
                .sortedWith(compareByDescending<KhataTransactionEntity> { it.timestamp }.thenByDescending { it.id })
            val newCredit = customerTx
                .filter { it.type == KhataTransactionType.CREDIT.name }
                .sumOf { it.amount }
            val payments = customerTx
                .filter { it.type == KhataTransactionType.PAYMENT.name }
                .sumOf { it.amount }
            // Remaining Balance = Previous Balance + New Credit - Payments Received
            val remaining = customer.openingBalance + newCredit - payments
            CustomerAccountSummary(
                customer = customer,
                previousBalance = customer.openingBalance,
                newCreditPurchases = newCredit,
                paymentsReceived = payments,
                remainingBalance = remaining,
                transactions = customerTx
            )
        }
    }

    fun calculateDashboardMetrics(
        products: List<ProductEntity>,
        sales: List<SaleEntity>,
        purchases: List<PurchaseEntity>,
        expenses: List<ExpenseEntity>,
        customerSummaries: List<CustomerAccountSummary>,
        nowMillis: Long = System.currentTimeMillis()
    ): DashboardMetrics {
        val todayStart = startOfTodayMillis(nowMillis)
        val todaySalesList = sales.filter { it.timestamp >= todayStart }
        val todayExpensesList = expenses.filter { it.timestamp >= todayStart }

        val totalSales = sales.sumOf { it.totalAmount }
        val totalGrossProfit = sales.sumOf { it.totalProfit }
        val totalExpenses = expenses.sumOf { it.amount }
        val totalNetProfit = totalGrossProfit - totalExpenses

        val todaySales = todaySalesList.sumOf { it.totalAmount }
        val todayGrossProfit = todaySalesList.sumOf { it.totalProfit }
        val todayExpenses = todayExpensesList.sumOf { it.amount }

        return DashboardMetrics(
            totalSales = totalSales,
            totalPurchases = purchases.sumOf { it.totalCost },
            totalExpenses = totalExpenses,
            totalGrossProfit = totalGrossProfit,
            totalNetProfit = totalNetProfit,
            availableStockUnits = products.sumOf { max(0, it.stockQuantity) },
            availableStockValue = products.sumOf { max(0, it.stockQuantity) * it.purchasePrice },
            lowStockCount = products.count { it.stockQuantity <= it.lowStockThreshold },
            totalCustomerCredit = customerSummaries.sumOf { max(0.0, it.remainingBalance) },
            todaySales = todaySales,
            todayGrossProfit = todayGrossProfit,
            todayNetProfit = todayGrossProfit - todayExpenses
        )
    }

    /**
     * Computes accurate accrual-style retail Profit & Loss without double-counting credit sales:
     * - Sales (both CASH and CREDIT) recognize revenue and gross profit ONCE when the sale happens.
     * - Khata PAYMENT transactions only reduce Accounts Receivable (outstanding customer credit)
     *   and are tracked as cash collections; they are NEVER added to sales revenue or profit.
     * - Operating Expenses are deducted from Gross Profit to yield Net Profit After Expenses.
     */
    fun calculateProfitAndLoss(
        sales: List<SaleEntity>,
        expenses: List<ExpenseEntity>,
        khataTransactions: List<KhataTransactionEntity>,
        customerSummaries: List<CustomerAccountSummary>,
        nowMillis: Long = System.currentTimeMillis()
    ): ProfitAndLossSummary {
        val todayStart = startOfTodayMillis(nowMillis)
        val weekStart = startOfWeekMillis(nowMillis)
        val monthStart = startOfMonthMillis(nowMillis)

        val dailySales = sales.filter { it.timestamp >= todayStart }
        val weeklySales = sales.filter { it.timestamp >= weekStart }
        val monthlySales = sales.filter { it.timestamp >= monthStart }

        val dailyExp = expenses.filter { it.timestamp >= todayStart }.sumOf { it.amount }
        val weeklyExp = expenses.filter { it.timestamp >= weekStart }.sumOf { it.amount }
        val monthlyExp = expenses.filter { it.timestamp >= monthStart }.sumOf { it.amount }
        val allTimeExp = expenses.sumOf { it.amount }

        val dailyGross = dailySales.sumOf { it.totalProfit }
        val weeklyGross = weeklySales.sumOf { it.totalProfit }
        val monthlyGross = monthlySales.sumOf { it.totalProfit }
        val allTimeGross = sales.sumOf { it.totalProfit }

        val cashCollectedOnSales = sales.sumOf { it.paidAmount }
        val creditIssuedOnSales = sales.sumOf { it.creditAmount }
        val khataPayments = khataTransactions
            .filter { it.type == KhataTransactionType.PAYMENT.name }
            .sumOf { it.amount }

        return ProfitAndLossSummary(
            dailySalesRevenue = dailySales.sumOf { it.totalAmount },
            dailyGrossProfit = dailyGross,
            dailyExpenses = dailyExp,
            dailyNetProfit = dailyGross - dailyExp,
            weeklySalesRevenue = weeklySales.sumOf { it.totalAmount },
            weeklyGrossProfit = weeklyGross,
            weeklyExpenses = weeklyExp,
            weeklyNetProfit = weeklyGross - weeklyExp,
            monthlySalesRevenue = monthlySales.sumOf { it.totalAmount },
            monthlyGrossProfit = monthlyGross,
            monthlyExpenses = monthlyExp,
            monthlyNetProfit = monthlyGross - monthlyExp,
            allTimeSalesRevenue = sales.sumOf { it.totalAmount },
            allTimeGrossProfit = allTimeGross,
            allTimeExpenses = allTimeExp,
            allTimeNetProfit = allTimeGross - allTimeExp,
            totalCashSalesRevenue = cashCollectedOnSales,
            totalCreditSalesRevenue = creditIssuedOnSales,
            totalKhataPaymentsCollected = khataPayments,
            outstandingCustomerCredit = customerSummaries.sumOf { max(0.0, it.remainingBalance) }
        )
    }
}
