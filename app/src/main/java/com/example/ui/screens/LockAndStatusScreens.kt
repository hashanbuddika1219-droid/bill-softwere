package com.example.ui.screens

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.usb.UsbManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Bluetooth
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Usb
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.BuildConfig
import com.example.data.Shop
import com.example.hardware.EscPosPrinter
import com.example.hardware.PrinterConnectionState
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.components.StatusPill
import com.example.ui.components.formatDateTime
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
import kotlinx.coroutines.delay
import java.util.Date

@Composable
fun LockScreenOverlay(
    shopName: String,
    activeCashierName: String,
    hasAnyPinConfigured: Boolean,
    onUnlockWithPin: (String) -> Boolean,
    onBypassWhenUnconfigured: () -> Unit,
    onSignOut: () -> Unit
) {
    val strings = LocalAppStrings.current
    var entered by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var failedAttempts by remember { mutableIntStateOf(0) }
    var cooldownSec by remember { mutableIntStateOf(0) }

    LaunchedEffect(cooldownSec) {
        if (cooldownSec > 0) {
            delay(1000L)
            cooldownSec--
        }
    }

    fun submitPin(pin: String) {
        if (cooldownSec > 0 || pin.length < 4) return
        if (onUnlockWithPin(pin)) {
            entered = ""
            errorMsg = null
            failedAttempts = 0
        } else {
            failedAttempts++
            entered = ""
            if (failedAttempts >= 5) {
                cooldownSec = 15
                failedAttempts = 0
                errorMsg = "Too many failed attempts. Wait 15 seconds."
            } else {
                errorMsg = "Incorrect PIN ($failedAttempts/5)"
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 28.dp, vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .background(BrandTealContainer, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Default.Lock, contentDescription = null, tint = BrandTeal, modifier = Modifier.size(30.dp))
                }
                Spacer(Modifier.height(14.dp))
                Text(shopName.ifBlank { "LankaPOS" }, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                Text(
                    text = if (hasAnyPinConfigured) strings.unlockWithPin else "No PIN configured yet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
                Text("Current user: $activeCashierName", style = MaterialTheme.typography.labelMedium, color = BrandTeal)
                Spacer(Modifier.height(18.dp))

                if (hasAnyPinConfigured) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        val dots = maxOf(4, entered.length)
                        repeat(dots.coerceAtMost(8)) { idx ->
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .background(
                                        if (idx < entered.length) BrandTeal else MaterialTheme.colorScheme.surfaceVariant,
                                        CircleShape
                                    )
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    if (errorMsg != null) {
                        Text(errorMsg!!, color = StatusDanger, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
                    } else if (cooldownSec > 0) {
                        Text("Locked for ${cooldownSec}s", color = StatusWarning, style = MaterialTheme.typography.labelLarge)
                    } else {
                        Text("Enter Owner or Staff PIN to unlock / switch cashier", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    }
                }
            }

            if (hasAnyPinConfigured) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val rows = listOf(listOf("1", "2", "3"), listOf("4", "5", "6"), listOf("7", "8", "9"))
                    rows.forEach { row ->
                        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                            row.forEach { d ->
                                PinPadButton(text = d, enabled = cooldownSec == 0 && entered.length < 8) {
                                    entered += d
                                    errorMsg = null
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            onClick = { if (entered.isNotEmpty()) entered = entered.dropLast(1) },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "Backspace", tint = InkPrimary)
                            }
                        }
                        PinPadButton(text = "0", enabled = cooldownSec == 0 && entered.length < 8) {
                            entered += "0"
                            errorMsg = null
                        }
                        Surface(
                            onClick = { submitPin(entered) },
                            shape = CircleShape,
                            color = if (entered.length >= 4 && cooldownSec == 0) BrandTeal else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    "OK",
                                    color = if (entered.length >= 4 && cooldownSec == 0) Color.White else InkSecondary,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    OutlinedButton(onClick = onSignOut, modifier = Modifier.fillMaxWidth()) {
                        Text(strings.signOut, color = StatusDanger)
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Text(
                        "Set an encrypted Owner PIN in More → App Settings to protect checkout and switch cashiers.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = InkSecondary,
                        textAlign = TextAlign.Center
                    )
                    Button(onClick = onBypassWhenUnconfigured, modifier = Modifier.fillMaxWidth().height(50.dp)) {
                        Text("Continue to App")
                    }
                }
            }
        }
    }
}

@Composable
private fun PinPadButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        shadowElevation = 1.dp,
        modifier = Modifier.size(72.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                color = if (enabled) InkPrimary else InkSecondary
            )
        }
    }
}

