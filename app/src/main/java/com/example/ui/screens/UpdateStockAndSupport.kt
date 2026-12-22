package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.Product
import com.example.data.Shop
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.components.CleanPillChip
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.UnitUtils
import com.example.ui.components.formatQty
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.viewmodel.StaffPermissions

const val SUPPORT_WHATSAPP_LOCAL = "0783180598"
private const val SUPPORT_WHATSAPP_INTL = "94783180598"

fun openWhatsAppSupport(
    context: Context,
    shopName: String,
    customMessage: String? = null
): Result<Unit> {
    val text = customMessage ?: "Hello SmartShop POS Support! I need help with my shop: $shopName (v${BuildConfig.VERSION_NAME})"
    val encoded = Uri.encode(text)
    val uri = Uri.parse("https://wa.me/$SUPPORT_WHATSAPP_INTL?text=$encoded")

    return try {
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }
}

@Composable
fun UpdateStockScreen(
    products: List<Product>,
    permissions: StaffPermissions,
    onBack: () -> Unit,
    onAdjustStock: (Product, Double, String) -> Unit,
    onNotify: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var query by remember { mutableStateOf("") }
    var filterIdx by remember { mutableIntStateOf(0) } // 0=All, 1=Low, 2=Out
    var targetProduct by remember { mutableStateOf<Product?>(null) }

    val filtered = remember(products, query, filterIdx) {
        val q = query.trim()
        products.filter { p ->
            val qOk = q.isEmpty() || p.name.contains(q, true) || p.barcode.contains(q, true)
            val fOk = when (filterIdx) {
                1 -> p.stockQty > 0 && p.stockQty <= p.minStock
                2 -> p.stockQty <= 0
                else -> true
            }
            qOk && fOk
        }.sortedBy { it.stockQty }
    }

    val lowCount = remember(products) { products.count { it.stockQty > 0 && it.stockQty <= it.minStock } }
    val outCount = remember(products) { products.count { it.stockQty <= 0 } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        SubScreenHeader("Update stock", onBack)

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Search item or barcode") },
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                singleLine = true,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("update_stock_search_input")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterIdx == 0,
                        onClick = { filterIdx = 0 },
                        label = { Text("All (${products.size})") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterIdx == 1,
                        onClick = { filterIdx = 1 },
                        label = { Text("Low ($lowCount)") }
                    )
                }
                item {
                    FilterChip(
                        selected = filterIdx == 2,
                        onClick = { filterIdx = 2 },
                        label = { Text("Out ($outCount)") }
                    )
                }
            }
        }
        HorizontalDivider(color = BorderHairline)

        if (filtered.isEmpty()) {
            EmptyStatePanel(
                icon = Icons.Default.Inventory2,
                title = "No matching items",
                subtitle = "Add products in Items first, then adjust quantities quickly here.",
                modifier = Modifier.weight(1f)
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filtered, key = { it.id }, contentType = { "stock_row" }) { p ->
                    val unit = UnitUtils.normalizeUnit(p.unit)
                    val step = UnitUtils.defaultStepForUnit(unit)
                    val qtyColor = when {
                        p.stockQty <= 0 -> StatusDanger
                        p.stockQty <= p.minStock -> StatusWarning
                        else -> StatusSuccess
                    }
                    CleanCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("update_stock_row_${p.id}"),
                        onClick = {
                            if (permissions.canManageStock) targetProduct = p
                            else onNotify("You don't have permission to update stock")
                        }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = InkPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Current: ${formatQty(p.stockQty)} $unit",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = qtyColor
                                )
                            }
                            if (permissions.canManageStock) {
                                IconButton(
                                    onClick = { onAdjustStock(p, -step, "Quick stock update") },
                                    modifier = Modifier.testTag("stock_minus_${p.id}")
                                ) {
                                    Icon(Icons.Default.Remove, contentDescription = "Decrease stock", tint = StatusDanger)
                                }
                                IconButton(
                                    onClick = { onAdjustStock(p, step, "Quick stock update") },
                                    modifier = Modifier.testTag("stock_plus_${p.id}")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = "Increase stock", tint = BrandTeal)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    targetProduct?.let { prod ->
        val unit = UnitUtils.normalizeUnit(prod.unit)
        var newQtyStr by remember(prod.id) { mutableStateOf(UnitUtils.formatQtyPlain(prod.stockQty)) }
        var reason by remember(prod.id) { mutableStateOf("Stock count adjustment") }
        val newQty = newQtyStr.toDoubleOrNull()
        val delta = if (newQty != null) newQty - prod.stockQty else 0.0

        AlertDialog(
            onDismissRequest = { targetProduct = null },
            properties = DialogProperties(dismissOnClickOutside = false),
            title = { Text("Update ${prod.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Current stock: ${formatQty(prod.stockQty)} $unit",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                    OutlinedTextField(
                        value = newQtyStr,
                        onValueChange = { newQtyStr = it },
                        label = { Text("New stock qty ($unit)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(5.0, 10.0, 25.0, 50.0, 100.0)) { addAmt ->
                            CleanPillChip(
                                label = "+${addAmt.toLong()}",
                                selected = false,
                                onClick = {
                                    val base = newQtyStr.toDoubleOrNull() ?: prod.stockQty
                                    newQtyStr = UnitUtils.formatQtyPlain(base + addAmt)
                                }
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
                Button(
                    onClick = {
                        if (newQty != null && kotlin.math.abs(delta) > 0.0001) {
                            onAdjustStock(prod, delta, reason.trim().ifBlank { "Stock count adjustment" })
                        }
                        targetProduct = null
                    },
                    enabled = newQty != null && newQty >= 0.0
                ) {
                    Text(strings.save)
                }
            },
            dismissButton = {
                TextButton(onClick = { targetProduct = null }) { Text(strings.cancel) }
            }
        )
    }
}

@Composable
fun SubscriptionPlanDialog(
    shop: Shop,
    onDismiss: () -> Unit,
    onContactWhatsApp: () -> Unit
) {
    val features = remember {
        listOf(
            "Unlimited billing, Quick Sale & barcode scan",
            "All 9 business & money reports (PDF / CSV)",
            "Thermal Bluetooth & Wi-Fi receipt printing",
            "Multi-device cloud sync & staff role controls",
            "Customer, Supplier & Purchase management"
        )
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                Icons.Default.WorkspacePremium,
                contentDescription = null,
                tint = BrandTeal,
                modifier = Modifier.size(32.dp)
            )
        },
        title = { Text("SmartShop ${shop.subscriptionPlan}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Status: ${shop.subscriptionStatus} • v${BuildConfig.VERSION_NAME}",
                    style = MaterialTheme.typography.labelLarge,
                    color = BrandTeal
                )
                HorizontalDivider(color = BorderHairline)
                features.forEach { feat ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = StatusSuccess, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(feat, style = MaterialTheme.typography.bodySmall, color = InkPrimary)
                    }
                }
                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onContactWhatsApp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.SupportAgent, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("WhatsApp Support ($SUPPORT_WHATSAPP_LOCAL)")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
