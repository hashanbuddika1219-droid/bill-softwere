package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items as gridItems
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import com.example.data.BillLineItem
import com.example.data.Customer
import com.example.data.HeldBill
import com.example.data.Invoice
import com.example.data.PaymentMethod
import com.example.data.PrinterType
import com.example.data.Product
import com.example.data.Shop
import com.example.export.ReportExporter
import com.example.hardware.EscPosPrinter
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.components.CleanPillChip
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.components.formatMoney
import com.example.ui.components.formatQty
import com.example.ui.theme.ActionGreen
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.BrandTealContainer
import com.example.ui.theme.HeroBlueTrack
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusSuccessBg
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.CartState
import com.example.ui.viewmodel.StaffPermissions
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PosScreen(
    shop: Shop,
    products: List<Product>,
    customers: List<Customer>,
    heldBills: List<HeldBill>,
    cart: CartState,
    permissions: StaffPermissions,
    onAddProduct: (Product) -> Unit,
    onAddProductWithOptions: (Product, Double, Double, Double?) -> Unit = { p, _, _, _ -> onAddProduct(p) },
    onAddManualItem: (String, Double, Double, String) -> Unit,
    onBarcodeEntered: (String) -> Unit,
    onUpdateLineQty: (Int, Double) -> Unit,
    onUpdateLineDiscountPrice: (Int, Double, Double) -> Unit,
    onUpdateLine: (Int, Double, Double, Double) -> Unit = { i, _, p, d -> onUpdateLineDiscountPrice(i, p, d) },
    onSetBillDiscount: (Double) -> Unit,
    onSetBillDiscountWithMode: (Double, Boolean) -> Unit = { v, _ -> onSetBillDiscount(v) },
    onSetCustomer: (Customer?) -> Unit,
    onToggleWholesale: () -> Unit,
    onHoldBill: (String) -> Unit,
    onResumeBill: (HeldBill) -> Unit,
    onDeleteHeldBill: (String) -> Unit,
    onClearCart: () -> Unit,
    onCompleteSale: (PaymentMethod, Double, Double, Double, String, (Invoice) -> Unit) -> Unit,
    onOpenScanner: () -> Unit,
    confirmScanMode: Boolean = true,
    onToggleConfirmScanMode: () -> Unit = {},
    nextBillNumber: Int = 1,
    isGridMode: Boolean = true,
    onToggleGridMode: () -> Unit = {},
    isCheckingOut: Boolean = false,
    onReceiptShared: () -> Unit = {},
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cur = shop.currency
    val effectiveTaxRate = shop.effectiveTaxRate

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showCartSheet by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var showQuickSaleDialog by remember { mutableStateOf(false) }
    var showHeldDialog by remember { mutableStateOf(false) }
    var editingLineIndex by remember { mutableIntStateOf(-1) }
    var completedInvoice by remember { mutableStateOf<Invoice?>(null) }
    var pickingProduct by remember { mutableStateOf<Product?>(null) }

    val categories = remember(products) {
        listOf("All") + products.map { it.category }.distinct().sorted()
    }
    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        val q = searchQuery.trim()
        products.filter { p ->
            val catOk = selectedCategory == "All" || p.category == selectedCategory
            val qOk = q.isEmpty() || p.name.contains(q, true) || p.barcode.contains(q, true) || p.sku.contains(q, true)
            catOk && qOk
        }
    }

    val cartQtyByProductId = remember(cart.items) {
        buildMap(cart.items.size) {
            for (line in cart.items) {
                if (line.productId.isNotEmpty()) {
                    put(line.productId, (get(line.productId) ?: 0.0) + line.qty)
                }
            }
        }
    }

    val grandTotal = cart.grandTotal(shop.taxRate)
    val lineItemCount = cart.items.size

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bill #N Header + Search + Barcode Scan bar
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Bill #$nextBillNumber",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showManualDialog = true },
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("pos_add_item_button")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Item", maxLines = 1)
                            }
                            IconButton(
                                onClick = onToggleGridMode,
                                modifier = Modifier.testTag("pos_toggle_view_mode_button")
                            ) {
                                Icon(
                                    imageVector = if (isGridMode) Icons.Default.ViewAgenda else Icons.Default.GridView,
                                    contentDescription = if (isGridMode) "Switch to list view" else "Switch to grid view",
                                    tint = BrandTeal
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(strings.searchBarcodeHint, maxLines = 1) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            trailingIcon = if (searchQuery.isNotEmpty()) {
                                {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear search")
                                    }
                                }
                            } else null,
                            singleLine = true,
                            shape = RoundedCornerShape(999.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                val exact = products.firstOrNull {
                                    it.barcode.equals(searchQuery.trim(), true) || it.sku.equals(searchQuery.trim(), true)
                                }
                                if (exact != null) {
                                    if (com.example.ui.components.UnitUtils.isWeightOrVolumeOrLength(exact.unit) || confirmScanMode) {
                                        pickingProduct = exact
                                    } else {
                                        onAddProduct(exact)
                                    }
                                    searchQuery = ""
                                } else if (searchQuery.trim().all { it.isDigit() } && searchQuery.trim().length >= 6) {
                                    onBarcodeEntered(searchQuery.trim())
                                    searchQuery = ""
                                }
                            }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("pos_search_input")
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            onClick = onOpenScanner,
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("pos_scan_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    Icons.Default.QrCodeScanner,
                                    contentDescription = strings.scanBarcode,
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!isGridMode) {
                            item(key = "chip_quick_sale") {
                                CleanPillChip(
                                    label = "Quick Sale",
                                    selected = false,
                                    onClick = { showQuickSaleDialog = true },
                                    modifier = Modifier.testTag("pos_quick_sale_chip")
                                )
                            }
                        }
                        item(key = "chip_scan_mode") {
                            CleanPillChip(
                                label = if (confirmScanMode) "Ask Qty" else "Tap +1",
                                selected = confirmScanMode,
                                onClick = onToggleConfirmScanMode,
                                modifier = Modifier.testTag("pos_scan_mode_chip")
                            )
                        }
                        item(key = "chip_pricing") {
                            CleanPillChip(
                                label = if (cart.useWholesalePrice) "Wholesale" else "Retail",
                                selected = cart.useWholesalePrice,
                                onClick = onToggleWholesale
                            )
                        }
                        item(key = "chip_held") {
                            CleanPillChip(
                                label = "Held (${heldBills.size})",
                                selected = heldBills.isNotEmpty(),
                                onClick = { showHeldDialog = true }
                            )
                        }
                        items(categories, key = { "cat_$it" }) { cat ->
                            CleanPillChip(
                                label = cat,
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat }
                            )
                        }
                    }
                }
            }
            HorizontalDivider(color = BorderHairline)

            // Instant zero-lag Grid / List Product Picker with Quick Sale tile
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (isGridMode) {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(2),
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentPadding = PaddingValues(
                            start = 12.dp,
                            end = 12.dp,
                            top = 10.dp,
                            bottom = 104.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        item(key = "quick_sale_tile", contentType = "quick_sale") {
                            QuickSaleGridTile(onClick = { showQuickSaleDialog = true })
                        }
                        gridItems(filteredProducts, key = { it.id }, contentType = { "product_grid" }) { product ->
                            val activePrice = if (cart.useWholesalePrice && product.wholesalePrice > 0.0) {
                                product.wholesalePrice
                            } else product.sellingPrice
                            val inCartQty = cartQtyByProductId[product.id] ?: 0.0
                            PosProductGridCard(
                                product = product,
                                price = activePrice,
                                currency = cur,
                                inCartQty = inCartQty,
                                onClick = {
                                    if (com.example.ui.components.UnitUtils.isWeightOrVolumeOrLength(product.unit)) {
                                        pickingProduct = product
                                    } else {
                                        onAddProduct(product)
                                    }
                                }
                            )
                        }
                    }
                } else if (filteredProducts.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Default.ShoppingCart,
                        title = strings.noData,
                        subtitle = "Add products in Inventory or tap Quick Sale to start billing.",
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.surface),
                        contentPadding = PaddingValues(bottom = 104.dp)
                    ) {
                        items(filteredProducts, key = { it.id }, contentType = { "product_list" }) { product ->
                            val activePrice = if (cart.useWholesalePrice && product.wholesalePrice > 0.0) {
                                product.wholesalePrice
                            } else product.sellingPrice
                            val inCartQty = cartQtyByProductId[product.id] ?: 0.0
                            val stockColor = when {
                                product.stockQty <= 0 -> StatusDanger
                                product.stockQty <= product.minStock -> StatusWarning
                                else -> InkSecondary
                            }
                            Surface(
                                onClick = {
                                    if (com.example.ui.components.UnitUtils.isWeightOrVolumeOrLength(product.unit)) {
                                        pickingProduct = product
                                    } else {
                                        onAddProduct(product)
                                    }
                                },
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pos_product_${product.id}")
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        val cleanUnit = com.example.ui.components.UnitUtils.normalizeUnit(product.unit)
                                        val isMeasured = com.example.ui.components.UnitUtils.isWeightOrVolumeOrLength(cleanUnit)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = product.name,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Normal),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(4.dp))
                                            Text(
                                                text = "${formatMoney(activePrice, cur)} / $cleanUnit",
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontFeatureSettings = "tnum",
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (product.barcode.isNotBlank() || inCartQty > 0) {
                                                Spacer(Modifier.height(4.dp))
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    if (product.barcode.isNotBlank()) {
                                                        Text(
                                                            product.barcode,
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = InkTertiary
                                                        )
                                                    }
                                                    if (inCartQty > 0) {
                                                        StatusPill(
                                                            text = "In bill • ${formatQty(inCartQty)} $cleanUnit",
                                                            textColor = BrandTeal,
                                                            backgroundColor = BrandTealContainer
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = if (isMeasured) "Select $cleanUnit" else "+ Add",
                                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                                color = BrandTeal
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = "${formatQty(product.stockQty)} $cleanUnit",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                                color = stockColor
                                            )
                                        }
                                    }
                                    HorizontalDivider(
                                        color = BorderHairline,
                                        modifier = Modifier.padding(horizontal = 16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky Bottom Checkout Bar (calm muted hint when empty, vivid green CTA when active!)
        val hasCartItems = cart.items.isNotEmpty()
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(16.dp),
            color = if (hasCartItems) ActionGreen else MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, if (hasCartItems) ActionGreen else BorderHairline),
            onClick = { showCartSheet = true }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp)
                    .testTag("pos_open_cart_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                    Icon(
                        imageVector = Icons.Default.ShoppingCart,
                        contentDescription = null,
                        tint = if (hasCartItems) Color.White else InkSecondary
                    )
                    Spacer(Modifier.width(10.dp))
                    if (hasCartItems) {
                        Column {
                            Text(
                                text = "$lineItemCount ${if (lineItemCount == 1) "item" else "items"} in bill" +
                                    if (cart.exchangeCreditAmount > 0.0) " • Exch -${formatMoney(cart.exchangeCreditAmount, cur)}" else "",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = Color.White.copy(alpha = 0.9f)
                            )
                            Text(
                                text = formatMoney(grandTotal, cur),
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFeatureSettings = "tnum",
                                    fontWeight = FontWeight.ExtraBold
                                ),
                                color = Color.White
                            )
                        }
                    } else {
                        Text(
                            text = "Tap any item or scan barcode to start",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (hasCartItems) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White
                    ) {
                        Text(
                            text = "${strings.checkout} →",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = com.example.ui.theme.ActionGreenDark,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    // Unified, Crystal-Clear Cart + Checkout Sheet (single step — no confusing dialog bounce)
    if (showCartSheet) {
        UnifiedBillingSheet(
            nextBillNumber = nextBillNumber,
            currency = cur,
            shopTaxRate = effectiveTaxRate,
            defaultPaymentMethod = PaymentMethod.safeValueOf(shop.defaultPaymentMethod),
            canApplyDiscount = permissions.canApplyDiscount,
            isCheckingOut = isCheckingOut,
            cart = cart,
            customers = customers,
            heldBillCount = heldBills.size,
            onDismiss = { showCartSheet = false },
            onHoldBill = {
                onHoldBill("Bill ${heldBills.size + 1}")
                showCartSheet = false
            },
            onClearCart = onClearCart,
            onSetCustomer = onSetCustomer,
            onSetBillDiscount = onSetBillDiscount,
            onSetBillDiscountWithMode = onSetBillDiscountWithMode,
            onUpdateLineQty = onUpdateLineQty,
            onEditLine = { idx -> editingLineIndex = idx },
            onCompleteSale = { method, cash, card, bank, notes ->
                showCartSheet = false
                onCompleteSale(method, cash, card, bank, notes) { inv ->
                    completedInvoice = inv
                    if (shop.autoPrint && PrinterType.safeValueOf(shop.printerType) != PrinterType.NONE) {
                        scope.launch {
                            val logo = com.example.hardware.LocalMediaHelper.loadShopLogoBitmap(context, shop.id)
                            val bytes = EscPosPrinter.buildInvoiceBytes(shop, inv, cart.selectedCustomer?.let { it.outstandingBalance + inv.creditAmount }, logo)
                            EscPosPrinter.sendRawBytes(
                                context,
                                PrinterType.safeValueOf(shop.printerType),
                                shop.printerAddress,
                                shop.printerPort.toInt(),
                                bytes
                            ).onSuccess { onNotify("Printed ${inv.invoiceNumber}") }
                                .onFailure { onNotify(it.localizedMessage ?: "Print error") }
                        }
                    }
                }
            }
        )
    }

    // Unit-aware Qty/Discount Picker when tapping kg/g/L/ml/m product in POS list
    pickingProduct?.let { prod ->
        com.example.ui.components.ScannedProductConfirmDialog(
            product = prod,
            currency = cur,
            useWholesalePrice = cart.useWholesalePrice,
            canOverridePrice = permissions.canOverridePrice,
            showScanNext = false,
            badgeLabel = "Select Qty",
            onCancel = { pickingProduct = null },
            onAdd = { qty, disc, priceOverride, _ ->
                onAddProductWithOptions(prod, qty, disc, priceOverride)
                pickingProduct = null
            }
        )
    }

    // Edit Line Qty/Price/Discount Dialog (Price override gated by RBAC permission)
    if (editingLineIndex in cart.items.indices) {
        val line = cart.items[editingLineIndex]
        EditCartLineDialog(
            line = line,
            currency = cur,
            canOverridePrice = permissions.canOverridePrice,
            onDismiss = { editingLineIndex = -1 },
            onSave = { qty, price, disc ->
                onUpdateLine(editingLineIndex, qty, price, disc)
                editingLineIndex = -1
            }
        )
    }

    // Quick Sale (type a price) Dialog
    if (showQuickSaleDialog) {
        QuickSaleDialog(
            currency = cur,
            onDismiss = { showQuickSaleDialog = false },
            onAdd = { label, price ->
                onAddManualItem(label, price, 1.0, "pcs")
                showQuickSaleDialog = false
            }
        )
    }

    // Manual Item Entry Dialog
    if (showManualDialog) {
        var name by remember { mutableStateOf("") }
        var price by remember { mutableStateOf("") }
        var qty by remember { mutableStateOf("1") }
        var unit by remember { mutableStateOf("pcs") }
        val quickPresets = remember(unit) { com.example.ui.components.UnitUtils.quickQtyPresetsForUnit(unit) }
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text("Add Manual Item") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.productName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    Text(strings.unit, style = MaterialTheme.typography.labelLarge, color = InkSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(com.example.ui.components.UnitUtils.STANDARD_UNITS) { u ->
                            CleanPillChip(
                                label = u,
                                selected = unit.equals(u, ignoreCase = true),
                                onClick = { unit = u }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = price,
                        onValueChange = { price = it },
                        label = { Text("${strings.sellingPrice} ($cur / $unit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = qty,
                        onValueChange = { qty = it },
                        label = { Text("Qty ($unit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(quickPresets) { (lbl, value) ->
                            CleanPillChip(
                                label = lbl,
                                selected = kotlin.math.abs((qty.toDoubleOrNull() ?: -1.0) - value) < 0.0005,
                                onClick = { qty = com.example.ui.components.UnitUtils.formatQtyPlain(value) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onAddManualItem(name, price.toDoubleOrNull() ?: 0.0, qty.toDoubleOrNull() ?: 1.0, unit)
                        showManualDialog = false
                    },
                    enabled = name.isNotBlank() && (qty.toDoubleOrNull() ?: 0.0) > 0.0
                ) { Text(strings.add) }
            },
            dismissButton = { TextButton(onClick = { showManualDialog = false }) { Text(strings.cancel) } }
        )
    }

    // Held Bills Dialog
    if (showHeldDialog) {
        AlertDialog(
            onDismissRequest = { showHeldDialog = false },
            title = { Text(strings.heldBills) },
            text = {
                if (heldBills.isEmpty()) {
                    Text(strings.noData, color = InkSecondary)
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        heldBills.forEach { bill ->
                            CleanCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(bill.label, style = MaterialTheme.typography.titleSmall)
                                        Text(formatMoney(bill.estimatedTotal, cur), style = MaterialTheme.typography.labelMedium, color = BrandTeal)
                                    }
                                    TextButton(onClick = {
                                        onResumeBill(bill)
                                        showHeldDialog = false
                                    }) { Text(strings.resume) }
                                    IconButton(onClick = { onDeleteHeldBill(bill.id) }) {
                                        Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = StatusDanger)
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showHeldDialog = false }) { Text(strings.close) } }
        )
    }



    // Sale Complete Receipt Dialog
    completedInvoice?.let { inv ->
        val matchedCustomer = customers.firstOrNull { it.id == inv.customerId }
        val custBal = matchedCustomer?.outstandingBalance
        val logoBitmap = remember(shop.id, inv.id) {
            com.example.hardware.LocalMediaHelper.loadShopLogoBitmap(context, shop.id)
        }
        AlertDialog(
            onDismissRequest = { completedInvoice = null },
            icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(34.dp)) },
            title = { Text(strings.saleComplete) },
            text = {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 460.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    com.example.ui.components.ReceiptPreviewCard(
                        shop = shop,
                        logoBitmap = logoBitmap,
                        invoice = inv,
                        customerBalance = custBal
                    )
                    Button(
                        onClick = {
                            scope.launch {
                                val logo = com.example.hardware.LocalMediaHelper.loadShopLogoBitmap(context, shop.id)
                                val bytes = EscPosPrinter.buildInvoiceBytes(shop, inv, custBal, logo)
                                EscPosPrinter.sendRawBytes(
                                    context,
                                    PrinterType.safeValueOf(shop.printerType),
                                    shop.printerAddress,
                                    shop.printerPort.toInt(),
                                    bytes
                                ).onSuccess {
                                    onReceiptShared()
                                    onNotify("Receipt sent to printer")
                                }
                                    .onFailure { onNotify(it.localizedMessage ?: "Printer not connected") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("receipt_print_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.printReceipt)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = {
                                com.example.hardware.LocalMediaHelper.shareReceiptViaWhatsApp(
                                    context,
                                    shop,
                                    inv,
                                    matchedCustomer?.phone
                                ).onSuccess { onReceiptShared() }
                                    .onFailure { onNotify(it.localizedMessage ?: "WhatsApp not available") }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(1.35f).testTag("receipt_whatsapp_button")
                        ) {
                            Icon(Icons.Default.Chat, contentDescription = null, modifier = Modifier.size(16.dp), tint = StatusSuccess)
                            Spacer(Modifier.width(5.dp))
                            Text("WhatsApp", maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis)
                        }
                        OutlinedButton(
                            onClick = {
                                ReportExporter.exportInvoicePdf(context, shop, inv)
                                    .onSuccess { onReceiptShared() }
                                    .onFailure { onNotify(it.localizedMessage ?: "PDF failed") }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 10.dp),
                            modifier = Modifier.weight(0.95f)
                        ) {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("PDF", maxLines = 1, softWrap = false)
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { completedInvoice = null }) { Text(strings.close) }
            }
        )
    }
}

@Composable
private fun SummaryRow(
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
        Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold), color = valueColor)
    }
}

@Composable
private fun EditCartLineDialog(
    line: BillLineItem,
    currency: String,
    canOverridePrice: Boolean,
    onDismiss: () -> Unit,
    onSave: (Double, Double, Double) -> Unit
) {
    val strings = LocalAppStrings.current
    val cleanUnit = com.example.ui.components.UnitUtils.normalizeUnit(line.unit)
    val quickPresets = remember(cleanUnit) { com.example.ui.components.UnitUtils.quickQtyPresetsForUnit(cleanUnit) }
    var qtyStr by remember { mutableStateOf(com.example.ui.components.UnitUtils.formatQtyPlain(line.qty)) }
    var price by remember { mutableStateOf(line.unitPrice.toString()) }
    var discount by remember { mutableStateOf(if (line.discount > 0) line.discount.toString() else "") }
    val qtyVal = qtyStr.toDoubleOrNull() ?: line.qty
    val priceVal = price.toDoubleOrNull() ?: line.unitPrice
    val gross = qtyVal.coerceAtLeast(0.0) * priceVal.coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text("${line.name} ($cleanUnit)") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = qtyStr,
                    onValueChange = { qtyStr = it },
                    label = { Text("Quantity ($cleanUnit)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickPresets) { (lbl, value) ->
                        CleanPillChip(
                            label = lbl,
                            selected = kotlin.math.abs(qtyVal - value) < 0.0005,
                            onClick = { qtyStr = com.example.ui.components.UnitUtils.formatQtyPlain(value) }
                        )
                    }
                }
                OutlinedTextField(
                    value = price,
                    onValueChange = { if (canOverridePrice) price = it },
                    enabled = canOverridePrice,
                    label = { Text("${strings.overridePrice} ($currency / $cleanUnit)") },
                    supportingText = if (!canOverridePrice) { { Text("Requires Manager/Owner permission") } } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = discount,
                    onValueChange = { discount = it },
                    label = { Text("Item ${strings.discount} ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(listOf(5, 10, 15)) { pct ->
                        val amt = com.example.ui.components.UnitUtils.roundMoney(gross * pct / 100.0)
                        CleanPillChip(
                            label = "-$pct%",
                            selected = amt > 0.0 && kotlin.math.abs((discount.toDoubleOrNull() ?: 0.0) - amt) < 0.05,
                            onClick = { discount = if (amt % 1.0 == 0.0) amt.toLong().toString() else "%.2f".format(amt) }
                        )
                    }
                    item {
                        CleanPillChip(
                            label = "Clear",
                            selected = (discount.toDoubleOrNull() ?: 0.0) <= 0.0,
                            onClick = { discount = "" }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        qtyStr.toDoubleOrNull() ?: line.qty,
                        price.toDoubleOrNull() ?: line.unitPrice,
                        discount.toDoubleOrNull() ?: 0.0
                    )
                },
                enabled = (qtyStr.toDoubleOrNull() ?: 0.0) > 0.0
            ) {
                Text(strings.save)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun UnifiedBillingSheet(
    nextBillNumber: Int,
    currency: String,
    shopTaxRate: Double,
    defaultPaymentMethod: PaymentMethod = PaymentMethod.CASH,
    canApplyDiscount: Boolean = true,
    isCheckingOut: Boolean = false,
    cart: CartState,
    customers: List<Customer>,
    heldBillCount: Int,
    onDismiss: () -> Unit,
    onHoldBill: () -> Unit,
    onClearCart: () -> Unit,
    onSetCustomer: (Customer?) -> Unit,
    onSetBillDiscount: (Double) -> Unit,
    onSetBillDiscountWithMode: (Double, Boolean) -> Unit = { v, _ -> onSetBillDiscount(v) },
    onUpdateLineQty: (Int, Double) -> Unit,
    onEditLine: (Int) -> Unit,
    onCompleteSale: (PaymentMethod, Double, Double, Double, String) -> Unit
) {
    val strings = LocalAppStrings.current
    val total = cart.grandTotal(shopTaxRate)
    fun fmtInput(v: Double): String = if (v <= 0.0) "" else if (v % 1.0 == 0.0) v.toLong().toString() else "%.2f".format(v)
    var method by remember(defaultPaymentMethod) { mutableStateOf(defaultPaymentMethod) }
    var cashStr by remember { mutableStateOf(fmtInput(total)) }
    var cardStr by remember { mutableStateOf("") }
    var bankStr by remember { mutableStateOf("") }
    var cashEditedManually by remember { mutableStateOf(false) }
    var notes by remember { mutableStateOf("") }
    var showItems by remember { mutableStateOf(cart.items.size <= 3) }
    var showDiscountAndNote by remember { mutableStateOf(cart.billDiscount > 0.0) }
    var billDiscIsPercent by remember(cart.billDiscountIsPercent) { mutableStateOf(cart.billDiscountIsPercent) }
    var billDiscText by remember(cart.billDiscount, cart.billDiscountPercent, cart.billDiscountIsPercent) {
        mutableStateOf(if (cart.billDiscountIsPercent) fmtInput(cart.billDiscountPercent) else fmtInput(cart.billDiscount))
    }

    // Keep exact tender auto-synced when items/discount change unless cashier typed a custom cash amount
    LaunchedEffect(total, method) {
        if (!cashEditedManually) {
            when (method) {
                PaymentMethod.CASH -> cashStr = fmtInput(total)
                PaymentMethod.CARD -> cardStr = fmtInput(total)
                PaymentMethod.BANK_TRANSFER -> bankStr = fmtInput(total)
                PaymentMethod.CREDIT -> { cashStr = ""; cardStr = ""; bankStr = "" }
                PaymentMethod.SPLIT -> {}
            }
        }
    }

    val cash = if (method == PaymentMethod.CASH || method == PaymentMethod.SPLIT) cashStr.toDoubleOrNull() ?: 0.0 else 0.0
    val card = if (method == PaymentMethod.CARD || method == PaymentMethod.SPLIT) cardStr.toDoubleOrNull() ?: 0.0 else 0.0
    val bank = if (method == PaymentMethod.BANK_TRANSFER || method == PaymentMethod.SPLIT) bankStr.toDoubleOrNull() ?: 0.0 else 0.0
    val tendered = cash + card + bank
    val change = (tendered - total).coerceAtLeast(0.0)
    val creditDue = (total - tendered).coerceAtLeast(0.0)
    val needsCustomer = creditDue > 0.01 && cart.selectedCustomer == null

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Bill #$nextBillNumber • ${cart.items.size} ${if (cart.items.size == 1) "item" else "items"}",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (cart.items.isNotEmpty()) {
                    TextButton(onClick = onHoldBill) {
                        Icon(Icons.Default.PauseCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.holdBill)
                    }
                    TextButton(onClick = onClearCart) {
                        Text(strings.delete, color = StatusDanger)
                    }
                }
            }

            if (cart.items.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 36.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(strings.emptyCart, color = InkSecondary, style = MaterialTheme.typography.bodyLarge)
                }
                Spacer(Modifier.height(16.dp))
            } else {
                // Scrollable Unified Billing Content — Total, Cash Given & Change FIRST (zero scrolling!)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Highlighted Bill Total Banner
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = BrandTealContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.total,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = formatMoney(total, currency),
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = BrandTeal
                                )
                            }
                            val subInfo = buildString {
                                append("${strings.subtotal}: ${formatMoney(cart.subtotal, currency)}")
                                val disc = cart.itemDiscountTotal + cart.billDiscount
                                if (disc > 0) append(" • Disc -${formatMoney(disc, currency)}")
                                if (shopTaxRate > 0) append(" • Tax ${formatMoney(cart.taxAmount(shopTaxRate), currency)}")
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = subInfo,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                    color = InkSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "${strings.profit}: ${formatMoney(cart.profit(shopTaxRate), currency)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = StatusSuccess,
                                    maxLines = 1
                                )
                            }
                            if (cart.exchangeCreditAmount > 0.0) {
                                Text(
                                    text = "Exchange ${cart.exchangeRefInvoiceId} • Credit -${formatMoney(cart.exchangeCreditAmount, currency)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = StatusSuccess
                                )
                            }
                        }
                    }

                    // 2. Payment Method Selector (compact 1-tap row)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(PaymentMethod.entries) { m ->
                            val label = when (m) {
                                PaymentMethod.CASH -> strings.cash
                                PaymentMethod.CARD -> strings.card
                                PaymentMethod.BANK_TRANSFER -> strings.bankTransfer
                                PaymentMethod.CREDIT -> strings.credit
                                PaymentMethod.SPLIT -> strings.split
                            }
                            CleanPillChip(
                                label = label,
                                selected = method == m,
                                onClick = {
                                    method = m
                                    cashEditedManually = false
                                    when (m) {
                                        PaymentMethod.CASH -> { cashStr = fmtInput(total); cardStr = ""; bankStr = "" }
                                        PaymentMethod.CARD -> { cardStr = fmtInput(total); cashStr = ""; bankStr = "" }
                                        PaymentMethod.BANK_TRANSFER -> { bankStr = fmtInput(total); cashStr = ""; cardStr = "" }
                                        PaymentMethod.CREDIT -> { cashStr = ""; cardStr = ""; bankStr = "" }
                                        PaymentMethod.SPLIT -> {}
                                    }
                                }
                            )
                        }
                    }

                    // 3. Cash Given Input (front & center with 1-tap clear + smart note chips)
                    if (method == PaymentMethod.CASH || method == PaymentMethod.SPLIT) {
                        OutlinedTextField(
                            value = cashStr,
                            onValueChange = {
                                cashStr = it
                                cashEditedManually = true
                            },
                            label = { Text("Cash Given / සල්ලි දුන් ගාන ($currency)") },
                            placeholder = { Text(fmtInput(total)) },
                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            trailingIcon = {
                                if (cashStr.isNotEmpty()) {
                                    IconButton(onClick = {
                                        cashStr = ""
                                        cashEditedManually = true
                                    }) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear cash")
                                    }
                                }
                            },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("checkout_cash_input")
                        )
                        val quickCashOptions = remember(total) {
                            val opts = mutableListOf<Pair<String, Double>>("Exact" to total)
                            listOf(100.0, 500.0, 1000.0, 1500.0, 2000.0, 5000.0, 10000.0)
                                .filter { it > total + 0.01 }
                                .take(4)
                                .forEach { note ->
                                    opts.add(note.toLong().toString() to note)
                                }
                            opts
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(quickCashOptions) { (label, value) ->
                                val isSelected = kotlin.math.abs((cashStr.toDoubleOrNull() ?: -1.0) - value) < 0.01
                                CleanPillChip(
                                    label = label,
                                    selected = isSelected,
                                    onClick = {
                                        cashEditedManually = (label != "Exact")
                                        cashStr = fmtInput(value)
                                    }
                                )
                            }
                        }
                    }
                    if (method == PaymentMethod.CARD || method == PaymentMethod.SPLIT) {
                        OutlinedTextField(
                            value = cardStr,
                            onValueChange = {
                                cardStr = it
                                cashEditedManually = true
                            },
                            label = { Text("${strings.card} ($currency)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    if (method == PaymentMethod.BANK_TRANSFER || method == PaymentMethod.SPLIT) {
                        OutlinedTextField(
                            value = bankStr,
                            onValueChange = {
                                bankStr = it
                                cashEditedManually = true
                            },
                            label = { Text("${strings.bankTransfer} ($currency)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // 4. Live Change / Credit Due Banner (always right under Cash Given!)
                    val isExact = creditDue <= 0.01 && change <= 0.01
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = if (creditDue > 0.01) StatusDangerBg else StatusSuccessBg
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    creditDue > 0.01 -> "${strings.dueCredit} / ණය"
                                    isExact -> "✓ Exact amount — ready!"
                                    else -> "${strings.changeBalance} / ඉතිරි මුදල"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = if (creditDue > 0.01) StatusDanger else StatusSuccess
                            )
                            if (!isExact) {
                                Text(
                                    text = formatMoney(if (creditDue > 0.01) creditDue else change, currency),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (creditDue > 0.01) StatusDanger else StatusSuccess
                                )
                            }
                        }
                    }

                    // 5. Compact Items in Bill (toggleable when long)
                    Surface(
                        onClick = { showItems = !showItems },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Items (${cart.items.size})",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (showItems) "Hide" else "Show / Edit",
                                style = MaterialTheme.typography.labelMedium,
                                color = BrandTeal
                            )
                        }
                    }
                    AnimatedVisibility(visible = showItems) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            cart.items.forEachIndexed { idx, line ->
                                val cleanUnit = com.example.ui.components.UnitUtils.normalizeUnit(line.unit)
                                val lineStep = com.example.ui.components.UnitUtils.defaultStepForUnit(cleanUnit)
                                CleanCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = line.name,
                                                style = MaterialTheme.typography.titleSmall.copy(
                                                    fontSize = 14.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${formatMoney(line.unitPrice, currency)}/$cleanUnit → ${formatMoney(line.total, currency)}",
                                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                                color = BrandTeal
                                            )
                                        }
                                        IconButton(onClick = { onEditLine(idx) }) {
                                            Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onUpdateLineQty(idx, line.qty - lineStep) }) {
                                            Icon(Icons.Default.Remove, contentDescription = "Decrease")
                                        }
                                        Text(
                                            text = "${formatQty(line.qty)}",
                                            style = MaterialTheme.typography.titleSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontFeatureSettings = "tnum"
                                            )
                                        )
                                        IconButton(onClick = { onUpdateLineQty(idx, line.qty + lineStep) }) {
                                            Icon(Icons.Default.Add, contentDescription = "Increase")
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 6. Customer Picker (compact chips)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (creditDue > 0.01) "Customer (required for credit)" else "Customer (optional)",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (needsCustomer) StatusDanger else InkSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            item {
                                FilterChip(
                                    selected = cart.selectedCustomer == null,
                                    onClick = { onSetCustomer(null) },
                                    leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                    label = { Text(strings.walkInCustomer) }
                                )
                            }
                            items(customers, key = { it.id }) { cust ->
                                FilterChip(
                                    selected = cart.selectedCustomer?.id == cust.id,
                                    onClick = { onSetCustomer(cust) },
                                    label = { Text(cust.name) }
                                )
                            }
                        }
                    }

                    // 7. Optional Bill Discount & Notes toggle
                    TextButton(
                        onClick = { showDiscountAndNote = !showDiscountAndNote },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (showDiscountAndNote) "Hide discount & note" else "+ Add bill discount / note",
                            color = BrandTeal
                        )
                    }
                    AnimatedVisibility(visible = showDiscountAndNote) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (canApplyDiscount) {
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    CleanPillChip(
                                        label = "$currency Fixed",
                                        selected = !billDiscIsPercent,
                                        onClick = {
                                            billDiscIsPercent = false
                                            onSetBillDiscountWithMode(billDiscText.toDoubleOrNull() ?: 0.0, false)
                                        }
                                    )
                                    CleanPillChip(
                                        label = "% Percent",
                                        selected = billDiscIsPercent,
                                        onClick = {
                                            billDiscIsPercent = true
                                            onSetBillDiscountWithMode(billDiscText.toDoubleOrNull() ?: 0.0, true)
                                        }
                                    )
                                }
                                OutlinedTextField(
                                    value = billDiscText,
                                    onValueChange = {
                                        billDiscText = it
                                        onSetBillDiscountWithMode(it.toDoubleOrNull() ?: 0.0, billDiscIsPercent)
                                    },
                                    label = {
                                        Text(
                                            if (billDiscIsPercent) "${strings.billDiscount} (%)"
                                            else "${strings.billDiscount} ($currency)"
                                        )
                                    },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            } else {
                                Text(
                                    "Your role does not allow bill discounts.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StatusWarning
                                )
                            }
                            OutlinedTextField(
                                value = notes,
                                onValueChange = { notes = it },
                                label = { Text("Notes (optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))

                // Sticky Primary Complete Sale Button
                Button(
                    onClick = { onCompleteSale(method, cash, card, bank, notes) },
                    enabled = !needsCustomer && !isCheckingOut,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ActionGreen,
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("confirm_complete_sale_button")
                ) {
                    Text(
                        text = when {
                            isCheckingOut -> "Processing..."
                            needsCustomer -> "Select a customer for credit"
                            change > 0.01 -> "${strings.completeSale} • Change ${formatMoney(change, currency)}"
                            else -> "${strings.completeSale} • ${formatMoney(total, currency)}"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(18.dp))
            }
        }
    }
}
