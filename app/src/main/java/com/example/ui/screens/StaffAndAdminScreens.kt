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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AuditLog
import com.example.data.BusinessType
import com.example.data.Shift
import com.example.data.Shop
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.data.SubscriptionPlan
import com.example.data.SubscriptionStatus
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTime
import com.example.ui.components.formatMoney
import com.example.ui.components.formatShortDate
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.BrandTealContainer
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg

@Composable
fun StaffAndAuditScreen(
    shop: Shop,
    staff: List<StaffMember>,
    auditLogs: List<AuditLog>,
    isOwner: Boolean,
    onBack: () -> Unit,
    onSaveStaff: (String?, String, String, String, StaffRole, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onSaveStaffExtended: ((String?, String, String, String, StaffRole, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, String, Boolean, Double, Boolean) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    var tab by remember { mutableIntStateOf(0) }
    var showStaffDialog by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Column(modifier = Modifier.fillMaxSize()) {
            SubScreenHeader(strings.staffAndRoles, onBack)
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(selected = tab == 0, onClick = { tab = 0 }, label = { Text("${strings.staffAndRoles} (${staff.size})") })
                FilterChip(selected = tab == 1, onClick = { tab = 1 }, label = { Text("${strings.auditLog} (${auditLogs.size})") })
            }

            if (tab == 0) {
                LazyColumn(
                    contentPadding = PaddingValues(start = 14.dp, end = 14.dp, top = 6.dp, bottom = 88.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (staff.isEmpty()) {
                        item { EmptyStatePanel(Icons.Default.Group, strings.noData, "Add Managers, Cashiers, Inventory Managers, or Custom roles with PIN login & permissions.") }
                    } else {
                        items(staff, key = { it.id }) { m ->
                            CleanCard {
                                Column(Modifier.padding(14.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Column {
                                            Text(m.name, style = MaterialTheme.typography.titleMedium)
                                            Text(m.email.ifBlank { if (m.pinHash.isNotBlank()) "PIN login enabled" else "Staff member" }, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                        }
                                        StatusPill(StaffRole.safeValueOf(m.role).label, BrandTeal, BrandTealContainer)
                                    }
                                    Spacer(Modifier.height(6.dp))
                                    val perms = buildList {
                                        if (m.pinHash.isNotBlank()) add("PIN ✓")
                                        if (m.canApplyDiscount) add("Disc ≤${m.maxDiscountPercent.toInt()}%")
                                        if (m.canOverridePrice) add("Price")
                                        if (m.canCancelBills) add("Cancel/Refund")
                                        if (m.canDeleteProducts) add("Delete")
                                        if (m.canManageStock) add("Stock")
                                        if (m.canViewReports) add("Reports")
                                        if (m.canManageExpenses) add("Expenses")
                                        if (m.canManageSettings) add("Settings")
                                    }.joinToString(" • ")
                                    Text(perms.ifBlank { "Basic billing" }, style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (auditLogs.isEmpty()) {
                        item { EmptyStatePanel(Icons.Default.History, strings.noData, "Sales, refunds, price overrides, and stock updates are audited here.") }
                    } else {
                        items(auditLogs, key = { it.id }) { log ->
                            CleanCard {
                                Column(Modifier.padding(12.dp)) {
                                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                        Text(log.action, style = MaterialTheme.typography.titleSmall, color = BrandTeal)
                                        Text(formatDateTime(log.createdAt?.toDate()), style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                    }
                                    Text(log.details, style = MaterialTheme.typography.bodyMedium)
                                    Text("By ${log.actorName}", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                }
                            }
                        }
                    }
                }
            }
        }
        if (isOwner && tab == 0) {
            FloatingActionButton(
                onClick = { showStaffDialog = true },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp)
            ) {
                Icon(Icons.Default.Add, contentDescription = "Add Staff")
            }
        }
    }

    if (showStaffDialog) {
        var name by remember { mutableStateOf("") }
        var email by remember { mutableStateOf("") }
        var pin by remember { mutableStateOf("") }
        var role by remember { mutableStateOf(StaffRole.CASHIER) }
        var overridePrice by remember { mutableStateOf(false) }
        var applyDiscount by remember { mutableStateOf(true) }
        var maxDiscStr by remember { mutableStateOf("10") }
        var cancelBills by remember { mutableStateOf(false) }
        var deleteProds by remember { mutableStateOf(false) }
        var manageStock by remember { mutableStateOf(false) }
        var viewReports by remember { mutableStateOf(false) }
        var manageExp by remember { mutableStateOf(false) }
        var manageSettings by remember { mutableStateOf(false) }

        AlertDialog(
            onDismissRequest = { showStaffDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false),
            title = { Text("Add Staff Member") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Name*") }, singleLine = true)
                    OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email (optional)") }, singleLine = true)
                    OutlinedTextField(
                        value = pin,
                        onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) pin = it },
                        label = { Text("Quick Switch PIN (4–8 digits, encrypted)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(StaffRole.entries.filter { it != StaffRole.OWNER }) { r ->
                            FilterChip(selected = role == r, onClick = {
                                role = r
                                when (r) {
                                    StaffRole.MANAGER -> { overridePrice = true; applyDiscount = true; maxDiscStr = "100"; cancelBills = true; deleteProds = true; manageStock = true; viewReports = true; manageExp = true; manageSettings = true }
                                    StaffRole.CASHIER -> { overridePrice = false; applyDiscount = true; maxDiscStr = "5"; cancelBills = false; deleteProds = false; manageStock = false; viewReports = false; manageExp = false; manageSettings = false }
                                    StaffRole.STOCK_MANAGER -> { overridePrice = false; applyDiscount = false; maxDiscStr = "0"; cancelBills = false; deleteProds = false; manageStock = true; viewReports = true; manageExp = false; manageSettings = false }
                                    StaffRole.CUSTOM -> {}
                                    else -> {}
                                }
                            }, label = { Text(r.label) })
                        }
                    }
                    PermRow("Apply Discounts", applyDiscount) { applyDiscount = it }
                    if (applyDiscount) {
                        OutlinedTextField(
                            value = maxDiscStr,
                            onValueChange = { maxDiscStr = it },
                            label = { Text("Max Discount %") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true
                        )
                    }
                    PermRow("Override Selling Price", overridePrice) { overridePrice = it }
                    PermRow("Cancel / Return Bills", cancelBills) { cancelBills = it }
                    PermRow("Delete Products", deleteProds) { deleteProds = it }
                    PermRow("Manage Stock", manageStock) { manageStock = it }
                    PermRow("View Reports", viewReports) { viewReports = it }
                    PermRow("Manage Expenses", manageExp) { manageExp = it }
                    PermRow("Manage Settings", manageSettings) { manageSettings = it }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val maxDisc = (maxDiscStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0)
                        if (onSaveStaffExtended != null) {
                            onSaveStaffExtended(
                                null, name, email, "", role,
                                overridePrice, cancelBills, deleteProds, manageStock, viewReports, manageExp,
                                pin, applyDiscount, maxDisc, manageSettings
                            )
                        } else {
                            onSaveStaff(null, name, email, "", role, overridePrice, cancelBills, deleteProds, manageStock, viewReports, manageExp)
                        }
                        showStaffDialog = false
                    },
                    enabled = name.isNotBlank() && (pin.isEmpty() || pin.length in 4..8)
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { showStaffDialog = false }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun PermRow(label: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = checked, onCheckedChange = onChange)
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun ShiftsScreen(
    shop: Shop,
    openShift: Shift?,
    shifts: List<Shift>,
    onBack: () -> Unit,
    onOpenShift: (Double) -> Unit,
    onCloseShift: (Shift, Double) -> Unit,
    drawerEntries: List<com.example.data.CashDrawerEntry> = emptyList(),
    onRecordDrawerEntry: ((com.example.data.CashDrawerEntryType, Double, String) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val cur = shop.currency
    var openingStr by remember { mutableStateOf("0") }
    var closingStr by remember { mutableStateOf("") }
    var drawerDialogType by remember { mutableStateOf<com.example.data.CashDrawerEntryType?>(null) }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenHeader(strings.shiftsAndDrawer, onBack)
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (openShift == null) {
                            Text("No Active Shift", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = openingStr,
                                onValueChange = { openingStr = it },
                                label = { Text("${strings.openingCash} ($cur)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onOpenShift(openingStr.toDoubleOrNull() ?: 0.0) },
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) { Text(strings.openShift) }
                        } else {
                            val expected = com.example.util.MoneyUtils.roundMoney(
                                (openShift.openingCash + openShift.cashSales + openShift.cashIn - openShift.cashOut - openShift.refundTotal)
                                    .coerceAtLeast(0.0)
                            )
                            Text("Active Shift • ${openShift.cashierName}", style = MaterialTheme.typography.titleMedium)
                            Text("${strings.openingCash}: ${formatMoney(openShift.openingCash, cur)}", color = InkSecondary)
                            Text("Cash Sales: +${formatMoney(openShift.cashSales, cur)}", color = StatusSuccess)
                            if (openShift.cashIn > 0.0) Text("${strings.cashIn}: +${formatMoney(openShift.cashIn, cur)}", color = StatusSuccess)
                            if (openShift.cashOut > 0.0) Text("${strings.cashOut}: -${formatMoney(openShift.cashOut, cur)}", color = StatusDanger)
                            if (openShift.refundTotal > 0.0) Text("Cash Refunds: -${formatMoney(openShift.refundTotal, cur)}", color = StatusDanger)
                            Text("${strings.expectedCash}: ${formatMoney(expected, cur)}", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = BrandTeal)
                            if (onRecordDrawerEntry != null) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(
                                        onClick = { drawerDialogType = com.example.data.CashDrawerEntryType.CASH_IN },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("+ ${strings.cashIn}") }
                                    OutlinedButton(
                                        onClick = { drawerDialogType = com.example.data.CashDrawerEntryType.CASH_OUT },
                                        modifier = Modifier.weight(1f)
                                    ) { Text("- ${strings.cashOut}") }
                                }
                            }
                            OutlinedTextField(
                                value = closingStr,
                                onValueChange = { closingStr = it },
                                label = { Text("${strings.closingCash} ($cur)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = { onCloseShift(openShift, closingStr.toDoubleOrNull() ?: expected) },
                                modifier = Modifier.fillMaxWidth().height(50.dp)
                            ) { Text(strings.closeShift) }
                        }
                    }
                }
            }
            if (drawerEntries.isNotEmpty()) {
                item {
                    Text("Drawer Cash In / Out Log", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), color = InkSecondary)
                }
                items(drawerEntries.take(20), key = { it.id }) { e ->
                    val isIn = e.type == com.example.data.CashDrawerEntryType.CASH_IN.name || e.type == com.example.data.CashDrawerEntryType.OPENING.name
                    CleanCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(e.reason.ifBlank { e.type }, style = MaterialTheme.typography.titleSmall)
                                Text("${e.actorName} • ${formatDateTime(e.createdAt?.toDate())}", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            }
                            Text(
                                text = (if (isIn) "+" else "-") + formatMoney(e.amount, cur),
                                color = if (isIn) StatusSuccess else StatusDanger,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }
            if (shifts.isEmpty()) {
                item { EmptyStatePanel(Icons.Default.PointOfSale, strings.noData, "Open a shift to track cash drawer balances accurately.") }
            } else {
                items(shifts, key = { it.id }) { s ->
                    CleanCard {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(Modifier.weight(1f)) {
                                Text(s.cashierName, style = MaterialTheme.typography.titleSmall)
                                Text("Open: ${formatMoney(s.openingCash, cur)} • Sales: ${formatMoney(s.cashSales, cur)}", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                if (s.status == "CLOSED") {
                                    val varText = when {
                                        s.variance < -0.01 -> "Shortage ${formatMoney(-s.variance, cur)}"
                                        s.variance > 0.01 -> "Excess ${formatMoney(s.variance, cur)}"
                                        else -> "Balanced"
                                    }
                                    Text(
                                        "Expected: ${formatMoney(s.expectedCash ?: 0.0, cur)} • Counted: ${formatMoney(s.closingCash ?: 0.0, cur)} • $varText",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (s.variance < -0.01) StatusDanger else if (s.variance > 0.01) com.example.ui.theme.StatusWarning else StatusSuccess
                                    )
                                }
                                Text(formatDateTime(s.openedAt?.toDate()), style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                            }
                            StatusPill(
                                text = s.status,
                                textColor = if (s.status == "OPEN") StatusSuccess else InkSecondary,
                                backgroundColor = if (s.status == "OPEN") StatusSuccessBg else MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    drawerDialogType?.let { dType ->
        var amtStr by remember { mutableStateOf("") }
        var reason by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { drawerDialogType = null },
            title = { Text(if (dType == com.example.data.CashDrawerEntryType.CASH_IN) strings.cashIn else strings.cashOut) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = amtStr,
                        onValueChange = { amtStr = it },
                        label = { Text("Amount ($cur)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val amt = amtStr.toDoubleOrNull() ?: 0.0
                        if (amt > 0.0) {
                            onRecordDrawerEntry?.invoke(dType, amt, reason.ifBlank { dType.name })
                            drawerDialogType = null
                        }
                    },
                    enabled = (amtStr.toDoubleOrNull() ?: 0.0) > 0.0
                ) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { drawerDialogType = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
fun SuperAdminScreen(
    allShops: List<Shop>,
    releaseConfig: com.example.update.AppReleaseConfig?,
    onBack: () -> Unit,
    onUpdateSubscription: (String, SubscriptionStatus, SubscriptionPlan, Int) -> Unit,
    onPublishRelease: (Long, String, String, String, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var verCode by remember(releaseConfig?.latestVersionCode) {
        mutableStateOf((releaseConfig?.latestVersionCode ?: (com.example.BuildConfig.VERSION_CODE + 1L)).toString())
    }
    var verName by remember(releaseConfig?.latestVersionName) {
        mutableStateOf(releaseConfig?.latestVersionName ?: "1.1")
    }
    var dlUrl by remember(releaseConfig?.downloadUrl) {
        mutableStateOf(releaseConfig?.downloadUrl ?: "")
    }
    var ghRepo by remember(releaseConfig?.githubRepo) {
        mutableStateOf(releaseConfig?.githubRepo ?: "")
    }
    var notes by remember(releaseConfig?.releaseNotes) {
        mutableStateOf(releaseConfig?.releaseNotes ?: "")
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenHeader(strings.superAdminPanel, onBack)
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CleanCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Publish App Update (All Shops)", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Every shop automatically checks this on startup and shows a Download Update popup when versionCode is higher than their installed app.",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = verCode,
                                onValueChange = { verCode = it },
                                label = { Text("Version Code") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = verName,
                                onValueChange = { verName = it },
                                label = { Text("Version Name") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        OutlinedTextField(
                            value = dlUrl,
                            onValueChange = { dlUrl = it },
                            label = { Text("APK / Release URL (https://)") },
                            placeholder = { Text("https://github.com/user/bill-softwere/releases/latest") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = ghRepo,
                            onValueChange = { ghRepo = it },
                            label = { Text("GitHub Repo (optional: owner/repo)") },
                            placeholder = { Text("username/bill-softwere") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = notes,
                            onValueChange = { notes = it },
                            label = { Text("What's new (release notes)") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                onPublishRelease(
                                    verCode.toLongOrNull() ?: 1L,
                                    verName.trim().ifBlank { "1.0" },
                                    dlUrl.trim(),
                                    ghRepo.trim(),
                                    notes.trim()
                                )
                            },
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) { Text("Publish Update Alert") }
                    }
                }
            }
            if (allShops.isEmpty()) {
                item {
                    EmptyStatePanel(Icons.Default.AdminPanelSettings, strings.noData, "Registered tenant shops appear here for subscription management.")
                }
            } else {
                items(allShops, key = { it.id }) { tenant ->
                    val status = SubscriptionStatus.safeValueOf(tenant.subscriptionStatus)
                    val sColor = when (status) {
                        SubscriptionStatus.ACTIVE -> StatusSuccess
                        SubscriptionStatus.TRIAL -> BrandTeal
                        else -> StatusDanger
                    }
                    val sBg = when (status) {
                        SubscriptionStatus.ACTIVE -> StatusSuccessBg
                        SubscriptionStatus.TRIAL -> BrandTealContainer
                        else -> StatusDangerBg
                    }
                    CleanCard {
                        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(tenant.name, style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        "${BusinessType.safeValueOf(tenant.businessType).label} • ${tenant.subscriptionPlan} • Exp: ${formatShortDate(tenant.trialEndsAt?.toDate()?.time)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = InkSecondary
                                    )
                                }
                                StatusPill(status.name, sColor, sBg)
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                OutlinedButton(onClick = { onUpdateSubscription(tenant.id, SubscriptionStatus.ACTIVE, SubscriptionPlan.PRO, 30) }) {
                                    Text("Activate 30d")
                                }
                                OutlinedButton(onClick = { onUpdateSubscription(tenant.id, SubscriptionStatus.ACTIVE, SubscriptionPlan.ENTERPRISE, 365) }) {
                                    Text("1 Yr Pro")
                                }
                                TextButton(onClick = { onUpdateSubscription(tenant.id, SubscriptionStatus.SUSPENDED, SubscriptionPlan.safeValueOf(tenant.subscriptionPlan), 0) }) {
                                    Text("Suspend", color = StatusDanger)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
