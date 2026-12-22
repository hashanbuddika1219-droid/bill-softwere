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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.BillLineItem
import com.example.data.Customer
import com.example.data.LedgerEntry
import com.example.data.PrinterType
import com.example.data.Product
import com.example.data.Purchase
import com.example.data.Shop
import com.example.data.Supplier
import com.example.export.ReportExporter
import com.example.hardware.EscPosPrinter
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatMoney
import com.example.ui.components.formatQty
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.BrandTealContainer
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import kotlinx.coroutines.launch

@Composable
fun PartiesScreen(
    shop: Shop,
    customers: List<Customer>,
    suppliers: List<Supplier>,
    purchases: List<Purchase>,
    products: List<Product>,
    ledgerEntries: List<LedgerEntry>,
    onSaveCustomer: (String?, String, String, String, Double) -> Unit,
    onPayCustomerDebt: (Customer, Double, String) -> Unit,
    onSaveSupplier: (String?, String, String, String) -> Unit,
    onPaySupplierDebt: (Supplier, Double, String) -> Unit,
    onConfirmPurchase: (Supplier, List<BillLineItem>, Double, Double, Double, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cur = shop.currency

    var tab by remember { mutableIntStateOf(0) } // 0=Customers, 1=Suppliers, 2=Purchases
    var showCustomerDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var payingCustomer by remember { mutableStateOf<Customer?>(null) }
    var statementCustomer by remember { mutableStateOf<Customer?>(null) }

    var showSupplierDialog by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var payingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var showPurchaseDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Text(strings.navParties, style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(10.dp))
                com.example.ui.components.PillSegmentedTabs(
                    tabs = listOf(
                        "${strings.customers} (${customers.size})",
                        "${strings.suppliers} (${suppliers.size})",
                        "${strings.purchases} (${purchases.size})"
                    ),
                    selectedIndex = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.fillMaxWidth()
                )
            }
            HorizontalDivider(color = BorderHairline)

            when (tab) {
                0 -> {
                    if (customers.isEmpty()) {
                        EmptyStatePanel(Icons.Default.People, strings.noData, "Add credit customers to track limits, balances, and statements.")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(customers, key = { it.id }) { c ->
                                CleanCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(c.name, style = MaterialTheme.typography.titleMedium)
                                                Text("${c.phone} ${if (c.address.isNotBlank()) "• ${c.address}" else ""}", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                            }
                                            StatusPill(
                                                text = formatMoney(c.outstandingBalance, cur),
                                                textColor = if (c.outstandingBalance > 0) StatusDanger else StatusSuccess,
                                                backgroundColor = if (c.outstandingBalance > 0) StatusDangerBg else StatusSuccessBg
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "${strings.totalPurchases}: ${formatMoney(c.totalPurchases, cur)} • ${strings.paid}: ${formatMoney(c.totalPaid, cur)} • Limit: ${formatMoney(c.creditLimit, cur)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkTertiary
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { payingCustomer = c }) {
                                                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(strings.recordPayment)
                                            }
                                            OutlinedButton(onClick = { statementCustomer = c }) {
                                                Text(strings.statement)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (suppliers.isEmpty()) {
                        EmptyStatePanel(Icons.Default.LocalShipping, strings.noData, "Add suppliers to log purchases and track payable balances.")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(suppliers, key = { it.id }) { s ->
                                CleanCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(s.name, style = MaterialTheme.typography.titleMedium)
                                                Text(s.phone, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                            }
                                            StatusPill(
                                                text = formatMoney(s.outstandingBalance, cur),
                                                textColor = if (s.outstandingBalance > 0) StatusDanger else StatusSuccess,
                                                backgroundColor = if (s.outstandingBalance > 0) StatusDangerBg else StatusSuccessBg
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "Purchased: ${formatMoney(s.totalPurchased, cur)} • ${strings.paid}: ${formatMoney(s.totalPaid, cur)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkTertiary
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        OutlinedButton(onClick = { payingSupplier = s }) {
                                            Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.recordPayment)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    if (purchases.isEmpty()) {
                        EmptyStatePanel(Icons.Default.ReceiptLong, strings.noData, "Confirm purchase entries to auto-increment inventory stock.")
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(purchases, key = { it.id }) { po ->
                                CleanCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(po.purchaseNumber, style = MaterialTheme.typography.titleSmall)
                                            Text("${po.supplierName} • ${po.parsedItems().size} items", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                            Text(formatDateTime(po.createdAt?.toDate()), style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(formatMoney(po.totalAmount, cur), style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = BrandTeal)
                                            if (po.outstandingAmount > 0) {
                                                Text("Due: ${formatMoney(po.outstandingAmount, cur)}", style = MaterialTheme.typography.labelSmall, color = StatusDanger)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                when (tab) {
                    0 -> { editingCustomer = null; showCustomerDialog = true }
                    1 -> { editingSupplier = null; showSupplierDialog = true }
                    else -> {
                        if (suppliers.isEmpty()) onNotify("Add a supplier first")
                        else if (products.isEmpty()) onNotify("Add a product in Inventory first")
                        else showPurchaseDialog = true
                    }
                }
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("parties_add_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.add)
        }
    }

    if (showCustomerDialog) {
        var name by remember { mutableStateOf(editingCustomer?.name ?: "") }
        var phone by remember { mutableStateOf(editingCustomer?.phone ?: "") }
        var addr by remember { mutableStateOf(editingCustomer?.address ?: "") }
        var limit by remember { mutableStateOf(editingCustomer?.creditLimit?.toString() ?: "50000") }
        AlertDialog(
            onDismissRequest = { showCustomerDialog = false },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text(strings.addCustomer) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name*") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.phone) }, singleLine = true)
                    OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text(strings.address) }, singleLine = true)
                    OutlinedTextField(value = limit, onValueChange = { limit = it }, label = { Text("${strings.creditLimit} ($cur)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveCustomer(editingCustomer?.id, name, phone, addr, limit.toDoubleOrNull() ?: 0.0)
                    showCustomerDialog = false
                }, enabled = name.isNotBlank()) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showCustomerDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showSupplierDialog) {
        var name by remember { mutableStateOf(editingSupplier?.name ?: "") }
        var phone by remember { mutableStateOf(editingSupplier?.phone ?: "") }
        var addr by remember { mutableStateOf(editingSupplier?.address ?: "") }
        AlertDialog(
            onDismissRequest = { showSupplierDialog = false },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text(strings.addSupplier) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Supplier Name*") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.phone) }, singleLine = true)
                    OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text(strings.address) }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveSupplier(editingSupplier?.id, name, phone, addr)
                    showSupplierDialog = false
                }, enabled = name.isNotBlank()) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showSupplierDialog = false }) { Text(strings.cancel) } }
        )
    }

    payingCustomer?.let { c ->
        DebtPaymentDialog(
            title = "${c.name} — ${strings.recordPayment}",
            currency = cur,
            outstanding = c.outstandingBalance,
            onDismiss = { payingCustomer = null },
            onConfirm = { amt, notes ->
                onPayCustomerDebt(c, amt, notes)
                payingCustomer = null
            }
        )
    }

    payingSupplier?.let { s ->
        DebtPaymentDialog(
            title = "${s.name} — ${strings.recordPayment}",
            currency = cur,
            outstanding = s.outstandingBalance,
            onDismiss = { payingSupplier = null },
            onConfirm = { amt, notes ->
                onPaySupplierDebt(s, amt, notes)
                payingSupplier = null
            }
        )
    }

    statementCustomer?.let { c ->
        val entries = ledgerEntries.filter { it.partyType == "CUSTOMER" && it.partyId == c.id }
        AlertDialog(
            onDismissRequest = { statementCustomer = null },
            title = { Text("${c.name} • ${strings.statement}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text("${strings.outstanding}: ${formatMoney(c.outstandingBalance, cur)}", style = MaterialTheme.typography.titleMedium, color = if (c.outstandingBalance > 0) StatusDanger else StatusSuccess)
                    HorizontalDivider(color = BorderHairline)
                    if (entries.isEmpty()) {
                        Text("No credit or payment ledger entries yet.", color = InkSecondary)
                    } else {
                        entries.forEach { e ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f)) {
                                    Text(e.entryType, style = MaterialTheme.typography.labelLarge)
                                    Text("${e.reference} • ${formatDateTime(e.createdAt?.toDate())}", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                }
                                Text(formatMoney(e.amount, cur), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                val bytes = EscPosPrinter.buildCustomerStatementBytes(shop, c, entries)
                                EscPosPrinter.sendRawBytes(
                                    context,
                                    PrinterType.safeValueOf(shop.printerType),
                                    shop.printerAddress,
                                    shop.printerPort.toInt(),
                                    bytes
                                ).onSuccess { onNotify("Statement printed") }
                                    .onFailure { onNotify(it.localizedMessage ?: "Printer not connected") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.printStatement)
                    }
                    OutlinedButton(
                        onClick = {
                            ReportExporter.exportCustomerStatementPdf(context, shop, c, entries)
                                .onFailure { onNotify(it.localizedMessage ?: "Export failed") }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.exportPdf)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { statementCustomer = null }) { Text(strings.close) } }
        )
    }

    if (showPurchaseDialog && suppliers.isNotEmpty() && products.isNotEmpty()) {
        NewPurchaseDialog(
            currency = cur,
            suppliers = suppliers,
            products = products,
            onDismiss = { showPurchaseDialog = false },
            onConfirm = { sup, items, disc, extra, paid, notes ->
                onConfirmPurchase(sup, items, disc, extra, paid, notes)
                showPurchaseDialog = false
            }
        )
    }
}

@Composable
private fun DebtPaymentDialog(
    title: String,
    currency: String,
    outstanding: Double,
    onDismiss: () -> Unit,
    onConfirm: (Double, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var amount by remember { mutableStateOf(if (outstanding > 0) "%.2f".format(outstanding) else "") }
    var notes by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("${strings.outstanding}: ${formatMoney(outstanding, currency)}", color = InkSecondary)
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Payment Amount ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                if (outstanding > 0) {
                    TextButton(onClick = { amount = "%.2f".format(outstanding) }) {
                        Text(strings.fullSettlement)
                    }
                }
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) onConfirm(amt, notes)
                },
                enabled = (amount.toDoubleOrNull() ?: 0.0) > 0.0
            ) { Text(strings.confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
private fun NewPurchaseDialog(
    currency: String,
    suppliers: List<Supplier>,
    products: List<Product>,
    onDismiss: () -> Unit,
    onConfirm: (Supplier, List<BillLineItem>, Double, Double, Double, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedSup by remember { mutableStateOf(suppliers.first()) }
    var selectedProd by remember { mutableStateOf(products.first()) }
    var qtyStr by remember { mutableStateOf("10") }
    var costStr by remember { mutableStateOf(products.first().purchasePrice.toString()) }
    var lines by remember { mutableStateOf(emptyList<BillLineItem>()) }
    var discStr by remember { mutableStateOf("0") }
    var extraStr by remember { mutableStateOf("0") }
    var paidStr by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }

    val sub = lines.sumOf { it.qty * it.purchasePrice }
    val total = (sub - (discStr.toDoubleOrNull() ?: 0.0) + (extraStr.toDoubleOrNull() ?: 0.0)).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(strings.newPurchase) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("Supplier", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(suppliers, key = { it.id }) { s ->
                        FilterChip(selected = selectedSup.id == s.id, onClick = { selectedSup = s }, label = { Text(s.name) })
                    }
                }
                Text("Add Item", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(products, key = { it.id }) { p ->
                        FilterChip(
                            selected = selectedProd.id == p.id,
                            onClick = { selectedProd = p; costStr = p.purchasePrice.toString() },
                            label = { Text(p.name) }
                        )
                    }
                }
                val pUnit = com.example.ui.components.UnitUtils.normalizeUnit(selectedProd.unit)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text("Qty ($pUnit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = costStr, onValueChange = { costStr = it }, label = { Text("Cost/$pUnit") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    Button(onClick = {
                        val q = com.example.ui.components.UnitUtils.roundQty(qtyStr.toDoubleOrNull() ?: 0.0)
                        val c = costStr.toDoubleOrNull() ?: 0.0
                        if (q > 0) {
                            lines = lines + BillLineItem(
                                productId = selectedProd.id, name = selectedProd.name,
                                barcode = selectedProd.barcode, unit = pUnit,
                                qty = q, purchasePrice = c, unitPrice = c,
                                total = com.example.ui.components.UnitUtils.roundMoney(q * c)
                            )
                        }
                    }) { Text("+") }
                }
                lines.forEachIndexed { idx, l ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "• ${l.name}: ${formatQty(l.qty)} ${l.unit} x ${formatMoney(l.purchasePrice, currency)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = BrandTeal,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { lines = lines.filterIndexed { i, _ -> i != idx } }) {
                            Text("Remove", color = StatusDanger, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                HorizontalDivider(color = BorderHairline)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = discStr, onValueChange = { discStr = it }, label = { Text(strings.discount) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = extraStr, onValueChange = { extraStr = it }, label = { Text("Extra Exp") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = paidStr, onValueChange = { paidStr = it }, label = { Text("${strings.paid} ($currency)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Text("Total Purchase: ${formatMoney(total, currency)}", style = MaterialTheme.typography.titleMedium, color = BrandTeal)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(selectedSup, lines, discStr.toDoubleOrNull() ?: 0.0, extraStr.toDoubleOrNull() ?: 0.0, paidStr.toDoubleOrNull() ?: 0.0, notes)
                },
                enabled = lines.isNotEmpty()
            ) { Text(strings.confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
