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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.Invoice
import com.example.data.InvoiceStatus
import com.example.data.PrinterType
import com.example.data.Shop
import com.example.export.ReportExporter
import com.example.hardware.EscPosPrinter
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatMoney
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.BrandTealContainer
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.viewmodel.StaffPermissions
import kotlinx.coroutines.launch
import java.util.Calendar

@Composable
fun SubScreenHeader(title: String, onBack: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text(title, style = MaterialTheme.typography.titleLarge)
        }
        trailing?.invoke()
    }
}

@Composable
fun ExpensesScreen(
    shop: Shop,
    expenses: List<Expense>,
    permissions: StaffPermissions,
    onBack: () -> Unit,
    onAddExpense: (ExpenseCategory, String, Double, String) -> Unit,
    onDeleteExpense: (String) -> Unit,
    autoOpenAdd: Boolean = false
) {
    val strings = LocalAppStrings.current
    val cur = shop.currency
    var showAdd by remember(autoOpenAdd) { mutableStateOf(autoOpenAdd) }

    val startToday = remember {
        Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val startWeek = remember { startToday - 6L * 86_400_000L }
    val startMonth = remember {
        Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
    val todaySum = expenses.filter { (it.createdAt?.toDate()?.time ?: 0L) >= startToday }.sumOf { it.amount }
    val weekSum = expenses.filter { (it.createdAt?.toDate()?.time ?: 0L) >= startWeek }.sumOf { it.amount }
    val monthSum = expenses.filter { (it.createdAt?.toDate()?.time ?: 0L) >= startMonth }.sumOf { it.amount }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenHeader(strings.expenses, onBack)
            LazyColumn(
                contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 12.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CleanCard(modifier = Modifier.weight(1f)) {
                            Column(Modifier.padding(12.dp)) {
                                Text("Today", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                Text(formatMoney(todaySum, cur), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                        CleanCard(modifier = Modifier.weight(1f)) {
                            Column(Modifier.padding(12.dp)) {
                                Text("7 Days", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                Text(formatMoney(weekSum, cur), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                        CleanCard(modifier = Modifier.weight(1f)) {
                            Column(Modifier.padding(12.dp)) {
                                Text("Month", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                Text(formatMoney(monthSum, cur), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                            }
                        }
                    }
                }
                if (expenses.isEmpty()) {
                    item { EmptyStatePanel(Icons.Default.MoneyOff, strings.noData, "Log electricity, rent, salaries, transport, and daily costs.") }
                } else {
                    items(expenses, key = { it.id }) { e ->
                        CleanCard {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(e.title, style = MaterialTheme.typography.titleSmall)
                                    Text("${ExpenseCategory.safeValueOf(e.category).label} • ${formatDateTime(e.createdAt?.toDate())}", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(formatMoney(e.amount, cur), style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = StatusDanger)
                                    if (permissions.isOwner) {
                                        IconButton(onClick = { onDeleteExpense(e.id) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = InkTertiary, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        if (permissions.canManageExpenses) {
            FloatingActionButton(
                onClick = { showAdd = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = strings.addExpense)
            }
        }
    }

    if (showAdd) {
        var cat by remember { mutableStateOf(ExpenseCategory.ELECTRICITY) }
        var title by remember { mutableStateOf("") }
        var amount by remember { mutableStateOf("") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAdd = false },
            properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false),
            title = { Text(strings.addExpense) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(ExpenseCategory.entries) { c ->
                            FilterChip(selected = cat == c, onClick = { cat = c }, label = { Text(c.label) })
                        }
                    }
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Description") }, singleLine = true)
                    OutlinedTextField(value = amount, onValueChange = { amount = it }, label = { Text("Amount ($cur)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amount.toDoubleOrNull() ?: 0.0
                        if (amt > 0) {
                            onAddExpense(cat, title.ifBlank { cat.label }, amt, notes)
                            showAdd = false
                        }
                    },
                    enabled = (amount.toDoubleOrNull() ?: 0.0) > 0
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
fun InvoicesScreen(
    shop: Shop,
    invoices: List<Invoice>,
    customers: List<Customer>,
    permissions: StaffPermissions,
    onBack: () -> Unit,
    onReturnOrCancel: (Invoice, Boolean, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cur = shop.currency
    var actionTarget by remember { mutableStateOf<Pair<Invoice, Boolean>?>(null) }
    var previewInvoice by remember { mutableStateOf<Invoice?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenHeader(strings.invoices, onBack)
        if (invoices.isEmpty()) {
            EmptyStatePanel(Icons.Default.ReceiptLong, strings.noData, "Completed POS invoices appear here for reprinting and returns.")
        } else {
            LazyColumn(
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(invoices, key = { it.id }) { inv ->
                    val status = InvoiceStatus.safeValueOf(inv.status)
                    val sColor = when (status) {
                        InvoiceStatus.COMPLETED -> StatusSuccess
                        InvoiceStatus.PARTIAL, InvoiceStatus.CREDIT -> StatusWarning
                        else -> StatusDanger
                    }
                    val sBg = when (status) {
                        InvoiceStatus.COMPLETED -> StatusSuccessBg
                        InvoiceStatus.PARTIAL, InvoiceStatus.CREDIT -> StatusWarningBg
                        else -> StatusDangerBg
                    }
                    val canMutate = status != InvoiceStatus.RETURNED && status != InvoiceStatus.CANCELLED
                    CleanCard(onClick = { previewInvoice = inv }) {
                        Column(Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f)) {
                                    Text(inv.invoiceNumber, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${inv.customerName.ifBlank { strings.walkInCustomer }} • ${inv.paymentMethod} • ${formatDateTime(inv.createdAt?.toDate())}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkSecondary
                                    )
                                }
                                StatusPill(status.name, sColor, sBg)
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    formatMoney(inv.grandTotal, cur),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = BrandTeal
                                )
                                Text(
                                    "${strings.profit}: ${formatMoney(inv.profit, cur)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StatusSuccess
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                val matchedCustomer = customers.firstOrNull { it.id == inv.customerId }
                                OutlinedButton(onClick = {
                                    scope.launch {
                                        val logo = com.example.hardware.LocalMediaHelper.loadShopLogoBitmap(context, shop.id)
                                        val bytes = EscPosPrinter.buildInvoiceBytes(shop, inv, matchedCustomer?.outstandingBalance, logo)
                                        EscPosPrinter.sendRawBytes(
                                            context, PrinterType.safeValueOf(shop.printerType),
                                            shop.printerAddress, shop.printerPort.toInt(), bytes
                                        ).onSuccess { onNotify("Reprinted ${inv.invoiceNumber}") }
                                            .onFailure { onNotify(it.localizedMessage ?: "Print failed") }
                                    }
                                }) {
                                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text(strings.reprint)
                                }
                                OutlinedButton(onClick = {
                                    ReportExporter.exportInvoicePdf(context, shop, inv)
                                        .onFailure { onNotify(it.localizedMessage ?: "PDF failed") }
                                }) {
                                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("PDF")
                                }
                                IconButton(onClick = {
                                    com.example.hardware.LocalMediaHelper.shareReceiptViaWhatsApp(
                                        context,
                                        shop,
                                        inv,
                                        matchedCustomer?.phone
                                    ).onFailure { onNotify(it.localizedMessage ?: "WhatsApp not available") }
                                }) {
                                    Icon(Icons.Default.Chat, contentDescription = strings.sendWhatsApp, tint = StatusSuccess)
                                }
                                if (canMutate && permissions.canCancelBills) {
                                    TextButton(onClick = { actionTarget = inv to true }) {
                                        Icon(Icons.Default.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(2.dp))
                                        Text("Return")
                                    }
                                    TextButton(onClick = { actionTarget = inv to false }) {
                                        Text(strings.cancel, color = StatusDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    previewInvoice?.let { inv ->
        val matchedCustomer = customers.firstOrNull { it.id == inv.customerId }
        val logoBitmap = remember(shop.id, inv.id) {
            com.example.hardware.LocalMediaHelper.loadShopLogoBitmap(context, shop.id)
        }
        AlertDialog(
            onDismissRequest = { previewInvoice = null },
            title = { Text(inv.invoiceNumber) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    com.example.ui.components.ReceiptPreviewCard(
                        shop = shop,
                        logoBitmap = logoBitmap,
                        invoice = inv,
                        customerBalance = matchedCustomer?.outstandingBalance
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = {
                                scope.launch {
                                    val logo = com.example.hardware.LocalMediaHelper.loadShopLogoBitmap(context, shop.id)
                                    val bytes = EscPosPrinter.buildInvoiceBytes(shop, inv, matchedCustomer?.outstandingBalance, logo)
                                    EscPosPrinter.sendRawBytes(
                                        context, PrinterType.safeValueOf(shop.printerType),
                                        shop.printerAddress, shop.printerPort.toInt(), bytes
                                    ).onSuccess { onNotify("Reprinted ${inv.invoiceNumber}") }
                                        .onFailure { onNotify(it.localizedMessage ?: "Print failed") }
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(strings.print)
                        }
                        OutlinedButton(
                            onClick = {
                                ReportExporter.exportInvoicePdf(context, shop, inv)
                                    .onFailure { onNotify(it.localizedMessage ?: "PDF failed") }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF")
                        }
                    }
                    OutlinedButton(
                        onClick = {
                            com.example.hardware.LocalMediaHelper.shareReceiptViaWhatsApp(
                                context, shop, inv, matchedCustomer?.phone
                            ).onFailure { onNotify(it.localizedMessage ?: "WhatsApp not available") }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusSuccess)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.sendWhatsApp)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { previewInvoice = null }) { Text(strings.close) }
            }
        )
    }

    actionTarget?.let { (inv, asReturn) ->
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false),
            title = { Text(if (asReturn) "${strings.returnRefund} ${inv.invoiceNumber}" else "${strings.cancelBill} ${inv.invoiceNumber}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Stock quantities will be restored automatically and any linked credit debt will be credited back.")
                    OutlinedTextField(value = reason, onValueChange = { reason = it }, label = { Text("Reason*") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onReturnOrCancel(inv, asReturn, reason.ifBlank { "Authorized adjustment" })
                    actionTarget = null
                }) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { actionTarget = null }) { Text(strings.cancel) } }
        )
    }
}
