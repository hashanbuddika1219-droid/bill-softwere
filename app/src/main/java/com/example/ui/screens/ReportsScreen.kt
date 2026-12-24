package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Warehouse
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.Expense
import com.example.data.Invoice
import com.example.data.InvoiceStatus
import com.example.data.Product
import com.example.data.Purchase
import com.example.data.Shift
import com.example.data.Shop
import com.example.data.Supplier
import com.example.export.ReportExporter
import com.example.localization.LocalAppStrings
import com.example.util.MoneyUtils
import com.example.ui.components.UnitUtils
import com.example.ui.components.formatMoney
import com.example.ui.components.formatQty
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.BrandTealContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.SurfaceMuted
import java.util.Calendar

private enum class ReportType(
    val title: String,
    val subtitle: String,
    val icon: ImageVector
) {
    SALES("Sales Report", "Show details of sales bills", Icons.Default.ReceiptLong),
    PROFIT_LOSS("Profit & Loss (P&L)", "Gross profit from real cost minus expenses", Icons.Default.MenuBook),
    TOP_PRODUCTS_CUSTOMERS("Top Products/Customers", "Details of top customers and items by sales", Icons.Default.EmojiEvents),
    SLOW_MOVING("Slow-Moving & Low Stock", "Items needing reorder or slow turnover", Icons.Default.Inventory2),
    EXPIRY("Expiry & Near-Expiry", "Expired and expiring-within-30-days items", Icons.Default.Schedule),
    DAY_BOOK("Day Book", "One day: sales, money received, credit and expenses", Icons.Default.MenuBook),
    STOCK_REPORT("Stock Report", "Stock quantities and balances by item", Icons.Default.Inventory2),
    STOCK_VALUE("Stock value", "What the stock you have today is worth", Icons.Default.Warehouse),
    CASH_REGISTER("Cash Register Report", "Display the transactions in/out for registers", Icons.Default.Payments),
    CASHIER_PERF("Cashier Performance", "Sales, bills and profit grouped by cashier", Icons.Default.EmojiEvents),
    RETURNS("Returns & Refunds", "Full/partial returns, cancellations & refund totals", Icons.Default.ReceiptLong),
    OVERDUE("Overdue Report", "Balance due report for unpaid bills and customers", Icons.Default.Schedule),
    PAYMENT("Payment Report", "Sales by payment types", Icons.Default.CreditCard),
    TAX("Tax Report", "Tax summary details", Icons.Default.AccountBalance)
}

