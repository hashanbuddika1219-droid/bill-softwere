package com.example

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.camera.core.ExperimentalGetImage
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.FirestoreProvider
import com.example.data.Shop
import com.example.data.ShopPreferences
import com.example.data.SmartShopRepository
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.localization.stringsFor
import com.example.ui.components.BarcodeScannerDialog
import com.example.ui.components.ScannedProductConfirmDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.InventoryScreen
import com.example.ui.screens.LockScreenOverlay
import com.example.ui.screens.MoreRoute
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.PartiesScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.ShopSetupScreen
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.BrandTealContainer
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.SmartShopTheme
import com.example.ui.viewmodel.ShopsLoadState
import com.example.ui.viewmodel.SmartShopViewModel
import com.example.update.AppUpdateChecker
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

private val NAV_ICONS = listOf(
    Icons.Filled.Home to Icons.Outlined.Home,
    Icons.Filled.PointOfSale to Icons.Outlined.PointOfSale,
    Icons.Filled.Inventory2 to Icons.Outlined.Inventory2,
    Icons.Filled.People to Icons.Outlined.People,
    Icons.Filled.MoreHoriz to Icons.Outlined.MoreHoriz
)

@ExperimentalGetImage
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Clean white light default; dynamically flips if user enables Dark Mode in App Settings
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        )
        setContent {
            val prefs = remember { ShopPreferences(applicationContext) }
            val darkMode by prefs.darkModeFlow.collectAsStateWithLifecycle(initialValue = false)
            LaunchedEffect(darkMode) {
                if (darkMode) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    )
                }
            }
            SmartShopTheme(darkTheme = darkMode) {
                SmartShopRoot()
            }
        }
    }
}

@ExperimentalGetImage
@Composable
private fun SmartShopRoot() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember { ShopPreferences(context) }
    val localLanguage by prefs.languageFlow.collectAsStateWithLifecycle(initialValue = AppLanguage.ENGLISH)

    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    CompositionLocalProvider(LocalAppStrings provides stringsFor(localLanguage)) {
        val user = currentUser
        if (user == null) {
            AuthScreen(
                language = localLanguage,
                onLanguageChange = { lang -> scope.launch { prefs.setLanguage(lang) } },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        } else {
            val uid = user.uid
            key(uid) {
                val vm: SmartShopViewModel = viewModel(
                    key = uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY])
                            val db = FirestoreProvider.get(app)
                            SmartShopViewModel(
                                repository = SmartShopRepository(db),
                                preferences = ShopPreferences(app),
                                currentUserId = uid,
                                currentUserEmail = user.email ?: "",
                                currentUserName = user.displayName ?: user.email?.substringBefore("@") ?: "User"
                            )
                        }
                    }
                )
                AuthenticatedSmartShopApp(
                    viewModel = vm,
                    onSignOut = {
                        val cm = CredentialManager.create(context)
                        signOutUser(cm, scope) { currentUser = null }
                    }
                )
            }
        }
    }
}

