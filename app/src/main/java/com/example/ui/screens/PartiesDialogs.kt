package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.BillLineItem
import com.example.data.LedgerEntry
import com.example.data.Product
import com.example.data.Purchase
import com.example.data.Supplier
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanPillChip
import com.example.ui.components.StatusPill
import com.example.ui.components.UnitUtils
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatMoney
import com.example.ui.components.formatQty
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

@Composable
internal fun DebtPaymentDialog(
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
                Text(
                    "${strings.outstanding}: ${formatMoney(outstanding, currency)}",
                    color = if (outstanding > 0) StatusDanger else StatusSuccess,
                    fontWeight = FontWeight.SemiBold
                )
                OutlinedTextField(
                    value = amount,
                    onValueChange = { amount = it },
                    label = { Text("Payment Amount ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (outstanding > 0) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            CleanPillChip(
                                label = strings.fullSettlement,
                                selected = kotlin.math.abs((amount.toDoubleOrNull() ?: -1.0) - outstanding) < 0.01,
                                onClick = { amount = "%.2f".format(outstanding) }
                            )
                        }
                        if (outstanding >= 1000.0) {
                            item {
                                CleanPillChip(
                                    label = "50%",
                                    selected = false,
                                    onClick = { amount = "%.2f".format(outstanding / 2.0) }
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (e.g. Cash / Bank Ref)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amount.toDoubleOrNull() ?: 0.0
                    if (amt > 0.0) onConfirm(UnitUtils.roundMoney(amt), notes)
                },
                enabled = (amount.toDoubleOrNull() ?: 0.0) > 0.0
            ) { Text(strings.confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
internal fun PartyDeleteConfirmDialog(
    partyTypeLabel: String,
    partyName: String,
    currency: String,
    outstandingBalance: Double,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        icon = { Icon(Icons.Default.DeleteOutline, contentDescription = null, tint = StatusDanger) },
        title = { Text("Delete $partyTypeLabel?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Are you sure you want to delete \"$partyName\"?")
                if (outstandingBalance > 0.01) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StatusWarningBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = StatusWarning, modifier = Modifier.size(18.dp))
                            Text(
                                "Unpaid balance: ${formatMoney(outstandingBalance, currency)}. Past invoices & ledger history will stay safe.",
                                style = MaterialTheme.typography.labelMedium,
                                color = StatusWarning
                            )
                        }
                    }
                } else {
                    Text(
                        "Past invoices and ledger history remain safely preserved.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = StatusDanger),
                modifier = Modifier.testTag("party_confirm_delete_button")
            ) { Text(strings.delete) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
internal fun PartyStatementDialog(
    title: String,
    currency: String,
    outstanding: Double,
    totalVolumeLabel: String,
    totalVolume: Double,
    totalPaid: Double,
    entries: List<LedgerEntry>,
    onPrint: (() -> Unit)?,
    onExportPdf: (() -> Unit)?,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(totalVolumeLabel, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        Text(formatMoney(totalVolume, currency), style = MaterialTheme.typography.labelLarge)
                    }
                    Column {
                        Text(strings.paid, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        Text(formatMoney(totalPaid, currency), style = MaterialTheme.typography.labelLarge, color = StatusSuccess)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(strings.outstanding, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        Text(
                            formatMoney(outstanding, currency),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (outstanding > 0.0) StatusDanger else StatusSuccess
                        )
                    }
                }
                HorizontalDivider(color = BorderHairline)
                if (entries.isEmpty()) {
                    Text("No credit or payment ledger entries yet.", color = InkSecondary)
                } else {
                    entries.forEach { e ->
                        val isCredit = e.entryType in listOf("SALE_CREDIT", "PURCHASE_CREDIT")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(e.entryType.replace('_', ' '), style = MaterialTheme.typography.labelLarge)
                                Text(
                                    "${e.reference.ifBlank { "-" }} • ${formatDateTime(e.createdAt?.toDate())}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkTertiary
                                )
                                if (e.notes.isNotBlank()) {
                                    Text(e.notes, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                }
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    "${if (isCredit) "+" else "-"}${formatMoney(e.amount, currency)}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                    color = if (isCredit) StatusDanger else StatusSuccess
                                )
                                Text(
                                    "Bal: ${formatMoney(e.balanceAfter, currency)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = InkTertiary
                                )
                            }
                        }
                        HorizontalDivider(color = BorderHairline)
                    }
                }
                if (onPrint != null) {
                    Button(onClick = onPrint, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.printStatement)
                    }
                }
                if (onExportPdf != null) {
                    OutlinedButton(onClick = onExportPdf, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.exportPdf)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(strings.close) } }
    )
}

@Composable
internal fun PurchaseDetailDialog(
    purchase: Purchase,
    currency: String,
    canReturn: Boolean,
    onPayBalance: () -> Unit,
    onReturnPurchase: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var showReturnConfirm by remember { mutableStateOf(false) }
    var returnReason by remember { mutableStateOf("") }
    val isReturned = purchase.status == "RETURNED"

    if (showReturnConfirm) {
        AlertDialog(
            onDismissRequest = { showReturnConfirm = false },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text("Return ${purchase.purchaseNumber}?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "This marks the purchase as RETURNED, deducts stock quantities back from Inventory, and updates the supplier balance.",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    OutlinedTextField(
                        value = returnReason,
                        onValueChange = { returnReason = it },
                        label = { Text("Reason*") },
                        placeholder = { Text("e.g. Damaged goods / wrong entry") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onReturnPurchase(returnReason.ifBlank { "Returned by user" })
                        showReturnConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = StatusDanger)
                ) { Text(strings.confirm) }
            },
            dismissButton = { TextButton(onClick = { showReturnConfirm = false }) { Text(strings.cancel) } }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(purchase.purchaseNumber, modifier = Modifier.weight(1f))
                StatusPill(
                    text = purchase.status,
                    textColor = if (isReturned) StatusDanger else StatusSuccess,
                    backgroundColor = if (isReturned) StatusDangerBg else StatusSuccessBg
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text("${strings.supplier}: ${purchase.supplierName}", style = MaterialTheme.typography.titleSmall)
                Text(formatDateTime(purchase.createdAt?.toDate()), style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                HorizontalDivider(color = BorderHairline)
                purchase.parsedItems().forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(
                                "${formatQty(item.qty)} ${item.unit} × ${formatMoney(item.purchasePrice, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                        }
                        Text(
                            formatMoney(item.qty * item.purchasePrice, currency),
                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum")
                        )
                    }
                }
                HorizontalDivider(color = BorderHairline)
                if (purchase.discount > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.discount, color = InkSecondary, style = MaterialTheme.typography.bodySmall)
                        Text("-${formatMoney(purchase.discount, currency)}", style = MaterialTheme.typography.bodySmall)
                    }
                }
                if (purchase.additionalExpenses > 0) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Extra Expenses", color = InkSecondary, style = MaterialTheme.typography.bodySmall)
                        Text(formatMoney(purchase.additionalExpenses, currency), style = MaterialTheme.typography.bodySmall)
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.total, style = MaterialTheme.typography.titleMedium)
                    Text(formatMoney(purchase.totalAmount, currency), style = MaterialTheme.typography.titleMedium, color = BrandTeal)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(strings.paid, color = InkSecondary)
                    Text(formatMoney(purchase.paidAmount, currency), color = StatusSuccess, fontWeight = FontWeight.SemiBold)
                }
                if (purchase.outstandingAmount > 0.01) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(strings.outstanding, color = StatusDanger, fontWeight = FontWeight.SemiBold)
                        Text(formatMoney(purchase.outstandingAmount, currency), color = StatusDanger, fontWeight = FontWeight.Bold)
                    }
                }
                if (purchase.notes.isNotBlank()) {
                    Text("Notes: ${purchase.notes}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                }
                Spacer(Modifier.height(6.dp))
                if (!isReturned && purchase.outstandingAmount > 0.01) {
                    Button(onClick = onPayBalance, modifier = Modifier.fillMaxWidth()) {
                        Text("Pay Due Balance")
                    }
                }
                if (!isReturned && canReturn) {
                    OutlinedButton(
                        onClick = { showReturnConfirm = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Return / Cancel Purchase", color = StatusDanger)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(strings.close) } }
    )
}

@Composable
internal fun NewPurchaseDialog(
    currency: String,
    suppliers: List<Supplier>,
    products: List<Product>,
    onDismiss: () -> Unit,
    onConfirm: (Supplier, List<BillLineItem>, Double, Double, Double, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var selectedSup by remember { mutableStateOf(suppliers.first()) }
    var productSearch by remember { mutableStateOf("") }
    var selectedProd by remember { mutableStateOf(products.first()) }
    var qtyStr by remember { mutableStateOf("10") }
    var costStr by remember { mutableStateOf(products.first().purchasePrice.toString()) }
    var lines by remember { mutableStateOf(emptyList<BillLineItem>()) }
    var discStr by remember { mutableStateOf("0") }
    var extraStr by remember { mutableStateOf("0") }
    var paidStr by remember { mutableStateOf("0") }
    var notes by remember { mutableStateOf("") }

    val matchingProducts = remember(products, productSearch) {
        val q = productSearch.trim()
        if (q.isEmpty()) products
        else products.filter {
            it.name.contains(q, true) || it.barcode.contains(q, true) || it.sku.contains(q, true)
        }
    }

    val sub = lines.sumOf { it.qty * it.purchasePrice }
    val total = UnitUtils.roundMoney((sub - (discStr.toDoubleOrNull() ?: 0.0) + (extraStr.toDoubleOrNull() ?: 0.0)).coerceAtLeast(0.0))
    val paidVal = (paidStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
    val dueVal = (total - paidVal).coerceAtLeast(0.0)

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
                        FilterChip(
                            selected = selectedSup.id == s.id,
                            onClick = { selectedSup = s },
                            label = { Text(s.name) }
                        )
                    }
                }
                Text("Add Item", style = MaterialTheme.typography.labelLarge)
                OutlinedTextField(
                    value = productSearch,
                    onValueChange = { productSearch = it },
                    placeholder = { Text("Search product / barcode...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(matchingProducts, key = { it.id }) { p ->
                        FilterChip(
                            selected = selectedProd.id == p.id,
                            onClick = { selectedProd = p; costStr = p.purchasePrice.toString() },
                            label = { Text("${p.name} (${UnitUtils.normalizeUnit(p.unit)})") }
                        )
                    }
                }
                val pUnit = UnitUtils.normalizeUnit(selectedProd.unit)
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = qtyStr,
                        onValueChange = { qtyStr = it },
                        label = { Text("Qty ($pUnit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = costStr,
                        onValueChange = { costStr = it },
                        label = { Text("Cost/$pUnit") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        val q = UnitUtils.roundQty(qtyStr.toDoubleOrNull() ?: 0.0)
                        val c = (costStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
                        if (q > 0) {
                            lines = lines + BillLineItem(
                                productId = selectedProd.id, name = selectedProd.name,
                                barcode = selectedProd.barcode, unit = pUnit,
                                qty = q, purchasePrice = c, unitPrice = c,
                                total = UnitUtils.roundMoney(q * c)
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
                    OutlinedTextField(
                        value = discStr,
                        onValueChange = { discStr = it },
                        label = { Text(strings.discount) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = extraStr,
                        onValueChange = { extraStr = it },
                        label = { Text("Extra Exp") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = paidStr,
                    onValueChange = { paidStr = it },
                    label = { Text("${strings.paid} ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    item {
                        CleanPillChip(
                            label = "Paid Full",
                            selected = total > 0 && kotlin.math.abs(paidVal - total) < 0.01,
                            onClick = { paidStr = "%.2f".format(total) }
                        )
                    }
                    item {
                        CleanPillChip(
                            label = "Full Credit (0)",
                            selected = paidVal <= 0.0,
                            onClick = { paidStr = "0" }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes / Invoice Ref") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Total: ${formatMoney(total, currency)}", style = MaterialTheme.typography.titleMedium, color = BrandTeal)
                    if (dueVal > 0.01) {
                        Text("Due: ${formatMoney(dueVal, currency)}", style = MaterialTheme.typography.titleSmall, color = StatusDanger)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(
                        selectedSup, lines,
                        (discStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                        (extraStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0),
                        paidVal,
                        notes
                    )
                },
                enabled = lines.isNotEmpty()
            ) { Text(strings.confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
