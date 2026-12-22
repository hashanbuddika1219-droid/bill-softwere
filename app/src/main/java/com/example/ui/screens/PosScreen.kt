package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PauseCircleOutline
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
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
import com.example.ui.theme.BorderHairline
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
    onAddManualItem: (String, Double, Double) -> Unit,
    onBarcodeEntered: (String) -> Unit,
    onUpdateLineQty: (Int, Double) -> Unit,
    onUpdateLineDiscountPrice: (Int, Double, Double) -> Unit,
    onSetBillDiscount: (Double) -> Unit,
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
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cur = shop.currency

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    var showCartSheet by remember { mutableStateOf(false) }
    var showCheckoutDialog by remember { mutableStateOf(false) }
    var showManualDialog by remember { mutableStateOf(false) }
    var showHeldDialog by remember { mutableStateOf(false) }
    var editingLineIndex by remember { mutableIntStateOf(-1) }
    var completedInvoice by remember { mutableStateOf<Invoice?>(null) }

    val categories = remember(products) {
        listOf("All") + products.map { it.category }.distinct().sorted()
    }
    val filteredProducts = remember(products, searchQuery, selectedCategory) {
        products.filter { p ->
            val catOk = selectedCategory == "All" || p.category == selectedCategory
            val q = searchQuery.trim()
            val qOk = q.isEmpty() || p.name.contains(q, true) || p.barcode.contains(q, true) || p.sku.contains(q, true)
            catOk && qOk
        }
    }

    val grandTotal = cart.grandTotal(shop.taxRate)
    val itemCount = cart.items.sumOf { it.qty }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Search + Barcode Scan bar (also accepts external Bluetooth HID scanner Enter key!)
            Surface(color = MaterialTheme.colorScheme.surface) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(strings.searchBarcodeHint, maxLines = 1) },
                            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                            singleLine = true,
                            shape = RoundedCornerShape(999.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                val exact = products.firstOrNull {
                                    it.barcode.equals(searchQuery.trim(), true) || it.sku.equals(searchQuery.trim(), true)
                                }
                                if (exact != null) {
                                    onAddProduct(exact)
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

                    Spacer(Modifier.height(10.dp))
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        item {
                            CleanPillChip(
                                label = if (confirmScanMode) "Scan: Ask Qty" else "Scan: Fast +1",
                                selected = confirmScanMode,
                                onClick = onToggleConfirmScanMode,
                                modifier = Modifier.testTag("pos_scan_mode_chip")
                            )
                        }
                        item {
                            CleanPillChip(
                                label = if (cart.useWholesalePrice) "Wholesale" else "Retail",
                                selected = cart.useWholesalePrice,
                                onClick = onToggleWholesale
                            )
                        }
                        item {
                            CleanPillChip(
                                label = "+ Manual",
                                selected = false,
                                onClick = { showManualDialog = true }
                            )
                        }
                        item {
                            CleanPillChip(
                                label = "${strings.heldBills} (${heldBills.size})",
                                selected = heldBills.isNotEmpty(),
                                onClick = { showHeldDialog = true }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(categories) { cat ->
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

            // Product List
            if (filteredProducts.isEmpty()) {
                EmptyStatePanel(
                    icon = Icons.Default.ShoppingCart,
                    title = strings.noData,
                    subtitle = "Add products in Inventory or scan a barcode to start billing.",
                    modifier = Modifier.weight(1f)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f).background(MaterialTheme.colorScheme.surface),
                    contentPadding = PaddingValues(bottom = 96.dp)
                ) {
                    items(filteredProducts, key = { it.id }) { product ->
                        val activePrice = if (cart.useWholesalePrice && product.wholesalePrice > 0.0) {
                            product.wholesalePrice
                        } else product.sellingPrice
                        val inCartQty = cart.items.firstOrNull { it.productId == product.id }?.qty ?: 0.0
                        val stockColor = when {
                            product.stockQty <= 0 -> StatusDanger
                            product.stockQty <= product.minStock -> StatusWarning
                            else -> InkSecondary
                        }
                        Surface(
                            onClick = { onAddProduct(product) },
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
                                            text = formatMoney(activePrice, cur),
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
                                                        text = "In bill ×${formatQty(inCartQty)}",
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
                                            text = "+ Add",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Medium),
                                            color = BrandTeal
                                        )
                                        Spacer(Modifier.height(8.dp))
                                        Text(
                                            text = "${formatQty(product.stockQty)} ${product.unit}",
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

        // Sticky Bottom Checkout Bar
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(12.dp),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.primary,
            shadowElevation = 6.dp,
            onClick = { showCartSheet = true }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp)
                    .testTag("pos_open_cart_bar"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.ShoppingCart, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "${strings.cart} • ${formatQty(itemCount)} items",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.85f)
                        )
                        Text(
                            text = formatMoney(grandTotal, cur),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }
                Text(
                    text = if (cart.items.isEmpty()) strings.cart else strings.checkout,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }
    }

    // Cart Modal Sheet
    if (showCartSheet) {
        ModalBottomSheet(
            onDismissRequest = { showCartSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${strings.cart} (${cart.items.size})", style = MaterialTheme.typography.titleLarge)
                    Row {
                        if (cart.items.isNotEmpty()) {
                            TextButton(onClick = {
                                onHoldBill("Bill ${heldBills.size + 1}")
                                showCartSheet = false
                            }) {
                                Icon(Icons.Default.PauseCircleOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(strings.holdBill)
                            }
                            TextButton(onClick = onClearCart) {
                                Text(strings.delete, color = StatusDanger)
                            }
                        }
                    }
                }

                // Customer selector chips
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

                Spacer(Modifier.height(8.dp))
                if (cart.items.isEmpty()) {
                    Text(
                        strings.emptyCart,
                        color = InkSecondary,
                        modifier = Modifier.padding(vertical = 28.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height((cart.items.size * 84).coerceIn(110, 300).dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(cart.items) { idx, line ->
                            CleanCard {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(line.name, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${formatMoney(line.unitPrice, cur)}${if (line.discount > 0) " • -${formatMoney(line.discount, cur)}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkSecondary
                                        )
                                        Text(
                                            formatMoney(line.total, cur),
                                            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                            color = BrandTeal
                                        )
                                    }
                                    IconButton(onClick = { editingLineIndex = idx }) {
                                        Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { onUpdateLineQty(idx, line.qty - 1.0) }) {
                                        Icon(Icons.Default.Remove, contentDescription = "Decrease")
                                    }
                                    Text(formatQty(line.qty), style = MaterialTheme.typography.titleSmall)
                                    IconButton(onClick = { onUpdateLineQty(idx, line.qty + 1.0) }) {
                                        Icon(Icons.Default.Add, contentDescription = "Increase")
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(10.dp))
                    var billDiscText by remember(cart.billDiscount) {
                        mutableStateOf(if (cart.billDiscount > 0) cart.billDiscount.toString() else "")
                    }
                    OutlinedTextField(
                        value = billDiscText,
                        onValueChange = {
                            billDiscText = it
                            onSetBillDiscount(it.toDoubleOrNull() ?: 0.0)
                        },
                        label = { Text("${strings.billDiscount} ($cur)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(10.dp))
                    HorizontalDivider(color = BorderHairline)
                    Spacer(Modifier.height(8.dp))
                    SummaryRow(strings.subtotal, formatMoney(cart.subtotal, cur))
                    if (cart.itemDiscountTotal + cart.billDiscount > 0) {
                        SummaryRow(strings.discount, "-${formatMoney(cart.itemDiscountTotal + cart.billDiscount, cur)}")
                    }
                    if (shop.taxRate > 0) {
                        SummaryRow("${strings.tax} (${shop.taxRate}%)", formatMoney(cart.taxAmount(shop.taxRate), cur))
                    }
                    SummaryRow(strings.profit, formatMoney(cart.profit(shop.taxRate), cur), valueColor = StatusSuccess)
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(strings.total, style = MaterialTheme.typography.titleLarge)
                        Text(
                            formatMoney(grandTotal, cur),
                            style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"),
                            color = BrandTeal
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            showCartSheet = false
                            showCheckoutDialog = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("pos_charge_button")
                    ) {
                        Text("${strings.checkout} • ${formatMoney(grandTotal, cur)}")
                    }
                    Spacer(Modifier.height(20.dp))
                }
            }
        }
    }

    // Edit Line Price/Discount Dialog (Price override gated by RBAC permission)
    if (editingLineIndex in cart.items.indices) {
        val line = cart.items[editingLineIndex]
        EditCartLineDialog(
            line = line,
            currency = cur,
            canOverridePrice = permissions.canOverridePrice,
            onDismiss = { editingLineIndex = -1 },
            onSave = { price, disc ->
                onUpdateLineDiscountPrice(editingLineIndex, price, disc)
                editingLineIndex = -1
            }
        )
    }

    // Manual Item Entry Dialog
    if (showManualDialog) {
        var name by remember { mutableStateOf("") }
        var price by remember { mutableStateOf("") }
        var qty by remember { mutableStateOf("1") }
        AlertDialog(
            onDismissRequest = { showManualDialog = false },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text("Add Manual Item") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.productName) }, singleLine = true)
                    OutlinedTextField(value = price, onValueChange = { price = it }, label = { Text("${strings.sellingPrice} ($cur)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = qty, onValueChange = { qty = it }, label = { Text("Qty") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    onAddManualItem(name, price.toDoubleOrNull() ?: 0.0, qty.toDoubleOrNull() ?: 1.0)
                    showManualDialog = false
                }, enabled = name.isNotBlank()) { Text(strings.add) }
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

    // Checkout Payment Dialog (Cash / Card / Bank / Split / Partial / Credit)
    if (showCheckoutDialog) {
        CheckoutPaymentDialog(
            currency = cur,
            total = grandTotal,
            customer = cart.selectedCustomer,
            onDismiss = { showCheckoutDialog = false },
            onConfirm = { method, cash, card, bank, notes ->
                showCheckoutDialog = false
                onCompleteSale(method, cash, card, bank, notes) { inv ->
                    completedInvoice = inv
                    if (shop.autoPrint && PrinterType.safeValueOf(shop.printerType) != PrinterType.NONE) {
                        scope.launch {
                            val bytes = EscPosPrinter.buildInvoiceBytes(shop, inv, cart.selectedCustomer?.let { it.outstandingBalance + inv.creditAmount })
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

    // Sale Complete Receipt Dialog
    completedInvoice?.let { inv ->
        val custBal = customers.firstOrNull { it.id == inv.customerId }?.outstandingBalance
        AlertDialog(
            onDismissRequest = { completedInvoice = null },
            icon = { Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(36.dp)) },
            title = { Text(strings.saleComplete) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(inv.invoiceNumber, style = MaterialTheme.typography.titleMedium)
                    SummaryRow(strings.total, formatMoney(inv.grandTotal, cur))
                    SummaryRow(strings.paid, formatMoney(inv.paidAmount, cur))
                    if (inv.changeAmount > 0) SummaryRow(strings.changeBalance, formatMoney(inv.changeAmount, cur), valueColor = StatusSuccess)
                    if (inv.creditAmount > 0) SummaryRow(strings.dueCredit, formatMoney(inv.creditAmount, cur), valueColor = StatusDanger)
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                val bytes = EscPosPrinter.buildInvoiceBytes(shop, inv, custBal)
                                EscPosPrinter.sendRawBytes(
                                    context,
                                    PrinterType.safeValueOf(shop.printerType),
                                    shop.printerAddress,
                                    shop.printerPort.toInt(),
                                    bytes
                                ).onSuccess { onNotify("Receipt sent to printer") }
                                    .onFailure { onNotify(it.localizedMessage ?: "Printer not connected") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("receipt_print_button")
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.printReceipt)
                    }
                    OutlinedButton(
                        onClick = {
                            ReportExporter.exportInvoicePdf(context, shop, inv)
                                .onFailure { onNotify(it.localizedMessage ?: "PDF failed") }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(strings.sharePdf)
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
    onSave: (Double, Double) -> Unit
) {
    val strings = LocalAppStrings.current
    var price by remember { mutableStateOf(line.unitPrice.toString()) }
    var discount by remember { mutableStateOf(if (line.discount > 0) line.discount.toString() else "") }
    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(line.name) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = price,
                    onValueChange = { if (canOverridePrice) price = it },
                    enabled = canOverridePrice,
                    label = { Text("${strings.overridePrice} ($currency)") },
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
            }
        },
        confirmButton = {
            Button(onClick = { onSave(price.toDoubleOrNull() ?: line.unitPrice, discount.toDoubleOrNull() ?: 0.0) }) {
                Text(strings.save)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}

@Composable
private fun CheckoutPaymentDialog(
    currency: String,
    total: Double,
    customer: Customer?,
    onDismiss: () -> Unit,
    onConfirm: (PaymentMethod, Double, Double, Double, String) -> Unit
) {
    val strings = LocalAppStrings.current
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var cashStr by remember { mutableStateOf("%.2f".format(total)) }
    var cardStr by remember { mutableStateOf("") }
    var bankStr by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    val cash = if (method == PaymentMethod.CASH || method == PaymentMethod.SPLIT) cashStr.toDoubleOrNull() ?: 0.0 else 0.0
    val card = if (method == PaymentMethod.CARD || method == PaymentMethod.SPLIT) cardStr.toDoubleOrNull() ?: 0.0 else 0.0
    val bank = if (method == PaymentMethod.BANK_TRANSFER || method == PaymentMethod.SPLIT) bankStr.toDoubleOrNull() ?: 0.0 else 0.0
    val tendered = cash + card + bank
    val change = (tendered - total).coerceAtLeast(0.0)
    val creditDue = (total - tendered).coerceAtLeast(0.0)

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text("${strings.checkout} • ${formatMoney(total, currency)}") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(PaymentMethod.entries) { m ->
                        FilterChip(
                            selected = method == m,
                            onClick = {
                                method = m
                                when (m) {
                                    PaymentMethod.CASH -> { cashStr = "%.2f".format(total); cardStr = ""; bankStr = "" }
                                    PaymentMethod.CARD -> { cardStr = "%.2f".format(total); cashStr = ""; bankStr = "" }
                                    PaymentMethod.BANK_TRANSFER -> { bankStr = "%.2f".format(total); cashStr = ""; cardStr = "" }
                                    PaymentMethod.CREDIT -> { cashStr = ""; cardStr = ""; bankStr = "" }
                                    PaymentMethod.SPLIT -> {}
                                }
                            },
                            label = {
                                Text(
                                    when (m) {
                                        PaymentMethod.CASH -> strings.cash
                                        PaymentMethod.CARD -> strings.card
                                        PaymentMethod.BANK_TRANSFER -> strings.bankTransfer
                                        PaymentMethod.SPLIT -> strings.split
                                        PaymentMethod.CREDIT -> strings.credit
                                    }
                                )
                            }
                        )
                    }
                }
                if (method == PaymentMethod.CASH || method == PaymentMethod.SPLIT) {
                    OutlinedTextField(
                        value = cashStr,
                        onValueChange = { cashStr = it },
                        label = { Text("${strings.cash} ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("checkout_cash_input")
                    )
                    val quickCashOptions = remember(total) {
                        listOf(
                            "Exact" to total,
                            "500" to 500.0,
                            "1000" to 1000.0,
                            "2000" to 2000.0,
                            "5000" to 5000.0
                        )
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(quickCashOptions) { (label, value) ->
                            val isSelected = kotlin.math.abs((cashStr.toDoubleOrNull() ?: -1.0) - value) < 0.01
                            CleanPillChip(
                                label = label,
                                selected = isSelected,
                                onClick = { cashStr = "%.2f".format(value) }
                            )
                        }
                    }
                }
                if (method == PaymentMethod.CARD || method == PaymentMethod.SPLIT) {
                    OutlinedTextField(
                        value = cardStr,
                        onValueChange = { cardStr = it },
                        label = { Text("${strings.card} ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (method == PaymentMethod.BANK_TRANSFER || method == PaymentMethod.SPLIT) {
                    OutlinedTextField(
                        value = bankStr,
                        onValueChange = { bankStr = it },
                        label = { Text("${strings.bankTransfer} ($currency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Notes (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                HorizontalDivider(color = BorderHairline)
                SummaryRow(strings.amountReceived, formatMoney(tendered, currency))
                SummaryRow(strings.changeBalance, formatMoney(change, currency), valueColor = StatusSuccess)
                if (creditDue > 0.01) {
                    SummaryRow(strings.dueCredit, formatMoney(creditDue, currency), valueColor = StatusDanger)
                    if (customer == null) {
                        Text(
                            "Select a customer in Cart before saving a credit/partial bill.",
                            color = StatusDanger,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(method, cash, card, bank, notes) },
                enabled = creditDue <= 0.01 || customer != null,
                modifier = Modifier.testTag("confirm_complete_sale_button")
            ) {
                Text(strings.completeSale)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
