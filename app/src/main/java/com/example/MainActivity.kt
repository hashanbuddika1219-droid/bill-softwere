package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.camera.core.ExperimentalGetImage
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.signOutUser
import com.example.data.FirestoreProvider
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
import com.example.ui.screens.MoreRoute
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.PartiesScreen
import com.example.ui.screens.PosScreen
import com.example.ui.screens.ShopSetupScreen
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.BrandTealContainer
import com.example.ui.theme.SmartShopTheme
import com.example.ui.viewmodel.SmartShopViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import kotlinx.coroutines.launch

@ExperimentalGetImage
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            SmartShopTheme {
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
    val language by viewModel.language.collectAsStateWithLifecycle()
    val myShops by viewModel.myShops.collectAsStateWithLifecycle()
    val activeShop by viewModel.activeShop.collectAsStateWithLifecycle()
    val allShopsAdmin by viewModel.adminAllShops.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val movements by viewModel.stockMovements.collectAsStateWithLifecycle()
    val invoices by viewModel.invoices.collectAsStateWithLifecycle()
    val heldBills by viewModel.heldBills.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val ledgerEntries by viewModel.ledgerEntries.collectAsStateWithLifecycle()
    val staff by viewModel.staff.collectAsStateWithLifecycle()
    val shifts by viewModel.shifts.collectAsStateWithLifecycle()
    val openShift by viewModel.openShift.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val permissions by viewModel.permissions.collectAsStateWithLifecycle()
    val metrics by viewModel.dashboardMetrics.collectAsStateWithLifecycle()
    val cart by viewModel.cart.collectAsStateWithLifecycle()
    val unknownBarcode by viewModel.unknownBarcodePrompt.collectAsStateWithLifecycle()
    val scannedProduct by viewModel.scannedProductPrompt.collectAsStateWithLifecycle()
    val confirmScanMode by viewModel.confirmScanMode.collectAsStateWithLifecycle()
    val releaseConfig by viewModel.appReleaseConfig.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showShopPicker by remember { mutableStateOf(false) }
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Dash,1=POS,2=Inv,3=Parties,4=More
    var moreRoute by remember { mutableStateOf(MoreRoute.HUB) }
    var showScanner by remember { mutableStateOf(false) }
    var scannerCallback by remember { mutableStateOf<((String) -> Unit)?>(null) }
    var prefillInventoryBarcode by remember { mutableStateOf<String?>(null) }

    fun notify(msg: String) {
        scope.launch { snackbarHostState.showSnackbar(msg) }
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    CompositionLocalProvider(LocalAppStrings provides stringsFor(language)) {
        val strings = LocalAppStrings.current
        val shop = activeShop

        if (shop == null || showShopPicker) {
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
                onSignOut = onSignOut
            )
        } else {
            val navItems = listOf(
                Triple(strings.navDashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
                Triple(strings.navPos, Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale),
                Triple(strings.navInventory, Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
                Triple(strings.navParties, Icons.Filled.People, Icons.Outlined.People),
                Triple(strings.navMore, Icons.Filled.Menu, Icons.Outlined.Menu)
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            androidx.compose.foundation.layout.Column {
                                androidx.compose.material3.HorizontalDivider(color = com.example.ui.theme.BorderHairline)
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 0.dp,
                                    modifier = Modifier.navigationBarsPadding()
                                ) {
                                    navItems.forEachIndexed { idx, (label, filled, outlined) ->
                                        NavigationBarItem(
                                            selected = selectedTab == idx,
                                            onClick = {
                                                selectedTab = idx
                                                if (idx == 4) moreRoute = MoreRoute.HUB
                                            },
                                            icon = { Icon(if (selectedTab == idx) filled else outlined, contentDescription = label) },
                                            label = { Text(label, maxLines = 1) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = BrandTeal,
                                                selectedTextColor = BrandTeal,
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
                                        icon = { Icon(if (selectedTab == idx) filled else outlined, contentDescription = label) },
                                        label = { Text(label, maxLines = 1) }
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            when (selectedTab) {
                                0 -> DashboardScreen(
                                    shop = shop,
                                    metrics = metrics,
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
                                    onSwitchShop = { showShopPicker = true }
                                )

                                1 -> PosScreen(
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
                                    onSetCustomer = viewModel::setCartCustomer,
                                    onToggleWholesale = viewModel::toggleWholesalePricing,
                                    onHoldBill = viewModel::holdCurrentBill,
                                    onResumeBill = viewModel::resumeHeldBill,
                                    onDeleteHeldBill = viewModel::removeHeldBill,
                                    onClearCart = viewModel::clearCart,
                                    onCompleteSale = viewModel::completeSale,
                                    onOpenScanner = {
                                        scannerCallback = { code -> viewModel.handleBarcodeScanned(code) }
                                        showScanner = true
                                    },
                                    confirmScanMode = confirmScanMode,
                                    onToggleConfirmScanMode = viewModel::toggleConfirmScanMode,
                                    onNotify = ::notify
                                )

                                2 -> InventoryScreen(
                                    shop = shop,
                                    products = products,
                                    movements = movements,
                                    permissions = permissions,
                                    prefillNewBarcode = prefillInventoryBarcode,
                                    onConsumePrefillBarcode = { prefillInventoryBarcode = null },
                                    onSaveProduct = { id, name, bc, sku, cat, brand, cost, sell, ws, qty, minS, maxS, unit, var_, batch, expMs, sup, img ->
                                        viewModel.saveProduct(id, name, bc, sku, cat, brand, cost, sell, ws, qty, minS, maxS, unit, var_, batch, expMs, sup, img)
                                    },
                                    onDeleteProduct = viewModel::deleteProduct,
                                    onAdjustStock = viewModel::adjustStock,
                                    onOpenScannerForBarcode = { cb ->
                                        scannerCallback = cb
                                        showScanner = true
                                    },
                                    onNotify = ::notify
                                )

                                3 -> PartiesScreen(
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
                                    onNotify = ::notify
                                )

                                4 -> MoreScreen(
                                    currentRoute = moreRoute,
                                    onNavigate = { moreRoute = it },
                                    shop = shop,
                                    products = products,
                                    invoices = invoices,
                                    purchases = purchases,
                                    expenses = expenses,
                                    customers = customers,
                                    suppliers = suppliers,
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
                                    onAddExpense = viewModel::addExpense,
                                    onDeleteExpense = viewModel::deleteExpense,
                                    onSaveShopSettings = { viewModel.updateShopSettings(it) },
                                    onSaveStaff = viewModel::saveStaffMember,
                                    onOpenShift = viewModel::openShift,
                                    onCloseShift = viewModel::closeShift,
                                    onAdminUpdateSubscription = viewModel::adminUpdateSubscription,
                                    releaseConfig = releaseConfig,
                                    onPublishRelease = viewModel::adminPublishAppRelease,
                                    onCheckForUpdates = { viewModel.checkForAppUpdate() },
                                    onSwitchShop = { showShopPicker = true },
                                    onSignOut = onSignOut,
                                    onNotify = ::notify
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showScanner) {
            BarcodeScannerDialog(
                onDismiss = { showScanner = false },
                onBarcodeDetected = { code ->
                    scannerCallback?.invoke(code)
                },
                continuousMode = (selectedTab == 1),
                paused = (scannedProduct != null || unknownBarcode != null)
            )
        }

        scannedProduct?.let { prod ->
            ScannedProductConfirmDialog(
                product = prod,
                currency = activeShop?.currency ?: "LKR",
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
                        scannerCallback = { code -> viewModel.handleBarcodeScanned(code) }
                        showScanner = true
                    } else {
                        showScanner = false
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
                        prefillInventoryBarcode = code
                        selectedTab = 2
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
                        "Current: v${com.example.BuildConfig.VERSION_NAME}\n" +
                            "New: v${upd.latestVersionName}\n\n" +
                            upd.releaseNotes
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            com.example.update.AppUpdateChecker.openDownloadUrl(ctx, upd.downloadUrl)
                                .onFailure { notify(it.localizedMessage ?: "Could not open download link") }
                            viewModel.dismissAvailableUpdate()
                        },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp)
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
}
