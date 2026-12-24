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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Checkbox
import androidx.compose.material3.IconButton
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.Customer
import com.example.data.Invoice
import com.example.data.InvoiceStatus
import com.example.data.PrinterType
import com.example.data.Shop
import com.example.export.ReportExporter
import com.example.hardware.EscPosPrinter
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.PillSegmentedTabs
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatMoney
import com.example.ui.components.formatQty
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.viewmodel.StaffPermissions
import kotlinx.coroutines.launch

@Composable
fun SalesReturnScreen(
    shop: Shop,
    invoices: List<Invoice>,
    permissions: StaffPermissions,
    onBack: () -> Unit,
    onReturnBill: (Invoice, Boolean, String) -> Unit,
    onReturnItems: (Invoice, Map<Int, Double>, String) -> Unit = { _, _, _ -> },
    onExchangeItems: (Invoice, Map<Int, Double>, String) -> Unit = { _, _, _ -> },
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val cur = shop.currency
    var tab by remember { mutableIntStateOf(0) } // 0 = Returnable, 1 = Returned History
    var query by remember { mutableStateOf("") }
    var returningInvoice by remember { mutableStateOf<Invoice?>(null) }

    val returnable = remember(invoices, query) {
        val q = query.trim()
        invoices.filter { inv ->
            inv.status != InvoiceStatus.RETURNED.name &&
                inv.status != InvoiceStatus.CANCELLED.name &&
                (q.isEmpty() || inv.invoiceNumber.contains(q, true) || inv.customerName.contains(q, true))
        }
    }
    val returned = remember(invoices, query) {
        val q = query.trim()
        invoices.filter { inv ->
            (inv.status == InvoiceStatus.RETURNED.name ||
                inv.status == InvoiceStatus.CANCELLED.name ||
                inv.status == InvoiceStatus.PARTIAL_RETURN.name) &&
                (q.isEmpty() || inv.invoiceNumber.contains(q, true) || inv.customerName.contains(q, true))
        }
    }
    val shown = if (tab == 0) returnable else returned

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SubScreenHeader(strings.salesReturn, onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search bill # or customer") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sales_return_search_input")
            )
            PillSegmentedTabs(
                tabs = listOf("Active Bills (${returnable.size})", "Returned (${returned.size})"),
                selectedIndex = tab,
                onSelect = { tab = it }
            )
        }
        HorizontalDivider(color = BorderHairline)

        if (shown.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Default.AssignmentReturn,
                title = if (tab == 0) "No active bills to return" else "No returned bills yet",
                subtitle = if (tab == 0) {
                    "Completed bills will appear here so you can process returns and restock items."
                } else {
                    "Processed sales returns and refunds will appear in this list."
                },
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(shown, key = { it.id }) { inv ->
                    val isFullyReturned = inv.status == InvoiceStatus.RETURNED.name || inv.status == InvoiceStatus.CANCELLED.name
                    val isPartialReturn = inv.status == InvoiceStatus.PARTIAL_RETURN.name
                    CleanCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = {
                            if (!isFullyReturned) {
                                if (permissions.canCancelBills) {
                                    returningInvoice = inv
                                } else {
                                    onNotify("Only Manager/Owner can process returns")
                                }
                            }
                        }
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = inv.invoiceNumber,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                                )
                                StatusPill(
                                    text = inv.status.replace('_', ' '),
                                    textColor = when {
                                        isFullyReturned -> StatusDanger
                                        isPartialReturn -> StatusWarning
                                        else -> BrandTeal
                                    },
                                    backgroundColor = when {
                                        isFullyReturned -> StatusDangerBg
                                        isPartialReturn -> StatusWarningBg
                                        else -> MaterialTheme.colorScheme.primaryContainer
                                    }
                                )
                            }
                            Text(
                                text = "${inv.customerName.ifBlank { strings.walkInCustomer }} • ${formatDateTime(inv.createdAt?.toDate())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = formatMoney(inv.grandTotal, cur),
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isFullyReturned) StatusDanger else InkPrimary
                                )
                                if (!isFullyReturned) {
                                    TextButton(
                                        onClick = {
                                            if (permissions.canCancelBills) {
                                                returningInvoice = inv
                                            } else {
                                                onNotify("Only Manager/Owner can process returns")
                                            }
                                        },
                                        modifier = Modifier.testTag("return_bill_button_${inv.id}")
                                    ) {
                                        Icon(Icons.Default.AssignmentReturn, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusDanger)
                                        Spacer(Modifier.width(4.dp))
                                        Text("Return", color = StatusDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    returningInvoice?.let { inv ->
        var reason by remember(inv.id) { mutableStateOf("Customer return") }
        var mode by remember(inv.id) { mutableIntStateOf(0) } // 0 = Full Bill, 1 = Partial Items
        val lines = remember(inv) { inv.parsedItems() }
        var selectedQtys by remember(inv.id) { mutableStateOf<Map<Int, Double>>(emptyMap()) }
        val partialRefundTotal = remember(lines, selectedQtys) {
            selectedQtys.entries.sumOf { (idx, rQty) ->
                val line = lines.getOrNull(idx) ?: return@sumOf 0.0
                val remaining = (line.qty - inv.alreadyReturnedQty(idx)).coerceAtLeast(0.0)
                if (line.qty <= 0.0) 0.0 else (line.total / line.qty) * rQty.coerceIn(0.0, remaining)
            }
        }
        val remainingFullTotal = remember(inv) {
            (inv.grandTotal - inv.returnedTotal).coerceAtLeast(0.0)
        }
        val refundTotal = if (mode == 0) remainingFullTotal else partialRefundTotal
        val canConfirm = mode == 0 || selectedQtys.values.any { it > 0.0 }

        AlertDialog(
            onDismissRequest = { returningInvoice = null },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text("Return ${inv.invoiceNumber}") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PillSegmentedTabs(
                        tabs = listOf(strings.fullReturn, strings.partialReturn),
                        selectedIndex = mode,
                        onSelect = { mode = it }
                    )
                    Text(
                        text = if (mode == 0) {
                            "Marks the full bill as RETURNED, restores all item stock, and adjusts customer due."
                        } else {
                            "Select specific items and quantities to return, restock, or exchange in POS."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    HorizontalDivider(color = BorderHairline)
                    lines.forEachIndexed { idx, item ->
                        val alreadyReturned = inv.alreadyReturnedQty(idx)
                        val remaining = (item.qty - alreadyReturned).coerceAtLeast(0.0)
                        if (mode == 0) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${item.name} (${formatQty(remaining)}/${formatQty(item.qty)} ${item.unit})",
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = formatMoney(item.total, cur),
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    )
                                )
                            }
                        } else {
                            val rQty = (selectedQtys[idx] ?: 0.0).coerceAtMost(remaining)
                            val checked = rQty > 0.0
                            val step = if (com.example.ui.components.UnitUtils.isWeightOrVolumeOrLength(item.unit)) 0.25 else 1.0
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        enabled = remaining > 0.0001,
                                        onCheckedChange = { isChecked ->
                                            selectedQtys = if (isChecked && remaining > 0.0001) {
                                                selectedQtys + (idx to remaining)
                                            } else {
                                                selectedQtys - idx
                                            }
                                        }
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.name,
                                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold)
                                        )
                                        val returnedNote = if (alreadyReturned > 0.0001) " • Returned: ${formatQty(alreadyReturned)}" else ""
                                        Text(
                                            text = "Available: ${formatQty(remaining)}/${formatQty(item.qty)} ${item.unit}$returnedNote",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkSecondary
                                        )
                                    }
                                }
                                if (checked) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(start = 40.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text("Return qty:", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            IconButton(
                                                onClick = {
                                                    val next = (rQty - step).coerceAtLeast(0.0)
                                                    selectedQtys = if (next <= 0.001) selectedQtys - idx else selectedQtys + (idx to next)
                                                }
                                            ) {
                                                Icon(Icons.Default.Remove, contentDescription = "Decrease return quantity")
                                            }
                                            Text(
                                                text = "${formatQty(rQty)} ${item.unit}",
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontFeatureSettings = "tnum"
                                                )
                                            )
                                            IconButton(
                                                onClick = {
                                                    val next = (rQty + step).coerceAtMost(remaining)
                                                    selectedQtys = selectedQtys + (idx to next)
                                                }
                                            ) {
                                                Icon(Icons.Default.Add, contentDescription = "Increase return quantity")
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider(color = BorderHairline)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Refund Total", style = MaterialTheme.typography.titleSmall)
                        Text(
                            text = formatMoney(refundTotal, cur),
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = StatusDanger
                        )
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Return reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (mode == 1 && selectedQtys.values.any { it > 0.0 }) {
                        OutlinedButton(
                            onClick = {
                                val finalReason = reason.trim().ifBlank { "Customer exchange" }
                                val filtered = selectedQtys.filterValues { it > 0.0 }
                                onExchangeItems(inv, filtered, finalReason)
                                returningInvoice = null
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(strings.exchange)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val finalReason = reason.trim().ifBlank { "Customer return" }
                        if (mode == 0) {
                            onReturnBill(inv, true, finalReason)
                        } else {
                            val filtered = selectedQtys.filterValues { it > 0.0 }
                            onReturnItems(inv, filtered, finalReason)
                        }
                        returningInvoice = null
                    },
                    enabled = canConfirm,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                    modifier = Modifier.testTag("confirm_sales_return_button")
                ) {
                    Text(if (mode == 0) "Process Full Return" else "Return Selected")
                }
            },
            dismissButton = {
                TextButton(onClick = { returningInvoice = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
fun CreditNotesScreen(
    shop: Shop,
    invoices: List<Invoice>,
    customers: List<Customer>,
    onBack: () -> Unit,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cur = shop.currency
    var filter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Returned/Refund, 2 = Credit Due

    val returnedNotes = remember(invoices) {
        invoices.filter {
            it.status == InvoiceStatus.RETURNED.name ||
                it.status == InvoiceStatus.CANCELLED.name ||
                it.status == InvoiceStatus.PARTIAL_RETURN.name
        }
    }
    val creditBills = remember(invoices) {
        invoices.filter {
            it.status != InvoiceStatus.RETURNED.name &&
                it.status != InvoiceStatus.CANCELLED.name &&
                it.creditAmount > 0.01
        }
    }
    val totalRefunds = remember(returnedNotes) { returnedNotes.sumOf { it.grandTotal } }
    val totalCreditDue = remember(creditBills) { creditBills.sumOf { it.creditAmount } }

    val list = remember(filter, returnedNotes, creditBills) {
        when (filter) {
            1 -> returnedNotes
            2 -> creditBills
            else -> (returnedNotes + creditBills).sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SubScreenHeader(strings.creditNotes, onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CleanCard(modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Returns Issued", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatMoney(totalRefunds, cur),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = StatusDanger
                        )
                    }
                }
                CleanCard(modifier = Modifier.weight(1f)) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Credit Bill Due", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = formatMoney(totalCreditDue, cur),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = StatusWarning
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = filter == 0, onClick = { filter = 0 }, label = { Text("All (${returnedNotes.size + creditBills.size})") })
                FilterChip(selected = filter == 1, onClick = { filter = 1 }, label = { Text("Returns (${returnedNotes.size})") })
                FilterChip(selected = filter == 2, onClick = { filter = 2 }, label = { Text("Credit (${creditBills.size})") })
            }
        }
        HorizontalDivider(color = BorderHairline)

        if (list.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Default.ReceiptLong,
                title = "No credit notes yet",
                subtitle = "Returned bills and credit sales will appear here with printable PDF notes.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(list, key = { it.id }) { inv ->
                    val isReturn = inv.status == InvoiceStatus.RETURNED.name ||
                        inv.status == InvoiceStatus.CANCELLED.name ||
                        inv.status == InvoiceStatus.PARTIAL_RETURN.name
                    val noteAmount = if (isReturn) inv.grandTotal else inv.creditAmount
                    val noteTitle = if (isReturn) "CN-${inv.invoiceNumber}" else "CR-${inv.invoiceNumber}"

                    CleanCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(noteTitle, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                                StatusPill(
                                    text = if (isReturn) "RETURNED" else "CREDIT DUE",
                                    textColor = if (isReturn) StatusDanger else StatusWarning,
                                    backgroundColor = if (isReturn) StatusDangerBg else StatusWarningBg
                                )
                            }
                            Text(
                                text = "${inv.customerName.ifBlank { "Walk-in" }} • ${formatDateTime(inv.createdAt?.toDate())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                            Text(
                                text = formatMoney(noteAmount, cur),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (isReturn) StatusDanger else StatusWarning
                            )
                            if (inv.notes.isNotBlank()) {
                                Text(inv.notes, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = {
                                        val rows = listOf(
                                            "Note Ref" to noteTitle,
                                            "Original Bill" to inv.invoiceNumber,
                                            "Type" to if (isReturn) "Sales Return / Credit Note" else "Credit Bill Due",
                                            "Customer" to inv.customerName.ifBlank { "Walk-in" },
                                            "Date" to formatDateTime(inv.createdAt?.toDate()),
                                            "Amount" to formatMoney(noteAmount, cur),
                                            "Notes" to inv.notes.ifBlank { "-" }
                                        )
                                        ReportExporter.exportTextReportPdf(
                                            context,
                                            "credit_note_${inv.invoiceNumber.lowercase()}",
                                            "${shop.name} — Credit Note",
                                            noteTitle,
                                            rows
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
                                        val custBal = customers.firstOrNull { it.id == inv.customerId }?.outstandingBalance
                                        scope.launch {
                                            val logo = com.example.hardware.LocalMediaHelper.loadShopLogoBitmap(context, shop.id)
                                            val bytes = EscPosPrinter.buildInvoiceBytes(shop, inv, custBal, logo)
                                            EscPosPrinter.sendRawBytes(
                                                context,
                                                PrinterType.safeValueOf(shop.printerType),
                                                shop.printerAddress,
                                                shop.printerPort.toInt(),
                                                bytes
                                            ).onSuccess { onNotify("Sent $noteTitle to printer") }
                                                .onFailure { onNotify(it.localizedMessage ?: "Printer not connected") }
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Print")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
