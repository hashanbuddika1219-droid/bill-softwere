package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.AuditLog
import com.example.data.Customer
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.Invoice
import com.example.data.Product
import com.example.data.Purchase
import com.example.data.Shift
import com.example.data.Shop
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.data.SubscriptionPlan
import com.example.data.SubscriptionStatus
import com.example.data.Supplier
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusDanger
import com.example.ui.viewmodel.StaffPermissions

enum class MoreRoute {
    HUB, INVOICES, EXPENSES, REPORTS, PRINTER, STAFF, SHIFTS, SETTINGS, SUPER_ADMIN
}

@Composable
fun MoreScreen(
    currentRoute: MoreRoute,
    onNavigate: (MoreRoute) -> Unit,
    shop: Shop,
    products: List<Product>,
    invoices: List<Invoice>,
    purchases: List<Purchase>,
    expenses: List<Expense>,
    customers: List<Customer>,
    suppliers: List<Supplier>,
    staff: List<StaffMember>,
    shifts: List<Shift>,
    openShift: Shift?,
    auditLogs: List<AuditLog>,
    allShopsForAdmin: List<Shop>,
    permissions: StaffPermissions,
    isSuperAdmin: Boolean,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onReturnOrCancel: (Invoice, Boolean, String) -> Unit,
    onAddExpense: (ExpenseCategory, String, Double, String) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onSaveShopSettings: (Map<String, Any>) -> Unit,
    onSaveStaff: (String?, String, String, String, StaffRole, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onOpenShift: (Double) -> Unit,
    onCloseShift: (Shift, Double) -> Unit,
    onAdminUpdateSubscription: (String, SubscriptionStatus, SubscriptionPlan, Int) -> Unit,
    releaseConfig: com.example.update.AppReleaseConfig? = null,
    onPublishRelease: (Long, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onCheckForUpdates: () -> Unit = {},
    onSwitchShop: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current

    if (currentRoute != MoreRoute.HUB) {
        BackHandler { onNavigate(MoreRoute.HUB) }
    }

    when (currentRoute) {
        MoreRoute.INVOICES -> InvoicesScreen(shop, invoices, customers, permissions, { onNavigate(MoreRoute.HUB) }, onReturnOrCancel, onNotify)
        MoreRoute.EXPENSES -> ExpensesScreen(shop, expenses, permissions, { onNavigate(MoreRoute.HUB) }, onAddExpense, onDeleteExpense)
        MoreRoute.REPORTS -> ReportsScreen(shop, products, invoices, purchases, expenses, customers, suppliers, { onNavigate(MoreRoute.HUB) }, onNotify)
        MoreRoute.PRINTER -> PrinterSetupScreen(shop, { onNavigate(MoreRoute.HUB) }, onSaveShopSettings, onNotify)
        MoreRoute.STAFF -> StaffAndAuditScreen(shop, staff, auditLogs, permissions.isOwner, { onNavigate(MoreRoute.HUB) }, onSaveStaff)
        MoreRoute.SHIFTS -> ShiftsScreen(shop, openShift, shifts, { onNavigate(MoreRoute.HUB) }, onOpenShift, onCloseShift)
        MoreRoute.SETTINGS -> ShopSettingsScreen(shop, products, language, onLanguageChange, { onNavigate(MoreRoute.HUB) }, onSaveShopSettings, onNotify, onCheckForUpdates)
        MoreRoute.SUPER_ADMIN -> SuperAdminScreen(allShopsForAdmin, releaseConfig, { onNavigate(MoreRoute.HUB) }, onAdminUpdateSubscription, onPublishRelease)
        MoreRoute.HUB -> {
            LazyColumn(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface),
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                item {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        Text(strings.navMore, style = MaterialTheme.typography.headlineMedium)
                        Text("${shop.name} • ${permissions.role.label}", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                    }
                    androidx.compose.material3.HorizontalDivider(color = com.example.ui.theme.BorderHairline)
                }
                item { HubMenuItem(Icons.Default.ReceiptLong, strings.invoices, "Reprint, return/refund & cancellations", "hub_invoices") { onNavigate(MoreRoute.INVOICES) } }
                item { HubMenuItem(Icons.Default.MoneyOff, strings.expenses, "Electricity, rent, salary & transport", "hub_expenses") { onNavigate(MoreRoute.EXPENSES) } }
                if (permissions.canViewReports) {
                    item { HubMenuItem(Icons.Default.Assessment, strings.reports, "P&L, cash flow, PDF & CSV exports", "hub_reports") { onNavigate(MoreRoute.REPORTS) } }
                }
                item { HubMenuItem(Icons.Default.Print, strings.printerSetup, "Bluetooth & Wi-Fi ESC/POS 58/80mm", "hub_printer") { onNavigate(MoreRoute.PRINTER) } }
                item { HubMenuItem(Icons.Default.PointOfSale, strings.shiftsAndDrawer, if (openShift != null) "Shift active" else "Open or close cash drawer shift", "hub_shifts") { onNavigate(MoreRoute.SHIFTS) } }
                item { HubMenuItem(Icons.Default.Group, strings.staffAndRoles, "Role permissions & audit log", "hub_staff") { onNavigate(MoreRoute.STAFF) } }
                item { HubMenuItem(Icons.Default.Settings, strings.shopSettings, "Tax, receipt footer, language & backup", "hub_settings") { onNavigate(MoreRoute.SETTINGS) } }
                if (isSuperAdmin) {
                    item { HubMenuItem(Icons.Default.AdminPanelSettings, strings.superAdminPanel, "Manage registered shops & subscriptions", "hub_admin") { onNavigate(MoreRoute.SUPER_ADMIN) } }
                }
                item {
                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(onClick = onSwitchShop, shape = RoundedCornerShape(999.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.switchShop)
                        }
                        OutlinedButton(onClick = onSignOut, shape = RoundedCornerShape(999.dp), modifier = Modifier.weight(1f).testTag("more_sign_out_button")) {
                            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(strings.signOut, color = StatusDanger)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HubMenuItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    androidx.compose.material3.Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxWidth().testTag(tag)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(10.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = BrandTeal, modifier = Modifier.size(20.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium)
                    Text(subtitle, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                }
                Icon(Icons.Default.ChevronRight, contentDescription = null, tint = InkSecondary)
            }
            androidx.compose.material3.HorizontalDivider(
                color = com.example.ui.theme.BorderHairline,
                modifier = Modifier.padding(horizontal = 16.dp)
            )
        }
    }
}
