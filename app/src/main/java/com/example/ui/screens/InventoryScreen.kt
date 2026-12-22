package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.PrinterType
import com.example.data.Product
import com.example.data.Shop
import com.example.data.StockMovement
import com.example.export.ReportExporter
import com.example.hardware.BarcodeGenerator
import com.example.hardware.EscPosPrinter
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
import com.example.ui.viewmodel.StaffPermissions
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Locale

@Composable
fun InventoryScreen(
    shop: Shop,
    products: List<Product>,
    movements: List<StockMovement>,
    permissions: StaffPermissions,
    prefillNewBarcode: String?,
    onConsumePrefillBarcode: () -> Unit,
    onSaveProduct: (
        existingId: String?, name: String, barcode: String, sku: String, category: String,
        brand: String, purchasePrice: Double, sellingPrice: Double, wholesalePrice: Double,
        stockQty: Double, minStock: Double, maxStock: Double, unit: String, variant: String,
        batchNumber: String, expiryDateMillis: Long?, supplierName: String, imageUri: String
    ) -> Unit,
    onDeleteProduct: (Product) -> Unit,
    onAdjustStock: (Product, Double, String) -> Unit,
    onOpenScannerForBarcode: ((String) -> Unit) -> Unit,
    onNotify: (String) -> Unit,
    autoOpenAddProduct: Boolean = false,
    onConsumeAutoOpenAdd: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cur = shop.currency

    var search by remember { mutableStateOf("") }
    var selectedTab by remember { mutableIntStateOf(0) } // 0=All,1=Low,2=Out,3=Over,4=Expiring,5=Movements
    var editorProduct by remember { mutableStateOf<Product?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var editorInitialBarcode by remember { mutableStateOf("") }
    var adjustTarget by remember { mutableStateOf<Product?>(null) }
    var labelTarget by remember { mutableStateOf<Product?>(null) }
    var deleteConfirm by remember { mutableStateOf<Product?>(null) }

    LaunchedEffect(prefillNewBarcode) {
        if (!prefillNewBarcode.isNullOrBlank()) {
            editorProduct = null
            editorInitialBarcode = prefillNewBarcode
            showEditor = true
            onConsumePrefillBarcode()
        }
    }

    LaunchedEffect(autoOpenAddProduct) {
        if (autoOpenAddProduct) {
            editorProduct = null
            editorInitialBarcode = ""
            showEditor = true
            onConsumeAutoOpenAdd()
        }
    }

    val thirtyDays = remember { System.currentTimeMillis() + 30L * 86_400_000L }
    val filtered = remember(products, search, selectedTab) {
        products.filter { p ->
            val q = search.trim()
            val qOk = q.isEmpty() || p.name.contains(q, true) || p.barcode.contains(q, true) || p.sku.contains(q, true)
            val tabOk = when (selectedTab) {
                1 -> p.stockQty > 0 && p.stockQty <= p.minStock
                2 -> p.stockQty <= 0
                3 -> p.maxStock > 0 && p.stockQty > p.maxStock
                4 -> p.expiryDateMillis != null && p.expiryDateMillis in 1..thirtyDays
                else -> true
            }
            qOk && tabOk
        }
    }

    val tabs = listOf(
        strings.allItems,
        strings.lowStock,
        strings.outOfStock,
        strings.overstock,
        strings.expiring,
        strings.stockMovements
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(strings.navInventory, style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "${products.size} items • ${strings.stockValue}: ${formatMoney(products.sumOf { it.stockQty.coerceAtLeast(0.0) * it.purchasePrice }, cur)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                    }
                    IconButton(
                        onClick = {
                            ReportExporter.exportInventoryCsv(context, shop, products)
                                .onFailure { onNotify(it.localizedMessage ?: "Export failed") }
                        }
                    ) {
                        Icon(Icons.Default.Download, contentDescription = strings.exportCsv)
                    }
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(strings.searchBarcodeHint) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().testTag("inventory_search_input")
                )
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(tabs.indices.toList()) { idx ->
                        com.example.ui.components.CleanPillChip(
                            label = tabs[idx],
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx }
                        )
                    }
                }
            }
            androidx.compose.material3.HorizontalDivider(color = com.example.ui.theme.BorderHairline)

            if (selectedTab == 5) {
                if (movements.isEmpty()) {
                    EmptyStatePanel(Icons.Default.Exposure, strings.noData, "Stock sales, purchases, and adjustments appear here.")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(movements, key = { it.id }) { m ->
                            val isPos = m.qtyDelta >= 0
                            CleanCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(m.productName, style = MaterialTheme.typography.titleSmall)
                                        Text("${m.type} • ${m.reason}", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                                        Text("${m.actorName} • ${formatDateTime(m.createdAt?.toDate())}", style = MaterialTheme.typography.labelSmall, color = InkTertiary)
                                    }
                                    val prodUnit = products.firstOrNull { it.id == m.productId }?.unit?.takeIf { it.isNotBlank() } ?: ""
                                    StatusPill(
                                        text = "${if (isPos) "+" else ""}${formatQty(m.qtyDelta)}${if (prodUnit.isNotBlank()) " $prodUnit" else ""}",
                                        textColor = if (isPos) StatusSuccess else StatusDanger,
                                        backgroundColor = if (isPos) StatusSuccessBg else StatusDangerBg
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                if (filtered.isEmpty()) {
                    EmptyStatePanel(Icons.Default.Inventory2, strings.noData, "Tap + to add your first product with barcode & pricing.")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 10.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(filtered, key = { it.id }) { p ->
                            val badgeColor = when {
                                p.stockQty <= 0 -> StatusDanger
                                p.stockQty <= p.minStock -> StatusWarning
                                else -> BrandTeal
                            }
                            val badgeBg = when {
                                p.stockQty <= 0 -> StatusDangerBg
                                p.stockQty <= p.minStock -> StatusWarningBg
                                else -> BrandTealContainer
                            }
                            CleanCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (p.imageUri.isNotBlank()) {
                                        AsyncImage(
                                            model = p.imageUri,
                                            contentDescription = p.name,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp))
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier
                                                .size(48.dp)
                                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Default.Inventory2, contentDescription = null, tint = InkSecondary)
                                        }
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(p.name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${p.category}${if (p.barcode.isNotBlank()) " • ${p.barcode}" else ""}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkSecondary
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                            StatusPill("${formatQty(p.stockQty)} ${p.unit}", badgeColor, badgeBg)
                                            Text(
                                                formatMoney(p.sellingPrice, cur),
                                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                        if (p.expiryDateMillis != null && p.expiryDateMillis > 0) {
                                            Text(
                                                "Exp: ${formatShortDate(p.expiryDateMillis)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (p.expiryDateMillis <= thirtyDays) StatusDanger else InkTertiary
                                            )
                                        }
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Row {
                                            IconButton(onClick = { labelTarget = p }) {
                                                Icon(Icons.Default.QrCode2, contentDescription = strings.barcodeLabel, modifier = Modifier.size(20.dp))
                                            }
                                            if (permissions.canManageStock) {
                                                IconButton(onClick = { adjustTarget = p }) {
                                                    Icon(Icons.Default.Exposure, contentDescription = strings.adjustStock, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                            IconButton(onClick = {
                                                editorProduct = p
                                                editorInitialBarcode = p.barcode
                                                showEditor = true
                                            }) {
                                                Icon(Icons.Default.Edit, contentDescription = strings.edit, modifier = Modifier.size(20.dp))
                                            }
                                            if (permissions.canDeleteProducts) {
                                                IconButton(onClick = { deleteConfirm = p }) {
                                                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = StatusDanger, modifier = Modifier.size(20.dp))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = {
                editorProduct = null
                editorInitialBarcode = ""
                showEditor = true
            },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_product_fab")
        ) {
            Icon(Icons.Default.Add, contentDescription = strings.addProduct)
        }
    }

    if (showEditor) {
        ProductEditorDialog(
            currency = cur,
            existing = editorProduct,
            initialBarcode = editorInitialBarcode,
            existingProducts = products,
            onScanBarcode = { onPicked -> onOpenScannerForBarcode(onPicked) },
            onDismiss = { showEditor = false },
            onSave = { name, barcode, sku, cat, brand, cost, sell, wholesale, stock, minS, maxS, unit, variant, batch, expMs, sup, img ->
                showEditor = false
                onSaveProduct(editorProduct?.id, name, barcode, sku, cat, brand, cost, sell, wholesale, stock, minS, maxS, unit, variant, batch, expMs, sup, img)
            }
        )
    }

    adjustTarget?.let { p ->
        var deltaStr by remember { mutableStateOf("") }
        var reason by remember { mutableStateOf("Physical count adjustment") }
        AlertDialog(
            onDismissRequest = { adjustTarget = null },
            properties = androidx.compose.ui.window.DialogProperties(dismissOnClickOutside = false),
            title = { Text("${strings.adjustStock}: ${p.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val stepPresets = remember(p.unit) {
                        if (com.example.ui.components.UnitUtils.isWeightOrVolumeOrLength(p.unit)) {
                            listOf("-1" to -1.0, "-0.5" to -0.5, "+0.5" to 0.5, "+1" to 1.0, "+5" to 5.0, "+10" to 10.0)
                        } else {
                            listOf("-5" to -5.0, "-1" to -1.0, "+1" to 1.0, "+5" to 5.0, "+10" to 10.0, "+50" to 50.0)
                        }
                    }
                    Text("Current stock: ${formatQty(p.stockQty)} ${p.unit}", color = InkSecondary)
                    OutlinedTextField(
                        value = deltaStr,
                        onValueChange = { deltaStr = it },
                        label = { Text("Change qty (${p.unit}, use - for decrease)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(stepPresets) { (lbl, val_) ->
                            com.example.ui.components.CleanPillChip(
                                label = lbl,
                                selected = deltaStr.toDoubleOrNull() == val_,
                                onClick = { deltaStr = com.example.ui.components.UnitUtils.formatQtyPlain(val_) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { reason = it },
                        label = { Text("Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val delta = deltaStr.toDoubleOrNull() ?: 0.0
                    if (delta != 0.0) onAdjustStock(p, delta, reason)
                    adjustTarget = null
                }) { Text(strings.save) }
            },
            dismissButton = { TextButton(onClick = { adjustTarget = null }) { Text(strings.cancel) } }
        )
    }

    labelTarget?.let { p ->
        val bmp = remember(p.id, p.barcode, p.sellingPrice) {
            BarcodeGenerator.generateLabelBitmap(
                shopName = shop.name,
                productName = p.name,
                priceText = formatMoney(p.sellingPrice, cur),
                barcodeValue = p.barcode.ifBlank { p.sku.ifBlank { p.id.takeLast(8) } }
            )
        }
        AlertDialog(
            onDismissRequest = { labelTarget = null },
            title = { Text(strings.barcodeLabel) },
            text = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = p.barcode,
                        modifier = Modifier.fillMaxWidth().height(170.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = {
                            scope.launch {
                                val bytes = EscPosPrinter.buildBitmapPrintBytes(bmp)
                                EscPosPrinter.sendRawBytes(
                                    context,
                                    PrinterType.safeValueOf(shop.printerType),
                                    shop.printerAddress,
                                    shop.printerPort.toInt(),
                                    bytes
                                ).onSuccess { onNotify("Barcode label printed") }
                                    .onFailure { onNotify(it.localizedMessage ?: "Printer not connected") }
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text(strings.print)
                    }
                }
            },
            confirmButton = { TextButton(onClick = { labelTarget = null }) { Text(strings.close) } }
        )
    }

    deleteConfirm?.let { p ->
        AlertDialog(
            onDismissRequest = { deleteConfirm = null },
            title = { Text("${strings.delete} ${p.name}?") },
            text = { Text("This removes the product from your active catalog. Past invoices remain preserved.") },
            confirmButton = {
                Button(onClick = {
                    onDeleteProduct(p)
                    deleteConfirm = null
                }) { Text(strings.delete) }
            },
            dismissButton = { TextButton(onClick = { deleteConfirm = null }) { Text(strings.cancel) } }
        )
    }
}

@Composable
private fun ProductEditorDialog(
    currency: String,
    existing: Product?,
    initialBarcode: String,
    existingProducts: List<Product>,
    onScanBarcode: ((String) -> Unit) -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        String, String, String, String, String, Double, Double, Double,
        Double, Double, Double, String, String, String, Long?, String, String
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var barcode by remember { mutableStateOf(existing?.barcode ?: initialBarcode) }
    var sku by remember { mutableStateOf(existing?.sku ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "General") }
    var brand by remember { mutableStateOf(existing?.brand ?: "") }
    var cost by remember { mutableStateOf(existing?.purchasePrice?.toString() ?: "") }
    var sell by remember { mutableStateOf(existing?.sellingPrice?.toString() ?: "") }
    var wholesale by remember { mutableStateOf(existing?.wholesalePrice?.toString() ?: "") }
    var stock by remember { mutableStateOf(existing?.stockQty?.toString() ?: "0") }
    var minStock by remember { mutableStateOf(existing?.minStock?.toString() ?: "5") }
    var maxStock by remember { mutableStateOf(existing?.maxStock?.toString() ?: "500") }
    var unit by remember { mutableStateOf(existing?.unit ?: "pcs") }
    var variant by remember { mutableStateOf(existing?.variant ?: "") }
    var batch by remember { mutableStateOf(existing?.batchNumber ?: "") }
    var expiryStr by remember {
        mutableStateOf(
            existing?.expiryDateMillis?.takeIf { it > 0 }?.let { formatShortDate(it) } ?: ""
        )
    }
    var supplierName by remember { mutableStateOf(existing?.supplierName ?: "") }
    var imageUri by remember { mutableStateOf(existing?.imageUri ?: "") }

    val dialogContext = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            com.example.hardware.LocalMediaHelper.saveProductPhoto(dialogContext, existing?.id ?: "new", uri)
                .onSuccess { path -> imageUri = path }
                .onFailure { imageUri = uri.toString() }
        }
    }

    val duplicateBarcode = barcode.isNotBlank() && existingProducts.any {
        it.id != existing?.id && it.barcode.equals(barcode.trim(), ignoreCase = true)
    }
    val costVal = cost.toDoubleOrNull() ?: 0.0
    val sellVal = sell.toDoubleOrNull() ?: 0.0
    val marginPct = if (sellVal > 0 && costVal > 0) ((sellVal - costVal) / sellVal) * 100.0 else null

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(
            dismissOnClickOutside = false,
            dismissOnBackPress = false
        ),
        title = { Text(if (existing == null) strings.addProduct else strings.edit) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("${strings.productName}*") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("product_name_input"))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text(strings.barcode) },
                        isError = duplicateBarcode,
                        supportingText = if (duplicateBarcode) { { Text("Another product already uses this barcode") } } else null,
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("product_barcode_input")
                    )
                    IconButton(onClick = { onScanBarcode { code -> barcode = code } }) {
                        Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanBarcode)
                    }
                }
                val cleanUnit = com.example.ui.components.UnitUtils.normalizeUnit(unit)
                Text(
                    text = "${strings.unit} *",
                    style = MaterialTheme.typography.labelLarge,
                    color = InkSecondary
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(com.example.ui.components.UnitUtils.STANDARD_UNITS) { u ->
                        com.example.ui.components.CleanPillChip(
                            label = u,
                            selected = cleanUnit.equals(u, ignoreCase = true),
                            onClick = { unit = u },
                            modifier = Modifier.testTag("unit_chip_$u")
                        )
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text(strings.sku) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = unit, onValueChange = { unit = it }, label = { Text("Custom ${strings.unit}") }, singleLine = true, modifier = Modifier.weight(1f).testTag("product_unit_input"))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(strings.category) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text(strings.brand) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = cost, onValueChange = { cost = it }, label = { Text("Cost ($currency/$cleanUnit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = sell, onValueChange = { sell = it }, label = { Text("Price ($currency/$cleanUnit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f).testTag("product_sell_input"))
                }
                if (marginPct != null) {
                    Text(
                        text = if (sellVal < costVal) "⚠ Selling below cost price (${"%.1f".format(marginPct)}%)" else "Profit margin: ${"%.1f".format(marginPct)}% (${formatMoney(sellVal - costVal, currency)} / $cleanUnit)",
                        style = MaterialTheme.typography.labelSmall,
                        color = if (sellVal < costVal) StatusDanger else StatusSuccess
                    )
                }
                OutlinedTextField(value = wholesale, onValueChange = { wholesale = it }, label = { Text("${strings.wholesalePrice} ($currency / $cleanUnit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = stock, onValueChange = { stock = it }, label = { Text("Stock ($cleanUnit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = minStock, onValueChange = { minStock = it }, label = { Text("Min ($cleanUnit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = maxStock, onValueChange = { maxStock = it }, label = { Text("Max ($cleanUnit)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = variant, onValueChange = { variant = it }, label = { Text(strings.variant) }, singleLine = true, modifier = Modifier.weight(1f))
                    OutlinedTextField(value = batch, onValueChange = { batch = it }, label = { Text(strings.batchNumber) }, singleLine = true, modifier = Modifier.weight(1f))
                }
                OutlinedTextField(value = expiryStr, onValueChange = { expiryStr = it }, label = { Text("Expiry (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = supplierName, onValueChange = { supplierName = it }, label = { Text(strings.supplier) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (imageUri.isBlank()) "Pick Product Photo" else "Photo Attached (Change)")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val expMs = if (expiryStr.isBlank()) null else try {
                        SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(expiryStr.trim())?.time
                    } catch (_: Exception) { null }
                    onSave(
                        name, barcode, sku, category, brand,
                        cost.toDoubleOrNull() ?: 0.0,
                        sell.toDoubleOrNull() ?: 0.0,
                        wholesale.toDoubleOrNull() ?: 0.0,
                        stock.toDoubleOrNull() ?: 0.0,
                        minStock.toDoubleOrNull() ?: 5.0,
                        maxStock.toDoubleOrNull() ?: 500.0,
                        com.example.ui.components.UnitUtils.normalizeUnit(unit), variant, batch, expMs, supplierName, imageUri
                    )
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("save_product_button")
            ) { Text(strings.save) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(strings.cancel) } }
    )
}
