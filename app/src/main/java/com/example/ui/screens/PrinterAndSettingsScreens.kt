package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.Print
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.PrinterType
import com.example.data.Product
import com.example.data.Shop
import com.example.export.ReportExporter
import com.example.hardware.EscPosPrinter
import com.example.hardware.PairedPrinterDevice
import com.example.localization.AppLanguage
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.InkSecondary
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
                CleanCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Connection Type", style = MaterialTheme.typography.titleMedium)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = type == PrinterType.BLUETOOTH,
                                onClick = { type = PrinterType.BLUETOOTH },
                                leadingIcon = { Icon(Icons.Default.Bluetooth, contentDescription = null) },
                                label = { Text("Bluetooth") }
                            )
                            FilterChip(
                                selected = type == PrinterType.WIFI,
                                onClick = { type = PrinterType.WIFI },
                                leadingIcon = { Icon(Icons.Default.Wifi, contentDescription = null) },
                                label = { Text("Wi-Fi / LAN") }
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

            if (type == PrinterType.BLUETOOTH) {
                item {
                    CleanCard {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Bluetooth ESC/POS Printer", style = MaterialTheme.typography.titleMedium)
                            Text("Uses RFCOMM SPP + raster GS v 0 mode so Sinhala & English receipts print cleanly on all 58mm/80mm printers.", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                            OutlinedButton(onClick = { requestBtAndLoad() }, modifier = Modifier.fillMaxWidth()) {
                                Icon(Icons.Default.Bluetooth, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.discoverBluetooth)
                            }
                            if (btStatus.isNotBlank()) Text(btStatus, style = MaterialTheme.typography.labelMedium, color = BrandTeal)
                            pairedDevices.forEach { d ->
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

            item {
                Button(
                    onClick = {
                        onSavePrinterSettings(
                            mapOf(
                                "printerType" to type.name,
                                "printerName" to printerName.trim(),
                                "printerAddress" to address.trim(),
                                "printerPort" to (portStr.toLongOrNull() ?: 9100L).coerceIn(1L, 65535L),
                                "paperWidthMm" to paperWidth.toLong(),
                                "autoPrint" to autoPrint
                            )
                        )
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
                                val updatedShop = shop.copy(
                                    printerType = type.name,
                                    printerAddress = address.trim(),
                                    printerPort = (portStr.toLongOrNull() ?: 9100L).coerceIn(1L, 65535L),
                                    paperWidthMm = paperWidth.toLong()
                                )
                                val bytes = EscPosPrinter.buildTestPrint(updatedShop)
                                EscPosPrinter.sendRawBytes(context, type, address.trim(), portStr.toIntOrNull() ?: 9100, bytes)
                                    .onSuccess { onNotify("Test print sent!") }
                                    .onFailure { onNotify(it.localizedMessage ?: "Test print failed") }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.Print, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text(strings.testPrint)
                    }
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
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Default.PointOfSale, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("Drawer")
                    }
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
    onCheckForUpdates: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current

    var name by remember(shop.name) { mutableStateOf(shop.name) }
    var address by remember(shop.address) { mutableStateOf(shop.address) }
    var phone by remember(shop.phone) { mutableStateOf(shop.phone) }
    var currency by remember(shop.currency) { mutableStateOf(shop.currency) }
    var taxRate by remember(shop.taxRate) { mutableStateOf(shop.taxRate.toString()) }
    var header by remember(shop.receiptHeader) { mutableStateOf(shop.receiptHeader) }
    var footer by remember(shop.receiptFooter) { mutableStateOf(shop.receiptFooter) }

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
                        Text("Shop Profile & Receipt", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text(strings.shopName) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = address, onValueChange = { address = it }, label = { Text(strings.address) }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text(strings.phone) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(value = currency, onValueChange = { currency = it.uppercase().take(6) }, label = { Text(strings.currency) }, singleLine = true, modifier = Modifier.weight(1f))
                            OutlinedTextField(value = taxRate, onValueChange = { taxRate = it }, label = { Text("${strings.tax} %") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        }
                        OutlinedTextField(value = header, onValueChange = { header = it }, label = { Text("Receipt Header") }, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(value = footer, onValueChange = { footer = it }, label = { Text("Receipt Footer") }, modifier = Modifier.fillMaxWidth())
                        Button(
                            onClick = {
                                onSave(
                                    mapOf(
                                        "name" to name.trim().ifBlank { shop.name },
                                        "address" to address.trim(),
                                        "phone" to phone.trim(),
                                        "currency" to currency.trim().ifBlank { "LKR" },
                                        "taxRate" to (taxRate.toDoubleOrNull() ?: 0.0).coerceIn(0.0, 100.0),
                                        "receiptHeader" to header.trim(),
                                        "receiptFooter" to footer.trim()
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
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Cloud Sync & Backup", style = MaterialTheme.typography.titleMedium)
                        Text("Firestore offline cache syncs automatically whenever internet is available. Export a manual CSV backup anytime.", style = MaterialTheme.typography.bodyMedium, color = InkSecondary)
                        OutlinedButton(
                            onClick = {
                                ReportExporter.exportInventoryCsv(context, shop, products)
                                    .onFailure { onNotify(it.localizedMessage ?: "Export failed") }
                            },
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Download, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("Export Catalog Backup (CSV)")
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