@ExperimentalGetImage
@Composable
private fun AuthenticatedSmartShopApp(
    viewModel: SmartShopViewModel,
    onSignOut: () -> Unit
) {
    // Collect ONLY shell-level state here; each tab collects its own Firestore streams
    // so cart edits or background syncs never recompose the entire app shell.
    val language by viewModel.language.collectAsStateWithLifecycle()
    val shopsLoadState by viewModel.shopsLoadState.collectAsStateWithLifecycle()
    val activeShop by viewModel.activeShop.collectAsStateWithLifecycle()
    val isAppLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()
    val lockEnabled by viewModel.lockEnabled.collectAsStateWithLifecycle()
    val ownerPinHash by viewModel.ownerPinHash.collectAsStateWithLifecycle()
    val activeCashierName by viewModel.activeCashierName.collectAsStateWithLifecycle()
    val staff by viewModel.staff.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showShopPicker by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Dashboard,1=POS,2=Inventory,3=Customers,4=More
    var moreRoute by remember { mutableStateOf(MoreRoute.HUB) }
    var showScanner by remember { mutableStateOf(false) }
    var scannerCallback by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var prefillInventoryBarcode by remember { mutableStateOf<String?>(null) }
    var autoOpenAddProduct by remember { mutableStateOf(false) }
    var startupLockApplied by remember { mutableStateOf(false) }

    LaunchedEffect(lockEnabled, ownerPinHash) {
        if (!startupLockApplied && lockEnabled && ownerPinHash.isNotBlank()) {
            startupLockApplied = true
            viewModel.lockApp()
        }
    }

    val notify: (String) -> Unit = remember(scope, snackbarHostState) {
        { msg ->
            scope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                snackbarHostState.showSnackbar(msg)
            }
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.messages.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    CompositionLocalProvider(LocalAppStrings provides stringsFor(language)) {
        val strings = LocalAppStrings.current
        val navItems = remember(strings) {
            listOf(
                Triple(strings.navHome, NAV_ICONS[0].first, NAV_ICONS[0].second),
                Triple(strings.navSell, NAV_ICONS[1].first, NAV_ICONS[1].second),
                Triple(strings.navItems, NAV_ICONS[2].first, NAV_ICONS[2].second),
                Triple(strings.navCustomers, NAV_ICONS[3].first, NAV_ICONS[3].second),
                Triple(strings.navMore, NAV_ICONS[4].first, NAV_ICONS[4].second)
            )
        }
        val shop = activeShop

        if (shop == null && !showShopPicker && shopsLoadState is ShopsLoadState.Loading) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = BrandTeal)
                        Text(
                            text = "Loading your shop...",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = viewModel.currentUserEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = InkSecondary
                        )
                    }
                }
            }
        } else if (shop == null && !showShopPicker && shopsLoadState is ShopsLoadState.Error) {
            val err = (shopsLoadState as ShopsLoadState.Error).message
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Could not load your shop",
                            style = MaterialTheme.typography.headlineSmall
                        )
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(top = 8.dp)
                        ) {
                            OutlinedButton(onClick = onSignOut) {
                                Text(strings.signOut)
                            }
                            Button(
                                onClick = viewModel::retryLoadShops,
                                modifier = Modifier.testTag("retry_load_shops_button")
                            ) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }
        } else if (shop == null || showShopPicker) {
            val myShops by viewModel.myShops.collectAsStateWithLifecycle()
            ShopSetupScreen(
                shops = myShops,
                language = language,
                userEmail = viewModel.currentUserEmail,
                onLanguageChange = viewModel::setLanguage,
                onSelectShop = { id ->
                    viewModel.selectShop(id)
                    showShopPicker = false
                    selectedTab = 0
                    moreRoute = MoreRoute.HUB
                },
                onCreateShop = { name, type, addr, phone, cur ->
                    viewModel.registerShop(name, type, addr, phone, cur) { ok ->
                        if (ok) showShopPicker = false
                    }
                },
                onRefresh = viewModel::retryLoadShops,
                onSignOut = onSignOut
            )
        } else if (isAppLocked) {
            val hasAnyPin = ownerPinHash.isNotBlank() || staff.any { it.active && it.pinHash.isNotBlank() }
            LockScreenOverlay(
                shopName = shop.name,
                activeCashierName = activeCashierName.ifBlank { viewModel.currentUserName },
                hasAnyPinConfigured = hasAnyPin,
                onUnlockWithPin = viewModel::unlockOrSwitchWithPin,
                onBypassWhenUnconfigured = {
                    viewModel.unlockWhenNoPinConfigured()
                    selectedTab = 4
                    moreRoute = MoreRoute.SETTINGS
                },
                onSignOut = onSignOut
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing.only(
                        WindowInsetsSides.Top + WindowInsetsSides.Horizontal
                    ),
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            Column {
                                HorizontalDivider(color = BorderHairline)
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp
                                ) {
                                    navItems.forEachIndexed { idx, (label, filled, outlined) ->
                                        NavigationBarItem(
                                            selected = selectedTab == idx,
                                            alwaysShowLabel = true,
                                            onClick = {
                                                selectedTab = idx
                                                if (idx == 4) moreRoute = MoreRoute.HUB
                                            },
                                            icon = {
                                                Icon(
                                                    if (selectedTab == idx) filled else outlined,
                                                    contentDescription = label
                                                )
                                            },
                                            label = { Text(label, maxLines = 1, softWrap = false) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = BrandTeal,
                                                selectedTextColor = BrandTeal,
                                                unselectedIconColor = InkSecondary,
                                                unselectedTextColor = InkSecondary,
                                                indicatorColor = BrandTealContainer
                                            ),
                                            modifier = Modifier.testTag("nav_tab_$idx")
                                        )
                                    }
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .then(if (useRail) Modifier.statusBarsPadding() else Modifier)
                    ) {
                        if (useRail) {
                            NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                                navItems.forEachIndexed { idx, (label, filled, outlined) ->
                                    NavigationRailItem(
                                        selected = selectedTab == idx,
                                        onClick = {
                                            selectedTab = idx
                                            if (idx == 4) moreRoute = MoreRoute.HUB
                                        },
                                        icon = {
                                            Icon(
                                                if (selectedTab == idx) filled else outlined,
                                                contentDescription = label
                                            )
                                        },
                                        label = { Text(label, maxLines = 1) },
                                        colors = NavigationRailItemDefaults.colors(
                                            selectedIconColor = BrandTeal,
                                            selectedTextColor = BrandTeal,
                                            unselectedIconColor = InkSecondary,
                                            unselectedTextColor = InkSecondary,
                                            indicatorColor = BrandTealContainer
                                        )
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (selectedTab) {
                                0 -> HomeTabHost(
                                    viewModel = viewModel,
                                    shop = shop,
                                    onOpenPos = { selectedTab = 1 },
                                    onOpenScanner = {
                                        selectedTab = 1
                                        scannerCallback = { code -> viewModel.handleBarcodeScanned(code) }
                                        showScanner = true
                                    },
                                    onOpenInventory = { selectedTab = 2 },
                                    onOpenExpenses = {
                                        selectedTab = 4
                                        moreRoute = MoreRoute.EXPENSES
                                    },
                                    onOpenReports = {
                                        selectedTab = 4
                                        moreRoute = MoreRoute.REPORTS
                                    },
                                    onOpenShifts = {
                                        selectedTab = 4
                                        moreRoute = MoreRoute.SHIFTS
                                    },
                                    onOpenPrinter = {
                                        selectedTab = 4
                                        moreRoute = MoreRoute.PRINTER
                                    },
                                    onOpenSettings = {
                                        selectedTab = 4
                                        moreRoute = MoreRoute.SETTINGS
                                    },
                                    onSwitchShop = { showShopPicker = true },
                                    onNotify = notify
                                )

                                1 -> SellTabHost(
                                    viewModel = viewModel,
                                    shop = shop,
                                    onOpenScanner = {
                                        scannerCallback = { code -> viewModel.handleBarcodeScanned(code) }
                                        showScanner = true
                                    },
                                    onNotify = notify
                                )

                                2 -> ItemsTabHost(
                                    viewModel = viewModel,
                                    shop = shop,
                                    prefillBarcode = prefillInventoryBarcode,
                                    onConsumePrefillBarcode = { prefillInventoryBarcode = null },
                                    autoOpenAddProduct = autoOpenAddProduct,
                                    onConsumeAutoOpenAdd = { autoOpenAddProduct = false },
                                    onOpenScannerForBarcode = { cb ->
                                        scannerCallback = cb
                                        showScanner = true
                                    },
                                    onNotify = notify
                                )

                                3 -> CustomersTabHost(
                                    viewModel = viewModel,
                                    shop = shop,
                                    onNotify = notify
                                )

                                4 -> MoreTabHost(
                                    viewModel = viewModel,
                                    shop = shop,
                                    currentRoute = moreRoute,
                                    onNavigate = { moreRoute = it },
                                    language = language,
                                    onOpenAddItem = {
                                        autoOpenAddProduct = true
                                        selectedTab = 2
                                    },
                                    onOpenPosAfterExchange = {
                                        moreRoute = MoreRoute.HUB
                                        selectedTab = 1
                                    },
                                    onSwitchShop = { showShopPicker = true },
                                    onSignOut = onSignOut,
                                    onNotify = notify
                                )
                            }
                        }
                    }
                }
            }
        }

        // Scoped dialog/overlay host so scanner & barcode prompts never recompose tabs
        ScannerAndPromptsHost(
            viewModel = viewModel,
            activeShopCurrency = activeShop?.currency ?: "LKR",
            showScanner = showScanner,
            continuousMode = (selectedTab == 1),
            onDismissScanner = { showScanner = false },
            onBarcodeDetected = { code -> scannerCallback?.invoke(code) },
            onScanNext = {
                scannerCallback = { code -> viewModel.handleBarcodeScanned(code) }
                showScanner = true
            },
            onCreateProductForBarcode = { code ->
                prefillInventoryBarcode = code
                selectedTab = 2
            },
            onNotify = notify
        )
    }
}

