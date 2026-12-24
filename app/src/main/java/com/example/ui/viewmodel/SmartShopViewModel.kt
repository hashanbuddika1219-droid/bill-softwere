package com.example.ui.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.auth.SUPER_ADMIN_EMAIL
import com.example.data.AuditLog
import com.example.data.BillLineItem
import com.example.data.BusinessType
import com.example.data.Customer
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.HeldBill
import com.example.data.Invoice
import com.example.data.InvoiceStatus
import com.example.data.LedgerEntry
import com.example.data.PaymentMethod
import com.example.data.Product
import com.example.data.Purchase
import com.example.data.Shift
import com.example.data.Shop
import com.example.data.ShopPreferences
import com.example.data.SmartShopRepository
import com.example.data.StaffMember
import com.example.data.StaffRole
import com.example.data.StockMovement
import com.example.data.SubscriptionPlan
import com.example.data.SubscriptionStatus
import com.example.data.Supplier
import com.example.data.addExpense
import com.example.data.bulkImportProducts
import com.example.data.closeShift
import com.example.data.confirmPurchaseAtomic
import com.example.data.createPurchaseOrder
import com.example.data.deleteBranch
import com.example.data.deleteCustomer
import com.example.data.deleteExpense
import com.example.data.deleteProductBatch
import com.example.data.deleteSupplier
import com.example.data.observeAuditLogs
import com.example.data.observeBatches
import com.example.data.observeBranches
import com.example.data.observeCashDrawerEntries
import com.example.data.observeCustomers
import com.example.data.observeExpenses
import com.example.data.observeLedgerEntries
import com.example.data.observePurchases
import com.example.data.observeShifts
import com.example.data.observeStaff
import com.example.data.observeStockTransfers
import com.example.data.observeSuppliers
import com.example.data.openShift
import com.example.data.payPurchaseBalance
import com.example.data.receivePurchaseOrderAtomic
import com.example.data.recordCashDrawerEntryAtomic
import com.example.data.recordCustomerPayment
import com.example.data.recordStockTransferAtomic
import com.example.data.recordSupplierPayment
import com.example.data.returnPurchaseAtomic
import com.example.data.saveBranch
import com.example.data.saveCustomer
import com.example.data.saveProductBatch
import com.example.data.saveStaffMember
import com.example.data.saveSupplier
import com.example.localization.AppLanguage
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.launch
import java.util.Calendar

data class DailySalePoint(val label: String, val amount: Double)

sealed class ShopsLoadState {
    data object Loading : ShopsLoadState()
    data class Loaded(val shops: List<Shop>) : ShopsLoadState()
    data class Error(val message: String) : ShopsLoadState()
}

data class DashboardMetrics(
    val todaySales: Double = 0.0,
    val todayProfit: Double = 0.0,
    val todayNetProfit: Double = 0.0,
    val todayExpenses: Double = 0.0,
    val todayBillCount: Int = 0,
    val todayCashSales: Double = 0.0,
    val todayCardSales: Double = 0.0,
    val todayBankSales: Double = 0.0,
    val todayCreditSales: Double = 0.0,
    val totalInvoices: Int = 0,
    val totalProducts: Int = 0,
    val stockValue: Double = 0.0,
    val lowStockCount: Int = 0,
    val outOfStockCount: Int = 0,
    val overstockCount: Int = 0,
    val expiringSoonCount: Int = 0,
    val customerDebts: Double = 0.0,
    val supplierDebts: Double = 0.0,
    val monthlySales: Double = 0.0,
    val weeklySales: List<DailySalePoint> = emptyList(),
    val bestSelling: List<Product> = emptyList()
)

data class StaffPermissions(
    val isOwner: Boolean = true,
    val role: StaffRole = StaffRole.OWNER,
    val canOverridePrice: Boolean = true,
    val canApplyDiscount: Boolean = true,
    val maxDiscountPercent: Double = 100.0,
    val canCancelBills: Boolean = true,
    val canDeleteProducts: Boolean = true,
    val canManageStock: Boolean = true,
    val canViewReports: Boolean = true,
    val canManageExpenses: Boolean = true,
    val canManageSettings: Boolean = true
)

data class CartState(
    val items: List<BillLineItem> = emptyList(),
    val billDiscount: Double = 0.0,
    val billDiscountIsPercent: Boolean = false,
    val billDiscountPercent: Double = 0.0,
    val selectedCustomer: Customer? = null,
    val useWholesalePrice: Boolean = false,
    val resumedHeldBillId: String? = null,
    val exchangeRefInvoiceId: String = "",
    val exchangeCreditAmount: Double = 0.0
) {
    val subtotal: Double
        get() = com.example.util.MoneyUtils.sumCents(
            items.map { com.example.util.MoneyUtils.multiply(it.qty, it.unitPrice) }
        )
    val itemDiscountTotal: Double
        get() = com.example.util.MoneyUtils.sumCents(items.map { it.discount })
    val effectiveBillDiscount: Double
        get() {
            val base = com.example.util.MoneyUtils.subtract(subtotal, itemDiscountTotal).coerceAtLeast(0.0)
            return if (billDiscountIsPercent) {
                com.example.util.MoneyUtils.computeDiscountAmount(base, billDiscountPercent, isPercent = true)
            } else {
                com.example.util.MoneyUtils.computeDiscountAmount(base, billDiscount, isPercent = false)
            }
        }
    val netBeforeTax: Double
        get() = com.example.util.MoneyUtils.subtract(
            com.example.util.MoneyUtils.subtract(subtotal, itemDiscountTotal),
            effectiveBillDiscount
        ).coerceAtLeast(0.0)
    fun taxAmount(taxRate: Double): Double =
        if (taxRate <= 0.0) 0.0 else com.example.util.MoneyUtils.percentageAmount(netBeforeTax, taxRate)
    fun grandTotal(taxRate: Double): Double {
        val gross = com.example.util.MoneyUtils.add(netBeforeTax, taxAmount(taxRate))
        return com.example.util.MoneyUtils.subtract(gross, exchangeCreditAmount).coerceAtLeast(0.0)
    }
    val totalCost: Double
        get() = com.example.util.MoneyUtils.sumCents(
            items.map { com.example.util.MoneyUtils.multiply(it.qty, it.purchasePrice) }
        )
    fun profit(taxRate: Double): Double =
        com.example.util.MoneyUtils.computeProfit(netBeforeTax, totalCost)
}

