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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Inventory
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Branch
import com.example.data.Product
import com.example.data.ProductBatch
import com.example.data.Shop
import com.example.data.StockTransfer
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatMoney
import com.example.ui.components.formatQty
import com.example.ui.components.formatShortDate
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
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun BranchesAndTransfersScreen(
    shop: Shop,
    branches: List<Branch>,
    activeBranch: Branch?,
    products: List<Product>,
    transfers: List<StockTransfer>,
    onBack: () -> Unit,
    onSelectBranch: (String) -> Unit,
    onSaveBranch: (String?, String, String, String, Boolean) -> Unit,
    onDeleteBranch: (Branch) -> Unit,
    onRecordTransfer: (Branch, Branch, Product, Double, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var tab by remember { mutableIntStateOf(0) }
    var showBranchDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenHeader(strings.branches, onBack)
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("Branches (${branches.size})") })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("Transfers (${transfers.size})") })
            }

            if (tab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (branches.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                Icons.Default.Store,
                                "Main Branch active",
                                "Add additional branches (e.g., Kandy, Galle, Colombo) to track branch-wise sales & stock transfers."
                            )
                        }
                    } else {
                        items(branches, key = { it.id }) { br ->
                            val isActive = activeBranch?.id == br.id
                            CleanCard(onClick = { onSelectBranch(br.id) }) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(Modifier.weight(1f)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            Text(br.name, style = MaterialTheme.typography.titleMedium)
                                            if (isActive) StatusPill("Active", StatusSuccess, StatusSuccessBg)
                                            if (br.isDefault) StatusPill("Default", BrandTeal, BrandTealContainer)
                                        }
                                        if (br.address.isNotBlank()) Text(br.address, style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                                        if (br.phone.isNotBlank()) Text(br.phone, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                    }
                                    if (!br.isDefault) {
                                        IconButton(onClick = { onDeleteBranch(br) }) {
                                            Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = StatusDanger)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (transfers.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                Icons.Default.SwapHoriz,
                                "No stock transfers yet",
                                "Create at least 2 branches, then tap + to transfer stock."
                            )
                        }
                    } else {
                        items(transfers, key = { it.id }) { tr ->
                            CleanCard {
                                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(tr.productName, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                        StatusPill("×${formatQty(tr.qty)}", BrandTeal, BrandTealContainer)
                                    }
                                    Text("${tr.fromBranchName} → ${tr.toBranchName}", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                    if (tr.notes.isNotBlank()) Text(tr.notes, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                    Text("${tr.actorName} • ${formatDateTime(tr.createdAt?.toDate())}", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { if (tab == 0) showBranchDialog = true else showTransferDialog = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            Icon(if (tab == 0) Icons.Default.Add else Icons.Default.SwapHoriz, contentDescription = "Add")
        }
    }

    if (showBranchDialog) {
        var name by remember { mutableStateOf("") }
        var addr by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var isDef by remember { mutableStateOf(branches.isEmpty()) }
        AlertDialog(
            onDismissRequest = { showBranchDialog = false },
            title = { Text("Add Branch") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Branch Name*") }, singleLine = true)
                    OutlinedTextField(value = addr, onValueChange = { addr = it }, label = { Text(strings.address) })
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.phone) }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = isDef, onCheckedChange = { isDef = it })
                        Text("Default branch")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSaveBranch(null, name.trim(), addr.trim(), phone.trim(), isDef)
                        showBranchDialog = false
                    },
                    enabled = name.isNotBlank()
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showBranchDialog = false }) { Text(strings.cancel) } }
        )
    }

    if (showTransferDialog) {
        var fromBr by remember { mutableStateOf(branches.firstOrNull()) }
        var toBr by remember { mutableStateOf(branches.getOrNull(1)) }
        var prod by remember { mutableStateOf(products.firstOrNull()) }
        var qtyStr by remember { mutableStateOf("1") }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showTransferDialog = false },
            title = { Text("Transfer Stock") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (branches.size < 2) {
                        Text("Create at least 2 branches first to record stock transfers.", color = StatusDanger)
                    } else {
                        Text("From Branch", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(branches, key = { "f_${it.id}" }) { b ->
                                FilterChip(selected = fromBr?.id == b.id, onClick = { fromBr = b }, label = { Text(b.name) })
                            }
                        }
                        Text("To Branch", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(branches, key = { "t_${it.id}" }) { b ->
                                FilterChip(selected = toBr?.id == b.id, onClick = { toBr = b }, label = { Text(b.name) })
                            }
                        }
                        Text("Product", style = MaterialTheme.typography.labelLarge)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(products.take(30), key = { "p_${it.id}" }) { p ->
                                FilterChip(selected = prod?.id == p.id, onClick = { prod = p }, label = { Text(p.name.take(18)) })
                            }
                        }
                        OutlinedTextField(
                            value = qtyStr,
                            onValueChange = { qtyStr = it },
                            label = { Text("Qty") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                        OutlinedTextField(value = notes, onValueChange = { notes = it }, label = { Text("Notes") }, singleLine = true)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val f = fromBr; val t = toBr; val p = prod; val q = qtyStr.toDoubleOrNull() ?: 0.0
                        if (f != null && t != null && p != null && q > 0.0 && f.id != t.id) {
                            onRecordTransfer(f, t, p, q, notes)
                            showTransferDialog = false
                        }
                    },
                    enabled = branches.size >= 2 && fromBr != null && toBr != null && fromBr?.id != toBr?.id && prod != null && (qtyStr.toDoubleOrNull() ?: 0.0) > 0.0
                ) { Text("Transfer") }
            },
            dismissButton = { TextButton(onClick = { showTransferDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
fun BatchesAndExpiryScreen(
    shop: Shop,
    products: List<Product>,
    batches: List<ProductBatch>,
    onBack: () -> Unit,
    onSaveBatch: (String?, Product, String, Double, Double, Long?, Long?) -> Unit,
    onDeleteBatch: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var showAdd by remember { mutableStateOf(false) }
    var filterMode by remember { mutableIntStateOf(0) } // 0=All, 1=Near Expiry (30d), 2=Expired
    val now = remember { System.currentTimeMillis() }
    val thirtyDays = remember(now) { now + 30L * 86_400_000L }

    val filtered = remember(batches, filterMode, now, thirtyDays) {
        batches.filter { b ->
            val exp = b.expiryDateMillis
            when (filterMode) {
                1 -> exp != null && exp in now..thirtyDays
                2 -> exp != null && exp in 1 until now
                else -> true
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenHeader(strings.batches, onBack)
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item { FilterChip(selected = filterMode == 0, onClick = { filterMode = 0 }, label = { Text("All (${batches.size})") }) }
                item { FilterChip(selected = filterMode == 1, onClick = { filterMode = 1 }, label = { Text("Near Expiry (30d)") }) }
                item { FilterChip(selected = filterMode == 2, onClick = { filterMode = 2 }, label = { Text("Expired") }) }
            }

            if (filtered.isEmpty()) {
                EmptyStatePanel(
                    Icons.Default.Inventory,
                    "No matching batches",
                    "Track batch numbers, manufacturing dates, and expiry dates for pharmacy, grocery & retail stock."
                )
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filtered, key = { it.id }) { b ->
                        val exp = b.expiryDateMillis
                        val (badge, bColor, bBg) = when {
                            exp != null && exp in 1 until now -> Triple("Expired", StatusDanger, StatusDangerBg)
                            exp != null && exp in now..thirtyDays -> Triple("Expiring", StatusWarning, StatusWarningBg)
                            else -> Triple("Good", StatusSuccess, StatusSuccessBg)
                        }
                        CleanCard {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("${b.productName} • ${b.batchNumber}", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                                    Text("Qty: ${formatQty(b.qty)} • Cost: ${formatMoney(b.purchasePrice, shop.currency)}", style = MaterialTheme.typography.labelMedium, color = InkSecondary)
                                    Text("MFG: ${formatShortDate(b.manufacturingDateMillis)} • EXP: ${formatShortDate(b.expiryDateMillis)}", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    StatusPill(badge, bColor, bBg)
                                    Spacer(Modifier.width(4.dp))
                                    IconButton(onClick = { onDeleteBatch(b.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = InkTertiary)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { showAdd = true },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
        ) {
            Icon(Icons.Default.Add, contentDescription = "Add Batch")
        }
    }

    if (showAdd) {
        var selectedProd by remember { mutableStateOf(products.firstOrNull()) }
        var batchNo by remember { mutableStateOf("") }
        var qtyStr by remember { mutableStateOf("10") }
        var costStr by remember { mutableStateOf(selectedProd?.purchasePrice?.toString() ?: "0") }
        var mfgStr by remember { mutableStateOf("") }
        var expStr by remember { mutableStateOf("") }
        val df = remember { SimpleDateFormat("dd/MM/yyyy", Locale.US) }

        fun parseDate(raw: String): Long? = runCatching {
            if (raw.isBlank()) null else df.parse(raw.trim())?.time
        }.getOrNull()

        AlertDialog(
            onDismissRequest = { showAdd = false },
            title = { Text("Add Product Batch") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Product", style = MaterialTheme.typography.labelLarge)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(products.take(40), key = { it.id }) { p ->
                            FilterChip(selected = selectedProd?.id == p.id, onClick = {
                                selectedProd = p
                                costStr = p.purchasePrice.toString()
                            }, label = { Text(p.name.take(18)) })
                        }
                    }
                    OutlinedTextField(value = batchNo, onValueChange = { batchNo = it }, label = { Text("Batch Number*") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = qtyStr, onValueChange = { qtyStr = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = costStr, onValueChange = { costStr = it }, label = { Text("Cost (${shop.currency})") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = mfgStr, onValueChange = { mfgStr = it }, label = { Text("MFG Date (DD/MM/YYYY)") }, singleLine = true)
                    OutlinedTextField(value = expStr, onValueChange = { expStr = it }, label = { Text("EXP Date (DD/MM/YYYY)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val p = selectedProd
                        if (p != null && batchNo.isNotBlank()) {
                            onSaveBatch(null, p, batchNo.trim(), qtyStr.toDoubleOrNull() ?: 0.0, costStr.toDoubleOrNull() ?: 0.0, parseDate(mfgStr), parseDate(expStr))
                            showAdd = false
                        }
                    },
                    enabled = selectedProd != null && batchNo.isNotBlank()
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showAdd = false }) { Text(strings.cancel) } }
        )
    }
}
