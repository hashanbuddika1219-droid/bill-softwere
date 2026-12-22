package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.Expense
import com.example.data.Invoice
import com.example.data.InvoiceStatus
import com.example.data.Product
import com.example.data.Purchase
import com.example.data.Shop
import com.example.data.Supplier
import com.example.export.ReportExporter
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.components.formatMoney
import com.example.ui.components.formatQty
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import java.util.Calendar

@Composable
fun ReportsScreen(
    shop: Shop,
    products: List<Product>,
    invoices: List<Invoice>,
    purchases: List<Purchase>,
    expenses: List<Expense>,
    customers: List<Customer>,
    suppliers: List<Supplier>,
    onBack: () -> Unit,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val cur = shop.currency

    var periodIdx by remember { mutableIntStateOf(2) } // 0=Today,1=Weekly,2=Monthly,3=Annual,4=All
    val periods = listOf("Daily", "Weekly", "Monthly", "Annual", "All Time")

    val cutoff = remember(periodIdx) {
        val cal = Calendar.getInstance()
        when (periodIdx) {
            0 -> cal.apply { set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0) }.timeInMillis
            1 -> cal.apply { add(Calendar.DAY_OF_YEAR, -7) }.timeInMillis
            2 -> cal.apply { set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0) }.timeInMillis
            3 -> cal.apply { set(Calendar.DAY_OF_YEAR, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0) }.timeInMillis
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
    val periodExps = remember(expenses, cutoff) {
        expenses.filter { (it.createdAt?.toDate()?.time ?: 0L) >= cutoff }
    }
    val periodPurch = remember(purchases, cutoff) {
        purchases.filter { (it.createdAt?.toDate()?.time ?: 0L) >= cutoff }
    }

    val grossSales = activeInvs.sumOf { it.grandTotal }
    val grossProfit = activeInvs.sumOf { it.profit }
    val expTotal = periodExps.sumOf { it.amount }
    val netProfit = grossProfit - expTotal
    val cashIn = activeInvs.sumOf { it.paidAmount }
    val purchaseTotal = periodPurch.sumOf { it.totalAmount }
    val cashOut = periodPurch.sumOf { it.paidAmount } + expTotal
    val stockCostValue = products.sumOf { it.stockQty.coerceAtLeast(0.0) * it.purchasePrice }
    val stockRetailValue = products.sumOf { it.stockQty.coerceAtLeast(0.0) * it.sellingPrice }
    val custDebtTotal = customers.sumOf { it.outstandingBalance.coerceAtLeast(0.0) }
    val supDebtTotal = suppliers.sumOf { it.outstandingBalance.coerceAtLeast(0.0) }

    val categorySales = remember(activeInvs, products) {
        val prodCat = products.associate { it.id to it.category }
        val map = mutableMapOf<String, Double>()
        activeInvs.forEach { inv ->
            inv.parsedItems().forEach { line ->
                val cat = prodCat[line.productId] ?: "General"
                map[cat] = (map[cat] ?: 0.0) + line.total
            }
        }
        map.entries.sortedByDescending { it.value }
    }
    val bestSellers = remember(products) {
        products.filter { it.soldCount > 0 }.sortedByDescending { it.soldCount }.take(6)
    }
    val slowMovers = remember(products) {
        products.filter { it.stockQty > 0 }.sortedBy { it.soldCount }.take(6)
    }

    val exportRows = listOf(
        "Period" to periods[periodIdx],
        "Invoices Count" to activeInvs.size.toString(),
        "Total Sales" to formatMoney(grossSales, cur),
        "Gross Profit" to formatMoney(grossProfit, cur),
        "Operating Expenses" to formatMoney(expTotal, cur),
        "Net Profit / Loss" to formatMoney(netProfit, cur),
        "Cash Flow In (Collected)" to formatMoney(cashIn, cur),
        "Cash Flow Out (Purchases + Exp)" to formatMoney(cashOut, cur),
        "Total Purchases" to formatMoney(purchaseTotal, cur),
        "Inventory Cost Value" to formatMoney(stockCostValue, cur),
        "Inventory Retail Value" to formatMoney(stockRetailValue, cur),
        "Customer Debts Receivable" to formatMoney(custDebtTotal, cur),
        "Supplier Debts Payable" to formatMoney(supDebtTotal, cur)
    )

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenHeader(strings.reports, onBack)
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(periods.indices.toList()) { idx ->
                        FilterChip(selected = periodIdx == idx, onClick = { periodIdx = idx }, label = { Text(periods[idx]) })
                    }
                }
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            ReportExporter.exportTextReportPdf(
                                context,
                                "report_${periods[periodIdx].lowercase()}",
                                "${shop.name} — ${periods[periodIdx]} Report",
                                "SmartShop POS Analytics & P&L",
                                exportRows
                            ).onFailure { onNotify(it.localizedMessage ?: "PDF export failed") }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.exportPdf)
                    }
                    OutlinedButton(
                        onClick = {
                            ReportExporter.exportCsv(
                                context,
                                "report_${periods[periodIdx].lowercase()}",
                                listOf("Metric", "Value"),
                                exportRows.map { listOf(it.first, it.second) },
                                "${shop.name} ${periods[periodIdx]} Report CSV"
                            ).onFailure { onNotify(it.localizedMessage ?: "CSV export failed") }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.exportCsv)
                    }
                }
            }

            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Profit & Loss / Cash Flow", style = MaterialTheme.typography.titleMedium)
                        HorizontalDivider(color = BorderHairline)
                        ReportLine("Sales Revenue (${activeInvs.size} bills)", formatMoney(grossSales, cur), BrandTeal)
                        ReportLine("Gross Profit", formatMoney(grossProfit, cur), StatusSuccess)
                        ReportLine("Operating Expenses", formatMoney(expTotal, cur), StatusDanger)
                        ReportLine("Net Profit / Loss", formatMoney(netProfit, cur), if (netProfit >= 0) StatusSuccess else StatusDanger)
                        HorizontalDivider(color = BorderHairline)
                        ReportLine("Cash In (Collected)", formatMoney(cashIn, cur))
                        ReportLine("Cash Out (Purchases + Exp)", formatMoney(cashOut, cur))
                        ReportLine("Total Purchases", formatMoney(purchaseTotal, cur))
                    }
                }
            }

            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Stock & Debt Summary", style = MaterialTheme.typography.titleMedium)
                        HorizontalDivider(color = BorderHairline)
                        ReportLine("Stock Value (Cost)", formatMoney(stockCostValue, cur))
                        ReportLine("Stock Value (Retail)", formatMoney(stockRetailValue, cur))
                        ReportLine("Customer Debts", formatMoney(custDebtTotal, cur), StatusDanger)
                        ReportLine("Supplier Debts", formatMoney(supDebtTotal, cur))
                    }
                }
            }

            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Category-Wise Sales", style = MaterialTheme.typography.titleMedium)
                        HorizontalDivider(color = BorderHairline)
                        if (categorySales.isEmpty()) Text(strings.noData, color = InkSecondary)
                        else categorySales.forEach { (cat, total) ->
                            ReportLine(cat, formatMoney(total, cur), BrandTeal)
                        }
                    }
                }
            }

            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.bestSelling, style = MaterialTheme.typography.titleMedium)
                        HorizontalDivider(color = BorderHairline)
                        if (bestSellers.isEmpty()) Text(strings.noData, color = InkSecondary)
                        else bestSellers.forEach { p ->
                            ReportLine(p.name, "${formatQty(p.soldCount)} ${p.unit}", StatusSuccess)
                        }
                    }
                }
            }

            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Slow-Moving Stock", style = MaterialTheme.typography.titleMedium)
                        HorizontalDivider(color = BorderHairline)
                        if (slowMovers.isEmpty()) Text(strings.noData, color = InkSecondary)
                        else slowMovers.forEach { p ->
                            ReportLine("${p.name} (${formatQty(p.stockQty)} in stock)", "${formatQty(p.soldCount)} sold")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReportLine(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = InkSecondary, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold), color = valueColor)
    }
}
