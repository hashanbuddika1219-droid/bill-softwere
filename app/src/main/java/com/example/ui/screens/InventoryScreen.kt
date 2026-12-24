package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Exposure
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import android.graphics.Bitmap
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.PrinterType
import com.example.data.Product
import com.example.data.Shop
import com.example.data.StockMovement
import com.example.export.ReportExporter
import com.example.hardware.BarcodeGenerator
import com.example.hardware.EscPosPrinter
import com.example.hardware.LocalMediaHelper
import com.example.hardware.ProductBarcodeLookup
import com.example.localization.LocalAppStrings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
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
    onConsumeAutoOpenAdd: () -> Unit = {},
    onBulkImportCsv: ((List<com.example.export.CsvImportRow>) -> Unit)? = null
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
    var editorResetKey by remember { mutableIntStateOf(0) }
    var adjustTarget by remember { mutableStateOf<Product?>(null) }
    var labelTarget by remember { mutableStateOf<Product?>(null) }
    var deleteConfirm by remember { mutableStateOf<Product?>(null) }
    var pendingCsvRows by remember { mutableStateOf<List<com.example.export.CsvImportRow>?>(null) }

    val csvImportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            com.example.export.CsvImportHelper.parseCsvFromUri(context, uri)
                .onSuccess { res ->
                    if (res.rows.isEmpty()) {
                        onNotify(res.errors.firstOrNull() ?: "No valid product rows found in CSV.")
                    } else {
                        pendingCsvRows = res.rows
                    }
                }
                .onFailure { onNotify(it.localizedMessage ?: "CSV import failed") }
        }
    }

    LaunchedEffect(prefillNewBarcode) {
        if (!prefillNewBarcode.isNullOrBlank()) {
            editorProduct = null
            editorInitialBarcode = prefillNewBarcode
            editorResetKey++
            showEditor = true
            onConsumePrefillBarcode()
        }
    }

    LaunchedEffect(autoOpenAddProduct) {
        if (autoOpenAddProduct) {
            editorProduct = null
            editorInitialBarcode = ""
            editorResetKey++
            showEditor = true
            onConsumeAutoOpenAdd()
        }
    }

    val thirtyDays = remember { System.currentTimeMillis() + 30L * 86_400_000L }
    val totalStockValue = remember(products) {
        products.sumOf { it.stockQty.coerceAtLeast(0.0) * it.purchasePrice }
    }
    val productUnitsById = remember(products) {
        buildMap(products.size) {
            for (p in products) put(p.id, p.unit)
        }
    }
    val nowMs = remember { System.currentTimeMillis() }
    var visibleLimit by remember(search, selectedTab) { mutableIntStateOf(80) }
    val filtered = remember(products, search, selectedTab, thirtyDays, nowMs) {
        val q = search.trim()
        products.filter { p ->
            val qOk = q.isEmpty() || p.name.contains(q, true) || p.barcode.contains(q, true) || p.sku.contains(q, true) || p.extraBarcodes.any { it.contains(q, true) }
            val tabOk = when (selectedTab) {
                1 -> p.stockQty > 0 && p.stockQty <= p.minStock
                2 -> p.stockQty <= 0
                3 -> p.maxStock > 0 && p.stockQty > p.maxStock
                4 -> p.expiryDateMillis != null && p.expiryDateMillis in nowMs..thirtyDays
                5 -> p.expiryDateMillis != null && p.expiryDateMillis in 1 until nowMs
                else -> true
            }
            qOk && tabOk
        }
    }

    val tabs = remember(strings) {
        listOf(
            strings.allItems,
            strings.lowStock,
            strings.outOfStock,
            strings.overstock,
            strings.expiring,
            "Expired",
            strings.stockMovements
        )
    }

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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(strings.navInventory, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                        Text(
                            "${products.size} items • ${strings.stockValue}: ${formatMoney(totalStockValue, cur)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row {
                        if (onBulkImportCsv != null) {
                            IconButton(onClick = { csvImportLauncher.launch(arrayOf("text/*", "application/csv", "*/*")) }) {
                                Icon(androidx.compose.material.icons.Icons.Default.Inventory2, contentDescription = strings.importCsv)
                            }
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
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text(strings.searchBarcodeHint, maxLines = 1) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    trailingIcon = if (search.isNotEmpty()) {
                        {
                            IconButton(onClick = { search = "" }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear search")
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.fillMaxWidth().testTag("inventory_search_input")
                )
                Spacer(Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(tabs, key = { idx, _ -> "inv_tab_$idx" }) { idx, label ->
                        com.example.ui.components.CleanPillChip(
                            label = label,
                            selected = selectedTab == idx,
                            onClick = { selectedTab = idx }
                        )
                    }
                }
            }
            HorizontalDivider(color = com.example.ui.theme.BorderHairline)

            if (selectedTab == 6) {
                if (movements.isEmpty()) {
                    EmptyStatePanel(Icons.Default.Exposure, strings.noData, "Stock sales, purchases, and adjustments appear here.")
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(movements, key = { it.id }, contentType = { "movement" }) { m ->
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
                                    val prodUnit = productUnitsById[m.productId].orEmpty()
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
                    EmptyStatePanel(Icons.Default.Inventory2, strings.noData, "Tap + to add your first product quickly.")
                } else {
                    val visibleItems = remember(filtered, visibleLimit) { filtered.take(visibleLimit) }
                    LazyColumn(
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 8.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(visibleItems, key = { it.id }, contentType = { "product" }) { p ->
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
                            CleanCard(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    editorProduct = p
                                    editorInitialBarcode = p.barcode
                                    editorResetKey++
                                    showEditor = true
                                }
                            ) {
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        LocalProductThumb(
                                            path = p.imageUri,
                                            contentDescription = p.name,
                                            modifier = Modifier.size(46.dp)
                                        )
                                        Spacer(Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = p.name,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            val meta = buildString {
                                                append(p.category.ifBlank { "General" })
                                                if (p.barcode.isNotBlank()) append(" • ${p.barcode}")
                                                if (p.expiryDateMillis != null && p.expiryDateMillis > 0) {
                                                    append(" • Exp ${formatShortDate(p.expiryDateMillis)}")
                                                }
                                            }
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (p.expiryDateMillis != null && p.expiryDateMillis in 1..thirtyDays) StatusDanger else InkSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(Modifier.width(10.dp))
                                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = formatMoney(p.sellingPrice, cur),
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontSize = 16.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontFeatureSettings = "tnum"
                                                ),
                                                color = BrandTeal,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                            StatusPill("${formatQty(p.stockQty)} ${p.unit}", badgeColor, badgeBg)
                                        }
                                    }
                                    HorizontalDivider(color = com.example.ui.theme.BorderHairline)
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        if (permissions.canManageStock) {
                                            TextButton(
                                                onClick = { adjustTarget = p },
                                                modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                            ) {
                                                Icon(Icons.Default.Exposure, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Stock", maxLines = 1)
                                            }
                                        }
                                        TextButton(
                                            onClick = { labelTarget = p },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Default.QrCode2, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Label", maxLines = 1)
                                        }
                                        TextButton(
                                            onClick = {
                                                editorProduct = p
                                                editorInitialBarcode = p.barcode
                                                editorResetKey++
                                                showEditor = true
                                            },
                                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                                        ) {
                                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text(strings.edit, maxLines = 1)
                                        }
                                        if (permissions.canDeleteProducts) {
                                            IconButton(
                                                onClick = { deleteConfirm = p },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = StatusDanger, modifier = Modifier.size(19.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (filtered.size > visibleItems.size) {
                            item(key = "load_more_products") {
                                OutlinedButton(
                                    onClick = { visibleLimit += 80 },
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                                ) {
                                    Text("Load more (${visibleItems.size} of ${filtered.size})")
                                }
                            }
                        }
                    }
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = {
                editorProduct = null
                editorInitialBarcode = ""
                editorResetKey++
                showEditor = true
            },
            icon = { Icon(Icons.Default.Add, contentDescription = null) },
            text = { Text("Add Item", fontWeight = FontWeight.Bold) },
            containerColor = com.example.ui.theme.ActionGreen,
            contentColor = Color(0xFF052E16),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_product_fab")
        )
    }

    if (showEditor) {
        key(editorResetKey) {
            ProductEditorDialog(
                currency = cur,
                existing = editorProduct,
                initialBarcode = editorInitialBarcode,
                existingProducts = products,
                onScanBarcode = { onPicked -> onOpenScannerForBarcode(onPicked) },
                onDismiss = { showEditor = false },
                onSave = { name, barcode, sku, cat, brand, cost, sell, wholesale, stock, minS, maxS, unit, variant, batch, expMs, sup, img, addAnother ->
                    onSaveProduct(editorProduct?.id, name, barcode, sku, cat, brand, cost, sell, wholesale, stock, minS, maxS, unit, variant, batch, expMs, sup, img)
                    if (addAnother && editorProduct == null) {
                        editorInitialBarcode = ""
                        editorResetKey++
                    } else {
                        showEditor = false
                    }
                }
            )
        }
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

private fun formatCleanNum(value: Double?): String {
    if (value == null || value == 0.0) return ""
    return if (value % 1.0 == 0.0) value.toLong().toString() else com.example.ui.components.UnitUtils.formatQtyPlain(value)
}

@Composable
private fun LocalProductThumb(
    path: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    var bmp by remember(path) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(path) {
        bmp = if (path.isBlank()) null else withContext(Dispatchers.IO) {
            LocalMediaHelper.loadProductPhotoBitmap(path)
        }
    }
    val image = bmp
    if (image != null) {
        Image(
            bitmap = image.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(RoundedCornerShape(10.dp))
        )
    } else {
        Box(
            modifier = modifier
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Default.Inventory2, contentDescription = null, tint = InkSecondary, modifier = Modifier.size(22.dp))
        }
    }
}

private sealed interface BarcodeLookupUiState {
    data object Idle : BarcodeLookupUiState
    data object Loading : BarcodeLookupUiState
    data class Found(val productName: String, val source: String) : BarcodeLookupUiState
    data object NotFound : BarcodeLookupUiState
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
        Double, Double, Double, String, String, String, Long?, String, String, Boolean
    ) -> Unit
) {
    val strings = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val sellFocusRequester = remember { FocusRequester() }

    var name by remember { mutableStateOf(existing?.name ?: "") }
    var barcode by remember { mutableStateOf(existing?.barcode ?: initialBarcode) }
    var sku by remember { mutableStateOf(existing?.sku ?: "") }
    var category by remember { mutableStateOf(existing?.category ?: "General") }
    var brand by remember { mutableStateOf(existing?.brand ?: "") }
    var cost by remember { mutableStateOf(formatCleanNum(existing?.purchasePrice)) }
    var sell by remember { mutableStateOf(formatCleanNum(existing?.sellingPrice)) }
    var wholesale by remember { mutableStateOf(formatCleanNum(existing?.wholesalePrice)) }
    var stock by remember { mutableStateOf(if (existing == null) "" else com.example.ui.components.UnitUtils.formatQtyPlain(existing.stockQty)) }
    var minStock by remember { mutableStateOf(if (existing == null) "5" else com.example.ui.components.UnitUtils.formatQtyPlain(existing.minStock)) }
    var maxStock by remember { mutableStateOf(if (existing == null) "500" else com.example.ui.components.UnitUtils.formatQtyPlain(existing.maxStock)) }
    var unit by remember { mutableStateOf(existing?.unit ?: "pcs") }
    var unitManuallySet by remember { mutableStateOf(existing != null) }
    var variant by remember { mutableStateOf(existing?.variant ?: "") }
    var batch by remember { mutableStateOf(existing?.batchNumber ?: "") }
    var expiryStr by remember {
        mutableStateOf(
            existing?.expiryDateMillis?.takeIf { it > 0 }?.let { formatShortDate(it) } ?: ""
        )
    }
    var supplierName by remember { mutableStateOf(existing?.supplierName ?: "") }
    var imageUri by remember { mutableStateOf(existing?.imageUri ?: "") }
    var showMoreDetails by remember { mutableStateOf(false) }

    var lookupState by remember { mutableStateOf<BarcodeLookupUiState>(BarcodeLookupUiState.Idle) }
    var lastLookedUpCode by remember { mutableStateOf("") }

    val existingCategories = remember(existingProducts) {
        existingProducts.map { it.category.trim() }.filter { it.isNotBlank() }.distinct().sorted().take(12)
    }
    val existingBrands = remember(existingProducts) {
        existingProducts.map { it.brand.trim() }.filter { it.isNotBlank() }.distinct().sorted().take(10)
    }

    val matchingExisting = remember(barcode, existingProducts, existing) {
        val code = barcode.trim()
        if (code.isBlank()) null
        else existingProducts.firstOrNull {
            it.id != existing?.id && it.barcode.equals(code, ignoreCase = true)
        }
    }
    val duplicateBarcode = matchingExisting != null

    fun triggerBarcodeAutoFill(rawCode: String, forceOverwriteName: Boolean = false) {
        val clean = rawCode.trim()
        if (!ProductBarcodeLookup.isValidLookupBarcode(clean)) return
        if (!forceOverwriteName && clean == lastLookedUpCode) return
        val dup = existingProducts.firstOrNull {
            it.id != existing?.id && it.barcode.equals(clean, ignoreCase = true)
        }
        if (dup != null && !forceOverwriteName) return
        lastLookedUpCode = clean
        lookupState = BarcodeLookupUiState.Loading
        scope.launch {
            val found = ProductBarcodeLookup.lookup(clean)
            if (found != null) {
                if (name.isBlank() || forceOverwriteName) {
                    name = found.name
                }
                if (brand.isBlank() && found.brand.isNotBlank()) {
                    brand = found.brand
                }
                if ((category.isBlank() || category == "General") && found.category.isNotBlank()) {
                    category = found.category
                }
                if (!unitManuallySet && !found.suggestedUnit.isNullOrBlank()) {
                    unit = found.suggestedUnit
                }
                lookupState = BarcodeLookupUiState.Found(found.name, found.source)
                if (sell.isBlank()) {
                    try { sellFocusRequester.requestFocus() } catch (_: Exception) {}
                }
            } else {
                lookupState = BarcodeLookupUiState.NotFound
            }
        }
    }

    // Automatically look up barcode when opened from POS unknown scan or after scanning/typing EAN/UPC
    LaunchedEffect(barcode, existing) {
        val clean = barcode.trim()
        if (existing == null && ProductBarcodeLookup.isValidLookupBarcode(clean) && clean.length in listOf(8, 12, 13, 14) && clean != lastLookedUpCode && !duplicateBarcode) {
            triggerBarcodeAutoFill(clean, forceOverwriteName = false)
        }
    }

    val dialogContext = LocalContext.current
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            LocalMediaHelper.saveProductPhoto(dialogContext, existing?.id ?: "new", uri)
                .onSuccess { path -> imageUri = path }
                .onFailure { imageUri = uri.toString() }
        }
    }

    val costVal = cost.toDoubleOrNull() ?: 0.0
    val sellVal = sell.toDoubleOrNull() ?: 0.0
    val marginPct = if (sellVal > 0 && costVal > 0) ((sellVal - costVal) / sellVal) * 100.0 else null
    val cleanUnit = com.example.ui.components.UnitUtils.normalizeUnit(unit)

    fun dispatchSave(addAnother: Boolean) {
        val expMs = if (expiryStr.isBlank()) null else try {
            SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(expiryStr.trim())?.time
        } catch (_: Exception) { null }
        onSave(
            name.trim(),
            barcode.trim(),
            sku.trim(),
            category.trim().ifBlank { "General" },
            brand.trim(),
            cost.toDoubleOrNull() ?: 0.0,
            sell.toDoubleOrNull() ?: 0.0,
            wholesale.toDoubleOrNull() ?: 0.0,
            stock.toDoubleOrNull() ?: 0.0,
            minStock.toDoubleOrNull() ?: 5.0,
            maxStock.toDoubleOrNull() ?: 500.0,
            cleanUnit,
            variant.trim(),
            batch.trim(),
            expMs,
            supplierName.trim(),
            imageUri,
            addAnother
        )
    }

    val canSave = name.isNotBlank() && (sell.toDoubleOrNull() ?: -1.0) >= 0.0 && sell.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnClickOutside = false
        )
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .widthIn(max = 520.dp),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, com.example.ui.theme.BorderHairline)
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 6.dp, top = 10.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (existing == null) strings.addProduct else strings.edit,
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (existing == null) "Scan barcode to auto-fill name — type price & stock" else "Update item details",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = strings.close)
                    }
                }
                HorizontalDivider(color = com.example.ui.theme.BorderHairline)

                // Simple, spacious form body (Scan-First Auto-Fill)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 520.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // 1. Scan / Barcode FIRST so Name, Brand, Category & Unit auto-fill!
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = barcode,
                            onValueChange = {
                                barcode = it
                                if (it.isBlank()) {
                                    lookupState = BarcodeLookupUiState.Idle
                                    lastLookedUpCode = ""
                                }
                            },
                            label = { Text(strings.barcode) },
                            placeholder = { Text("Scan or type code") },
                            isError = duplicateBarcode,
                            trailingIcon = when {
                                ProductBarcodeLookup.isValidLookupBarcode(barcode) && !duplicateBarcode -> {
                                    {
                                        IconButton(
                                            onClick = { triggerBarcodeAutoFill(barcode, forceOverwriteName = true) },
                                            modifier = Modifier.testTag("barcode_autofill_button")
                                        ) {
                                            Icon(Icons.Default.AutoFixHigh, contentDescription = "Auto-fill product name", tint = BrandTeal)
                                        }
                                    }
                                }
                                barcode.isBlank() -> {
                                    {
                                        IconButton(
                                            onClick = { barcode = BarcodeGenerator.generateEan13() },
                                            modifier = Modifier.testTag("barcode_generate_ean13_button")
                                        ) {
                                            Icon(Icons.Default.QrCode2, contentDescription = "Generate EAN-13 barcode", tint = BrandTeal)
                                        }
                                    }
                                }
                                else -> null
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("product_barcode_input")
                        )
                        Button(
                            onClick = {
                                onScanBarcode { code ->
                                    barcode = code
                                    lastLookedUpCode = ""
                                    triggerBarcodeAutoFill(code, forceOverwriteName = false)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .heightIn(min = 56.dp)
                                .testTag("product_scan_autofill_button")
                        ) {
                            Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanBarcode, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Scan", maxLines = 1)
                        }
                    }

                    // Live barcode auto-fill status feedback
                    when {
                        duplicateBarcode -> {
                            StatusPill(
                                text = "Already in shop: ${matchingExisting?.name.orEmpty()}",
                                textColor = StatusDanger,
                                backgroundColor = StatusDangerBg
                            )
                        }
                        lookupState is BarcodeLookupUiState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp, color = BrandTeal)
                                Text(
                                    text = "Auto-filling product details from barcode...",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BrandTeal
                                )
                            }
                        }
                        lookupState is BarcodeLookupUiState.Found -> {
                            val found = lookupState as BarcodeLookupUiState.Found
                            StatusPill(
                                text = "✓ Auto-filled (${found.source})",
                                textColor = StatusSuccess,
                                backgroundColor = StatusSuccessBg
                            )
                        }
                        lookupState is BarcodeLookupUiState.NotFound -> {
                            Text(
                                text = "Not found online — type product name manually below",
                                style = MaterialTheme.typography.labelSmall,
                                color = InkSecondary
                            )
                        }
                    }

                    // 2. Product Name (auto-filled from barcode or manual entry with live unit detection)
                    OutlinedTextField(
                        value = name,
                        onValueChange = { typed ->
                            name = typed
                            if (!unitManuallySet) {
                                ProductBarcodeLookup.detectUnit(typed)?.let { detected ->
                                    unit = detected
                                }
                            }
                        },
                        label = { Text("${strings.productName} *") },
                        placeholder = { Text("Auto-fills from barcode, or type") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("product_name_input")
                    )

                    // 3. Practical Manual Fields: Sell Price & Stock Qty
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = sell,
                            onValueChange = { sell = it },
                            label = { Text("Sell Price *") },
                            prefix = { Text("$currency ", color = InkSecondary) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(sellFocusRequester)
                                .testTag("product_sell_input")
                        )
                        OutlinedTextField(
                            value = stock,
                            onValueChange = { stock = it },
                            label = { Text("Stock Qty") },
                            placeholder = { Text("0") },
                            suffix = { Text(cleanUnit, color = InkSecondary) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // 4. Cost Price (optional) + Profit Margin indicator
                    OutlinedTextField(
                        value = cost,
                        onValueChange = { cost = it },
                        label = { Text("Cost Price (optional)") },
                        prefix = { Text("$currency ", color = InkSecondary) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    if (marginPct != null) {
                        val isLoss = sellVal < costVal
                        StatusPill(
                            text = if (isLoss) {
                                "Loss: ${"%.1f".format(marginPct)}% (${formatMoney(sellVal - costVal, currency)})"
                            } else {
                                "Profit: ${formatMoney(sellVal - costVal, currency)} / $cleanUnit (${"%.0f".format(marginPct)}%)"
                            },
                            textColor = if (isLoss) StatusDanger else StatusSuccess,
                            backgroundColor = if (isLoss) StatusDangerBg else StatusSuccessBg
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = strings.unit,
                            style = MaterialTheme.typography.labelLarge,
                            color = InkSecondary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(com.example.ui.components.UnitUtils.STANDARD_UNITS) { u ->
                                com.example.ui.components.CleanPillChip(
                                    label = u,
                                    selected = cleanUnit.equals(u, ignoreCase = true),
                                    onClick = {
                                        unit = u
                                        unitManuallySet = true
                                    },
                                    modifier = Modifier.testTag("unit_chip_$u")
                                )
                            }
                        }
                    }

                    // 5. Collapsible Optional Advanced Fields
                    Surface(
                        onClick = { showMoreDetails = !showMoreDetails },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "More details (optional)",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = BrandTeal
                            )
                            Icon(
                                imageVector = if (showMoreDetails) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showMoreDetails) "Hide more details" else "Show more details",
                                tint = BrandTeal
                            )
                        }
                    }

                    AnimatedVisibility(visible = showMoreDetails) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text(strings.category) }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = brand, onValueChange = { brand = it }, label = { Text(strings.brand) }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            if (existingCategories.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(existingCategories) { cat ->
                                        com.example.ui.components.CleanPillChip(
                                            label = cat,
                                            selected = category.equals(cat, ignoreCase = true),
                                            onClick = { category = cat }
                                        )
                                    }
                                }
                            }
                            if (existingBrands.isNotEmpty()) {
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    items(existingBrands) { b ->
                                        com.example.ui.components.CleanPillChip(
                                            label = b,
                                            selected = brand.equals(b, ignoreCase = true),
                                            onClick = { brand = b }
                                        )
                                    }
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(value = sku, onValueChange = { sku = it }, label = { Text(strings.sku) }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = unit, onValueChange = { unit = it; unitManuallySet = true }, label = { Text("Custom Unit") }, singleLine = true, modifier = Modifier.weight(1f).testTag("product_unit_input"))
                            }
                            OutlinedTextField(
                                value = wholesale,
                                onValueChange = { wholesale = it },
                                label = { Text("${strings.wholesalePrice} ($currency)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(value = minStock, onValueChange = { minStock = it }, label = { Text("Low Alert") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = maxStock, onValueChange = { maxStock = it }, label = { Text("Max Stock") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(value = variant, onValueChange = { variant = it }, label = { Text(strings.variant) }, singleLine = true, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = batch, onValueChange = { batch = it }, label = { Text("Batch No") }, singleLine = true, modifier = Modifier.weight(1f))
                            }
                            OutlinedTextField(value = expiryStr, onValueChange = { expiryStr = it }, label = { Text("Expiry (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedTextField(value = supplierName, onValueChange = { supplierName = it }, label = { Text(strings.supplier) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                            OutlinedButton(
                                onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (imageUri.isBlank()) "Pick Product Photo" else "Photo Attached (Change)")
                            }
                        }
                    }
                }

                HorizontalDivider(color = com.example.ui.theme.BorderHairline)

                // Footer action buttons
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (existing == null) {
                        OutlinedButton(
                            onClick = { dispatchSave(addAnother = true) },
                            enabled = canSave,
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .testTag("save_and_next_product_button")
                        ) {
                            Text("Save & Next", maxLines = 1)
                        }
                    } else {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(strings.cancel)
                        }
                    }
                    Button(
                        onClick = { dispatchSave(addAnother = false) },
                        enabled = canSave,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = com.example.ui.theme.ActionGreen,
                            contentColor = Color(0xFF052E16)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("save_product_button")
                    ) {
                        Text(strings.save, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }
            }
        }
    }
}