@Composable
private fun HomeTabHost(
    viewModel: SmartShopViewModel,
    shop: Shop,
    onOpenPos: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenShifts: () -> Unit,
    onOpenPrinter: () -> Unit,
    onOpenSettings: () -> Unit,
    onSwitchShop: () -> Unit,
    onNotify: (String) -> Unit
) {
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val openShift by viewModel.openShift.collectAsStateWithLifecycle()
    val receiptShared by viewModel.receiptShared.collectAsStateWithLifecycle()
    val hideGetStarted by viewModel.hideGetStarted.collectAsStateWithLifecycle()

    DashboardScreen(
        shop = shop,
        metrics = metrics,
        openShift = openShift,
        receiptShared = receiptShared,
        hideGetStarted = hideGetStarted,
        onHideGetStarted = viewModel::setHideGetStarted,
        onOpenPos = onOpenPos,
        onOpenScanner = onOpenScanner,
        onOpenInventory = onOpenInventory,
        onOpenExpenses = onOpenExpenses,
        onOpenReports = onOpenReports,
        onOpenShifts = onOpenShifts,
        onOpenPrinter = onOpenPrinter,
        onOpenSettings = onOpenSettings,
        onSwitchShop = onSwitchShop,
        onNotify = onNotify
    )
}

@Composable
private fun SellTabHost(
    viewModel: SmartShopViewModel,
    shop: Shop,
    onOpenScanner: () -> Unit,
    onNotify: (String) -> Unit
) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val heldBills by viewModel.heldBills.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val confirmScanMode by viewModel.confirmScanMode.collectAsStateWithLifecycle()
    val posGridMode by viewModel.posGridMode.collectAsStateWithLifecycle()
    val isCheckingOut by viewModel.isCheckingOut.collectAsStateWithLifecycle()

    PosScreen(
        shop = shop,
        products = products,
        customers = customers,
        heldBills = heldBills,
        cart = cart,
        permissions = permissions,
        onAddProduct = viewModel::addProductToCart,
        onAddProductWithOptions = viewModel::addProductToCartWithOptions,
        onAddManualItem = viewModel::addManualCartItem,
        onBarcodeEntered = viewModel::handleBarcodeScanned,
        onUpdateLineQty = viewModel::updateCartLineQty,
        onUpdateLineDiscountPrice = viewModel::updateCartLineDiscountAndPrice,
        onUpdateLine = viewModel::updateCartLine,
        onSetBillDiscount = viewModel::setBillDiscount,
        onSetBillDiscountWithMode = viewModel::setBillDiscountWithMode,
        onSetCustomer = viewModel::setCartCustomer,
        onToggleWholesale = viewModel::toggleWholesalePricing,
        onHoldBill = viewModel::holdCurrentBill,
        onResumeBill = viewModel::resumeHeldBill,
        onDeleteHeldBill = viewModel::removeHeldBill,
        onClearCart = viewModel::clearCart,
        onCompleteSale = viewModel::completeSale,
        onOpenScanner = onOpenScanner,
        confirmScanMode = confirmScanMode,
        onToggleConfirmScanMode = viewModel::toggleConfirmScanMode,
        nextBillNumber = (shop.lastBillNumber + 1L).toInt().coerceAtLeast(1),
        isGridMode = posGridMode,
        onToggleGridMode = { viewModel.setPosGridMode(!posGridMode) },
        isCheckingOut = isCheckingOut,
        onReceiptShared = viewModel::markReceiptShared,
        onNotify = onNotify
    )
}