@Composable
fun ReportsScreen(
    shop: Shop,
    products: List<Product>,
    invoices: List<Invoice>,
    purchases: List<Purchase>,
    expenses: List<Expense>,
    customers: List<Customer>,
    suppliers: List<Supplier>,
    shifts: List<Shift> = emptyList(),
    onBack: () -> Unit,
    onNotify: (String) -> Unit,
    showBackButton: Boolean = true
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val cur = shop.currency

    var periodIdx by remember { mutableIntStateOf(2) } // 0=Today,1=Weekly,2=Monthly,3=Annual,4=All
    val periods = listOf("Today", "Weekly", "Monthly", "Annual", "All Time")
    var selectedReport by remember { mutableStateOf<ReportType?>(null) }

    val startOfToday = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    val cutoff = remember(periodIdx, startOfToday) {
        val cal = Calendar.getInstance()
        when (periodIdx) {
            0 -> startOfToday
            1 -> cal.apply { add(Calendar.DAY_OF_YEAR, -7) }.timeInMillis
            2 -> cal.apply { set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
            3 -> cal.apply { set(Calendar.DAY_OF_YEAR, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
            else -> 0L
        }
    }

    val activeInvs = remember(invoices, cutoff) {
        invoices.filter {
            it.status != InvoiceStatus.CANCELLED.name &&
                it.status != InvoiceStatus.RETURNED.name &&
                (it.createdAt?.toDate()?.time ?: 0L) >= cutoff
        }
    }
    val todayInvs = remember(invoices, startOfToday) {
        invoices.filter {
            it.status != InvoiceStatus.CANCELLED.name &&
                it.status != InvoiceStatus.RETURNED.name &&
                (it.createdAt?.toDate()?.time ?: 0L) >= startOfToday
        }
    }
    val periodExps = remember(expenses, cutoff) {
        expenses.filter { (it.createdAt?.toDate()?.time ?: 0L) >= cutoff }
    }
    val todayExps = remember(expenses, startOfToday) {
        expenses.filter { (it.createdAt?.toDate()?.time ?: 0L) >= startOfToday }
    }
    val periodPurch = remember(purchases, cutoff) {
        purchases.filter { (it.createdAt?.toDate()?.time ?: 0L) >= cutoff }
    }

    val salesReportRows = remember(activeInvs, cur) {
        val total = activeInvs.sumOf { it.grandTotal }
        val profit = activeInvs.sumOf { it.profit }
        val paid = activeInvs.sumOf { it.paidAmount }
        val credit = activeInvs.sumOf { it.creditAmount }
        buildList {
            add("Bills Count" to activeInvs.size.toString())
            add("Total Sales" to formatMoney(total, cur))
            add("Money Collected" to formatMoney(paid, cur))
            add("Credit / Due" to formatMoney(credit, cur))
            add("Gross Profit" to formatMoney(profit, cur))
            activeInvs.take(25).forEach { inv ->
                add("${inv.invoiceNumber} • ${inv.customerName}" to formatMoney(inv.grandTotal, cur))
            }
        }
    }

    val topRows = remember(activeInvs, products, cur) {
        val itemTotals = mutableMapOf<String, Double>()
        activeInvs.forEach { inv ->
            inv.parsedItems().forEach { line ->
                itemTotals[line.name] = (itemTotals[line.name] ?: 0.0) + line.total
            }
        }
        val custTotals = activeInvs
            .groupBy { it.customerName.ifBlank { "Walk-in" } }
            .mapValues { (_, list) -> list.sumOf { it.grandTotal } }
            .entries.sortedByDescending { it.value }.take(8)
        buildList {
            add("— Top Products —" to "")
            val topItems = itemTotals.entries.sortedByDescending { it.value }.take(10)
            if (topItems.isEmpty()) add("No sales yet" to "—")
            else topItems.forEach { (name, sum) -> add(name to formatMoney(sum, cur)) }
            add("— Top Customers —" to "")
            if (custTotals.isEmpty()) add("No sales yet" to "—")
            else custTotals.forEach { (name, sum) -> add(name to formatMoney(sum, cur)) }
        }
    }

    val dayBookRows = remember(todayInvs, todayExps, cur) {
        val sales = todayInvs.sumOf { it.grandTotal }
        val cash = todayInvs.sumOf { (it.cashPaid - it.changeAmount).coerceAtLeast(0.0) }
        val card = todayInvs.sumOf { it.cardPaid }
        val bank = todayInvs.sumOf { it.bankPaid }
        val credit = todayInvs.sumOf { it.creditAmount }
        val expTotal = todayExps.sumOf { it.amount }
        val profit = todayInvs.sumOf { it.profit }
        listOf(
            "Bills Today" to todayInvs.size.toString(),
            "Total Sales" to formatMoney(sales, cur),
            "Cash Received" to formatMoney(cash, cur),
            "Card Received" to formatMoney(card, cur),
            "Bank Transfer" to formatMoney(bank, cur),
            "Credit Given" to formatMoney(credit, cur),
            "Expenses Paid" to formatMoney(expTotal, cur),
            "Gross Profit" to formatMoney(profit, cur),
            "Net Profit (After Exp)" to formatMoney(profit - expTotal, cur),
            "Net Cash (Cash - Exp)" to formatMoney(cash - expTotal, cur)
        )
    }

    val stockReportRows = remember(products) {
        buildList {
            add("Total Items" to products.size.toString())
            add("Out of Stock" to products.count { it.stockQty <= 0 }.toString())
            add("Low Stock" to products.count { it.stockQty > 0 && it.stockQty <= it.minStock }.toString())
            products.sortedBy { it.stockQty }.take(40).forEach { p ->
                val u = UnitUtils.normalizeUnit(p.unit)
                add(p.name to "${formatQty(p.stockQty)} $u (sold ${formatQty(p.soldCount)})")
            }
        }
    }

    val stockValueRows = remember(products, cur) {
        val costVal = products.sumOf { it.stockQty.coerceAtLeast(0.0) * it.purchasePrice }
        val retailVal = products.sumOf { it.stockQty.coerceAtLeast(0.0) * it.sellingPrice }
        val expectedProfit = (retailVal - costVal).coerceAtLeast(0.0)
        buildList {
            add("Cost Value (Purchase)" to formatMoney(costVal, cur))
            add("Retail Value (Selling)" to formatMoney(retailVal, cur))
            add("Potential Profit" to formatMoney(expectedProfit, cur))
            add("Positive Stock SKUs" to products.count { it.stockQty > 0 }.toString())
            products.filter { it.stockQty > 0 }
                .sortedByDescending { it.stockQty * it.purchasePrice }
                .take(15)
                .forEach { p ->
                    add(p.name to formatMoney(p.stockQty * p.purchasePrice, cur))
                }
        }
    }

    val cashRegisterRows = remember(shifts, activeInvs, periodExps, periodPurch, cur) {
        val cashIn = activeInvs.sumOf { (it.cashPaid - it.changeAmount).coerceAtLeast(0.0) }
        val purchCash = periodPurch.sumOf { it.paidAmount }
        val expTotal = periodExps.sumOf { it.amount }
        buildList {
            add("Cash In (Sales)" to formatMoney(cashIn, cur))
            add("Cash Out (Expenses)" to formatMoney(expTotal, cur))
            add("Cash Out (Purchases)" to formatMoney(purchCash, cur))
            add("Net Cash Flow" to formatMoney(cashIn - expTotal - purchCash, cur))
            if (shifts.isNotEmpty()) {
                add("— Shifts —" to "")
                shifts.take(12).forEach { s ->
                    add(
                        "${s.cashierName} (${s.status})" to
                            "Open ${formatMoney(s.openingCash, cur)} • Close ${s.closingCash?.let { formatMoney(it, cur) } ?: "Open"}"
                    )
                }
            }
        }
    }

    val overdueRows = remember(invoices, customers, suppliers, cur) {
        val unpaidBills = invoices.filter {
            it.status != InvoiceStatus.CANCELLED.name &&
                it.status != InvoiceStatus.RETURNED.name &&
                it.creditAmount > 0.01
        }
        val custDue = customers.filter { it.outstandingBalance > 0.01 }.sortedByDescending { it.outstandingBalance }
        val supDue = suppliers.filter { it.outstandingBalance > 0.01 }.sortedByDescending { it.outstandingBalance }
        buildList {
            add("Total Customer Receivable" to formatMoney(customers.sumOf { it.outstandingBalance.coerceAtLeast(0.0) }, cur))
            add("Total Supplier Payable" to formatMoney(suppliers.sumOf { it.outstandingBalance.coerceAtLeast(0.0) }, cur))
            add("Unpaid Sales Bills" to unpaidBills.size.toString())
            if (custDue.isNotEmpty()) {
                add("— Credit Customers —" to "")
                custDue.take(15).forEach { c ->
                    add("${c.name}${if (c.phone.isNotBlank()) " (${c.phone})" else ""}" to formatMoney(c.outstandingBalance, cur))
                }
            }
            if (supDue.isNotEmpty()) {
                add("— Supplier Dues —" to "")
                supDue.take(10).forEach { s ->
                    add(s.name to formatMoney(s.outstandingBalance, cur))
                }
            }
        }
    }

    val paymentRows = remember(activeInvs, cur) {
        val cash = activeInvs.sumOf { (it.cashPaid - it.changeAmount).coerceAtLeast(0.0) }
        val card = activeInvs.sumOf { it.cardPaid }
        val bank = activeInvs.sumOf { it.bankPaid }
        val credit = activeInvs.sumOf { it.creditAmount }
        val grand = activeInvs.sumOf { it.grandTotal }
        val byMethod = activeInvs.groupBy { it.paymentMethod }
        buildList {
            add("Cash Collected" to formatMoney(cash, cur))
            add("Card Collected" to formatMoney(card, cur))
            add("Bank Transfer" to formatMoney(bank, cur))
            add("Credit / Unpaid" to formatMoney(credit, cur))
            add("Total Billed" to formatMoney(grand, cur))
            add("— Bill Count by Type —" to "")
            byMethod.forEach { (method, list) ->
                add("$method (${list.size} bills)" to formatMoney(list.sumOf { it.grandTotal }, cur))
            }
        }
    }

    val taxRows = remember(activeInvs, shop, cur) {
        val taxableNet = activeInvs.sumOf { (it.grandTotal - it.taxAmount).coerceAtLeast(0.0) }
        val totalTax = activeInvs.sumOf { it.taxAmount }
        val gross = activeInvs.sumOf { it.grandTotal }
        listOf(
            "Configured Tax Rate" to "${shop.taxRate}%",
            "Bills Included" to activeInvs.size.toString(),
            "Taxable Subtotal" to formatMoney(taxableNet, cur),
            "Total Tax Collected" to formatMoney(totalTax, cur),
            "Gross Total (Incl. Tax)" to formatMoney(gross, cur)
        )
    }

    val pnlRows = remember(activeInvs, periodExps, periodPurch, cur) {
        val grossSales = MoneyUtils.sumCents(activeInvs.map { MoneyUtils.subtract(it.grandTotal, it.returnedTotal).coerceAtLeast(0.0) })
        val totalTax = MoneyUtils.sumCents(activeInvs.map { it.taxAmount })
        val netRevenue = MoneyUtils.subtract(grossSales, totalTax).coerceAtLeast(0.0)
        val totalCogs = MoneyUtils.sumCents(activeInvs.map { inv ->
            val ratio = if (inv.grandTotal > 0.0) ((inv.grandTotal - inv.returnedTotal) / inv.grandTotal).coerceIn(0.0, 1.0) else 1.0
            MoneyUtils.roundMoney(inv.totalCost * ratio)
        })
        val grossProfit = MoneyUtils.subtract(netRevenue, totalCogs)
        val totalExp = MoneyUtils.sumCents(periodExps.map { it.amount })
        val netProfit = MoneyUtils.subtract(grossProfit, totalExp)
        val totalPurch = MoneyUtils.sumCents(periodPurch.filter { it.status != "RETURNED" }.map { it.totalAmount })
        val marginPct = if (netRevenue > 0.0) MoneyUtils.roundMoney((grossProfit / netRevenue) * 100.0) else 0.0
        listOf(
            "Net Sales (Excl. Tax)" to formatMoney(netRevenue, cur),
            "Cost of Goods Sold (COGS)" to formatMoney(totalCogs, cur),
            "Gross Profit" to formatMoney(grossProfit, cur),
            "Gross Margin" to "$marginPct%",
            "Operating Expenses" to formatMoney(totalExp, cur),
            "Net Profit (Gross - Exp)" to formatMoney(netProfit, cur),
            "Purchases (Stock In)" to formatMoney(totalPurch, cur)
        )
    }

    val slowMovingRows = remember(products) {
        val low = products.filter { it.stockQty <= it.minStock }.sortedBy { it.stockQty }
        val slow = products.filter { it.stockQty > 0 && it.soldCount <= 2.0 }.sortedBy { it.soldCount }
        buildList {
            add("Low / Out of Stock SKUs" to low.size.toString())
            low.take(20).forEach { p -> add("LOW: ${p.name}" to "${formatQty(p.stockQty)} ${p.unit} (min ${formatQty(p.minStock)})") }
            add("— Slow-Moving (≤2 sold) —" to slow.size.toString())
            slow.take(20).forEach { p -> add(p.name to "Stock ${formatQty(p.stockQty)} • Sold ${formatQty(p.soldCount)}") }
        }
    }

    val expiryRows = remember(products) {
        val now = System.currentTimeMillis()
        val thirtyDays = now + 30L * 86_400_000L
        val expired = products.filter { it.expiryDateMillis != null && it.expiryDateMillis in 1 until now }
        val near = products.filter { it.expiryDateMillis != null && it.expiryDateMillis in now..thirtyDays }
        buildList {
            add("Expired Items" to expired.size.toString())
            expired.forEach { p -> add("EXPIRED: ${p.name}" to com.example.ui.components.formatShortDate(p.expiryDateMillis)) }
            add("— Near Expiry (≤30 days) —" to near.size.toString())
            near.forEach { p -> add(p.name to com.example.ui.components.formatShortDate(p.expiryDateMillis)) }
        }
    }

    val cashierRows = remember(activeInvs, cur) {
        activeInvs.groupBy { it.cashierName.ifBlank { "Owner" } }
            .map { (name, list) ->
                val net = MoneyUtils.sumCents(list.map { MoneyUtils.subtract(it.grandTotal, it.returnedTotal).coerceAtLeast(0.0) })
                val prof = MoneyUtils.sumCents(list.map { it.profit })
                Triple(name, list.size, net to prof)
            }
            .sortedByDescending { it.third.first }
            .map { (name, count, np) -> "$name ($count bills)" to "${formatMoney(np.first, cur)} • P: ${formatMoney(np.second, cur)}" }
            .ifEmpty { listOf("No sales in period" to "—") }
    }

    val returnsRows = remember(invoices, cutoff, cur) {
        val retInvs = invoices.filter {
            (it.createdAt?.toDate()?.time ?: 0L) >= cutoff &&
                (it.status == InvoiceStatus.RETURNED.name || it.status == InvoiceStatus.PARTIAL_RETURN.name || it.status == InvoiceStatus.CANCELLED.name || it.returnedTotal > 0.0)
        }
        val retSum = MoneyUtils.sumCents(retInvs.map { if (it.status == InvoiceStatus.RETURNED.name) it.grandTotal else it.returnedTotal })
        buildList {
            add("Returned / Cancelled Bills" to retInvs.size.toString())
            add("Total Refunded Value" to formatMoney(retSum, cur))
            retInvs.take(30).forEach { inv ->
                val valAmt = if (inv.status == InvoiceStatus.RETURNED.name) inv.grandTotal else inv.returnedTotal
                add("${inv.invoiceNumber} (${inv.status})" to formatMoney(valAmt, cur))
            }
        }
    }

    fun rowsFor(type: ReportType): List<Pair<String, String>> = when (type) {
        ReportType.SALES -> salesReportRows
        ReportType.PROFIT_LOSS -> pnlRows
        ReportType.TOP_PRODUCTS_CUSTOMERS -> topRows
        ReportType.SLOW_MOVING -> slowMovingRows
        ReportType.EXPIRY -> expiryRows
        ReportType.DAY_BOOK -> dayBookRows
        ReportType.STOCK_REPORT -> stockReportRows
        ReportType.STOCK_VALUE -> stockValueRows
        ReportType.CASH_REGISTER -> cashRegisterRows
        ReportType.CASHIER_PERF -> cashierRows
        ReportType.RETURNS -> returnsRows
        ReportType.OVERDUE -> overdueRows
        ReportType.PAYMENT -> paymentRows
        ReportType.TAX -> taxRows
    }

    val businessReports = remember {
        listOf(
            ReportType.SALES,
            ReportType.PROFIT_LOSS,
            ReportType.TOP_PRODUCTS_CUSTOMERS,
            ReportType.SLOW_MOVING,
            ReportType.EXPIRY,
            ReportType.DAY_BOOK,
            ReportType.STOCK_REPORT,
            ReportType.STOCK_VALUE
        )
    }
    val moneyReports = remember {
        listOf(
            ReportType.CASH_REGISTER,
            ReportType.CASHIER_PERF,
            ReportType.RETURNS,
            ReportType.OVERDUE,
            ReportType.PAYMENT,
            ReportType.TAX
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        if (showBackButton) {
            SubScreenHeader(strings.reports, onBack)
        } else {
            Text(
                text = strings.reports,
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary,
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            )
            HorizontalDivider(color = BorderHairline)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 24.dp)
        ) {
            item {
                LazyRow(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(periods.indices.toList()) { idx ->
                        FilterChip(
                            selected = periodIdx == idx,
                            onClick = { periodIdx = idx },
                            label = { Text(periods[idx]) }
                        )
                    }
                }
                HorizontalDivider(color = BorderHairline)
            }

            items(businessReports, key = { it.name }) { report ->
                ReportMenuRow(
                    report = report,
                    onClick = { selectedReport = report }
                )
            }

            item {
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Money",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = InkSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                )
            }

            items(moneyReports, key = { it.name }) { report ->
                ReportMenuRow(
                    report = report,
                    onClick = { selectedReport = report }
                )
            }
        }
    }

    selectedReport?.let { report ->
        val rows = rowsFor(report)
        val periodLabel = if (report == ReportType.DAY_BOOK) "Today" else periods[periodIdx]
        AlertDialog(
            onDismissRequest = { selectedReport = null },
            title = {
                Column {
                    Text(report.title, style = MaterialTheme.typography.titleLarge)
                    Text(periodLabel, style = MaterialTheme.typography.labelMedium, color = BrandTeal)
                }
            },
            text = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    rows.forEach { (label, value) ->
                        if (label.startsWith("—")) {
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = label.replace("—", "").trim(),
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = BrandTeal
                            )
                            HorizontalDivider(color = BorderHairline)
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = InkSecondary,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = value,
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = when {
                                        label.contains("Credit", true) || label.contains("Expense", true) || label.contains("Payable", true) || label.contains("Receivable", true) -> StatusDanger
                                        label.contains("Profit", true) -> StatusSuccess
                                        else -> InkPrimary
                                    }
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = {
                                ReportExporter.exportTextReportPdf(
                                    context,
                                    "${report.name.lowercase()}_${periodLabel.lowercase()}",
                                    "${shop.name} — ${report.title}",
                                    "Period: $periodLabel",
                                    rows.filter { !it.first.startsWith("—") }
                                ).onFailure { onNotify(it.localizedMessage ?: "PDF export failed") }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("PDF")
                        }
                        OutlinedButton(
                            onClick = {
                                ReportExporter.exportCsv(
                                    context,
                                    "${report.name.lowercase()}_${periodLabel.lowercase()}",
                                    listOf("Item", "Value"),
                                    rows.filter { !it.first.startsWith("—") }.map { listOf(it.first, it.second) },
                                    "${shop.name} ${report.title} ($periodLabel)"
                                ).onFailure { onNotify(it.localizedMessage ?: "CSV export failed") }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("CSV")
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedReport = null }) {
                    Text(strings.close)
                }
            }
        )
    }
}

@Composable
private fun ReportMenuRow(
    report: ReportType,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("report_row_${report.name.lowercase()}")
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(SurfaceMuted),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = report.icon,
                        contentDescription = report.title,
                        tint = BrandTeal,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = report.title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = InkPrimary
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = report.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = InkSecondary
                )
            }
            HorizontalDivider(
                color = BorderHairline,
                modifier = Modifier.padding(start = 74.dp, end = 16.dp)
            )
        }
    }
}
