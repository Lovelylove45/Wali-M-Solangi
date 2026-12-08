package com.example.domain.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.example.data.local.entity.ExpenseEntity
import com.example.data.local.entity.ProductEntity
import com.example.data.local.entity.PurchaseEntity
import com.example.data.local.entity.SaleEntity
import com.example.data.local.entity.SaleItemEntity
import com.example.domain.accounting.CustomerAccountSummary
import com.example.domain.accounting.ProfitAndLossSummary
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class ReportType {
    DAILY_SALES,
    MONTHLY_SALES,
    PRODUCT_STOCK,
    CUSTOMER_KHATA,
    PURCHASES,
    EXPENSES,
    PROFIT_AND_LOSS
}

data class ReportTable(
    val title: String,
    val subtitle: String,
    val headers: List<String>,
    val rows: List<List<String>>,
    val summaryLines: List<String> = emptyList()
)

object ReportExporter {

    private val numberFmt = NumberFormat.getNumberInstance(Locale.US).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }

    fun formatPkr(amount: Double): String {
        val rounded = kotlin.math.round(amount).toLong()
        return if (rounded < 0) "-Rs. ${numberFmt.format(-rounded)}"
        else "Rs. ${numberFmt.format(rounded)}"
    }

    fun formatDateTime(millis: Long): String {
        return SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.US).format(Date(millis))
    }

    fun buildReportTable(
        type: ReportType,
        storeName: String,
        products: List<ProductEntity>,
        sales: List<SaleEntity>,
        purchases: List<PurchaseEntity>,
        expenses: List<ExpenseEntity>,
        khataSummaries: List<CustomerAccountSummary>,
        pnl: ProfitAndLossSummary,
        todayStartMillis: Long,
        monthStartMillis: Long
    ): ReportTable {
        val generatedAt = formatDateTime(System.currentTimeMillis())
        return when (type) {
            ReportType.DAILY_SALES -> {
                val daily = sales.filter { it.timestamp >= todayStartMillis }
                ReportTable(
                    title = "$storeName - Daily Sales Report",
                    subtitle = "Generated: $generatedAt",
                    headers = listOf("Receipt", "Date & Time", "Customer / Type", "Total (PKR)", "Profit (PKR)"),
                    rows = daily.map {
                        listOf(
                            it.receiptNumber,
                            formatDateTime(it.timestamp),
                            it.customerName?.let { name -> "$name (${it.paymentType})" } ?: it.paymentType,
                            formatPkr(it.totalAmount),
                            formatPkr(it.totalProfit)
                        )
                    },
                    summaryLines = listOf(
                        "Bills Count: ${daily.size}",
                        "Total Daily Sales: ${formatPkr(daily.sumOf { it.totalAmount })}",
                        "Daily Gross Profit: ${formatPkr(daily.sumOf { it.totalProfit })}"
                    )
                )
            }

            ReportType.MONTHLY_SALES -> {
                val monthly = sales.filter { it.timestamp >= monthStartMillis }
                ReportTable(
                    title = "$storeName - Monthly Sales Report",
                    subtitle = "Generated: $generatedAt",
                    headers = listOf("Receipt", "Date & Time", "Payment", "Total (PKR)", "Profit (PKR)"),
                    rows = monthly.map {
                        listOf(
                            it.receiptNumber,
                            formatDateTime(it.timestamp),
                            it.customerName?.let { name -> "$name (${it.paymentType})" } ?: it.paymentType,
                            formatPkr(it.totalAmount),
                            formatPkr(it.totalProfit)
                        )
                    },
                    summaryLines = listOf(
                        "Monthly Bills: ${monthly.size}",
                        "Monthly Sales Revenue: ${formatPkr(monthly.sumOf { it.totalAmount })}",
                        "Monthly Gross Profit: ${formatPkr(monthly.sumOf { it.totalProfit })}"
                    )
                )
            }

            ReportType.PRODUCT_STOCK -> {
                ReportTable(
                    title = "$storeName - Product Stock Report",
                    subtitle = "Generated: $generatedAt",
                    headers = listOf("Product", "Category", "Stock", "Cost (PKR)", "Price (PKR)", "Status"),
                    rows = products.map {
                        val status = if (it.stockQuantity <= it.lowStockThreshold) "LOW STOCK" else "In Stock"
                        listOf(
                            it.name,
                            it.category,
                            "${it.stockQuantity} ${it.unit}",
                            formatPkr(it.purchasePrice),
                            formatPkr(it.sellingPrice),
                            status
                        )
                    },
                    summaryLines = listOf(
                        "Total Products: ${products.size}",
                        "Total Stock Units: ${products.sumOf { it.stockQuantity }}",
                        "Stock Cost Value: ${formatPkr(products.sumOf { it.stockQuantity * it.purchasePrice })}"
                    )
                )
            }

            ReportType.CUSTOMER_KHATA -> {
                ReportTable(
                    title = "$storeName - Customer Khata Report",
                    subtitle = "Generated: $generatedAt",
                    headers = listOf("Customer", "Mobile", "Prev. Bal", "New Credit", "Paid", "Remaining"),
                    rows = khataSummaries.map {
                        listOf(
                            it.customer.name,
                            it.customer.phone.ifBlank { "-" },
                            formatPkr(it.previousBalance),
                            formatPkr(it.newCreditPurchases),
                            formatPkr(it.paymentsReceived),
                            formatPkr(it.remainingBalance)
                        )
                    },
                    summaryLines = listOf(
                        "Total Customers: ${khataSummaries.size}",
                        "Total Outstanding Credit: ${formatPkr(pnl.outstandingCustomerCredit)}"
                    )
                )
            }

            ReportType.PURCHASES -> {
                ReportTable(
                    title = "$storeName - Purchase Records Report",
                    subtitle = "Generated: $generatedAt",
                    headers = listOf("Date & Time", "Product", "Supplier", "Qty", "Unit Cost", "Total Cost"),
                    rows = purchases.map {
                        listOf(
                            formatDateTime(it.timestamp),
                            it.productName,
                            it.supplierName,
                            it.quantity.toString(),
                            formatPkr(it.unitPurchasePrice),
                            formatPkr(it.totalCost)
                        )
                    },
                    summaryLines = listOf(
                        "Total Purchases: ${purchases.size}",
                        "Total Purchase Cost: ${formatPkr(purchases.sumOf { it.totalCost })}"
                    )
                )
            }

            ReportType.EXPENSES -> {
                ReportTable(
                    title = "$storeName - Shop Expenses Report",
                    subtitle = "Generated: $generatedAt",
                    headers = listOf("Date & Time", "Category", "Description", "Amount (PKR)"),
                    rows = expenses.map {
                        listOf(
                            formatDateTime(it.timestamp),
                            it.category,
                            it.title,
                            formatPkr(it.amount)
                        )
                    },
                    summaryLines = listOf(
                        "Total Entries: ${expenses.size}",
                        "Total Expenses: ${formatPkr(expenses.sumOf { it.amount })}"
                    )
                )
            }

            ReportType.PROFIT_AND_LOSS -> {
                ReportTable(
                    title = "$storeName - Profit & Loss Statement",
                    subtitle = "Generated: $generatedAt (Accrual Accounting - No Double Counting)",
                    headers = listOf("Period / Metric", "Sales Revenue", "Gross Profit", "Expenses", "Net Profit"),
                    rows = listOf(
                        listOf("Today (Daily)", formatPkr(pnl.dailySalesRevenue), formatPkr(pnl.dailyGrossProfit), formatPkr(pnl.dailyExpenses), formatPkr(pnl.dailyNetProfit)),
                        listOf("Last 7 Days (Weekly)", formatPkr(pnl.weeklySalesRevenue), formatPkr(pnl.weeklyGrossProfit), formatPkr(pnl.weeklyExpenses), formatPkr(pnl.weeklyNetProfit)),
                        listOf("This Month (Monthly)", formatPkr(pnl.monthlySalesRevenue), formatPkr(pnl.monthlyGrossProfit), formatPkr(pnl.monthlyExpenses), formatPkr(pnl.monthlyNetProfit)),
                        listOf("All-Time Total", formatPkr(pnl.allTimeSalesRevenue), formatPkr(pnl.allTimeGrossProfit), formatPkr(pnl.allTimeExpenses), formatPkr(pnl.allTimeNetProfit))
                    ),
                    summaryLines = listOf(
                        "Cash Received on Sales: ${formatPkr(pnl.totalCashSalesRevenue)}",
                        "Credit Issued on Sales: ${formatPkr(pnl.totalCreditSalesRevenue)}",
                        "Khata Payments Collected (Receivables): ${formatPkr(pnl.totalKhataPaymentsCollected)}",
                        "Outstanding Customer Credit: ${formatPkr(pnl.outstandingCustomerCredit)}"
                    )
                )
            }
        }
    }

    fun writeCsvToStream(table: ReportTable, outputStream: OutputStream) {
        outputStream.bufferedWriter(Charsets.UTF_8).use { writer ->
            // UTF-8 BOM for Microsoft Excel compatibility with Urdu & English characters
            writer.write("\uFEFF")
            writer.appendLine(csvRow(listOf(table.title)))
            writer.appendLine(csvRow(listOf(table.subtitle)))
            writer.appendLine()
            writer.appendLine(csvRow(table.headers))
            for (row in table.rows) {
                writer.appendLine(csvRow(row))
            }
            if (table.summaryLines.isNotEmpty()) {
                writer.appendLine()
                for (line in table.summaryLines) {
                    writer.appendLine(csvRow(listOf(line)))
                }
            }
        }
    }

    fun writePdfToStream(table: ReportTable, outputStream: OutputStream) {
        val pageWidth = 595
        val pageHeight = 842
        val margin = 36f
        val contentWidth = pageWidth - margin * 2

        val pdf = PdfDocument()
        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 124, 71)
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 10f
        }
        val headerBgPaint = Paint().apply {
            color = Color.rgb(232, 245, 238)
        }
        val headerTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(10, 92, 53)
            textSize = 9.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val rowTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 9f
        }
        val linePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 0.8f
        }
        val summaryPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 124, 71)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        fun drawHeader(yStart: Float): Float {
            var y = yStart
            canvas.drawText(table.title, margin, y, titlePaint)
            y += 16f
            canvas.drawText(table.subtitle, margin, y, subtitlePaint)
            y += 18f

            val colCount = table.headers.size.coerceAtLeast(1)
            val colWidth = contentWidth / colCount
            canvas.drawRect(margin, y - 12f, pageWidth - margin, y + 8f, headerBgPaint)
            table.headers.forEachIndexed { idx, header ->
                val text = ellipsize(header, colWidth - 6f, headerTextPaint)
                canvas.drawText(text, margin + idx * colWidth + 3f, y + 2f, headerTextPaint)
            }
            return y + 18f
        }

        var y = drawHeader(margin + 14f)
        val colCount = table.headers.size.coerceAtLeast(1)
        val colWidth = contentWidth / colCount

        for (row in table.rows) {
            if (y > pageHeight - margin - 60f) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = drawHeader(margin + 14f)
            }
            row.forEachIndexed { idx, cell ->
                val text = ellipsize(cell, colWidth - 6f, rowTextPaint)
                canvas.drawText(text, margin + idx * colWidth + 3f, y, rowTextPaint)
            }
            canvas.drawLine(margin, y + 5f, pageWidth - margin, y + 5f, linePaint)
            y += 18f
        }

        if (table.summaryLines.isNotEmpty()) {
            y += 12f
            if (y > pageHeight - margin - table.summaryLines.size * 16f) {
                pdf.finishPage(page)
                pageNum++
                page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = margin + 20f
            }
            for (line in table.summaryLines) {
                canvas.drawText(line, margin, y, summaryPaint)
                y += 16f
            }
        }

        pdf.finishPage(page)
        pdf.writeTo(outputStream)
        pdf.close()
    }

    fun writeReceiptPdfToStream(
        storeName: String,
        storePhone: String,
        storeAddress: String,
        sale: SaleEntity,
        items: List<SaleItemEntity>,
        outputStream: OutputStream
    ) {
        val pageWidth = 420
        val estimatedHeight = (320 + items.size * 24).coerceAtLeast(480)
        val pdf = PdfDocument()
        val page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, estimatedHeight, 1).create())
        val canvas = page.canvas
        val margin = 24f

        val headerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(14, 124, 71)
            textSize = 18f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val mutedPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 10f
        }
        val dividerPaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        var y = 36f
        canvas.drawText(storeName, margin, y, headerPaint)
        y += 16f
        if (storeAddress.isNotBlank()) {
            canvas.drawText(storeAddress, margin, y, mutedPaint)
            y += 14f
        }
        if (storePhone.isNotBlank()) {
            canvas.drawText("Tel: $storePhone", margin, y, mutedPaint)
            y += 14f
        }
        y += 6f
        canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
        y += 18f

        canvas.drawText("Receipt #: ${sale.receiptNumber}", margin, y, boldPaint)
        y += 16f
        canvas.drawText("Date: ${formatDateTime(sale.timestamp)}", margin, y, bodyPaint)
        y += 16f
        canvas.drawText(
            "Payment: ${sale.paymentType}" + (sale.customerName?.let { " ($it)" } ?: ""),
            margin,
            y,
            bodyPaint
        )
        y += 14f
        canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
        y += 18f

        canvas.drawText("Item", margin, y, boldPaint)
        canvas.drawText("Qty x Price", 210f, y, boldPaint)
        canvas.drawText("Total", 330f, y, boldPaint)
        y += 14f

        for (item in items) {
            canvas.drawText(ellipsize(item.productName, 175f, bodyPaint), margin, y, bodyPaint)
            canvas.drawText("${item.quantity} x ${formatPkr(item.unitSellingPrice)}", 210f, y, bodyPaint)
            canvas.drawText(formatPkr(item.lineTotal), 330f, y, bodyPaint)
            y += 20f
        }

        canvas.drawLine(margin, y, pageWidth - margin, y, dividerPaint)
        y += 20f
        canvas.drawText("Total Bill:", margin, y, boldPaint)
        canvas.drawText(formatPkr(sale.totalAmount), 310f, y, headerPaint)
        y += 18f
        canvas.drawText("Paid: ${formatPkr(sale.paidAmount)}", margin, y, bodyPaint)
        if (sale.creditAmount > 0.0) {
            y += 16f
            canvas.drawText("Added to Khata: ${formatPkr(sale.creditAmount)}", margin, y, boldPaint)
        }
        y += 28f
        canvas.drawText("Thank you for shopping with us!", margin, y, mutedPaint)

        pdf.finishPage(page)
        pdf.writeTo(outputStream)
        pdf.close()
    }

    fun createShareFileIntent(
        context: Context,
        fileName: String,
        mimeType: String,
        writeContent: (OutputStream) -> Unit
    ): Intent {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val file = File(exportDir, fileName)
        FileOutputStream(file).use(writeContent)
        val uri: Uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        return Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    private fun csvRow(cells: List<String>): String {
        return cells.joinToString(",") { cell ->
            val escaped = cell.replace("\"", "\"\"")
            "\"$escaped\""
        }
    }

    private fun ellipsize(text: String, maxWidth: Float, paint: Paint): String {
        if (paint.measureText(text) <= maxWidth) return text
        var end = text.length
        while (end > 1 && paint.measureText(text.substring(0, end) + "...") > maxWidth) {
            end--
        }
        return text.substring(0, end) + "..."
    }
}