@Composable
private fun ItemsTabHost(
    viewModel: SmartShopViewModel,
    shop: Shop,
    prefillBarcode: String?,
    onConsumePrefillBarcode: () -> Unit,
    autoOpenAddProduct: Boolean,
    onConsumeAutoOpenAdd: () -> Unit,
    onOpenScannerForBarcode: ((String) -> Unit) -> Unit,
    onNotify: (String) -> Unit
) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    val movements by viewModel.stockMovements.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()

    InventoryScreen(
        shop = shop,
        products = products,
        movements = movements,
        permissions = permissions,
        prefillNewBarcode = prefillBarcode,
        onConsumePrefillBarcode = onConsumePrefillBarcode,
        onSaveProduct = { id, name, bc, sku, cat, brand, cost, sell, ws, qty, minS, maxS, unit, var_, batch, expMs, sup, img ->
            viewModel.saveProduct(id, name, bc, sku, cat, brand, cost, sell, ws, qty, minS, maxS, unit, var_, batch, expMs, sup, img)
        },
        onDeleteProduct = viewModel::deleteProduct,
        onAdjustStock = viewModel::adjustStock,
        onOpenScannerForBarcode = onOpenScannerForBarcode,
        onNotify = onNotify,
        autoOpenAddProduct = autoOpenAddProduct,
        onConsumeAutoOpenAdd = onConsumeAutoOpenAdd,
        onBulkImportCsv = viewModel::bulkImportCsvProducts
    )
}

