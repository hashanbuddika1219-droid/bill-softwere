package com.example.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.ui.components.CleanPillChip
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PillSegmentedTabs
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatMoney
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import kotlinx.coroutines.launch

@Composable
fun PartiesScreen(
    shop: Shop,
    customers: List<Customer>,
    suppliers: List<Supplier>,
    purchases: List<Purchase>,
    products: List<Product>,
    ledgerEntries: List<LedgerEntry>,
    isOwner: Boolean = true,
    onSaveCustomer: (String?, String, String, String, Double) -> Unit,
    onDeleteCustomer: (Customer) -> Unit = {},
    onPayCustomerDebt: (Customer, Double, String) -> Unit,
    onSaveSupplier: (String?, String, String, String) -> Unit,
    onDeleteSupplier: (Supplier) -> Unit = {},
    onPaySupplierDebt: (Supplier, Double, String) -> Unit,
    onConfirmPurchase: (Supplier, List<BillLineItem>, Double, Double, Double, String) -> Unit,
    onPayPurchaseBalance: (Purchase, Double, String) -> Unit = { _, _, _ -> },
    onReturnPurchase: (Purchase, String) -> Unit = { _, _ -> },
    onNotify: (String) -> Unit,
    initialTab: Int = 0,
    autoOpenNewPurchase: Boolean = false,
    onBack: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cur = shop.currency

    var tab by remember(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 2)) } // 0=Customers, 1=Suppliers, 2=Purchases
    var searchQuery by remember { mutableStateOf("") }
    var onlyDue by remember { mutableStateOf(false) }

    var showCustomerDialog by remember { mutableStateOf(false) }
    var editingCustomer by remember { mutableStateOf<Customer?>(null) }
    var deletingCustomer by remember { mutableStateOf<Customer?>(null) }
    var payingCustomer by remember { mutableStateOf<Customer?>(null) }
    var statementCustomer by remember { mutableStateOf<Customer?>(null) }

    var showSupplierDialog by remember { mutableStateOf(false) }
    var editingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var deletingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var payingSupplier by remember { mutableStateOf<Supplier?>(null) }
    var statementSupplier by remember { mutableStateOf<Supplier?>(null) }

    var showPurchaseDialog by remember(autoOpenNewPurchase) { mutableStateOf(autoOpenNewPurchase) }
    var viewingPurchase by remember { mutableStateOf<Purchase?>(null) }
    var payingPurchase by remember { mutableStateOf<Purchase?>(null) }

    fun dialPhone(phone: String) {
        val clean = phone.trim()
        if (clean.isBlank()) {
            onNotify("No phone number saved")
            return
        }
        try {
            val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:$clean"))
            context.startActivity(intent)
        } catch (_: Exception) {
            onNotify("Could not open dialer")
        }
    }

    val q = searchQuery.trim()
    val filteredCustomers = remember(customers, q, onlyDue) {
        customers.filter { c ->
            val matchQ = q.isEmpty() || c.name.contains(q, true) || c.phone.contains(q, true) || c.address.contains(q, true)
            val matchDue = !onlyDue || c.outstandingBalance > 0.01
            matchQ && matchDue
        }
    }
    val filteredSuppliers = remember(suppliers, q, onlyDue) {
        suppliers.filter { s ->
            val matchQ = q.isEmpty() || s.name.contains(q, true) || s.phone.contains(q, true) || s.address.contains(q, true)
            val matchDue = !onlyDue || s.outstandingBalance > 0.01
            matchQ && matchDue
        }
    }
    val filteredPurchases = remember(purchases, q, onlyDue) {
        purchases.filter { po ->
            val matchQ = q.isEmpty() || po.purchaseNumber.contains(q, true) || po.supplierName.contains(q, true) || po.notes.contains(q, true)
            val matchDue = !onlyDue || (po.status != "RETURNED" && po.outstandingAmount > 0.01)
            matchQ && matchDue
        }
    }

    val totalCustomerDue = remember(customers) { customers.sumOf { it.outstandingBalance.coerceAtLeast(0.0) } }
    val totalSupplierDue = remember(suppliers) { suppliers.sumOf { it.outstandingBalance.coerceAtLeast(0.0) } }
    val totalPurchaseVol = remember(purchases) { purchases.filter { it.status != "RETURNED" }.sumOf { it.totalAmount } }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    androidx.compose.material.icons.Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back"
                                )
                            }
                        }
                        Text(
                            text = when {
                                onBack != null && tab == 0 -> strings.customers
                                onBack != null && tab == 1 -> strings.suppliers
                                onBack != null && tab == 2 -> "Purchase Bills"
                                else -> strings.navParties
                            },
                            style = MaterialTheme.typography.headlineMedium
                        )
                    }
                    val summaryLabel = when (tab) {
                        0 -> "Receivable: ${formatMoney(totalCustomerDue, cur)}"
                        1 -> "Payable: ${formatMoney(totalSupplierDue, cur)}"
                        else -> "Total: ${formatMoney(totalPurchaseVol, cur)}"
                    }
                    StatusPill(
                        text = summaryLabel,
                        textColor = if ((tab == 0 && totalCustomerDue > 0) || (tab == 1 && totalSupplierDue > 0)) StatusDanger else BrandTeal,
                        backgroundColor = if ((tab == 0 && totalCustomerDue > 0) || (tab == 1 && totalSupplierDue > 0)) StatusDangerBg else MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                Spacer(Modifier.height(10.dp))
                PillSegmentedTabs(
                    tabs = listOf(
                        "${strings.customers} (${customers.size})",
                        "${strings.suppliers} (${suppliers.size})",
                        "${strings.purchases} (${purchases.size})"
                    ),
                    selectedIndex = tab,
                    onSelect = { tab = it },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(
                            when (tab) {
                                0 -> "Search customer name or phone..."
                                1 -> "Search supplier name or phone..."
                                else -> "Search PO number or supplier..."
                            },
                            maxLines = 1
                        )
                    },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().testTag("parties_search_input")
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        CleanPillChip(
                            label = "All",
                            selected = !onlyDue,
                            onClick = { onlyDue = false }
                        )
                    }
                    item {
                        CleanPillChip(
                            label = if (tab == 2) "Unpaid POs" else "Has Due",
                            selected = onlyDue,
                            onClick = { onlyDue = true }
                        )
                    }
                }
            }
            HorizontalDivider(color = BorderHairline)

            when (tab) {
                0 -> {
                    if (filteredCustomers.isEmpty()) {
                        EmptyStatePanel(
                            Icons.Default.People,
                            strings.noData,
                            if (customers.isEmpty()) "Add credit customers to track limits, balances, and statements." else "No matching customers."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredCustomers, key = { it.id }) { c ->
                                val overLimit = c.creditLimit > 0 && c.outstandingBalance > c.creditLimit
                                CleanCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(c.name, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    listOf(c.phone, c.address).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "No contact details" },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = InkSecondary
                                                )
                                            }
                                            StatusPill(
                                                text = formatMoney(c.outstandingBalance, cur),
                                                textColor = if (c.outstandingBalance > 0.01) StatusDanger else StatusSuccess,
                                                backgroundColor = if (c.outstandingBalance > 0.01) StatusDangerBg else StatusSuccessBg
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "${strings.totalPurchases}: ${formatMoney(c.totalPurchases, cur)} • ${strings.paid}: ${formatMoney(c.totalPaid, cur)} • Limit: ${formatMoney(c.creditLimit, cur)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkTertiary
                                        )
                                        if (overLimit) {
                                            Spacer(Modifier.height(4.dp))
                                            StatusPill("Credit limit exceeded", StatusWarning, StatusWarningBg)
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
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
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            if (c.phone.isNotBlank()) {
                                                IconButton(onClick = { dialPhone(c.phone) }) {
                                                    Icon(Icons.Default.Call, contentDescription = "Call ${c.name}", tint = BrandTeal, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                            IconButton(
                                                onClick = { editingCustomer = c; showCustomerDialog = true },
                                                modifier = Modifier.testTag("edit_customer_${c.id}")
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(20.dp))
                                            }
                                            if (isOwner) {
                                                IconButton(
                                                    onClick = { deletingCustomer = c },
                                                    modifier = Modifier.testTag("delete_customer_${c.id}")
                                                ) {
                                                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = StatusDanger, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    if (filteredSuppliers.isEmpty()) {
                        EmptyStatePanel(
                            Icons.Default.LocalShipping,
                            strings.noData,
                            if (suppliers.isEmpty()) "Add suppliers to log purchases and track payable balances." else "No matching suppliers."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredSuppliers, key = { it.id }) { s ->
                                CleanCard(modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(s.name, style = MaterialTheme.typography.titleMedium)
                                                Text(
                                                    listOf(s.phone, s.address).filter { it.isNotBlank() }.joinToString(" • ").ifBlank { "No contact details" },
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = InkSecondary
                                                )
                                            }
                                            StatusPill(
                                                text = formatMoney(s.outstandingBalance, cur),
                                                textColor = if (s.outstandingBalance > 0.01) StatusDanger else StatusSuccess,
                                                backgroundColor = if (s.outstandingBalance > 0.01) StatusDangerBg else StatusSuccessBg
                                            )
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(
                                            "Purchased: ${formatMoney(s.totalPurchased, cur)} • ${strings.paid}: ${formatMoney(s.totalPaid, cur)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkTertiary
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = { payingSupplier = s }) {
                                                Icon(Icons.Default.Payments, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(strings.recordPayment)
                                            }
                                            OutlinedButton(onClick = { statementSupplier = s }) {
                                                Text(strings.statement)
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.End
                                        ) {
                                            if (s.phone.isNotBlank()) {
                                                IconButton(onClick = { dialPhone(s.phone) }) {
                                                    Icon(Icons.Default.Call, contentDescription = "Call ${s.name}", tint = BrandTeal, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                            IconButton(
                                                onClick = { editingSupplier = s; showSupplierDialog = true },
                                                modifier = Modifier.testTag("edit_supplier_${s.id}")
                                            ) {
                                                Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(20.dp))
                                            }
                                            if (isOwner) {
                                                IconButton(
                                                    onClick = { deletingSupplier = s },
                                                    modifier = Modifier.testTag("delete_supplier_${s.id}")
                                                ) {
                                                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = StatusDanger, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                2 -> {
                    if (filteredPurchases.isEmpty()) {
                        EmptyStatePanel(
                            Icons.Default.ReceiptLong,
                            strings.noData,
                            if (purchases.isEmpty()) "Confirm purchase entries to auto-increment inventory stock." else "No matching purchases."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 88.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(filteredPurchases, key = { it.id }) { po ->
                                val isReturned = po.status == "RETURNED"
                                CleanCard(
                                    onClick = { viewingPurchase = po },
                                    modifier = Modifier.fillMaxWidth().testTag("purchase_card_${po.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(po.purchaseNumber, style = MaterialTheme.typography.titleSmall)
                                                StatusPill(
                                                    text = po.status,
                                                    textColor = if (isReturned) StatusDanger else StatusSuccess,
                                                    backgroundColor = if (isReturned) StatusDangerBg else StatusSuccessBg
                                                )
                                            }
                                            Text(
                                                "${po.supplierName} • ${po.parsedItems().size} items",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = InkSecondary
                                            )
                                            Text(
                                                formatDateTime(po.createdAt?.toDate()),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = InkTertiary
                                            )
                                            if (po.notes.isNotBlank()) {
                                                Text(po.notes, style = MaterialTheme.typography.labelSmall, color = InkSecondary, maxLines = 1)
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                formatMoney(po.totalAmount, cur),
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = if (isReturned) InkTertiary else BrandTeal
                                            )
                                            if (!isReturned && po.outstandingAmount > 0.01) {
                                                Text("Due: ${formatMoney(po.outstandingAmount, cur)}", style = MaterialTheme.typography.labelSmall, color = StatusDanger)
                                            } else if (!isReturned) {
                                                Text("Paid", style = MaterialTheme.typography.labelSmall, color = StatusSuccess)
                                            }
                                            Text("Tap to view", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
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
        val curEdit = editingCustomer
        var name by remember(curEdit?.id) { mutableStateOf(curEdit?.name ?: "") }
        var phone by remember(curEdit?.id) { mutableStateOf(curEdit?.phone ?: "") }
        var addr by remember(curEdit?.id) { mutableStateOf(curEdit?.address ?: "") }
        var limit by remember(curEdit?.id) { mutableStateOf(curEdit?.creditLimit?.toString() ?: "50000") }
        AlertDialog(
            onDismissRequest = { showCustomerDialog = false },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text(if (curEdit == null) strings.addCustomer else "Edit Customer") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.phone) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text(strings.address) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = limit, onValueChange = { limit = it }, label = { Text("${strings.creditLimit} ($cur)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveCustomer(curEdit?.id, name, phone, addr, limit.toDoubleOrNull() ?: 0.0)
                    showCustomerDialog = false
                }, enabled = name.isNotBlank()) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showCustomerDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showSupplierDialog) {
        val curEdit = editingSupplier
        var name by remember(curEdit?.id) { mutableStateOf(curEdit?.name ?: "") }
        var phone by remember(curEdit?.id) { mutableStateOf(curEdit?.phone ?: "") }
        var addr by remember(curEdit?.id) { mutableStateOf(curEdit?.address ?: "") }
        AlertDialog(
            onDismissRequest = { showSupplierDialog = false },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text(if (curEdit == null) strings.addSupplier else "Edit Supplier") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Supplier Name*") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.phone) }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text(strings.address) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveSupplier(curEdit?.id, name, phone, addr)
                    showSupplierDialog = false
                }, enabled = name.isNotBlank()) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showSupplierDialog = false }) { Text(strings.cancel) } }
        )
    }

    deletingCustomer?.let { c ->
        PartyDeleteConfirmDialog(
            partyTypeLabel = "Customer",
            partyName = c.name,
            currency = cur,
            outstandingBalance = c.outstandingBalance,
            onDismiss = { deletingCustomer = null },
            onConfirm = {
                onDeleteCustomer(c)
                deletingCustomer = null
            }
        )
    }

    deletingSupplier?.let { s ->
        PartyDeleteConfirmDialog(
            partyTypeLabel = "Supplier",
            partyName = s.name,
            currency = cur,
            outstandingBalance = s.outstandingBalance,
            onDismiss = { deletingSupplier = null },
            onConfirm = {
                onDeleteSupplier(s)
                deletingSupplier = null
            }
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
        PartyStatementDialog(
            title = "${c.name} • ${strings.statement}",
            currency = cur,
            outstanding = c.outstandingBalance,
            totalVolumeLabel = strings.totalPurchases,
            totalVolume = c.totalPurchases,
            totalPaid = c.totalPaid,
            entries = entries,
            onPrint = {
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
            onExportPdf = {
                ReportExporter.exportCustomerStatementPdf(context, shop, c, entries)
                    .onFailure { onNotify(it.localizedMessage ?: "Export failed") }
            },
            onDismiss = { statementCustomer = null }
        )
    }

    statementSupplier?.let { s ->
        val entries = ledgerEntries.filter { it.partyType == "SUPPLIER" && it.partyId == s.id }
        PartyStatementDialog(
            title = "${s.name} • ${strings.statement}",
            currency = cur,
            outstanding = s.outstandingBalance,
            totalVolumeLabel = "Purchased",
            totalVolume = s.totalPurchased,
            totalPaid = s.totalPaid,
            entries = entries,
            onPrint = null,
            onExportPdf = {
                val rows = mutableListOf(
                    "Supplier" to s.name,
                    "Phone" to s.phone,
                    "Total Purchased" to formatMoney(s.totalPurchased, cur),
                    "Total Paid" to formatMoney(s.totalPaid, cur),
                    "Outstanding Payable" to formatMoney(s.outstandingBalance, cur),
                    "--- LEDGER ---" to ""
                )
                entries.forEach { e ->
                    rows.add("${formatDateTime(e.createdAt?.toDate())} ${e.entryType} (${e.reference})" to formatMoney(e.amount, cur))
                }
                ReportExporter.exportTextReportPdf(
                    context = context,
                    fileName = "supplier_${s.name.replace("[^a-zA-Z0-9]".toRegex(), "_").take(20)}",
                    title = "${shop.name} — Supplier Statement",
                    subtitle = s.name,
                    rows = rows
                ).onFailure { onNotify(it.localizedMessage ?: "Export failed") }
            },
            onDismiss = { statementSupplier = null }
        )
    }

    viewingPurchase?.let { po ->
        PurchaseDetailDialog(
            purchase = po,
            currency = cur,
            canReturn = isOwner,
            onPayBalance = {
                viewingPurchase = null
                payingPurchase = po
            },
            onReturnPurchase = { reason ->
                onReturnPurchase(po, reason)
                viewingPurchase = null
            },
            onDismiss = { viewingPurchase = null }
        )
    }

    payingPurchase?.let { po ->
        DebtPaymentDialog(
            title = "${po.purchaseNumber} — Pay Due",
            currency = cur,
            outstanding = po.outstandingAmount,
            onDismiss = { payingPurchase = null },
            onConfirm = { amt, notes ->
                onPayPurchaseBalance(po, amt, notes)
                payingPurchase = null
            }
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
