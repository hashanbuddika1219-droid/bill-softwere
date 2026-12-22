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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddCircleOutline
import androidx.compose.material.icons.filled.AddShoppingCart
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.AssignmentReturn
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.NoteAlt
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RequestQuote
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AuditLog
import com.example.data.BillLineItem
import com.example.data.Customer
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.Invoice
import com.example.data.LedgerEntry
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
import com.example.ui.components.StatusPill
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.BrandTealContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusDanger
import com.example.ui.viewmodel.StaffPermissions

enum class MoreRoute {
    HUB,
    INVOICES,
    SALES_RETURN,
    CREDIT_NOTES,
    NEW_PURCHASE,
    PURCHASE_BILLS,
    ADD_EXPENSE,
    EXPENSES,
    CUSTOMERS,
    SUPPLIERS,
    UPDATE_STOCK,
    REPORTS,
    PRINTER,
    STAFF,
    SHIFTS,
    SETTINGS,
    SUPER_ADMIN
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
    ledgerEntries: List<LedgerEntry> = emptyList(),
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
    onReturnInvoiceItems: (Invoice, Map<Int, Double>, String) -> Unit = { _, _, _ -> },
    onAddExpense: (ExpenseCategory, String, Double, String) -> Unit,
    onDeleteExpense: (String) -> Unit,
    onSaveCustomer: (String?, String, String, String, Double) -> Unit = { _, _, _, _, _ -> },
    onDeleteCustomer: (Customer) -> Unit = {},
    onPayCustomerDebt: (Customer, Double, String) -> Unit = { _, _, _ -> },
    onSaveSupplier: (String?, String, String, String) -> Unit = { _, _, _, _ -> },
    onDeleteSupplier: (Supplier) -> Unit = {},
    onPaySupplierDebt: (Supplier, Double, String) -> Unit = { _, _, _ -> },
    onConfirmPurchase: (Supplier, List<BillLineItem>, Double, Double, Double, String) -> Unit = { _, _, _, _, _, _ -> },
    onPayPurchaseBalance: (Purchase, Double, String) -> Unit = { _, _, _ -> },
    onReturnPurchase: (Purchase, String) -> Unit = { _, _ -> },
    onSaveShopSettings: (Map<String, Any>) -> Unit,
    onSaveStaff: (String?, String, String, String, StaffRole, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean) -> Unit,
    onOpenShift: (Double) -> Unit,
    onCloseShift: (Shift, Double) -> Unit,
    onAdminUpdateSubscription: (String, SubscriptionStatus, SubscriptionPlan, Int) -> Unit,
    releaseConfig: com.example.update.AppReleaseConfig? = null,
    onPublishRelease: (Long, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onCheckForUpdates: () -> Unit = {},
    onAdjustStock: (Product, Double, String) -> Unit = { _, _, _ -> },
    onOpenAddItem: () -> Unit = {},
    metrics: com.example.ui.viewmodel.DashboardMetrics = com.example.ui.viewmodel.DashboardMetrics(),
    dailySummaryEnabled: Boolean = false,
    onToggleDailySummary: (Boolean) -> Unit = {},
    onRestoreBackup: (com.example.export.BackupRestoreData) -> Unit = {},
    onSwitchShop: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    var showPlanDialog by remember { mutableStateOf(false) }

    if (currentRoute != MoreRoute.HUB) {
        BackHandler { onNavigate(MoreRoute.HUB) }
    }

    when (currentRoute) {
            MoreRoute.INVOICES -> InvoicesScreen(
                shop, invoices, customers, permissions, { onNavigate(MoreRoute.HUB) }, onReturnOrCancel, onNotify
            )
            MoreRoute.SALES_RETURN -> SalesReturnScreen(
                shop = shop,
                invoices = invoices,
                permissions = permissions,
                onBack = { onNavigate(MoreRoute.HUB) },
                onReturnBill = onReturnOrCancel,
                onReturnItems = onReturnInvoiceItems,
                onNotify = onNotify
            )
            MoreRoute.CREDIT_NOTES -> CreditNotesScreen(
                shop, invoices, customers, { onNavigate(MoreRoute.HUB) }, onNotify
            )
            MoreRoute.NEW_PURCHASE -> PartiesScreen(
                shop = shop,
                customers = customers,
                suppliers = suppliers,
                purchases = purchases,
                products = products,
                ledgerEntries = ledgerEntries,
                isOwner = permissions.isOwner,
                onSaveCustomer = onSaveCustomer,
                onDeleteCustomer = onDeleteCustomer,
                onPayCustomerDebt = onPayCustomerDebt,
                onSaveSupplier = onSaveSupplier,
                onDeleteSupplier = onDeleteSupplier,
                onPaySupplierDebt = onPaySupplierDebt,
                onConfirmPurchase = onConfirmPurchase,
                onPayPurchaseBalance = onPayPurchaseBalance,
                onReturnPurchase = onReturnPurchase,
                onNotify = onNotify,
                initialTab = 2,
                autoOpenNewPurchase = true,
                onBack = { onNavigate(MoreRoute.HUB) }
            )
            MoreRoute.PURCHASE_BILLS -> PartiesScreen(
                shop = shop,
                customers = customers,
                suppliers = suppliers,
                purchases = purchases,
                products = products,
                ledgerEntries = ledgerEntries,
                isOwner = permissions.isOwner,
                onSaveCustomer = onSaveCustomer,
                onDeleteCustomer = onDeleteCustomer,
                onPayCustomerDebt = onPayCustomerDebt,
                onSaveSupplier = onSaveSupplier,
                onDeleteSupplier = onDeleteSupplier,
                onPaySupplierDebt = onPaySupplierDebt,
                onConfirmPurchase = onConfirmPurchase,
                onPayPurchaseBalance = onPayPurchaseBalance,
                onReturnPurchase = onReturnPurchase,
                onNotify = onNotify,
                initialTab = 2,
                onBack = { onNavigate(MoreRoute.HUB) }
            )
            MoreRoute.CUSTOMERS -> PartiesScreen(
                shop = shop,
                customers = customers,
                suppliers = suppliers,
                purchases = purchases,
                products = products,
                ledgerEntries = ledgerEntries,
                isOwner = permissions.isOwner,
                onSaveCustomer = onSaveCustomer,
                onDeleteCustomer = onDeleteCustomer,
                onPayCustomerDebt = onPayCustomerDebt,
                onSaveSupplier = onSaveSupplier,
                onDeleteSupplier = onDeleteSupplier,
                onPaySupplierDebt = onPaySupplierDebt,
                onConfirmPurchase = onConfirmPurchase,
                onPayPurchaseBalance = onPayPurchaseBalance,
                onReturnPurchase = onReturnPurchase,
                onNotify = onNotify,
                initialTab = 0,
                onBack = { onNavigate(MoreRoute.HUB) }
            )
            MoreRoute.SUPPLIERS -> PartiesScreen(
                shop = shop,
                customers = customers,
                suppliers = suppliers,
                purchases = purchases,
                products = products,
                ledgerEntries = ledgerEntries,
                isOwner = permissions.isOwner,
                onSaveCustomer = onSaveCustomer,
                onDeleteCustomer = onDeleteCustomer,
                onPayCustomerDebt = onPayCustomerDebt,
                onSaveSupplier = onSaveSupplier,
                onDeleteSupplier = onDeleteSupplier,
                onPaySupplierDebt = onPaySupplierDebt,
                onConfirmPurchase = onConfirmPurchase,
                onPayPurchaseBalance = onPayPurchaseBalance,
                onReturnPurchase = onReturnPurchase,
                onNotify = onNotify,
                initialTab = 1,
                onBack = { onNavigate(MoreRoute.HUB) }
            )
            MoreRoute.ADD_EXPENSE -> ExpensesScreen(
                shop, expenses, permissions, { onNavigate(MoreRoute.HUB) }, onAddExpense, onDeleteExpense, autoOpenAdd = true
            )
            MoreRoute.EXPENSES -> ExpensesScreen(
                shop, expenses, permissions, { onNavigate(MoreRoute.HUB) }, onAddExpense, onDeleteExpense
            )
            MoreRoute.UPDATE_STOCK -> UpdateStockScreen(
                products = products,
                permissions = permissions,
                onBack = { onNavigate(MoreRoute.HUB) },
                onAdjustStock = onAdjustStock,
                onNotify = onNotify
            )
            MoreRoute.REPORTS -> ReportsScreen(
                shop, products, invoices, purchases, expenses, customers, suppliers, shifts, { onNavigate(MoreRoute.HUB) }, onNotify
            )
            MoreRoute.PRINTER -> PrinterSetupScreen(
                shop, { onNavigate(MoreRoute.HUB) }, onSaveShopSettings, onNotify
            )
            MoreRoute.STAFF -> StaffAndAuditScreen(
                shop, staff, auditLogs, permissions.isOwner, { onNavigate(MoreRoute.HUB) }, onSaveStaff
            )
            MoreRoute.SHIFTS -> ShiftsScreen(
                shop, openShift, shifts, { onNavigate(MoreRoute.HUB) }, onOpenShift, onCloseShift
            )
            MoreRoute.SETTINGS -> ShopSettingsScreen(
                shop = shop,
                products = products,
                language = language,
                onLanguageChange = onLanguageChange,
                onBack = { onNavigate(MoreRoute.HUB) },
                onSave = onSaveShopSettings,
                onNotify = onNotify,
                onCheckForUpdates = onCheckForUpdates,
                customers = customers,
                suppliers = suppliers,
                invoices = invoices,
                purchases = purchases,
                expenses = expenses,
                shifts = shifts,
                metrics = metrics,
                dailySummaryEnabled = dailySummaryEnabled,
                onToggleDailySummary = onToggleDailySummary,
                onRestoreBackup = onRestoreBackup
            )
            MoreRoute.SUPER_ADMIN -> SuperAdminScreen(
                allShopsForAdmin, releaseConfig, { onNavigate(MoreRoute.HUB) }, onAdminUpdateSubscription, onPublishRelease
            )
            MoreRoute.HUB -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentPadding = PaddingValues(bottom = 28.dp)
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(horizontal = 20.dp, vertical = 16.dp)
                        ) {
                            Text(
                                text = strings.navMore,
                                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary
                            )
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = "${shop.name} • ${permissions.role.label}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary
                            )
                        }
                        HorizontalDivider(color = BorderHairline)
                    }

                    // Primary Sales & Billing Group
                    item { MoreCleanRow(Icons.Default.Receipt, strings.bills, "hub_invoices") { onNavigate(MoreRoute.INVOICES) } }
                    item { MoreCleanRow(Icons.Default.AssignmentReturn, strings.salesReturn, "hub_sales_return") { onNavigate(MoreRoute.SALES_RETURN) } }
                    item { MoreCleanRow(Icons.Default.RequestQuote, strings.creditNotes, "hub_credit_notes") { onNavigate(MoreRoute.CREDIT_NOTES) } }

                    // Purchases and expenses
                    item { MoreSectionHeading(strings.purchasesExpensesSection) }
                    item { MoreCleanRow(Icons.Default.AddShoppingCart, strings.newPurchase, "hub_new_purchase") { onNavigate(MoreRoute.NEW_PURCHASE) } }
                    item { MoreCleanRow(Icons.Default.ReceiptLong, strings.purchaseBill, "hub_purchase_bill") { onNavigate(MoreRoute.PURCHASE_BILLS) } }
                    item { MoreCleanRow(Icons.Default.PostAdd, strings.addExpense, "hub_add_expense") { onNavigate(MoreRoute.ADD_EXPENSE) } }
                    item { MoreCleanRow(Icons.Default.MoneyOff, strings.expenses, "hub_expenses") { onNavigate(MoreRoute.EXPENSES) } }

                    // People
                    item { MoreSectionHeading(strings.peopleSection) }
                    item { MoreCleanRow(Icons.Default.People, strings.customers, "hub_customers") { onNavigate(MoreRoute.CUSTOMERS) } }
                    item { MoreCleanRow(Icons.Default.LocalShipping, strings.suppliers, "hub_suppliers") { onNavigate(MoreRoute.SUPPLIERS) } }

                    // Shop & System
                    item { MoreSectionHeading(strings.shopSystemSection) }
                    item { MoreCleanRow(Icons.Default.PointOfSale, strings.shiftsAndDrawer, "hub_shifts", trailingText = if (openShift != null) "Open" else null) { onNavigate(MoreRoute.SHIFTS) } }
                    item { MoreCleanRow(Icons.Default.Print, strings.printerSetup, "hub_printer") { onNavigate(MoreRoute.PRINTER) } }
                    item { MoreCleanRow(Icons.Default.Group, strings.staffAndRoles, "hub_staff") { onNavigate(MoreRoute.STAFF) } }
                    if (permissions.canViewReports) {
                        item { MoreCleanRow(Icons.Default.Assessment, strings.reports, "hub_reports") { onNavigate(MoreRoute.REPORTS) } }
                    }
                    if (isSuperAdmin) {
                        item { MoreCleanRow(Icons.Default.AdminPanelSettings, strings.superAdminPanel, "hub_admin") { onNavigate(MoreRoute.SUPER_ADMIN) } }
                    }

                    // App Section (matching Bille layout + WhatsApp Support 0783180598)
                    item { MoreSectionHeading(strings.appSection) }
                    item {
                        MoreCleanRow(
                            icon = Icons.Default.WorkspacePremium,
                            title = strings.unlockPro,
                            tag = "hub_pro_plan",
                            trailingText = shop.subscriptionStatus
                        ) { showPlanDialog = true }
                    }
                    item {
                        MoreCleanRow(Icons.Default.AddCircleOutline, strings.addItem, "hub_add_item") {
                            onOpenAddItem()
                        }
                    }
                    item {
                        MoreCleanRow(Icons.Default.Inventory2, strings.updateStock, "hub_update_stock") {
                            onNavigate(MoreRoute.UPDATE_STOCK)
                        }
                    }
                    item {
                        MoreCleanRow(Icons.Default.Settings, strings.settingsLabel, "hub_settings") {
                            onNavigate(MoreRoute.SETTINGS)
                        }
                    }
                    item {
                        MoreCleanRow(
                            icon = Icons.Default.SupportAgent,
                            title = strings.helpSupport,
                            tag = "hub_help_support",
                            trailingText = "WhatsApp"
                        ) {
                            openWhatsAppSupport(context, shop.name).onFailure {
                                onNotify("Could not open WhatsApp. Contact: $SUPPORT_WHATSAPP_LOCAL")
                            }
                        }
                    }

                    item {
                        Text(
                            text = "Version ${com.example.BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSwitchShop,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.switchShop)
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                shape = RoundedCornerShape(999.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("more_sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.signOut, color = StatusDanger)
                            }
                        }
                    }
                }
            }
    }

    if (showPlanDialog) {
        SubscriptionPlanDialog(
            shop = shop,
            onDismiss = { showPlanDialog = false },
            onContactWhatsApp = {
                openWhatsAppSupport(
                    context,
                    shop.name,
                    "Hello SmartShop Support! I'd like to upgrade/activate Pro for my shop: ${shop.name}"
                ).onFailure {
                    onNotify("Could not open WhatsApp. Contact: $SUPPORT_WHATSAPP_LOCAL")
                }
            }
        )
    }
}

@Composable
private fun MoreSectionHeading(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
        color = BrandTeal,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp)
    )
}

@Composable
private fun MoreCleanRow(
    icon: ImageVector,
    title: String,
    tag: String,
    trailingText: String? = null,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = InkPrimary,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(Modifier.width(18.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Medium),
                    color = InkPrimary,
                    modifier = Modifier.weight(1f)
                )
                if (trailingText != null) {
                    StatusPill(
                        text = trailingText,
                        textColor = BrandTeal,
                        backgroundColor = BrandTealContainer
                    )
                    Spacer(Modifier.width(6.dp))
                }
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = null,
                    tint = InkSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
            HorizontalDivider(
                color = BorderHairline,
                modifier = Modifier.padding(start = 60.dp, end = 16.dp)
            )
        }
    }
}