@Composable
private fun CustomersTabHost(
    viewModel: SmartShopViewModel,
    shop: Shop,
    onNotify: (String) -> Unit
) {
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val ledgerEntries by viewModel.ledgerEntries.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()

    PartiesScreen(
        shop = shop,
        customers = customers,
        suppliers = suppliers,
        purchases = purchases,
        products = products,
        ledgerEntries = ledgerEntries,
        isOwner = permissions.isOwner,
        onSaveCustomer = viewModel::saveCustomer,
        onDeleteCustomer = viewModel::deleteCustomer,
        onPayCustomerDebt = viewModel::payCustomerDebt,
        onSaveSupplier = viewModel::saveSupplier,
        onDeleteSupplier = viewModel::deleteSupplier,
        onPaySupplierDebt = viewModel::paySupplierDebt,
        onConfirmPurchase = viewModel::confirmPurchase,
        onPayPurchaseBalance = viewModel::payPurchaseBalance,
        onReturnPurchase = viewModel::returnPurchase,
        onNotify = onNotify,
        initialTab = 0,
        onBack = null
    )
}

@Composable
private fun MoreTabHost(
    viewModel: SmartShopViewModel,
    shop: Shop,
    currentRoute: MoreRoute,
    onNavigate: (MoreRoute) -> Unit,
    language: AppLanguage,
    onOpenAddItem: () -> Unit,
    onOpenPosAfterExchange: () -> Unit,
    onSwitchShop: () -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit
) {
    val products by viewModel.products.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val ledgerEntries by viewModel.ledgerEntries.collectAsStateWithLifecycle()
    val staff by viewModel.staff.collectAsStateWithLifecycle()
    val shifts by viewModel.shifts.collectAsStateWithLifecycle()
    val openShift by viewModel.openShift.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val allShopsAdmin by viewModel.adminAllShops.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val releaseConfig by viewModel.appReleaseConfig.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val dailySummaryEnabled by viewModel.dailySummaryEnabled.collectAsStateWithLifecycle()
    val darkMode by viewModel.darkMode.collectAsStateWithLifecycle()
    val lockEnabled by viewModel.lockEnabled.collectAsStateWithLifecycle()
    val ownerPinHash by viewModel.ownerPinHash.collectAsStateWithLifecycle()
    val activeCashierName by viewModel.activeCashierName.collectAsStateWithLifecycle()
    val lastSyncedAtMillis by viewModel.lastSyncedAtMillis.collectAsStateWithLifecycle()
    val drawerEntries by viewModel.cashDrawerEntries.collectAsStateWithLifecycle()
    val branches by viewModel.branches.collectAsStateWithLifecycle()
    val activeBranch by viewModel.activeBranch.collectAsStateWithLifecycle()
    val stockTransfers by viewModel.stockTransfers.collectAsStateWithLifecycle()
    val batches by viewModel.batches.collectAsStateWithLifecycle()

    MoreScreen(
        currentRoute = currentRoute,
        onNavigate = onNavigate,
        shop = shop,
        products = products,
        invoices = invoices,
        purchases = purchases,
        expenses = expenses,
        customers = customers,
        suppliers = suppliers,
        ledgerEntries = ledgerEntries,
        staff = staff,
        shifts = shifts,
        openShift = openShift,
        auditLogs = auditLogs,
        allShopsForAdmin = allShopsAdmin,
        permissions = permissions,
        isSuperAdmin = viewModel.isSuperAdmin,
        language = language,
        onLanguageChange = viewModel::setLanguage,
        onReturnOrCancel = viewModel::returnOrCancelInvoice,
        onReturnInvoiceItems = viewModel::returnInvoiceItems,
        onExchangeInvoiceItems = { inv, qtys, reason ->
            viewModel.startExchangeFromInvoice(inv, qtys, reason)
            onOpenPosAfterExchange()
        },
        onAddExpense = viewModel::addExpense,
        onDeleteExpense = viewModel::deleteExpense,
        onSaveCustomer = viewModel::saveCustomer,
        onDeleteCustomer = viewModel::deleteCustomer,
        onPayCustomerDebt = viewModel::payCustomerDebt,
        onSaveSupplier = viewModel::saveSupplier,
        onDeleteSupplier = viewModel::deleteSupplier,
        onPaySupplierDebt = viewModel::paySupplierDebt,
        onConfirmPurchase = viewModel::confirmPurchase,
        onPayPurchaseBalance = viewModel::payPurchaseBalance,
        onReturnPurchase = viewModel::returnPurchase,
        onSaveShopSettings = { viewModel.updateShopSettings(it) },
        onSaveStaff = { id, name, email, uid, role, p1, p2, p3, p4, p5, p6 ->
            viewModel.saveStaffMember(id, name, email, uid, role, p1, p2, p3, p4, p5, p6)
        },
        onSaveStaffExtended = viewModel::saveStaffMember,
        onOpenShift = viewModel::openShift,
        onCloseShift = viewModel::closeShift,
        drawerEntries = drawerEntries,
        onRecordDrawerEntry = viewModel::recordCashDrawerEntry,
        branches = branches,
        activeBranch = activeBranch,
        stockTransfers = stockTransfers,
        batches = batches,
        onSelectBranch = viewModel::selectBranch,
        onSaveBranch = viewModel::saveBranch,
        onDeleteBranch = viewModel::deleteBranch,
        onRecordTransfer = viewModel::recordStockTransfer,
        onSaveBatch = viewModel::saveProductBatch,
        onDeleteBatch = viewModel::deleteProductBatch,
        onAdminUpdateSubscription = viewModel::adminUpdateSubscription,
        releaseConfig = releaseConfig,
        onPublishRelease = viewModel::adminPublishAppRelease,
        onCheckForUpdates = { viewModel.checkForAppUpdate() },
        onAdjustStock = viewModel::adjustStock,
        onOpenAddItem = onOpenAddItem,
        metrics = metrics,
        dailySummaryEnabled = dailySummaryEnabled,
        onToggleDailySummary = viewModel::setDailySummaryEnabled,
        darkModeEnabled = darkMode,
        onToggleDarkMode = viewModel::setDarkMode,
        lockEnabled = lockEnabled,
        onToggleLockEnabled = viewModel::setLockEnabled,
        hasOwnerPin = ownerPinHash.isNotBlank(),
        onSetOwnerPin = viewModel::setOwnerPin,
        onLockNow = viewModel::lockApp,
        activeCashierName = activeCashierName,
        lastSyncedAtMillis = lastSyncedAtMillis,
        onRestoreBackup = viewModel::restoreFromBackup,
        onSwitchShop = onSwitchShop,
        onSignOut = onSignOut,
        onNotify = onNotify
    )
}