@Composable
fun SystemStatusScreen(
    shop: Shop,
    activeBranchName: String,
    activeCashierName: String,
    activeRoleLabel: String,
    lockEnabled: Boolean,
    hasOwnerPin: Boolean,
    lastSyncedAtMillis: Long,
    productCount: Int,
    invoiceCount: Int,
    customerCount: Int,
    supplierCount: Int,
    branchCount: Int,
    batchCount: Int,
    onBack: () -> Unit,
    onOpenPrinter: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val printerState by EscPosPrinter.connectionState.collectAsState()
    var refreshTick by remember { mutableIntStateOf(0) }

    val statusInfo = remember(refreshTick) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val netCaps = cm?.getNetworkCapabilities(cm.activeNetwork)
        val isOnline = netCaps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
        val netType = when {
            netCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true -> "Wi-Fi"
            netCaps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true -> "Mobile Data"
            netCaps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true -> "Ethernet"
            else -> "Offline"
        }
        val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val btMgr = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val btAvail = btMgr?.adapter != null
        val btOn = btMgr?.adapter?.isEnabled == true
        val usbMgr = context.getSystemService(Context.USB_SERVICE) as? UsbManager
        val usbDevices = usbMgr?.deviceList?.size ?: 0
        Triple(Pair(isOnline, netType), Pair(camOk, Pair(btAvail, btOn)), usbDevices)
    }

    val (net, hw, usbCount) = statusInfo
    val (isOnline, netType) = net
    val (camOk, btPair) = hw
    val (btAvail, btOn) = btPair

    Column(modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        SubScreenHeader(
            title = strings.systemStatus,
            onBack = onBack,
            trailing = {
                OutlinedButton(onClick = { refreshTick++ }) {
                    Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Refresh")
                }
            }
        )
        LazyColumn(
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item {
                StatusCardRow(
                    icon = if (isOnline) Icons.Default.CloudDone else Icons.Default.CloudOff,
                    title = "Network & Offline Sync",
                    subtitle = if (isOnline) "Online ($netType) • Persistent offline cache active" else "Offline Mode • Sales saved locally & queued for sync",
                    badge = if (isOnline) "ONLINE" else "OFFLINE",
                    ok = isOnline
                )
            }
            item {
                val (pMsg, pBadge, pOk) = when (val st = printerState) {
                    is PrinterConnectionState.Connected -> Triple("Verified: ${st.label} (${st.type.name})", "CONNECTED", true)
                    is PrinterConnectionState.Connecting -> Triple("Connecting to ${st.label}...", "CONNECTING", false)
                    is PrinterConnectionState.Error -> Triple(st.message, "ERROR", false)
                    PrinterConnectionState.Disconnected -> Triple("Configured: ${shop.printerType} • Tap to test connection", "STANDBY", false)
                }
                CleanCard(onClick = onOpenPrinter) {
                    StatusInnerRow(Icons.Default.Print, "Thermal Printer", pMsg, pBadge, pOk)
                }
            }
            item {
                StatusCardRow(
                    icon = Icons.Default.CameraAlt,
                    title = "Camera Barcode Scanner (ML Kit)",
                    subtitle = if (camOk) "Permission granted • 13 retail formats ready" else "Camera permission not granted yet",
                    badge = if (camOk) "READY" else "REQUIRED",
                    ok = camOk
                )
            }
            item {
                StatusCardRow(
                    icon = Icons.Default.Bluetooth,
                    title = "Bluetooth (Classic + BLE)",
                    subtitle = when {
                        !btAvail -> "No Bluetooth radio on this device"
                        btOn -> "Bluetooth adapter enabled"
                        else -> "Bluetooth is currently turned off"
                    },
                    badge = if (btAvail && btOn) "ON" else if (btAvail) "OFF" else "N/A",
                    ok = btAvail && btOn
                )
            }
            item {
                StatusCardRow(
                    icon = Icons.Default.Usb,
                    title = "USB Host / OTG",
                    subtitle = "$usbCount USB device(s) detected on host bus",
                    badge = if (usbCount > 0) "DETECTED" else "NONE",
                    ok = usbCount > 0
                )
            }
            item {
                CleanCard(onClick = onOpenSettings) {
                    StatusInnerRow(
                        Icons.Default.Security,
                        "Security & Active Session",
                        "User: $activeCashierName ($activeRoleLabel) • PIN: ${if (hasOwnerPin) "Encrypted" else "Not set"}",
                        if (lockEnabled && hasOwnerPin) "LOCK ON" else "UNLOCKED",
                        lockEnabled && hasOwnerPin
                    )
                }
            }
            item {
                CleanCard {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.Storage, contentDescription = null, tint = BrandTeal)
                            Text("Database & Store Snapshot", style = MaterialTheme.typography.titleMedium)
                        }
                        Text("Shop: ${shop.name} • Branch: $activeBranchName", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        Text("Tax: ${if (shop.taxEnabled) "Enabled (${shop.taxRate}%)" else "Disabled (default)"} • TZ: ${shop.timeZone}", style = MaterialTheme.typography.bodySmall, color = InkSecondary)
                        Text("Products: $productCount • Invoices: $invoiceCount • Customers: $customerCount", style = MaterialTheme.typography.bodySmall)
                        Text("Suppliers: $supplierCount • Branches: $branchCount • Batches: $batchCount", style = MaterialTheme.typography.bodySmall)
                        if (lastSyncedAtMillis > 0L) {
                            Text("Last sync check: ${formatDateTime(Date(lastSyncedAtMillis))}", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                        }
                        Text("LankaPOS v${BuildConfig.VERSION_NAME} (Build ${BuildConfig.VERSION_CODE}) • Android API ${Build.VERSION.SDK_INT}", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusCardRow(icon: ImageVector, title: String, subtitle: String, badge: String, ok: Boolean) {
    CleanCard {
        StatusInnerRow(icon, title, subtitle, badge, ok)
    }
}

@Composable
private fun StatusInnerRow(icon: ImageVector, title: String, subtitle: String, badge: String, ok: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(14.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier.size(38.dp).background(if (ok) StatusSuccessBg else StatusWarningBg, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = if (ok) StatusSuccess else StatusWarning, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold))
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = InkSecondary)
            }
        }
        Spacer(Modifier.width(8.dp))
        StatusPill(
            text = badge,
            textColor = if (ok) StatusSuccess else StatusWarning,
            backgroundColor = if (ok) StatusSuccessBg else StatusWarningBg
        )
    }
}
