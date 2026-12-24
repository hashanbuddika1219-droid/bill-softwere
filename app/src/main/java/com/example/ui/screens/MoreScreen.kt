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
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.EventAvailable
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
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
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Store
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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.heightIn
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.BrandTealContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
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
    BRANCHES,
    BATCHES,
    REPORTS,
    PRINTER,
    STAFF,
    SHIFTS,
    SETTINGS,
    SYSTEM_STATUS,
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
    onExchangeInvoiceItems: (Invoice, Map<Int, Double>, String) -> Unit = { _, _, _ -> },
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
    onSaveStaffExtended: ((String?, String, String, String, StaffRole, Boolean, Boolean, Boolean, Boolean, Boolean, Boolean, String, Boolean, Double, Boolean) -> Unit)? = null,
    onOpenShift: (Double) -> Unit,
    onCloseShift: (Shift, Double) -> Unit,
    drawerEntries: List<com.example.data.CashDrawerEntry> = emptyList(),
    onRecordDrawerEntry: ((com.example.data.CashDrawerEntryType, Double, String) -> Unit)? = null,
    branches: List<com.example.data.Branch> = emptyList(),
    activeBranch: com.example.data.Branch? = null,
    stockTransfers: List<com.example.data.StockTransfer> = emptyList(),
    batches: List<com.example.data.ProductBatch> = emptyList(),
    onSelectBranch: (String) -> Unit = {},
    onSaveBranch: (String?, String, String, String, Boolean) -> Unit = { _, _, _, _, _ -> },
    onDeleteBranch: (com.example.data.Branch) -> Unit = {},
    onRecordTransfer: (com.example.data.Branch, com.example.data.Branch, Product, Double, String) -> Unit = { _, _, _, _, _ -> },
    onSaveBatch: (String?, Product, String, Double, Double, Long?, Long?) -> Unit = { _, _, _, _, _, _, _ -> },
    onDeleteBatch: (String) -> Unit = {},
    onAdminUpdateSubscription: (String, SubscriptionStatus, SubscriptionPlan, Int) -> Unit,
    releaseConfig: com.example.update.AppReleaseConfig? = null,
    onPublishRelease: (Long, String, String, String, String) -> Unit = { _, _, _, _, _ -> },
    onCheckForUpdates: () -> Unit = {},
    onAdjustStock: (Product, Double, String) -> Unit = { _, _, _ -> },
    onOpenAddItem: () -> Unit = {},
    metrics: com.example.ui.viewmodel.DashboardMetrics = com.example.ui.viewmodel.DashboardMetrics(),
    dailySummaryEnabled: Boolean = false,
    onToggleDailySummary: (Boolean) -> Unit = {},
    darkModeEnabled: Boolean = false,
    onToggleDarkMode: (Boolean) -> Unit = {},
    lockEnabled: Boolean = false,
    onToggleLockEnabled: (Boolean) -> Unit = {},
    hasOwnerPin: Boolean = false,
    onSetOwnerPin: (String) -> Boolean = { false },
    onLockNow: () -> Unit = {},
    activeCashierName: String = "",
    lastSyncedAtMillis: Long = 0L,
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
                onExchangeItems = onExchangeInvoiceItems,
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
            MoreRoute.BRANCHES -> BranchesAndTransfersScreen(
                shop = shop,
                branches = branches,
                activeBranch = activeBranch,
                products = products,
                transfers = stockTransfers,
                onBack = { onNavigate(MoreRoute.HUB) },
                onSelectBranch = onSelectBranch,
                onSaveBranch = onSaveBranch,
                onDeleteBranch = onDeleteBranch,
                onRecordTransfer = onRecordTransfer
            )
            MoreRoute.BATCHES -> BatchesAndExpiryScreen(
                shop = shop,
                products = products,
                batches = batches,
                onBack = { onNavigate(MoreRoute.HUB) },
                onSaveBatch = onSaveBatch,
                onDeleteBatch = onDeleteBatch
            )
            MoreRoute.REPORTS -> ReportsScreen(
                shop, products, invoices, purchases, expenses, customers, suppliers, shifts, { onNavigate(MoreRoute.HUB) }, onNotify
            )
            MoreRoute.PRINTER -> PrinterSetupScreen(
                shop, { onNavigate(MoreRoute.HUB) }, onSaveShopSettings, onNotify
            )
            MoreRoute.STAFF -> StaffAndAuditScreen(
                shop = shop,
                staff = staff,
                auditLogs = auditLogs,
                isOwner = permissions.isOwner,
                onBack = { onNavigate(MoreRoute.HUB) },
                onSaveStaff = onSaveStaff,
                onSaveStaffExtended = onSaveStaffExtended
            )
            MoreRoute.SHIFTS -> ShiftsScreen(
                shop = shop,
                openShift = openShift,
                shifts = shifts,
                onBack = { onNavigate(MoreRoute.HUB) },
                onOpenShift = onOpenShift,
                onCloseShift = onCloseShift,
                drawerEntries = drawerEntries,
                onRecordDrawerEntry = onRecordDrawerEntry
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
                darkModeEnabled = darkModeEnabled,
                onToggleDarkMode = onToggleDarkMode,
                lockEnabled = lockEnabled,
                onToggleLockEnabled = onToggleLockEnabled,
                onSetOwnerPin = onSetOwnerPin,
                onRestoreBackup = onRestoreBackup
            )
            MoreRoute.SYSTEM_STATUS -> SystemStatusScreen(
                shop = shop,
                activeBranchName = activeBranch?.name ?: shop.activeBranchName.ifBlank { "Main Branch" },
                activeCashierName = activeCashierName.ifBlank { "Owner" },
                activeRoleLabel = permissions.role.label,
                lockEnabled = lockEnabled,
                hasOwnerPin = hasOwnerPin,
                lastSyncedAtMillis = lastSyncedAtMillis,
                productCount = products.size,
                invoiceCount = invoices.size,
                customerCount = customers.size,
                supplierCount = suppliers.size,
                branchCount = branches.size,
                batchCount = batches.size,
                onBack = { onNavigate(MoreRoute.HUB) },
                onOpenPrinter = { onNavigate(MoreRoute.PRINTER) },
                onOpenSettings = { onNavigate(MoreRoute.SETTINGS) }
            )
            MoreRoute.SUPER_ADMIN -> SuperAdminScreen(
                allShopsForAdmin, releaseConfig, { onNavigate(MoreRoute.HUB) }, onAdminUpdateSubscription, onPublishRelease
            )
            MoreRoute.HUB -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                    contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 28.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = strings.navMore,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = InkPrimary
                            )
                            Text(
                                text = "${shop.name} • ${permissions.role.label}",
                                style = MaterialTheme.typography.labelLarge,
                                color = InkSecondary
                            )
                        }
                    }

                    // Friendly 2x2 Everyday Shortcuts (the 4 things shopkeepers tap most!)
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MoreQuickTile(
                                    icon = Icons.Default.Receipt,
                                    label = strings.bills,
                                    tint = BrandTeal,
                                    bgTint = BrandTealContainer,
                                    tag = "hub_invoices",
                                    modifier = Modifier.weight(1f)
                                ) { onNavigate(MoreRoute.INVOICES) }
                                MoreQuickTile(
                                    icon = Icons.Default.People,
                                    label = strings.customers,
                                    tint = StatusSuccess,
                                    bgTint = StatusSuccessBg,
                                    tag = "hub_customers",
                                    modifier = Modifier.weight(1f)
                                ) { onNavigate(MoreRoute.CUSTOMERS) }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                MoreQuickTile(
                                    icon = Icons.Default.MoneyOff,
                                    label = strings.expenses,
                                    tint = StatusWarning,
                                    bgTint = StatusWarningBg,
                                    tag = "hub_expenses",
                                    modifier = Modifier.weight(1f)
                                ) { onNavigate(MoreRoute.EXPENSES) }
                                MoreQuickTile(
                                    icon = Icons.Default.LocalShipping,
                                    label = strings.suppliers,
                                    tint = BrandTeal,
                                    bgTint = BrandTealContainer,
                                    tag = "hub_suppliers",
                                    modifier = Modifier.weight(1f)
                                ) { onNavigate(MoreRoute.SUPPLIERS) }
                            }
                        }
                    }

                    // Quick Add / Stock actions
                    item {
                        MoreSectionHeading("Quick Actions")
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                MoreCleanRow(Icons.Default.AddCircleOutline, strings.addItem, "hub_add_item", iconTint = StatusSuccess, iconBg = StatusSuccessBg) {
                                    onOpenAddItem()
                                }
                                MoreCleanRow(Icons.Default.Inventory2, strings.updateStock, "hub_update_stock", iconTint = BrandTeal, iconBg = BrandTealContainer) {
                                    onNavigate(MoreRoute.UPDATE_STOCK)
                                }
                                MoreCleanRow(Icons.Default.PostAdd, strings.addExpense, "hub_add_expense", iconTint = StatusWarning, iconBg = StatusWarningBg) {
                                    onNavigate(MoreRoute.ADD_EXPENSE)
                                }
                                MoreCleanRow(Icons.Default.AddShoppingCart, strings.newPurchase, "hub_new_purchase", showDivider = false, iconTint = BrandTeal, iconBg = BrandTealContainer) {
                                    onNavigate(MoreRoute.NEW_PURCHASE)
                                }
                            }
                        }
                    }

                    // Returns & Purchases
                    item {
                        MoreSectionHeading(strings.purchasesExpensesSection)
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                MoreCleanRow(Icons.Default.ReceiptLong, strings.purchaseBill, "hub_purchase_bill") {
                                    onNavigate(MoreRoute.PURCHASE_BILLS)
                                }
                                MoreCleanRow(Icons.Default.AssignmentReturn, strings.salesReturn, "hub_sales_return", iconTint = StatusDanger, iconBg = StatusDangerBg) {
                                    onNavigate(MoreRoute.SALES_RETURN)
                                }
                                MoreCleanRow(Icons.Default.RequestQuote, strings.creditNotes, "hub_credit_notes", showDivider = false) {
                                    onNavigate(MoreRoute.CREDIT_NOTES)
                                }
                            }
                        }
                    }

                    // Shop & System
                    item {
                        MoreSectionHeading(strings.shopSystemSection)
                        CleanCard(modifier = Modifier.fillMaxWidth()) {
                            Column {
                                MoreCleanRow(Icons.Default.PointOfSale, strings.shiftsAndDrawer, "hub_shifts", trailingText = if (openShift != null) "Open" else null, iconTint = if (openShift != null) StatusSuccess else BrandTeal, iconBg = if (openShift != null) StatusSuccessBg else BrandTealContainer) {
                                    onNavigate(MoreRoute.SHIFTS)
                                }
                                MoreCleanRow(Icons.Default.Store, strings.branches, "hub_branches", trailingText = if (branches.isNotEmpty()) "${branches.size}" else null) {
                                    onNavigate(MoreRoute.BRANCHES)
                                }
                                MoreCleanRow(Icons.Default.EventAvailable, strings.batches, "hub_batches", trailingText = if (batches.isNotEmpty()) "${batches.size}" else null) {
                                    onNavigate(MoreRoute.BATCHES)
                                }
                                MoreCleanRow(Icons.Default.Print, strings.printerSetup, "hub_printer") {
                                    onNavigate(MoreRoute.PRINTER)
                                }
                                MoreCleanRow(Icons.Default.Group, strings.staffAndRoles, "hub_staff") {
                                    onNavigate(MoreRoute.STAFF)
                                }
                                MoreCleanRow(Icons.Default.Business, strings.businessProfiles, "hub_business_profiles") {
                                    onSwitchShop()
                                }
                                if (permissions.canViewReports) {
                                    MoreCleanRow(Icons.Default.Assessment, strings.reports, "hub_reports") {
                                        onNavigate(MoreRoute.REPORTS)
                                    }
                                }
                                MoreCleanRow(Icons.Default.Lock, strings.lockScreen, "hub_lock_screen", trailingText = if (hasOwnerPin) "PIN" else null, iconTint = BrandTeal, iconBg = BrandTealContainer) {
                                    onLockNow()
                                }
                                MoreCleanRow(Icons.Default.Speed, strings.systemStatus, "hub_system_status", iconTint = StatusSuccess, iconBg = StatusSuccessBg) {
                                    onNavigate(MoreRoute.SYSTEM_STATUS)
                                }
                                if (isSuperAdmin) {
                                    MoreCleanRow(Icons.Default.AdminPanelSettings, strings.superAdminPanel, "hub_admin", iconTint = StatusWarning, iconBg = StatusWarningBg) {
                                        onNavigate(MoreRoute.SUPER_ADMIN)
                                    }
                                }
                                MoreCleanRow(Icons.Default.Settings, strings.appSettings, "hub_settings") {
                                    onNavigate(MoreRoute.SETTINGS)
                                }
                                MoreCleanRow(
                                    icon = Icons.Default.WorkspacePremium,
                                    title = strings.unlockPro,
                                    tag = "hub_pro_plan",
                                    trailingText = shop.subscriptionStatus,
                                    iconTint = StatusWarning,
                                    iconBg = StatusWarningBg,
                                    showDivider = false
                                ) { showPlanDialog = true }
                            }
                        }
                    }

                    // Warm, one-tap WhatsApp Help & Support card
                    item {
                        Surface(
                            onClick = {
                                openWhatsAppSupport(context, shop.name).onFailure {
                                    onNotify("Could not open WhatsApp. Contact: $SUPPORT_WHATSAPP_LOCAL")
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = StatusSuccessBg,
                            border = BorderStroke(1.dp, StatusSuccess.copy(alpha = 0.35f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hub_help_support")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .background(StatusSuccess.copy(alpha = 0.2f), RoundedCornerShape(10.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.SupportAgent,
                                        contentDescription = strings.helpSupport,
                                        tint = StatusSuccess,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = strings.helpSupport,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = InkPrimary
                                    )
                                    Text(
                                        text = "WhatsApp • $SUPPORT_WHATSAPP_LOCAL",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = StatusSuccess
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Default.ChevronRight,
                                    contentDescription = null,
                                    tint = StatusSuccess
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = onSwitchShop,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.switchShop, maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onSignOut,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("more_sign_out_button")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = StatusDanger, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(strings.signOut, color = StatusDanger, maxLines = 1)
                            }
                        }
                    }

                    item {
                        Text(
                            text = "LankaPOS v${com.example.BuildConfig.VERSION_NAME}",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        )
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
                    "Hello LankaPOS Support! I'd like to upgrade/activate Pro for my shop: ${shop.name}"
                ).onFailure {
                    onNotify("Could not open WhatsApp. Contact: $SUPPORT_WHATSAPP_LOCAL")
                }
            }
        )
    }
}

@Composable
private fun MoreQuickTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    bgTint: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, BorderHairline),
        modifier = modifier
            .heightIn(min = 64.dp)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .background(bgTint, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = tint,
                    modifier = Modifier.size(21.dp)
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MoreSectionHeading(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
        color = InkSecondary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 4.dp, bottom = 6.dp)
    )
}

@Composable
private fun MoreCleanRow(
    icon: ImageVector,
    title: String,
    tag: String,
    trailingText: String? = null,
    iconTint: Color = BrandTeal,
    iconBg: Color = BrandTealContainer,
    showDivider: Boolean = true,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 54.dp)
            .testTag(tag)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .background(iconBg, RoundedCornerShape(9.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(Modifier.width(14.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (trailingText != null) {
                    StatusPill(
                        text = trailingText,
                        textColor = iconTint,
                        backgroundColor = iconBg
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
            if (showDivider) {
                HorizontalDivider(
                    color = BorderHairline,
                    modifier = Modifier.padding(start = 62.dp, end = 12.dp)
                )
            }
        }
    }
}