@ExperimentalGetImage
@Composable
private fun ScannerAndPromptsHost(
    viewModel: SmartShopViewModel,
    activeShopCurrency: String,
    showScanner: Boolean,
    continuousMode: Boolean,
    onDismissScanner: () -> Unit,
    onBarcodeDetected: (String) -> Unit,
    onScanNext: () -> Unit,
    onCreateProductForBarcode: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val scannedProduct by viewModel.scannedProductPrompt.collectAsStateWithLifecycle()
    val unknownBarcode by viewModel.unknownBarcodePrompt.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()

    if (showScanner) {
        BarcodeScannerDialog(
            onDismiss = onDismissScanner,
            onBarcodeDetected = onBarcodeDetected,
            continuousMode = continuousMode,
            paused = (scannedProduct != null || unknownBarcode != null)
        )
    }

    scannedProduct?.let { prod ->
        val cart by viewModel.cart.collectAsStateWithLifecycle()
        val permissions by viewModel.permissions.collectAsStateWithLifecycle()
        ScannedProductConfirmDialog(
            product = prod,
            currency = activeShopCurrency,
            useWholesalePrice = cart.useWholesalePrice,
            canOverridePrice = permissions.canOverridePrice,
            showScanNext = true,
            onCancel = { viewModel.clearScannedProductPrompt() },
            onAdd = { qty, disc, priceOverride, scanNext ->
                viewModel.addProductToCartWithOptions(
                    product = prod,
                    qtyToAdd = qty,
                    discountAmount = disc,
                    unitPriceOverride = priceOverride
                )
                viewModel.clearScannedProductPrompt()
                if (scanNext) {
                    onScanNext()
                } else {
                    onDismissScanner()
                }
            }
        )
    }

    unknownBarcode?.let { code ->
        AlertDialog(
            onDismissRequest = { viewModel.clearUnknownBarcodePrompt() },
            title = { Text(strings.unknownBarcodeTitle) },
            text = { Text("${strings.unknownBarcodeMessage}\n\nBarcode: $code") },
            confirmButton = {
                Button(onClick = {
                    viewModel.clearUnknownBarcodePrompt()
                    onCreateProductForBarcode(code)
                }) { Text(strings.createNow) }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.clearUnknownBarcodePrompt() }) {
                    Text(strings.cancel)
                }
            }
        )
    }

    availableUpdate?.let { upd ->
        val ctx = LocalContext.current
        AlertDialog(
            onDismissRequest = { viewModel.dismissAvailableUpdate() },
            title = { Text("Update Available (v${upd.latestVersionName})") },
            text = {
                Text(
                    "Current: v${BuildConfig.VERSION_NAME}\n" +
                        "New: v${upd.latestVersionName}\n\n" +
                        upd.releaseNotes
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        AppUpdateChecker.openDownloadUrl(ctx, upd.downloadUrl)
                            .onFailure { onNotify(it.localizedMessage ?: "Could not open download link") }
                        viewModel.dismissAvailableUpdate()
                    },
                    shape = RoundedCornerShape(999.dp)
                ) { Text("Download Update") }
            },
            dismissButton = {
                TextButton(onClick = { viewModel.dismissAvailableUpdate() }) {
                    Text("Later")
                }
            }
        )
    }
}