@OptIn(ExperimentalCoroutinesApi::class)
class SmartShopViewModel(
    private val repository: SmartShopRepository,
    private val preferences: ShopPreferences,
    val currentUserId: String,
    val currentUserEmail: String,
    val currentUserName: String
) : ViewModel() {

    val isSuperAdmin: Boolean = currentUserEmail.equals(SUPER_ADMIN_EMAIL, ignoreCase = true)

    private val checkoutInFlight = java.util.concurrent.atomic.AtomicBoolean(false)
    private val _isCheckingOut = MutableStateFlow(false)
    val isCheckingOut: StateFlow<Boolean> = _isCheckingOut.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private val _activeShopId = MutableStateFlow("")
    val activeShopId: StateFlow<String> = _activeShopId.asStateFlow()

    private val _activeBranchId = MutableStateFlow("")
    val activeBranchId: StateFlow<String> = _activeBranchId.asStateFlow()

    private val _activeStaffOverride = MutableStateFlow<StaffMember?>(null)
    val activeStaffOverride: StateFlow<StaffMember?> = _activeStaffOverride.asStateFlow()

    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _lastSyncedAtMillis = MutableStateFlow(0L)
    val lastSyncedAtMillis: StateFlow<Long> = _lastSyncedAtMillis.asStateFlow()

    private val _shopsError = MutableStateFlow<String?>(null)
    val shopsError: StateFlow<String?> = _shopsError.asStateFlow()

    private val _cart = MutableStateFlow(CartState())
    val cart: StateFlow<CartState> = _cart.asStateFlow()

    private val _unknownBarcodePrompt = MutableStateFlow<String?>(null)
    val unknownBarcodePrompt: StateFlow<String?> = _unknownBarcodePrompt.asStateFlow()

    private val _scannedProductPrompt = MutableStateFlow<Product?>(null)
    val scannedProductPrompt: StateFlow<Product?> = _scannedProductPrompt.asStateFlow()

    private val _confirmScanMode = MutableStateFlow(true)
    val confirmScanMode: StateFlow<Boolean> = _confirmScanMode.asStateFlow()

    private val _shopsRetryTrigger = MutableStateFlow(0)

    val darkMode: StateFlow<Boolean> = preferences.darkModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val lockEnabled: StateFlow<Boolean> = preferences.lockEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val autoLockMinutes: StateFlow<Int> = preferences.autoLockMinutesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 5)

    val ownerPinHash: StateFlow<String> = preferences.ownerPinHashFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "")

    val ownerPinSalt: StateFlow<String> = preferences.ownerPinSaltFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), "")

    val language: StateFlow<AppLanguage> = preferences.languageFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), AppLanguage.ENGLISH)

    val posGridMode: StateFlow<Boolean> = preferences.posGridModeFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), true)

    val dailySummaryEnabled: StateFlow<Boolean> = preferences.dailySummaryEnabledFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val shopsLoadState: StateFlow<ShopsLoadState> = _shopsRetryTrigger
        .flatMapLatest {
            repository.observeMyShops()
                .map<List<Shop>, ShopsLoadState> { ShopsLoadState.Loaded(it) }
                .retryWhen { cause, attempt ->
                    val fsError = generateSequence(cause) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && cause is CancellationException) return@retryWhen false
                    if (attempt < 2) {
                        delay(700L * (attempt + 1))
                        true
                    } else {
                        false
                    }
                }
                .onStart { emit(ShopsLoadState.Loading) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    val msg = (fsError ?: error).message ?: "Could not load your shops"
                    Log.w("SmartShopVM", "Stream error [myShops]: $msg", fsError ?: error)
                    _shopsError.value = msg
                    emit(ShopsLoadState.Error(msg))
                }
        }
        .stateIn(viewModelScope, SharingStarted.Eagerly, ShopsLoadState.Loading)

    val myShops: StateFlow<List<Shop>> = shopsLoadState
        .map { state -> if (state is ShopsLoadState.Loaded) state.shops else emptyList() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val adminAllShops: StateFlow<List<Shop>> = (if (isSuperAdmin) repository.observeAllShopsForAdmin() else flowOf(emptyList()))
        .safeCatchList("adminAllShops")
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val appReleaseConfig: StateFlow<com.example.update.AppReleaseConfig?> = repository.observeAppReleaseConfig()
        .catch { emit(null) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    private val _availableUpdate = MutableStateFlow<com.example.update.AvailableUpdate?>(null)
    val availableUpdate: StateFlow<com.example.update.AvailableUpdate?> = _availableUpdate.asStateFlow()

    private val _dismissedUpdateVersion = MutableStateFlow<String?>(null)

    val activeShop: StateFlow<Shop?> = combine(myShops, _activeShopId) { list, chosen ->
        list.firstOrNull { it.id == chosen } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val hideGetStarted: StateFlow<Boolean> = activeShop
        .flatMapLatest { shop ->
            if (shop == null) flowOf(false) else preferences.hideGetStartedFlow(shop.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val receiptShared: StateFlow<Boolean> = activeShop
        .flatMapLatest { shop ->
            if (shop == null) flowOf(false) else preferences.receiptSharedFlow(shop.id)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), false)

    val products: StateFlow<List<Product>> = shopStream { repository.observeProducts(it) }
    val barcodeIndex: StateFlow<Map<String, Product>> = products
        .map { list ->
            buildMap(list.size * 2) {
                for (p in list) {
                    if (p.barcode.isNotBlank()) put(p.barcode.trim().lowercase(java.util.Locale.US), p)
                    if (p.sku.isNotBlank()) putIfAbsent(p.sku.trim().lowercase(java.util.Locale.US), p)
                    for (extra in p.extraBarcodes) {
                        if (extra.isNotBlank()) putIfAbsent(extra.trim().lowercase(java.util.Locale.US), p)
                    }
                }
            }
        }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyMap())
    val stockMovements: StateFlow<List<StockMovement>> = shopStream { repository.observeStockMovements(it) }
    val invoices: StateFlow<List<Invoice>> = shopStream { repository.observeInvoices(it) }
    val invoiceCount: StateFlow<Int> = invoices
        .map { it.size }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), 0)
    val heldBills: StateFlow<List<HeldBill>> = shopStream { repository.observeHeldBills(it) }
    val customers: StateFlow<List<Customer>> = shopStream { repository.observeCustomers(it) }
    val suppliers: StateFlow<List<Supplier>> = shopStream { repository.observeSuppliers(it) }
    val purchases: StateFlow<List<Purchase>> = shopStream { repository.observePurchases(it) }
    val expenses: StateFlow<List<Expense>> = shopStream { repository.observeExpenses(it) }
    val ledgerEntries: StateFlow<List<LedgerEntry>> = shopStream { repository.observeLedgerEntries(it) }
    val staff: StateFlow<List<StaffMember>> = shopStream { repository.observeStaff(it) }
    val shifts: StateFlow<List<Shift>> = shopStream { repository.observeShifts(it) }
    val auditLogs: StateFlow<List<AuditLog>> = shopStream { repository.observeAuditLogs(it) }
    val branches: StateFlow<List<com.example.data.Branch>> = shopStream { repository.observeBranches(it) }
    val batches: StateFlow<List<com.example.data.ProductBatch>> = shopStream { repository.observeBatches(it) }
    val stockTransfers: StateFlow<List<com.example.data.StockTransfer>> = shopStream { repository.observeStockTransfers(it) }
    val cashDrawerEntries: StateFlow<List<com.example.data.CashDrawerEntry>> = shopStream { repository.observeCashDrawerEntries(it) }

    val activeBranch: StateFlow<com.example.data.Branch?> = combine(branches, _activeBranchId) { list, id ->
        list.firstOrNull { it.id == id } ?: list.firstOrNull { it.isDefault } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val openShift: StateFlow<Shift?> = shifts
        .map { list -> list.firstOrNull { it.status == "OPEN" } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val activeCashierName: StateFlow<String> = _activeStaffOverride
        .map { it?.name?.ifBlank { currentUserName } ?: currentUserName.ifBlank { currentUserEmail.substringBefore("@") } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), currentUserName.ifBlank { "Owner" })

    val permissions: StateFlow<StaffPermissions> = combine(activeShop, staff, _activeStaffOverride) { shop, list, override ->
        if (override != null) {
            StaffPermissions(
                isOwner = override.role == StaffRole.OWNER.name,
                role = StaffRole.safeValueOf(override.role),
                canOverridePrice = override.canOverridePrice,
                canApplyDiscount = override.canApplyDiscount,
                maxDiscountPercent = override.maxDiscountPercent,
                canCancelBills = override.canCancelBills,
                canDeleteProducts = override.canDeleteProducts,
                canManageStock = override.canManageStock,
                canViewReports = override.canViewReports,
                canManageExpenses = override.canManageExpenses,
                canManageSettings = override.canManageSettings
            )
        } else if (shop == null || shop.ownerId == currentUserId) {
            StaffPermissions()
        } else {
            val match = list.firstOrNull { it.userUid == currentUserId || it.email.equals(currentUserEmail, true) }
            if (match == null) {
                StaffPermissions(
                    isOwner = false, role = StaffRole.CASHIER, canOverridePrice = false,
                    canApplyDiscount = true, maxDiscountPercent = 5.0,
                    canCancelBills = false, canDeleteProducts = false, canManageStock = true,
                    canViewReports = false, canManageExpenses = false, canManageSettings = false
                )
            } else {
                StaffPermissions(
                    isOwner = match.role == StaffRole.OWNER.name,
                    role = StaffRole.safeValueOf(match.role),
                    canOverridePrice = match.canOverridePrice,
                    canApplyDiscount = match.canApplyDiscount,
                    maxDiscountPercent = match.maxDiscountPercent,
                    canCancelBills = match.canCancelBills,
                    canDeleteProducts = match.canDeleteProducts,
                    canManageStock = match.canManageStock,
                    canViewReports = match.canViewReports,
                    canManageExpenses = match.canManageExpenses,
                    canManageSettings = match.canManageSettings
                )
            }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), StaffPermissions())

    val dashboardMetrics: StateFlow<DashboardMetrics> = combine(
        products,
        invoices,
        expenses,
        customers,
        suppliers
    ) { prods, invs, exps, custs, sups ->
        computeMetrics(prods, invs, exps, custs, sups)
    }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), DashboardMetrics())

    init {
        viewModelScope.launch {
            preferences.activeShopIdFlow(currentUserId).collect { saved ->
                if (saved.isNotBlank() && _activeShopId.value.isBlank()) {
                    _activeShopId.value = saved
                }
            }
        }
        viewModelScope.launch {
            val lang = language.value.code
            val profile = repository.ensureUserProfile(lang).getOrNull()
            if (profile != null && profile.activeShopId.isNotBlank() && _activeShopId.value.isBlank()) {
                _activeShopId.value = profile.activeShopId
            }
        }
        viewModelScope.launch {
            appReleaseConfig.collect { cfg ->
                if (cfg != null) {
                    val cloudUpd = com.example.update.AppUpdateChecker.evaluateCloudConfig(cfg, com.example.BuildConfig.VERSION_CODE)
                    if (cloudUpd != null && cloudUpd.latestVersionName != _dismissedUpdateVersion.value) {
                        _availableUpdate.value = cloudUpd
                    } else if (cfg.githubRepo.isNotBlank() && _availableUpdate.value == null) {
                        val gh = com.example.update.AppUpdateChecker.checkGitHubRelease(
                            cfg.githubRepo,
                            com.example.BuildConfig.VERSION_NAME,
                            com.example.BuildConfig.VERSION_CODE
                        ).getOrNull()
                        if (gh != null && gh.latestVersionName != _dismissedUpdateVersion.value) {
                            _availableUpdate.value = gh
                        }
                    }
                }
            }
        }
    }

    private fun <T> shopStream(provider: (String) -> Flow<List<T>>): StateFlow<List<T>> =
        activeShop
            .flatMapLatest { shop ->
                if (shop == null) flowOf(emptyList()) else provider(shop.id).safeCatchList("shopStream")
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    private fun <T> Flow<List<T>>.safeCatchList(tag: String): Flow<List<T>> = this.catch { error ->
        val fsError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsError == null && error is CancellationException) throw error
        val msg = (fsError ?: error).message ?: "Sync error"
        Log.w("SmartShopVM", "Stream error [$tag]: $msg", fsError ?: error)
        _shopsError.value = msg
        emit(emptyList())
    }

    fun retryLoadShops() {
        _shopsError.value = null
        _shopsRetryTrigger.value += 1
    }

    fun setPosGridMode(isGrid: Boolean) {
        viewModelScope.launch { preferences.setPosGridMode(isGrid) }
    }

    fun setDailySummaryEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setDailySummaryEnabled(enabled) }
    }

    fun setHideGetStarted(hidden: Boolean) {
        val shopId = activeShop.value?.id ?: return
        viewModelScope.launch { preferences.setHideGetStarted(shopId, hidden) }
    }

    fun markReceiptShared() {
        val shopId = activeShop.value?.id ?: return
        viewModelScope.launch { preferences.setReceiptShared(shopId, true) }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch {
            preferences.setLanguage(lang)
            repository.updateUserLanguage(lang.code)
        }
    }

    fun selectShop(shopId: String) {
        _activeShopId.value = shopId
        _cart.value = CartState()
        viewModelScope.launch {
            preferences.setActiveShopId(currentUserId, shopId)
            repository.updateActiveShop(shopId)
        }
    }

    fun registerShop(
        name: String,
        businessType: BusinessType,
        address: String,
        phone: String,
        currency: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val res = repository.createShop(name, businessType, address, phone, currency)
            res.onSuccess { id ->
                _activeShopId.value = id
                preferences.setActiveShopId(currentUserId, id)
                _messages.tryEmit("Shop registered successfully")
                onDone(true)
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Failed to register shop")
                onDone(false)
            }
        }
    }

    fun updateShopSettings(updates: Map<String, Any>, message: String = "Settings saved") {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.updateShopSettings(shop.id, updates)
                .onSuccess { _messages.tryEmit(message) }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Update failed") }
        }
    }

    fun adminUpdateSubscription(shopId: String, status: SubscriptionStatus, plan: SubscriptionPlan, daysExtend: Int) {
        viewModelScope.launch {
            val end = Timestamp(java.util.Date(System.currentTimeMillis() + daysExtend.toLong() * 86_400_000L))
            repository.adminUpdateShopSubscription(shopId, status, plan, end)
                .onSuccess { _messages.tryEmit("Subscription updated") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Admin update failed") }
        }
    }

    fun dismissAvailableUpdate() {
        _dismissedUpdateVersion.value = _availableUpdate.value?.latestVersionName
        _availableUpdate.value = null
    }

    fun checkForAppUpdate(githubRepoOverride: String = "") {
        viewModelScope.launch {
            val cfg = appReleaseConfig.value
            val cloudUpd = cfg?.let {
                com.example.update.AppUpdateChecker.evaluateCloudConfig(it, com.example.BuildConfig.VERSION_CODE)
            }
            if (cloudUpd != null) {
                _dismissedUpdateVersion.value = null
                _availableUpdate.value = cloudUpd
                return@launch
            }
            val repo = githubRepoOverride.trim().ifBlank { cfg?.githubRepo.orEmpty() }
            if (repo.isBlank()) {
                _messages.tryEmit("You're on the latest version (v${com.example.BuildConfig.VERSION_NAME})")
                return@launch
            }
            com.example.update.AppUpdateChecker.checkGitHubRelease(
                repo = repo,
                currentVersionName = com.example.BuildConfig.VERSION_NAME,
                currentVersionCode = com.example.BuildConfig.VERSION_CODE
            ).onSuccess { upd ->
                if (upd != null) {
                    _dismissedUpdateVersion.value = null
                    _availableUpdate.value = upd
                } else {
                    _messages.tryEmit("You're on the latest version (v${com.example.BuildConfig.VERSION_NAME})")
                }
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Update check failed")
            }
        }
    }

    fun adminPublishAppRelease(
        versionCode: Long,
        versionName: String,
        downloadUrl: String,
        githubRepo: String,
        releaseNotes: String
    ) {
        viewModelScope.launch {
            repository.adminPublishAppRelease(versionCode, versionName, downloadUrl, githubRepo, releaseNotes)
                .onSuccess { _messages.tryEmit("App update published to all shops") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to publish update") }
        }
    }

    // ---------- Cart & Barcode ----------
    fun clearUnknownBarcodePrompt() {
        _unknownBarcodePrompt.value = null
    }

    fun clearScannedProductPrompt() {
        _scannedProductPrompt.value = null
    }

    fun toggleConfirmScanMode() {
        _confirmScanMode.value = !_confirmScanMode.value
    }

    fun addProductToCartWithOptions(
        product: Product,
        qtyToAdd: Double,
        discountAmount: Double,
        unitPriceOverride: Double? = null
    ) {
        val safeQty = com.example.ui.components.UnitUtils.roundQty(qtyToAdd.coerceAtLeast(0.001))
        val safeDisc = com.example.ui.components.UnitUtils.roundMoney(discountAmount.coerceAtLeast(0.0))
        val cleanUnit = com.example.ui.components.UnitUtils.normalizeUnit(product.unit)
        _cart.updateValue { current ->
            val existingIdx = current.items.indexOfFirst { it.productId == product.id }
            val projectedQty = if (existingIdx >= 0) {
                com.example.ui.components.UnitUtils.roundQty(current.items[existingIdx].qty + safeQty)
            } else safeQty
            val useWsTier = (current.useWholesalePrice || (product.wholesaleMinQty > 0.0 && projectedQty >= product.wholesaleMinQty)) &&
                product.wholesalePrice > 0.0
            val defaultPrice = if (useWsTier) product.wholesalePrice else product.sellingPrice
            val finalPrice = com.example.util.MoneyUtils.roundMoney((unitPriceOverride ?: defaultPrice).coerceAtLeast(0.0))
            val updated = if (existingIdx >= 0) {
                current.items.mapIndexed { idx, line ->
                    if (idx == existingIdx) {
                        val newDisc = com.example.util.MoneyUtils.add(line.discount, safeDisc)
                        line.copy(
                            unit = cleanUnit,
                            qty = projectedQty,
                            unitPrice = finalPrice,
                            discount = newDisc,
                            total = com.example.util.MoneyUtils.lineTotal(projectedQty, finalPrice, newDisc)
                        )
                    } else line
                }
            } else {
                current.items + BillLineItem(
                    productId = product.id,
                    name = product.name,
                    barcode = product.barcode,
                    unit = cleanUnit,
                    qty = safeQty,
                    purchasePrice = product.purchasePrice,
                    unitPrice = finalPrice,
                    discount = safeDisc,
                    total = com.example.util.MoneyUtils.lineTotal(safeQty, finalPrice, safeDisc)
                )
            }
            current.copy(items = updated)
        }
    }

    fun addProductToCart(product: Product) {
        addProductToCartWithOptions(product, qtyToAdd = 1.0, discountAmount = 0.0)
    }

    fun addManualCartItem(name: String, unitPrice: Double, qty: Double, unit: String = "pcs") {
        val safeQty = com.example.ui.components.UnitUtils.roundQty(qty)
        if (name.isBlank() || safeQty <= 0.0) return
        val cleanUnit = com.example.ui.components.UnitUtils.normalizeUnit(unit)
        val safePrice = unitPrice.coerceAtLeast(0.0)
        _cart.updateValue { current ->
            current.copy(
                items = current.items + BillLineItem(
                    productId = "",
                    name = name.trim(),
                    barcode = "",
                    unit = cleanUnit,
                    qty = safeQty,
                    purchasePrice = 0.0,
                    unitPrice = safePrice,
                    discount = 0.0,
                    total = com.example.ui.components.UnitUtils.roundMoney((safeQty * safePrice).coerceAtLeast(0.0))
                )
            )
        }
    }

    fun handleBarcodeScanned(code: String) {
        val clean = code.trim()
        if (clean.isEmpty()) return
        val match = barcodeIndex.value[clean.lowercase(java.util.Locale.US)]
            ?: products.value.firstOrNull {
                it.barcode.equals(clean, ignoreCase = true) ||
                    it.sku.equals(clean, ignoreCase = true) ||
                    it.extraBarcodes.any { e -> e.equals(clean, ignoreCase = true) }
            }
        if (match != null) {
            if (_confirmScanMode.value) {
                _scannedProductPrompt.value = match
            } else {
                addProductToCart(match)
            }
        } else {
            _unknownBarcodePrompt.value = clean
        }
    }

    fun updateCartLineQty(index: Int, newQty: Double) {
        val rounded = com.example.ui.components.UnitUtils.roundQty(newQty)
        _cart.updateValue { current ->
            val updated = if (rounded <= 0.0) {
                current.items.filterIndexed { i, _ -> i != index }
            } else {
                current.items.mapIndexed { i, line ->
                    if (i == index) {
                        line.copy(
                            qty = rounded,
                            total = com.example.util.MoneyUtils.lineTotal(rounded, line.unitPrice, line.discount)
                        )
                    } else line
                }
            }
            current.copy(items = updated)
        }
    }

    fun updateCartLineDiscountAndPrice(index: Int, newPrice: Double, newDiscount: Double) {
        _cart.updateValue { current ->
            val updated = current.items.mapIndexed { i, line ->
                if (i == index) {
                    val safePrice = com.example.util.MoneyUtils.roundMoney(newPrice.coerceAtLeast(0.0))
                    val safeDisc = com.example.util.MoneyUtils.roundMoney(newDiscount.coerceAtLeast(0.0))
                    line.copy(
                        unitPrice = safePrice,
                        discount = safeDisc,
                        total = com.example.util.MoneyUtils.lineTotal(line.qty, safePrice, safeDisc)
                    )
                } else line
            }
            current.copy(items = updated)
        }
    }

    fun updateCartLine(index: Int, newQty: Double, newPrice: Double, newDiscount: Double) {
        val rounded = com.example.ui.components.UnitUtils.roundQty(newQty)
        _cart.updateValue { current ->
            val updated = if (rounded <= 0.0) {
                current.items.filterIndexed { i, _ -> i != index }
            } else {
                current.items.mapIndexed { i, line ->
                    if (i == index) {
                        val safePrice = com.example.util.MoneyUtils.roundMoney(newPrice.coerceAtLeast(0.0))
                        val safeDisc = com.example.util.MoneyUtils.roundMoney(newDiscount.coerceAtLeast(0.0))
                        line.copy(
                            qty = rounded,
                            unitPrice = safePrice,
                            discount = safeDisc,
                            total = com.example.util.MoneyUtils.lineTotal(rounded, safePrice, safeDisc)
                        )
                    } else line
                }
            }
            current.copy(items = updated)
        }
    }

    fun setBillDiscount(discount: Double) {
        setBillDiscountWithMode(discount, isPercent = false)
    }

    fun setBillDiscountWithMode(value: Double, isPercent: Boolean) {
        val perms = permissions.value
        val curCart = _cart.value
        val base = com.example.util.MoneyUtils.subtract(curCart.subtotal, curCart.itemDiscountTotal).coerceAtLeast(0.0)
        if (value > 0.0 && !perms.canApplyDiscount) {
            _messages.tryEmit("Your role cannot apply discounts.")
            return
        }
        val impliedPct = if (isPercent) value else if (base > 0.0) (value / base) * 100.0 else 0.0
        if (value > 0.0 && !perms.isOwner && impliedPct > perms.maxDiscountPercent + 0.01) {
            _messages.tryEmit("Discount limited to ${perms.maxDiscountPercent}% for your role.")
            return
        }
        _cart.updateValue {
            if (isPercent) {
                val pct = value.coerceIn(0.0, 100.0)
                val amt = com.example.util.MoneyUtils.computeDiscountAmount(base, pct, isPercent = true)
                it.copy(billDiscount = amt, billDiscountIsPercent = true, billDiscountPercent = pct)
            } else {
                val amt = com.example.util.MoneyUtils.computeDiscountAmount(base, value, isPercent = false)
                it.copy(billDiscount = amt, billDiscountIsPercent = false, billDiscountPercent = 0.0)
            }
        }
    }

    fun setCartCustomer(customer: Customer?) {
        _cart.updateValue { current ->
            if (customer != null && customer.discountPercent > 0.0 && current.effectiveBillDiscount <= 0.0) {
                val base = com.example.util.MoneyUtils.subtract(current.subtotal, current.itemDiscountTotal).coerceAtLeast(0.0)
                val amt = com.example.util.MoneyUtils.computeDiscountAmount(base, customer.discountPercent, isPercent = true)
                current.copy(
                    selectedCustomer = customer,
                    billDiscount = amt,
                    billDiscountIsPercent = true,
                    billDiscountPercent = customer.discountPercent
                )
            } else {
                current.copy(selectedCustomer = customer)
            }
        }
    }

    fun toggleWholesalePricing() {
        _cart.updateValue { current ->
            val nextWholesale = !current.useWholesalePrice
            val prodMap = products.value.associateBy { it.id }
            val repriced = current.items.map { line ->
                val p = prodMap[line.productId]
                if (p != null) {
                    val newPrice = if (nextWholesale && p.wholesalePrice > 0.0) p.wholesalePrice else p.sellingPrice
                    line.copy(unitPrice = newPrice, total = com.example.util.MoneyUtils.lineTotal(line.qty, newPrice, line.discount))
                } else line
            }
            current.copy(useWholesalePrice = nextWholesale, items = repriced)
        }
    }

    fun clearCart() {
        _cart.value = CartState()
    }

    fun holdCurrentBill(label: String) {
        val shop = activeShop.value ?: return
        val c = _cart.value
        if (c.items.isEmpty()) return
        viewModelScope.launch {
            repository.holdBill(
                shop = shop,
                label = label,
                customer = c.selectedCustomer,
                items = c.items,
                billDiscount = c.effectiveBillDiscount,
                estimatedTotal = c.grandTotal(shop.effectiveTaxRate)
            ).onSuccess {
                _cart.value = CartState()
                _messages.tryEmit("Bill held")
            }.onFailure { _messages.tryEmit(it.localizedMessage ?: "Could not hold bill") }
        }
    }

    fun resumeHeldBill(bill: HeldBill) {
        val cust = customers.value.firstOrNull { it.id == bill.customerId }
        _cart.value = CartState(
            items = bill.parsedItems(),
            billDiscount = bill.billDiscount,
            selectedCustomer = cust,
            resumedHeldBillId = bill.id
        )
        _messages.tryEmit("Resumed ${bill.label}")
    }

    fun removeHeldBill(billId: String) {
        val shop = activeShop.value ?: return
        viewModelScope.launch { repository.deleteHeldBill(shop.id, billId) }
    }

    fun startExchangeFromInvoice(invoice: Invoice, returnQtysByIndex: Map<Int, Double>, reason: String) {
        val shop = activeShop.value ?: return
        val cust = customers.value.firstOrNull { it.id == invoice.customerId }
        val originalItems = invoice.parsedItems()
        val creditValue = com.example.util.MoneyUtils.sumCents(
            originalItems.mapIndexedNotNull { idx, item ->
                val remaining = (item.qty - invoice.alreadyReturnedQty(idx)).coerceAtLeast(0.0)
                val rQty = (returnQtysByIndex[idx] ?: 0.0).coerceIn(0.0, remaining)
                if (rQty > 0.0001 && item.qty > 0.0) {
                    com.example.util.MoneyUtils.roundMoney(item.total * (rQty / item.qty))
                } else null
            }
        )
        if (creditValue <= 0.0) {
            _messages.tryEmit("Select items to exchange first")
            return
        }
        viewModelScope.launch {
            repository.returnInvoiceItems(
                shop = shop,
                invoice = invoice,
                returnQtysByIndex = returnQtysByIndex,
                reason = "Exchange: $reason",
                actorName = activeCashierName.value,
                customer = cust,
                openShiftId = openShift.value?.id
            ).onSuccess {
                _cart.value = CartState(
                    selectedCustomer = cust,
                    exchangeRefInvoiceId = invoice.invoiceNumber,
                    exchangeCreditAmount = creditValue
                )
                _messages.tryEmit("Exchange credit ${shop.currency} ${com.example.util.MoneyUtils.formatAmount(creditValue)} loaded in POS cart")
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Exchange return failed")
            }
        }
    }

    fun completeSale(
        paymentMethod: PaymentMethod,
        cashPaid: Double,
        cardPaid: Double,
        bankPaid: Double,
        notes: String,
        onCompleted: (Invoice) -> Unit
    ) {
        val shop = activeShop.value ?: return
        val c = _cart.value
        if (c.items.isEmpty()) return
        if (!checkoutInFlight.compareAndSet(false, true)) {
            _messages.tryEmit("Processing previous bill...")
            return
        }
        val effectiveTax = shop.effectiveTaxRate
        val tax = c.taxAmount(effectiveTax)
        val total = c.grandTotal(effectiveTax)
        val totalTendered = com.example.util.MoneyUtils.sumCents(listOf(cashPaid, cardPaid, bankPaid))
        val paid = com.example.util.MoneyUtils.computePaidTowardBill(totalTendered, total)
        val change = com.example.util.MoneyUtils.computeChange(totalTendered, total)
        val credit = com.example.util.MoneyUtils.computeCreditDue(totalTendered, total)

        if (credit > 0.01 && c.selectedCustomer == null) {
            checkoutInFlight.set(false)
            _messages.tryEmit("Select a customer for credit or partial payment")
            return
        }
        val cust = c.selectedCustomer
        if (credit > 0.01 && cust != null && cust.creditLimit > 0.0) {
            val projected = com.example.util.MoneyUtils.add(cust.outstandingBalance, credit)
            if (projected > cust.creditLimit + 0.01) {
                checkoutInFlight.set(false)
                _messages.tryEmit(
                    "Credit limit exceeded (${shop.currency} ${com.example.util.MoneyUtils.formatAmount(cust.creditLimit)}). Projected balance: ${com.example.util.MoneyUtils.formatAmount(projected)}"
                )
                return
            }
        }

        val combinedNotes = buildString {
            if (c.exchangeRefInvoiceId.isNotBlank()) {
                append("Exchange for ${c.exchangeRefInvoiceId} (Credit ${shop.currency} ${com.example.util.MoneyUtils.formatAmount(c.exchangeCreditAmount)})")
                if (notes.isNotBlank()) append(" | ")
            }
            append(notes.trim())
        }

        _isCheckingOut.value = true
        viewModelScope.launch {
            try {
                repository.completeSaleAtomic(
                    shop = shop,
                    cashierName = activeCashierName.value,
                    customer = cust,
                    items = c.items,
                    subtotal = c.subtotal,
                    itemDiscountTotal = c.itemDiscountTotal,
                    billDiscount = c.effectiveBillDiscount,
                    taxAmount = tax,
                    grandTotal = total,
                    totalCost = c.totalCost,
                    profit = c.profit(effectiveTax),
                    paymentMethod = paymentMethod,
                    cashPaid = cashPaid,
                    cardPaid = cardPaid,
                    bankPaid = bankPaid,
                    paidAmount = paid,
                    creditAmount = credit,
                    changeAmount = change,
                    notes = combinedNotes,
                    openShiftId = openShift.value?.id,
                    heldBillIdToDelete = c.resumedHeldBillId,
                    branchId = activeBranch.value?.id ?: "",
                    branchName = activeBranch.value?.name ?: shop.activeBranchName,
                    cashierUid = _activeStaffOverride.value?.id ?: currentUserId,
                    billDiscountPercent = c.billDiscountPercent,
                    exchangeRefInvoiceId = c.exchangeRefInvoiceId
                ).onSuccess { invoice ->
                    _cart.value = CartState()
                    onCompleted(invoice)
                }.onFailure {
                    _messages.tryEmit(it.localizedMessage ?: "Checkout failed")
                }
            } finally {
                _isCheckingOut.value = false
                checkoutInFlight.set(false)
            }
        }
    }

    // ---------- Products ----------
    fun saveProduct(
        existingId: String?,
        name: String,
        barcode: String,
        sku: String,
        category: String,
        brand: String,
        purchasePrice: Double,
        sellingPrice: Double,
        wholesalePrice: Double,
        stockQty: Double,
        minStock: Double,
        maxStock: Double,
        unit: String,
        variant: String,
        batchNumber: String,
        expiryDateMillis: Long?,
        supplierName: String,
        imageUri: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.upsertProduct(
                shop, existingId, name, barcode, sku, category, brand,
                purchasePrice, sellingPrice, wholesalePrice, stockQty,
                minStock, maxStock, unit, variant, batchNumber, expiryDateMillis,
                supplierName, imageUri
            ).onSuccess {
                _messages.tryEmit("Product saved")
                onDone(true)
            }.onFailure {
                _messages.tryEmit(it.localizedMessage ?: "Failed to save product")
                onDone(false)
            }
        }
    }

    fun deleteProduct(product: Product) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.deleteProduct(shop, product)
                .onSuccess { _messages.tryEmit("Deleted ${product.name}") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Delete failed") }
        }
    }

    fun adjustStock(product: Product, qtyDelta: Double, reason: String) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.adjustStock(shop, product, qtyDelta, reason, currentUserName)
                .onSuccess { _messages.tryEmit("Stock updated") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Stock update failed") }
        }
    }

    // ---------- Invoices Return/Cancel ----------
    fun returnOrCancelInvoice(invoice: Invoice, asReturn: Boolean, reason: String) {
        val shop = activeShop.value ?: return
        val cust = customers.value.firstOrNull { it.id == invoice.customerId }
        viewModelScope.launch {
            repository.returnOrCancelInvoice(shop, invoice, asReturn, reason, currentUserName, cust)
                .onSuccess { _messages.tryEmit(if (asReturn) "Invoice returned & stock restored" else "Invoice cancelled") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Action failed") }
        }
    }

    fun returnInvoiceItems(invoice: Invoice, returnQtysByIndex: Map<Int, Double>, reason: String) {
        val shop = activeShop.value ?: return
        val cust = customers.value.firstOrNull { it.id == invoice.customerId }
        viewModelScope.launch {
            repository.returnInvoiceItems(shop, invoice, returnQtysByIndex, reason, activeCashierName.value, cust, openShift.value?.id)
                .onSuccess { _messages.tryEmit("Selected items returned & stock restored") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Partial return failed") }
        }
    }

    fun restoreFromBackup(data: com.example.export.BackupRestoreData) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            var count = 0
            data.products.forEach { p ->
                val exists = products.value.any {
                    (p.barcode.isNotBlank() && it.barcode.equals(p.barcode, true)) ||
                        it.name.equals(p.name, true)
                }
                if (!exists) {
                    repository.upsertProduct(
                        shop, null, p.name, p.barcode, p.sku, p.category, p.brand,
                        p.purchasePrice, p.sellingPrice, p.wholesalePrice, p.stockQty,
                        p.minStock, p.maxStock, p.unit, p.variant, p.batchNumber, p.expiryDateMillis,
                        p.supplierName, "", p.description, p.specialPrice, p.wholesaleMinQty,
                        p.manufacturingDateMillis, p.conversionUnit, p.conversionFactor, p.branchId
                    ).onSuccess { count++ }
                }
            }
            data.customers.forEach { c ->
                val exists = customers.value.any { it.name.equals(c.name, true) }
                if (!exists) {
                    repository.saveCustomer(shop, null, c.name, c.phone, c.address, c.creditLimit, c.discountPercent)
                        .onSuccess { count++ }
                }
            }
            data.suppliers.forEach { s ->
                val exists = suppliers.value.any { it.name.equals(s.name, true) }
                if (!exists) {
                    repository.saveSupplier(shop, null, s.name, s.phone, s.address)
                        .onSuccess { count++ }
                }
            }
            _messages.tryEmit(if (count > 0) "Restored $count new records from backup" else "All backup records already exist")
        }
    }

    // ---------- Customers, Suppliers, Purchases ----------
    fun saveCustomer(
        existingId: String?,
        name: String,
        phone: String,
        address: String,
        creditLimit: Double,
        discountPercent: Double = 0.0
    ) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.saveCustomer(shop, existingId, name, phone, address, creditLimit, discountPercent)
                .onSuccess { _messages.tryEmit("Customer saved") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to save customer") }
        }
    }

    fun payCustomerDebt(customer: Customer, amount: Double, notes: String) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.recordCustomerPayment(shop, customer, amount, notes, activeCashierName.value)
                .onSuccess { _messages.tryEmit("Payment recorded") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Payment failed") }
        }
    }

    fun saveSupplier(existingId: String?, name: String, phone: String, address: String) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.saveSupplier(shop, existingId, name, phone, address)
                .onSuccess { _messages.tryEmit("Supplier saved") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to save supplier") }
        }
    }

    fun paySupplierDebt(supplier: Supplier, amount: Double, notes: String) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.recordSupplierPayment(shop, supplier, amount, notes, activeCashierName.value)
                .onSuccess { _messages.tryEmit("Supplier payment recorded") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Payment failed") }
        }
    }

    fun confirmPurchase(
        supplier: Supplier,
        items: List<BillLineItem>,
        discount: Double,
        additionalExpenses: Double,
        paidAmount: Double,
        notes: String
    ) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.confirmPurchaseAtomic(shop, supplier, items, discount, additionalExpenses, paidAmount, notes, activeCashierName.value)
                .onSuccess { _messages.tryEmit("Purchase confirmed & stock updated") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Purchase failed") }
        }
    }

    fun createPurchaseOrderDraft(
        supplier: Supplier,
        items: List<BillLineItem>,
        discount: Double,
        additionalExpenses: Double,
        notes: String
    ) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.createPurchaseOrder(shop, supplier, items, discount, additionalExpenses, notes, activeCashierName.value)
                .onSuccess { _messages.tryEmit("Purchase order created") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to create PO") }
        }
    }

    fun receivePurchaseOrder(purchase: Purchase, paidAmount: Double) {
        val shop = activeShop.value ?: return
        val sup = suppliers.value.firstOrNull { it.id == purchase.supplierId }
        viewModelScope.launch {
            repository.receivePurchaseOrderAtomic(shop, purchase, sup, paidAmount, activeCashierName.value)
                .onSuccess { _messages.tryEmit("Purchase order received & stock updated") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to receive PO") }
        }
    }

    fun deleteCustomer(customer: Customer) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.deleteCustomer(shop, customer, activeCashierName.value)
                .onSuccess { _messages.tryEmit("Deleted customer ${customer.name}") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Only the shop owner can delete customers") }
        }
    }

    fun deleteSupplier(supplier: Supplier) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.deleteSupplier(shop, supplier, activeCashierName.value)
                .onSuccess { _messages.tryEmit("Deleted supplier ${supplier.name}") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Only the shop owner can delete suppliers") }
        }
    }

    fun payPurchaseBalance(purchase: Purchase, amount: Double, notes: String) {
        val shop = activeShop.value ?: return
        val sup = suppliers.value.firstOrNull { it.id == purchase.supplierId }
        viewModelScope.launch {
            repository.payPurchaseBalance(shop, purchase, sup, amount, notes, activeCashierName.value)
                .onSuccess { _messages.tryEmit("Purchase payment recorded") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Payment failed") }
        }
    }

    fun returnPurchase(purchase: Purchase, reason: String) {
        val shop = activeShop.value ?: return
        val sup = suppliers.value.firstOrNull { it.id == purchase.supplierId }
        viewModelScope.launch {
            repository.returnPurchaseAtomic(shop, purchase, sup, reason, activeCashierName.value)
                .onSuccess { _messages.tryEmit("Purchase returned & stock reversed") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Return failed") }
        }
    }

    // ---------- Expenses, Staff, Shifts ----------
    fun addExpense(category: ExpenseCategory, title: String, amount: Double, notes: String) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.addExpense(shop, category, title, amount, notes, activeCashierName.value)
                .onSuccess { _messages.tryEmit("Expense recorded") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to save expense") }
        }
    }

    fun deleteExpense(expenseId: String) {
        val shop = activeShop.value ?: return
        viewModelScope.launch { repository.deleteExpense(shop.id, expenseId) }
    }

    fun saveStaffMember(
        existingId: String?,
        name: String,
        email: String,
        userUid: String,
        role: StaffRole,
        canOverridePrice: Boolean,
        canCancelBills: Boolean,
        canDeleteProducts: Boolean,
        canManageStock: Boolean,
        canViewReports: Boolean,
        canManageExpenses: Boolean,
        plainPin: String = "",
        canApplyDiscount: Boolean = true,
        maxDiscountPercent: Double = if (role == StaffRole.OWNER || role == StaffRole.MANAGER) 100.0 else 10.0,
        canManageSettings: Boolean = (role == StaffRole.OWNER || role == StaffRole.MANAGER)
    ) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            val hashed = if (plainPin.isNotBlank() && com.example.security.PinSecurity.isValidPinFormat(plainPin)) {
                com.example.security.PinSecurity.hashPin(plainPin)
            } else null
            repository.saveStaffMember(
                shop, existingId, name, email, userUid, role,
                canOverridePrice, canCancelBills, canDeleteProducts,
                canManageStock, canViewReports, canManageExpenses,
                pinHash = hashed?.hash, pinSalt = hashed?.salt,
                canApplyDiscount = canApplyDiscount,
                maxDiscountPercent = maxDiscountPercent,
                canManageSettings = canManageSettings
            ).onSuccess { _messages.tryEmit("Staff saved") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to save staff") }
        }
    }

    fun openShift(openingCash: Double) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.openShift(shop, activeCashierName.value, openingCash)
                .onSuccess { _messages.tryEmit("Shift opened") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to open shift") }
        }
    }

    fun closeShift(shift: Shift, closingCash: Double) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.closeShift(shop, shift, closingCash)
                .onSuccess { _messages.tryEmit("Shift closed") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to close shift") }
        }
    }

    fun recordCashDrawerEntry(type: com.example.data.CashDrawerEntryType, amount: Double, reason: String) {
        val shop = activeShop.value ?: return
        val shift = openShift.value ?: run {
            _messages.tryEmit("Open a shift first to record cash drawer entries.")
            return
        }
        viewModelScope.launch {
            repository.recordCashDrawerEntryAtomic(shop, shift, type, amount, reason, activeCashierName.value)
                .onSuccess { _messages.tryEmit("${type.name.replace('_', ' ')} recorded") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to update drawer") }
        }
    }

    // ---------- LankaPOS Settings, Lock Screen, Branches, Batches, CSV ----------
    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { preferences.setDarkMode(enabled) }
    }

    fun setLockEnabled(enabled: Boolean) {
        viewModelScope.launch { preferences.setLockEnabled(enabled) }
    }

    fun setAutoLockMinutes(minutes: Int) {
        viewModelScope.launch { preferences.setAutoLockMinutes(minutes) }
    }

    fun setOwnerPin(plainPin: String): Boolean {
        if (!com.example.security.PinSecurity.isValidPinFormat(plainPin)) {
            _messages.tryEmit("PIN must be 4 to 8 digits.")
            return false
        }
        val hashed = com.example.security.PinSecurity.hashPin(plainPin)
        viewModelScope.launch {
            preferences.setOwnerPinHash(hashed.hash, hashed.salt)
            preferences.setLockEnabled(true)
            _messages.tryEmit("Owner Lock Screen PIN saved securely (salted SHA-256).")
        }
        return true
    }

    fun lockApp() {
        _isAppLocked.value = true
    }

    fun unlockWhenNoPinConfigured() {
        val hasOwnerPin = ownerPinHash.value.isNotBlank()
        val hasStaffPin = staff.value.any { it.active && it.pinHash.isNotBlank() }
        if (!hasOwnerPin && !hasStaffPin) {
            _activeStaffOverride.value = null
            _isAppLocked.value = false
        }
    }

    fun unlockOrSwitchWithPin(enteredPin: String): Boolean {
        // Check owner local PIN first
        val oHash = ownerPinHash.value
        val oSalt = ownerPinSalt.value
        if (oHash.isNotBlank() && com.example.security.PinSecurity.verifyPin(enteredPin, oHash, oSalt)) {
            _activeStaffOverride.value = null
            _isAppLocked.value = false
            _messages.tryEmit("Unlocked as Owner ($currentUserName)")
            return true
        }
        // Check staff PINs (active members only)
        val matchedStaff = staff.value.firstOrNull { m ->
            m.active && m.pinHash.isNotBlank() && m.pinSalt.isNotBlank() &&
                com.example.security.PinSecurity.verifyPin(enteredPin, m.pinHash, m.pinSalt)
        }
        if (matchedStaff != null) {
            _activeStaffOverride.value = matchedStaff
            _isAppLocked.value = false
            _messages.tryEmit("Switched to ${matchedStaff.name} (${StaffRole.safeValueOf(matchedStaff.role).label})")
            return true
        }
        return false
    }

    fun switchToOwnerAccount() {
        _activeStaffOverride.value = null
        _messages.tryEmit("Active user: $currentUserName (Owner)")
    }

    fun selectBranch(branchId: String) {
        _activeBranchId.value = branchId
        val shopId = activeShop.value?.id ?: return
        viewModelScope.launch { preferences.setActiveBranchId(shopId, branchId) }
    }

    fun saveBranch(existingId: String?, name: String, address: String, phone: String, isDefault: Boolean) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.saveBranch(shop, existingId, name, address, phone, isDefault)
                .onSuccess { _messages.tryEmit("Branch saved") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to save branch") }
        }
    }

    fun deleteBranch(branch: com.example.data.Branch) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.deleteBranch(shop, branch)
                .onSuccess { _messages.tryEmit("Branch deleted") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to delete branch") }
        }
    }

    fun recordStockTransfer(
        fromBranch: com.example.data.Branch,
        toBranch: com.example.data.Branch,
        product: Product,
        qty: Double,
        notes: String
    ) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.recordStockTransferAtomic(shop, fromBranch, toBranch, product, qty, notes, activeCashierName.value)
                .onSuccess { _messages.tryEmit("Stock transferred") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Transfer failed") }
        }
    }

    fun saveProductBatch(
        existingId: String?,
        product: Product,
        batchNumber: String,
        qty: Double,
        purchasePrice: Double,
        mfgMillis: Long?,
        expMillis: Long?
    ) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.saveProductBatch(shop, existingId, product, batchNumber, qty, purchasePrice, mfgMillis, expMillis, activeBranch.value?.id ?: "")
                .onSuccess { _messages.tryEmit("Batch saved") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to save batch") }
        }
    }

    fun deleteProductBatch(batchId: String) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.deleteProductBatch(shop, batchId)
                .onSuccess { _messages.tryEmit("Batch removed") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "Failed to remove batch") }
        }
    }

    fun bulkImportCsvProducts(rows: List<com.example.export.CsvImportRow>) {
        val shop = activeShop.value ?: return
        viewModelScope.launch {
            repository.bulkImportProducts(shop, rows, products.value, activeCashierName.value)
                .onSuccess { count -> _messages.tryEmit("Imported $count products from CSV") }
                .onFailure { _messages.tryEmit(it.localizedMessage ?: "CSV import failed") }
        }
    }

    fun markSyncedNow() {
        _lastSyncedAtMillis.value = System.currentTimeMillis()
    }

    private fun <T> MutableStateFlow<T>.updateValue(transform: (T) -> T) {
        value = transform(value)
    }

    private fun computeMetrics(
        prods: List<Product>,
        invs: List<Invoice>,
        exps: List<Expense>,
        custs: List<Customer>,
        sups: List<Supplier>
    ): DashboardMetrics {
        val cal = Calendar.getInstance()
        val nowMs = cal.timeInMillis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startOfToday = cal.timeInMillis
        val dayMs = 86_400_000L

        // Build 7-day rolling window in one Calendar instance
        val dayLabels = arrayOf("Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat")
        val weekStartMs = startOfToday - 6L * dayMs
        val dailySums = DoubleArray(7)
        val weekLabels = Array(7) { idx ->
            cal.timeInMillis = weekStartMs + idx * dayMs
            dayLabels[cal.get(Calendar.DAY_OF_WEEK) - 1]
        }

        // Start of current month
        cal.timeInMillis = startOfToday
        cal.set(Calendar.DAY_OF_MONTH, 1)
        val startOfMonth = cal.timeInMillis

        // Single pass over invoices
        var activeCount = 0
        var todaySales = 0.0
        var todayGrossProfit = 0.0
        var todayBillCount = 0
        var todayCash = 0.0
        var todayCard = 0.0
        var todayBank = 0.0
        var todayCredit = 0.0
        var monthlySales = 0.0

        val cancelled = InvoiceStatus.CANCELLED.name
        val returned = InvoiceStatus.RETURNED.name
        for (inv in invs) {
            if (inv.status == cancelled || inv.status == returned) continue
            activeCount++
            val netRatio = if (inv.grandTotal > 0.0 && inv.returnedTotal > 0.0) {
                ((inv.grandTotal - inv.returnedTotal) / inv.grandTotal).coerceIn(0.0, 1.0)
            } else {
                1.0
            }
            val netTotal = com.example.util.MoneyUtils.subtract(inv.grandTotal, inv.returnedTotal).coerceAtLeast(0.0)
            val netProfit = com.example.util.MoneyUtils.roundMoney(inv.profit * netRatio)
            val t = inv.createdAt?.toDate()?.time ?: 0L
            if (t >= startOfMonth) monthlySales = com.example.util.MoneyUtils.add(monthlySales, netTotal)
            if (t >= weekStartMs) {
                val dayIdx = ((t - weekStartMs) / dayMs).toInt()
                if (dayIdx in 0..6) dailySums[dayIdx] = com.example.util.MoneyUtils.add(dailySums[dayIdx], netTotal)
            }
            if (t >= startOfToday) {
                todayBillCount++
                todaySales = com.example.util.MoneyUtils.add(todaySales, netTotal)
                todayGrossProfit = com.example.util.MoneyUtils.add(todayGrossProfit, netProfit)
                val netCash = com.example.util.MoneyUtils.subtract(inv.cashPaid, inv.changeAmount)
                if (netCash > 0.0) todayCash = com.example.util.MoneyUtils.add(todayCash, netCash * netRatio)
                todayCard = com.example.util.MoneyUtils.add(todayCard, inv.cardPaid * netRatio)
                todayBank = com.example.util.MoneyUtils.add(todayBank, inv.bankPaid * netRatio)
                todayCredit = com.example.util.MoneyUtils.add(todayCredit, inv.creditAmount * netRatio)
            }
        }

        // Single pass over expenses
        var todayExpTotal = 0.0
        for (exp in exps) {
            if ((exp.createdAt?.toDate()?.time ?: 0L) >= startOfToday) {
                todayExpTotal = com.example.util.MoneyUtils.add(todayExpTotal, exp.amount)
            }
        }

        // Single pass over products
        var stockValue = 0.0
        var lowStock = 0
        var outOfStock = 0
        var overstock = 0
        var expiringSoon = 0
        val thirtyDaysAhead = nowMs + 30L * dayMs
        for (p in prods) {
            if (p.stockQty > 0.0) stockValue = com.example.util.MoneyUtils.add(stockValue, com.example.util.MoneyUtils.multiply(p.stockQty, p.purchasePrice))
            when {
                p.stockQty <= 0.0 -> outOfStock++
                p.stockQty <= p.minStock -> lowStock++
            }
            if (p.maxStock > 0.0 && p.stockQty > p.maxStock) overstock++
            val expMs = p.expiryDateMillis
            if (expMs != null && expMs in 1..thirtyDaysAhead) expiringSoon++
        }

        var customerDebts = 0.0
        for (c in custs) {
            if (c.outstandingBalance > 0.0) customerDebts = com.example.util.MoneyUtils.add(customerDebts, c.outstandingBalance)
        }
        var supplierDebts = 0.0
        for (s in sups) {
            if (s.outstandingBalance > 0.0) supplierDebts = com.example.util.MoneyUtils.add(supplierDebts, s.outstandingBalance)
        }

        val weeklyPoints = List(7) { idx -> DailySalePoint(weekLabels[idx], dailySums[idx]) }
        return DashboardMetrics(
            todaySales = todaySales,
            todayProfit = todayGrossProfit,
            todayNetProfit = com.example.util.MoneyUtils.subtract(todayGrossProfit, todayExpTotal),
            todayExpenses = todayExpTotal,
            todayBillCount = todayBillCount,
            todayCashSales = todayCash,
            todayCardSales = todayCard,
            todayBankSales = todayBank,
            todayCreditSales = todayCredit,
            totalInvoices = activeCount,
            totalProducts = prods.size,
            stockValue = stockValue,
            lowStockCount = lowStock,
            outOfStockCount = outOfStock,
            overstockCount = overstock,
            expiringSoonCount = expiringSoon,
            customerDebts = customerDebts,
            supplierDebts = supplierDebts,
            monthlySales = monthlySales,
            weeklySales = weeklyPoints,
            bestSelling = prods.asSequence().filter { it.soldCount > 0 }.sortedByDescending { it.soldCount }.take(5).toList()
        )
    }
}
