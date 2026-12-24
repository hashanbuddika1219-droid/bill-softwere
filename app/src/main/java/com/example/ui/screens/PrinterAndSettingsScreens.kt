package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.Customer
import com.example.data.Expense
import com.example.data.Invoice
import com.example.data.PrinterType
import com.example.data.Product
import com.example.data.Purchase
import com.example.data.Shift
import com.example.data.Shop
import com.example.data.Supplier
import com.example.export.BackupRestoreData
import com.example.export.DailySummaryNotifier
import com.example.export.ReportExporter
import com.example.export.ShopBackupHelper
import com.example.hardware.EscPosPrinter
import com.example.hardware.LocalMediaHelper
import com.example.hardware.PairedPrinterDevice
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.components.ReceiptPreviewCard
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusDanger
import com.example.ui.viewmodel.DashboardMetrics
import kotlinx.coroutines.launch

@Composable
fun PrinterSetupScreen(
    shop: Shop,
    onBack: () -> Unit,
    onSavePrinterSettings: (Map<String, Any>) -> Unit,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var type by remember(shop.printerType) { mutableStateOf(PrinterType.safeValueOf(shop.printerType)) }
    var paperWidth by remember(shop.paperWidthMm) { mutableStateOf(shop.paperWidthMm.toInt()) }
    var autoPrint by remember(shop.autoPrint) { mutableStateOf(shop.autoPrint) }
    var printerName by remember(shop.printerName) { mutableStateOf(shop.printerName) }
    var address by remember(shop.printerAddress) { mutableStateOf(shop.printerAddress) }
    var portStr by remember(shop.printerPort) { mutableStateOf(shop.printerPort.toString()) }
    var pairedDevices by remember { mutableStateOf<List<PairedPrinterDevice>>(emptyList()) }
    var btStatus by remember { mutableStateOf("") }
    var usbDevices by remember { mutableStateOf<List<PairedPrinterDevice>>(emptyList()) }
    var usbStatus by remember { mutableStateOf("") }
    var logoBitmap by remember(shop.id) { mutableStateOf<Bitmap?>(LocalMediaHelper.loadShopLogoBitmap(context, shop.id)) }
    val connectionState by EscPosPrinter.connectionState.collectAsState()
    var discoveredDevices by remember { mutableStateOf<List<PairedPrinterDevice>>(emptyList()) }
    var isScanningBt by remember { mutableStateOf(false) }

    androidx.compose.runtime.DisposableEffect(context) {
        val receiver = object : android.content.BroadcastReceiver() {
            @android.annotation.SuppressLint("MissingPermission")
            override fun onReceive(ctx: android.content.Context?, intent: android.content.Intent?) {
                when (intent?.action) {
                    android.bluetooth.BluetoothDevice.ACTION_FOUND -> {
                        val dev: android.bluetooth.BluetoothDevice? =
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                intent.getParcelableExtra(android.bluetooth.BluetoothDevice.EXTRA_DEVICE, android.bluetooth.BluetoothDevice::class.java)
                            } else {
                                @Suppress("DEPRECATION")
                                intent.getParcelableExtra(android.bluetooth.BluetoothDevice.EXTRA_DEVICE)
                            }
                        if (dev != null && !dev.address.isNullOrBlank()) {
                            val item = PairedPrinterDevice(dev.name ?: "Bluetooth Printer", dev.address)
                            if (discoveredDevices.none { it.address == item.address }) {
                                discoveredDevices = discoveredDevices + item
                            }
                        }
                    }
                    android.bluetooth.BluetoothAdapter.ACTION_DISCOVERY_FINISHED -> {
                        isScanningBt = false
                    }
                }
            }
        }
        val filter = android.content.IntentFilter().apply {
            addAction(android.bluetooth.BluetoothDevice.ACTION_FOUND)
            addAction(android.bluetooth.BluetoothAdapter.ACTION_DISCOVERY_FINISHED)
        }
        try {
            ContextCompat.registerReceiver(context, receiver, filter, ContextCompat.RECEIVER_EXPORTED)
        } catch (_: Exception) {}
        onDispose {
            try { context.unregisterReceiver(receiver) } catch (_: Exception) {}
        }
    }

    @android.annotation.SuppressLint("MissingPermission")
    fun startActiveBtDiscovery() {
        try {
            val mgr = context.getSystemService(android.content.Context.BLUETOOTH_SERVICE) as? android.bluetooth.BluetoothManager
            val adapter = mgr?.adapter
            if (adapter == null || !adapter.isEnabled) {
                btStatus = "Turn on Bluetooth to discover nearby printers."
                return
            }
            discoveredDevices = emptyList()
            if (adapter.isDiscovering) adapter.cancelDiscovery()
            if (adapter.startDiscovery()) {
                isScanningBt = true
                btStatus = "Scanning nearby Bluetooth printers..."
            } else {
                btStatus = "Could not start Bluetooth scan. Check Bluetooth & permissions."
            }
        } catch (e: SecurityException) {
            btStatus = "Bluetooth Scan permission required."
        } catch (e: Exception) {
            btStatus = e.localizedMessage ?: "Scan failed"
        }
    }

    val logoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            LocalMediaHelper.saveShopLogo(context, shop.id, uri)
                .onSuccess {
                    logoBitmap = LocalMediaHelper.loadShopLogoBitmap(context, shop.id)
                    onNotify("Shop logo saved for receipt printing")
                }
                .onFailure { onNotify(it.localizedMessage ?: "Could not save logo") }
        }
    }

    fun loadUsbPrinters() {
        EscPosPrinter.listUsbPrinters(context)
            .onSuccess {
                usbDevices = it
                usbStatus = if (it.isEmpty()) "No USB thermal printer detected. Connect via OTG cable and refresh." else "${it.size} USB device(s) found"
            }
            .onFailure { usbStatus = it.localizedMessage ?: "USB host unavailable" }
    }

    fun loadPairedDevices() {
        EscPosPrinter.listPairedBluetoothDevices(context)
            .onSuccess {
                pairedDevices = it
                btStatus = if (it.isEmpty()) "No paired Bluetooth devices found. Pair your thermal printer in Android Bluetooth settings." else "${it.size} paired devices"
            }
            .onFailure {
                btStatus = it.localizedMessage ?: "Bluetooth unavailable"
            }
    }

    val btPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        if (results.values.all { it }) {
            loadPairedDevices()
        } else {
            btStatus = "Bluetooth permission denied."
        }
    }

    fun requestBtAndLoad() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val need = listOf(Manifest.permission.BLUETOOTH_CONNECT, Manifest.permission.BLUETOOTH_SCAN)
                .filter { ContextCompat.checkSelfPermission(context, it) != PackageManager.PERMISSION_GRANTED }
            if (need.isEmpty()) loadPairedDevices()
            else btPermLauncher.launch(need.toTypedArray())
        } else {
            loadPairedDevices()
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenHeader(strings.printerSetup, onBack)
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                val (statusLabel, statusColor, statusBg) = when (val st = connectionState) {
                    is com.example.hardware.PrinterConnectionState.Connected -> Triple(
                        "Connected: ${st.label} (${st.type.name})",
                        com.example.ui.theme.StatusSuccess,
                        com.example.ui.theme.StatusSuccessBg
                    )
                    is com.example.hardware.PrinterConnectionState.Connecting -> Triple(
                        "Connecting to ${st.label}...",
                        com.example.ui.theme.StatusWarning,
                        com.example.ui.theme.StatusWarningBg
                    )
                    is com.example.hardware.PrinterConnectionState.Error -> Triple(
                        "Not connected: ${st.message}",
                        StatusDanger,
                        com.example.ui.theme.StatusDangerBg
                    )
                    com.example.hardware.PrinterConnectionState.Disconnected -> Triple(
                        "Not connected (run Test Connection to verify)",
                        InkSecondary,
                        MaterialTheme.colorScheme.surfaceVariant
                    )
                }
                androidx.compose.material3.Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusBg,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(statusLabel, color = statusColor, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f))
                        if (connectionState is com.example.hardware.PrinterConnectionState.Connected) {
                            androidx.compose.material3.TextButton(onClick = { EscPosPrinter.disconnect() }) {
                                Text("Disconnect", color = StatusDanger)
                            }
                        }
                    }
                }
            }

            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Connection Type", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = type == PrinterType.BLUETOOTH,
                                onClick = { type = PrinterType.BLUETOOTH },
                                leadingIcon = { Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("BT") }
                            )
                            FilterChip(
                                selected = type == PrinterType.BLE,
                                onClick = { type = PrinterType.BLE },
                                leadingIcon = { Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("BLE") }
                            )
                            FilterChip(
                                selected = type == PrinterType.WIFI,
                                onClick = { type = PrinterType.WIFI },
                                leadingIcon = { Icon(Icons.Default.Wifi, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("Wi-Fi") }
                            )
                            FilterChip(
                                selected = type == PrinterType.USB,
                                onClick = { type = PrinterType.USB },
                                leadingIcon = { Icon(Icons.Default.Usb, contentDescription = null, modifier = Modifier.size(16.dp)) },
                                label = { Text("USB") },
                                modifier = Modifier.testTag("printer_type_usb_chip")
                            )
                        }
                        Text(strings.paperWidth, style = MaterialTheme.typography.titleSmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(selected = paperWidth == 58, onClick = { paperWidth = 58 }, label = { Text("58mm (384px)") })
                            FilterChip(selected = paperWidth == 80, onClick = { paperWidth = 80 }, label = { Text("80mm (576px)") })
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.autoPrintLabel, modifier = Modifier.weight(1f))
                            Switch(checked = autoPrint, onCheckedChange = { autoPrint = it })
                        }
                    }
                }
            }

            if (type == PrinterType.BLUETOOTH || type == PrinterType.BLE) {
                item {
                    CleanCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                if (type == PrinterType.BLE) "Bluetooth Low Energy (BLE) Printer" else "Bluetooth Classic ESC/POS Printer",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                if (type == PrinterType.BLE) {
                                    "Connects via GATT writable characteristic (Nordic UART / ESC-POS BLE)."
                                } else {
                                    "Uses RFCOMM SPP + raster GS v 0 mode so Sinhala & English receipts print cleanly on all 58mm/80mm printers."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { requestBtAndLoad() }, modifier = Modifier.weight(1f)) {
                                    Icon(Icons.Default.Bluetooth, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Paired")
                                }
                                OutlinedButton(
                                    onClick = {
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                                            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_SCAN) != PackageManager.PERMISSION_GRANTED
                                        ) {
                                            requestBtAndLoad()
                                        } else {
                                            startActiveBtDiscovery()
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(if (isScanningBt) "Scanning..." else "Scan Nearby")
                                }
                            }
                            if (btStatus.isNotBlank()) Text(btStatus, style = MaterialTheme.typography.labelMedium, color = BrandTeal)
                            (pairedDevices + discoveredDevices).distinctBy { it.address }.forEach { d ->
                                CleanCard(onClick = {
                                    printerName = d.name
                                    address = d.address
                                }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(d.name, style = MaterialTheme.typography.titleSmall)
                                            Text(d.address, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                        }
                                        if (address == d.address) Text("Selected", color = BrandTeal, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it },
                                label = { Text("MAC Address") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (type == PrinterType.WIFI) {
                item {
                    CleanCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Wi-Fi / Ethernet ESC/POS Printer", style = MaterialTheme.typography.titleMedium)
                            OutlinedTextField(
                                value = printerName,
                                onValueChange = { printerName = it },
                                label = { Text("Printer Label") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it },
                                label = { Text(strings.wifiIpAddress) },
                                placeholder = { Text("192.168.1.100") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = portStr,
                                onValueChange = { portStr = it },
                                label = { Text(strings.wifiPort) },
                                placeholder = { Text("9100") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (type == PrinterType.USB) {
                item {
                    CleanCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("USB OTG Thermal Printer", style = MaterialTheme.typography.titleMedium)
                            Text("Connect your 58mm/80mm ESC/POS printer via USB OTG cable and grant USB permission when prompted.", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                            OutlinedButton(onClick = { loadUsbPrinters() }, modifier = Modifier.fillMaxWidth().testTag("discover_usb_printers_button")) {
                                Icon(Icons.Default.Usb, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Refresh USB Printers")
                            }
                            if (usbStatus.isNotBlank()) Text(usbStatus, style = MaterialTheme.typography.labelMedium, color = BrandTeal)
                            usbDevices.forEach { d ->
                                CleanCard(onClick = {
                                    printerName = d.name
                                    address = d.address
                                    EscPosPrinter.requestUsbPermission(context, d.address)
                                }) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(Modifier.weight(1f)) {
                                            Text(d.name, style = MaterialTheme.typography.titleSmall)
                                            Text(d.address, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                        }
                                        if (address == d.address) Text("Selected", color = BrandTeal, style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.shopLogo, style = MaterialTheme.typography.titleMedium)
                        Text("Shown centered at the top of printed thermal receipts (58mm & 80mm).", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                        val currentLogo = logoBitmap
                        if (currentLogo != null) {
                            Image(
                                bitmap = currentLogo.asImageBitmap(),
                                contentDescription = strings.shopLogo,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 100.dp)
                                    .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                                    .padding(8.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.weight(1f).testTag("pick_shop_logo_button")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (currentLogo == null) "Select Logo" else "Change Logo")
                            }
                            if (currentLogo != null) {
                                OutlinedButton(
                                    onClick = {
                                        LocalMediaHelper.deleteShopLogo(context, shop.id)
                                        logoBitmap = null
                                        onNotify("Shop logo removed")
                                    }
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = StatusDanger)
                                }
                            }
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        val portInt = (portStr.toIntOrNull() ?: 9100).coerceIn(1, 65535)
                        onSavePrinterSettings(
                            mapOf(
                                "printerType" to type.name,
                                "printerName" to printerName.trim(),
                                "printerAddress" to address.trim(),
                                "printerPort" to portInt.toLong(),
                                "paperWidthMm" to paperWidth.toLong(),
                                "autoPrint" to autoPrint
                            )
                        )
                        if (type != PrinterType.NONE && address.isNotBlank()) {
                            scope.launch {
                                EscPosPrinter.testConnection(context, type, printerName, address.trim(), portInt)
                                    .onSuccess { onNotify(it) }
                                    .onFailure { onNotify("Saved, but NOT connected: ${it.localizedMessage}") }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) {
                    Text(strings.connectPrinter)
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val portInt = (portStr.toIntOrNull() ?: 9100).coerceIn(1, 65535)
                                EscPosPrinter.testConnection(context, type, printerName, address.trim(), portInt)
                                    .onSuccess { onNotify(it) }
                                    .onFailure { onNotify(it.localizedMessage ?: "Connection failed") }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Test Connect")
                    }
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                val updatedShop = shop.copy(
                                    printerType = type.name,
                                    printerAddress = address.trim(),
                                    printerPort = (portStr.toLongOrNull() ?: 9100L).coerceIn(1L, 65535L),
                                    paperWidthMm = paperWidth.toLong()
                                )
                                val bytes = EscPosPrinter.buildTestPrint(updatedShop, logoBitmap)
                                EscPosPrinter.sendRawBytes(context, type, address.trim(), portStr.toIntOrNull() ?: 9100, bytes)
                                    .onSuccess { onNotify("Test print sent!") }
                                    .onFailure { onNotify(it.localizedMessage ?: "Test print failed") }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.testPrint)
                    }
                }
                Spacer(Modifier.height(6.dp))
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            EscPosPrinter.sendRawBytes(
                                context, type, address.trim(), portStr.toIntOrNull() ?: 9100,
                                EscPosPrinter.buildCashDrawerKick()
                            ).onSuccess { onNotify("Cash drawer signal sent") }
                                .onFailure { onNotify(it.localizedMessage ?: "Drawer kick failed") }
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.kickDrawer)
                }
            }
        }
    }
}

@Composable
fun ShopSettingsScreen(
    shop: Shop,
    products: List<Product>,
    language: AppLanguage,
    onLanguageChange: (AppLanguage) -> Unit,
    onBack: () -> Unit,
    onSave: (Map<String, Any>) -> Unit,
    onNotify: (String) -> Unit,
    onCheckForUpdates: () -> Unit = {},
    customers: List<Customer> = emptyList(),
    suppliers: List<Supplier> = emptyList(),
    invoices: List<Invoice> = emptyList(),
    purchases: List<Purchase> = emptyList(),
    expenses: List<Expense> = emptyList(),
    shifts: List<Shift> = emptyList(),
    metrics: DashboardMetrics = DashboardMetrics(),
    dailySummaryEnabled: Boolean = false,
    onToggleDailySummary: (Boolean) -> Unit = {},
    darkModeEnabled: Boolean = false,
    onToggleDarkMode: (Boolean) -> Unit = {},
    lockEnabled: Boolean = false,
    onToggleLockEnabled: (Boolean) -> Unit = {},
    onSetOwnerPin: (String) -> Boolean = { false },
    onRestoreBackup: (BackupRestoreData) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var name by remember(shop.name) { mutableStateOf(shop.name) }
    var address by remember(shop.address) { mutableStateOf(shop.address) }
    var phone by remember(shop.phone) { mutableStateOf(shop.phone) }
    var brn by remember(shop.brn) { mutableStateOf(shop.brn) }
    var tin by remember(shop.tin) { mutableStateOf(shop.tin) }
    var currency by remember(shop.currency) { mutableStateOf(shop.currency) }
    var taxEnabled by remember(shop.taxEnabled) { mutableStateOf(shop.taxEnabled) }
    var taxRate by remember(shop.taxRate) { mutableStateOf(shop.taxRate.toString()) }
    var timeZone by remember(shop.timeZone) { mutableStateOf(shop.timeZone.ifBlank { "Asia/Colombo" }) }
    var invoicePrefix by remember(shop.invoicePrefix) { mutableStateOf(shop.invoicePrefix.ifBlank { "INV" }) }
    var defaultPayMethod by remember(shop.defaultPaymentMethod) { mutableStateOf(com.example.data.PaymentMethod.safeValueOf(shop.defaultPaymentMethod)) }
    var header by remember(shop.receiptHeader) { mutableStateOf(shop.receiptHeader) }
    var footer by remember(shop.receiptFooter) {
        mutableStateOf(shop.receiptFooter.ifBlank { LocalMediaHelper.DEFAULT_RECEIPT_FOOTER })
    }
    var newPin by remember { mutableStateOf("") }
    var logoBitmap by remember(shop.id) { mutableStateOf<Bitmap?>(LocalMediaHelper.loadShopLogoBitmap(context, shop.id)) }

    val settingsLogoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            LocalMediaHelper.saveShopLogo(context, shop.id, uri)
                .onSuccess {
                    logoBitmap = LocalMediaHelper.loadShopLogoBitmap(context, shop.id)
                    onNotify("Shop logo updated on all bills")
                }
                .onFailure { onNotify(it.localizedMessage ?: "Could not save logo") }
        }
    }

    val backupRestoreLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            ShopBackupHelper.parseBackupJson(context, uri)
                .onSuccess { data ->
                    onRestoreBackup(data)
                    onNotify("Restoring ${data.products.size} items, ${data.customers.size} customers, ${data.suppliers.size} suppliers...")
                }
                .onFailure { onNotify(it.localizedMessage ?: "Invalid backup file") }
        }
    }

    val notifPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onToggleDailySummary(true)
            DailySummaryNotifier.ensureChannel(context)
            onNotify("Daily summary alerts enabled")
        } else {
            onToggleDailySummary(false)
            onNotify("Notification permission denied")
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenHeader(strings.shopSettings, onBack)
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.language, style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            AppLanguage.entries.forEach { lang ->
                                FilterChip(
                                    selected = language == lang,
                                    onClick = { onLanguageChange(lang) },
                                    label = { Text(lang.displayLabel) }
                                )
                            }
                        }
                    }
                }
            }
            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Shop Profile & Bill Design", style = MaterialTheme.typography.titleMedium)

                        Text(strings.shopLogo, style = MaterialTheme.typography.labelLarge)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val currentLogo = logoBitmap
                            if (currentLogo != null && !currentLogo.isRecycled) {
                                Image(
                                    bitmap = currentLogo.asImageBitmap(),
                                    contentDescription = strings.shopLogo,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .size(64.dp)
                                        .background(androidx.compose.ui.graphics.Color.White, RoundedCornerShape(10.dp))
                                        .padding(4.dp)
                                )
                            }
                            OutlinedButton(
                                onClick = { settingsLogoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                                modifier = Modifier.weight(1f).testTag("settings_pick_logo_button")
                            ) {
                                Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (currentLogo == null) "Upload Shop Logo" else "Change Logo")
                            }
                            if (currentLogo != null) {
                                OutlinedButton(
                                    onClick = {
                                        LocalMediaHelper.deleteShopLogo(context, shop.id)
                                        logoBitmap = null
                                        onNotify("Shop logo removed")
                                    }
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = strings.delete, tint = StatusDanger)
                                }
                            }
                        }

                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.shopName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(strings.address) }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.phone) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = brn, onValueChange = { brn = it }, label = { Text("BRN (Reg No)") }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = tin, onValueChange = { tin = it }, label = { Text("TIN / Tax ID") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = currency, onValueChange = { currency = it.uppercase().take(6) }, label = { Text(strings.currency) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = invoicePrefix, onValueChange = { invoicePrefix = it.uppercase().take(8) }, label = { Text("Invoice Prefix") }, singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = timeZone, onValueChange = { timeZone = it }, label = { Text("Time Zone (default Asia/Colombo)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${strings.enableTax} (Off by default)", modifier = Modifier.weight(1f))
                            Switch(checked = taxEnabled, onCheckedChange = { taxEnabled = it })
                        }
                        if (taxEnabled) {
                            OutlinedTextField(
                                value = taxRate,
                                onValueChange = { taxRate = it },
                                label = { Text("${strings.tax} %") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Text("Default Payment Method", style = MaterialTheme.typography.labelLarge)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf(
                                com.example.data.PaymentMethod.CASH,
                                com.example.data.PaymentMethod.CARD,
                                com.example.data.PaymentMethod.BANK_TRANSFER
                            ).forEach { pm ->
                                FilterChip(
                                    selected = defaultPayMethod == pm,
                                    onClick = { defaultPayMethod = pm },
                                    label = { Text(pm.name.replace('_', ' ')) }
                                )
                            }
                        }
                        OutlinedTextField(value = header, onValueChange = { header = it }, label = { Text("Receipt Header / Tagline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(
                            value = footer,
                            onValueChange = { footer = it },
                            label = { Text("Receipt Footer (Thank You Message)") },
                            minLines = 2,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = footer.trim() == LocalMediaHelper.DEFAULT_RECEIPT_FOOTER,
                                onClick = { footer = LocalMediaHelper.DEFAULT_RECEIPT_FOOTER },
                                label = { Text("EN+SI") }
                            )
                            FilterChip(
                                selected = footer.trim() == "Thank you! Come again.",
                                onClick = { footer = "Thank you! Come again." },
                                label = { Text("EN") }
                            )
                            FilterChip(
                                selected = footer.trim() == "ස්තූතියි! නැවත එන්න!",
                                onClick = { footer = "ස්තූතියි! නැවත එන්න!" },
                                label = { Text("සිං") }
                            )
                            FilterChip(
                                selected = footer.trim() == "நன்றி! மீண்டும் வருக!",
                                onClick = { footer = "நன்றி! மீண்டும் வருக!" },
                                label = { Text("தமி") }
                            )
                        }

                        Spacer(Modifier.height(2.dp))
                        Text("Live Bill Preview", style = MaterialTheme.typography.labelLarge)
                        ReceiptPreviewCard(
                            shop = shop.copy(
                                name = name.trim().ifBlank { shop.name },
                                address = address.trim(),
                                phone = phone.trim(),
                                brn = brn.trim(),
                                tin = tin.trim(),
                                currency = currency.trim().ifBlank { "LKR" },
                                taxEnabled = taxEnabled,
                                receiptHeader = header.trim(),
                                receiptFooter = footer.trim()
                            ),
                            logoBitmap = logoBitmap
                        )

                        Button(
                            onClick = {
                                onSave(
                                    mapOf(
                                        "name" to name.trim().ifBlank { shop.name },
                                        "address" to address.trim(),
                                        "phone" to phone.trim(),
                                        "brn" to brn.trim(),
                                        "tin" to tin.trim(),
                                        "currency" to currency.trim().ifBlank { "LKR" },
                                        "taxEnabled" to taxEnabled,
                                        "taxRate" to (taxRate.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0),
                                        "timeZone" to timeZone.trim().ifBlank { "Asia/Colombo" },
                                        "dateFormat" to "dd/MM/yyyy",
                                        "invoicePrefix" to invoicePrefix.trim().ifBlank { "INV" },
                                        "defaultPaymentMethod" to defaultPayMethod.name,
                                        "receiptHeader" to header.trim(),
                                        "receiptFooter" to footer.trim().ifBlank { LocalMediaHelper.DEFAULT_RECEIPT_FOOTER }
                                    )
                                )
                            },
                            modifier = Modifier.fillMaxWidth().height(50.dp)
                        ) { Text(strings.save) }
                    }
                }
            }
            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Appearance & Security", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(strings.darkMode, modifier = Modifier.weight(1f))
                            Switch(checked = darkModeEnabled, onCheckedChange = onToggleDarkMode)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("${strings.lockScreen} (PIN Required)", modifier = Modifier.weight(1f))
                            Switch(checked = lockEnabled, onCheckedChange = onToggleLockEnabled)
                        }
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) newPin = it },
                            label = { Text("Set / Change Owner PIN (4–8 digits)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedButton(
                            onClick = {
                                if (onSetOwnerPin(newPin)) newPin = ""
                            },
                            enabled = newPin.length in 4..8,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Save Encrypted PIN")
                        }
                    }
                }
            }
            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.backupRestore, style = MaterialTheme.typography.titleMedium)
                        Text("Firestore offline cache syncs automatically whenever internet is available. Export a CSV catalog or full JSON backup anytime.", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                        OutlinedButton(
                            onClick = {
                                ReportExporter.exportInventoryCsv(context, shop, products)
                                    .onFailure { onNotify(it.localizedMessage ?: "Export failed") }
                            },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Export Catalog Backup (CSV)")
                        }
                        OutlinedButton(
                            onClick = {
                                ShopBackupHelper.exportFullBackupJson(
                                    context, shop, products, customers, suppliers, invoices, purchases, expenses, shifts
                                ).onFailure { onNotify(it.localizedMessage ?: "JSON backup failed") }
                            },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth().testTag("export_json_backup_button")
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Export Full Backup (JSON)")
                        }
                        OutlinedButton(
                            onClick = { backupRestoreLauncher.launch(arrayOf("application/json", "*/*")) },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth().testTag("restore_json_backup_button")
                        ) {
                            Icon(Icons.Default.UploadFile, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Restore From Backup (JSON)")
                        }
                    }
                }
            }
            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(strings.dailySummaryAlert, style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                "Allow local daily sales & profit notification alerts.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = dailySummaryEnabled,
                                onCheckedChange = { enable ->
                                    if (enable && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        val granted = ContextCompat.checkSelfPermission(
                                            context, Manifest.permission.POST_NOTIFICATIONS
                                        ) == PackageManager.PERMISSION_GRANTED
                                        if (granted) {
                                            onToggleDailySummary(true)
                                        } else {
                                            notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                    } else {
                                        onToggleDailySummary(enable)
                                    }
                                },
                                modifier = Modifier.testTag("daily_summary_switch")
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                DailySummaryNotifier.showSummary(
                                    context = context,
                                    shopName = shop.name,
                                    currency = shop.currency,
                                    todaySales = metrics.todaySales,
                                    billCount = metrics.todayBillCount,
                                    todayExpenses = metrics.todayExpenses,
                                    netProfit = metrics.todayNetProfit
                                ).onSuccess { onNotify("Daily summary notification sent") }
                                    .onFailure { onNotify(it.localizedMessage ?: "Enable notification permission first") }
                            },
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth().testTag("send_daily_summary_now_button")
                        ) {
                            Icon(Icons.Default.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Send Summary Now")
                        }
                    }
                }
            }
            item {
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("App Updates", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Current version: v${com.example.BuildConfig.VERSION_NAME} (Build ${com.example.BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary
                        )
                        OutlinedButton(
                            onClick = onCheckForUpdates,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Check for Updates")
                        }
                    }
                }
            }
        }
    }
}
