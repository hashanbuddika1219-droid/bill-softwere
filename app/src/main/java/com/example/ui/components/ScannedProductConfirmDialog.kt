package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.Product
import com.example.localization.LocalAppStrings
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

@Composable
fun ScannedProductConfirmDialog(
    product: Product,
    currency: String,
    useWholesalePrice: Boolean,
    canOverridePrice: Boolean,
    showScanNext: Boolean,
    badgeLabel: String = "Item Scanned",
    onCancel: () -> Unit,
    onAdd: (qty: Double, discountAmount: Double, unitPriceOverride: Double?, scanNext: Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val unit = UnitUtils.normalizeUnit(product.unit)
    val isMeasurable = UnitUtils.isWeightOrVolumeOrLength(unit)
    val qtyStep = UnitUtils.defaultStepForUnit(unit)
    val quickPresets = remember(unit) { UnitUtils.quickQtyPresetsForUnit(unit) }
    val initialPrice = if (useWholesalePrice && product.wholesalePrice > 0.0) {
        product.wholesalePrice
    } else {
        product.sellingPrice
    }

    var qtyText by remember(product.id, unit) { mutableStateOf("1") }
    var buyByAmountMode by remember(product.id) { mutableStateOf(false) }
    var targetAmountText by remember(product.id) { mutableStateOf("") }
    var discountText by remember(product.id) { mutableStateOf("") }
    var priceText by remember(product.id, initialPrice) {
        mutableStateOf(
            if (initialPrice % 1.0 == 0.0) initialPrice.toLong().toString()
            else "%.2f".format(initialPrice)
        )
    }

    val unitPrice = if (canOverridePrice) (priceText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: initialPrice) else initialPrice
    val qty = UnitUtils.roundQty(qtyText.toDoubleOrNull()?.takeIf { it > 0.0 } ?: 0.0)
    val discount = UnitUtils.roundMoney(discountText.toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0)
    val gross = qty * unitPrice
    val lineTotal = UnitUtils.roundMoney((gross - discount).coerceAtLeast(0.0))
    val overStock = qty > product.stockQty
    val outOfStock = product.stockQty <= 0.0
    val subHint = UnitUtils.subUnitHint(qty, unit)

    fun setQty(newVal: Double) {
        val clamped = UnitUtils.roundQty(newVal.coerceAtLeast(0.001))
        qtyText = UnitUtils.formatQtyPlain(clamped)
        if (buyByAmountMode && unitPrice > 0.0) {
            targetAmountText = "%.0f".format(clamped * unitPrice)
        }
    }

    Dialog(
        onDismissRequest = onCancel,
        properties = DialogProperties(
            dismissOnClickOutside = false,
            dismissOnBackPress = false,
            usePlatformDefaultWidth = false
        )
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            shadowElevation = 10.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .testTag("scanned_product_confirm_dialog")
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Header with confirmation badge
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = StatusSuccessBg
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = StatusSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = badgeLabel,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = StatusSuccess
                            )
                        }
                    }
                    StatusPill(
                        text = unit.uppercase(),
                        textColor = BrandTeal,
                        backgroundColor = BrandTealContainer
                    )
                    if (useWholesalePrice && product.wholesalePrice > 0.0) {
                        StatusPill(
                            text = "Wholesale",
                            textColor = BrandTeal,
                            backgroundColor = BrandTealContainer
                        )
                    }
                }

                // Product name, barcode & stock
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = product.name,
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        if (product.barcode.isNotBlank()) {
                            Text(
                                text = product.barcode,
                                style = MaterialTheme.typography.labelMedium,
                                color = InkTertiary
                            )
                        }
                        StatusPill(
                            text = "Stock: ${formatQty(product.stockQty)} $unit",
                            textColor = when {
                                outOfStock -> StatusDanger
                                product.stockQty <= product.minStock -> StatusWarning
                                else -> StatusSuccess
                            },
                            backgroundColor = when {
                                outOfStock -> StatusDangerBg
                                product.stockQty <= product.minStock -> StatusWarningBg
                                else -> StatusSuccessBg
                            }
                        )
                    }
                }

                if (outOfStock || overStock) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (outOfStock) StatusDangerBg else StatusWarningBg,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                Icons.Default.Warning,
                                contentDescription = null,
                                tint = if (outOfStock) StatusDanger else StatusWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (outOfStock) {
                                    "Out of stock! Selling will make stock negative."
                                } else {
                                    "Qty exceeds available stock (${formatQty(product.stockQty)} $unit)."
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = if (outOfStock) StatusDanger else StatusWarning
                            )
                        }
                    }
                }

                HorizontalDivider(color = BorderHairline)

                // Quantity header + optional "By Rs" mode for kg/g/L/ml/m items
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Quantity ($unit)",
                            style = MaterialTheme.typography.labelLarge,
                            color = InkSecondary
                        )
                        if (subHint != null) {
                            Text(
                                text = "= $subHint",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = BrandTeal
                            )
                        }
                    }
                    if (isMeasurable && unitPrice > 0.0) {
                        CleanPillChip(
                            label = if (buyByAmountMode) "By Qty ($unit)" else "By $currency",
                            selected = buyByAmountMode,
                            onClick = { buyByAmountMode = !buyByAmountMode },
                            modifier = Modifier.testTag("scan_by_amount_toggle")
                        )
                    }
                }

                if (buyByAmountMode && unitPrice > 0.0) {
                    OutlinedTextField(
                        value = targetAmountText,
                        onValueChange = { txt ->
                            targetAmountText = txt
                            val amt = txt.toDoubleOrNull() ?: 0.0
                            if (amt > 0.0) {
                                val computed = UnitUtils.roundQty(amt / unitPrice)
                                qtyText = UnitUtils.formatQtyPlain(computed)
                            }
                        },
                        label = { Text("Enter amount ($currency) — auto calculates $unit") },
                        placeholder = { Text("e.g. 200") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        supportingText = {
                            if (qty > 0.0) {
                                Text("= ${formatQty(qty)} $unit${if (subHint != null) " ($subHint)" else ""}")
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("scan_target_amount_input")
                    )
                    val amtPresets = listOf(100.0, 200.0, 250.0, 500.0, 1000.0)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(amtPresets) { amt ->
                            CleanPillChip(
                                label = "$currency ${amt.toInt()}",
                                selected = kotlin.math.abs((targetAmountText.toDoubleOrNull() ?: -1.0) - amt) < 0.01,
                                onClick = {
                                    targetAmountText = amt.toInt().toString()
                                    qtyText = UnitUtils.formatQtyPlain(UnitUtils.roundQty(amt / unitPrice))
                                }
                            )
                        }
                    }
                } else {
                    // Quantity Stepper (unit-aware step!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.size(52.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    val curVal = qtyText.toDoubleOrNull() ?: qtyStep
                                    setQty((curVal - qtyStep).coerceAtLeast(qtyStep))
                                },
                                modifier = Modifier
                                    .size(52.dp)
                                    .testTag("scan_qty_minus")
                            ) {
                                Icon(Icons.Default.Remove, contentDescription = "Decrease quantity")
                            }
                        }
                        OutlinedTextField(
                            value = qtyText,
                            onValueChange = { qtyText = it },
                            singleLine = true,
                            suffix = { Text(unit, style = MaterialTheme.typography.labelLarge, color = InkSecondary) },
                            textStyle = MaterialTheme.typography.titleLarge.copy(
                                textAlign = TextAlign.Center,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum"
                            ),
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("scan_qty_input")
                        )
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BrandTealContainer,
                            modifier = Modifier.size(52.dp)
                        ) {
                            IconButton(
                                onClick = {
                                    val curVal = qtyText.toDoubleOrNull() ?: 0.0
                                    setQty(curVal + qtyStep)
                                },
                                modifier = Modifier
                                    .size(52.dp)
                                    .testTag("scan_qty_plus")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = "Increase quantity", tint = BrandTeal)
                            }
                        }
                    }

                    // Smart unit-aware quick qty presets
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(quickPresets) { (lbl, value) ->
                            CleanPillChip(
                                label = lbl,
                                selected = kotlin.math.abs(qty - value) < 0.0005,
                                onClick = { setQty(value) }
                            )
                        }
                    }
                }

                // Unit Price (RBAC gated)
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { if (canOverridePrice) priceText = it },
                    enabled = canOverridePrice,
                    label = { Text("${strings.sellingPrice} ($currency / $unit)") },
                    supportingText = if (!canOverridePrice) {
                        { Text("Price locked (Manager/Owner only)") }
                    } else null,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scan_price_input")
                )

                // Item Discount + Quick % chips
                OutlinedTextField(
                    value = discountText,
                    onValueChange = { discountText = it },
                    label = { Text("Item ${strings.discount} ($currency)") },
                    placeholder = { Text("0.00") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("scan_discount_input")
                )
                val pctPresets = listOf(5, 10, 15)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(pctPresets) { pct ->
                        val presetAmt = UnitUtils.roundMoney((gross * pct) / 100.0)
                        val selected = presetAmt > 0.0 && kotlin.math.abs(discount - presetAmt) < 0.05
                        CleanPillChip(
                            label = "-$pct%",
                            selected = selected,
                            onClick = {
                                discountText = if (presetAmt % 1.0 == 0.0) presetAmt.toLong().toString()
                                else "%.2f".format(presetAmt)
                            }
                        )
                    }
                    item {
                        CleanPillChip(
                            label = "No Disc",
                            selected = discount <= 0.0,
                            onClick = { discountText = "" }
                        )
                    }
                }

                // Live Total Preview
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${formatQty(qty)} $unit × ${formatMoney(unitPrice, currency)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                        if (discount > 0.0) {
                            Text(
                                text = "Saved ${formatMoney(discount, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = StatusSuccess
                            )
                        }
                    }
                    Text(
                        text = formatMoney(lineTotal, currency),
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = BrandTeal
                    )
                }

                // Actions
                val priceOverride = if (canOverridePrice && kotlin.math.abs(unitPrice - initialPrice) > 0.001) {
                    unitPrice
                } else null

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { onAdd(qty, discount, priceOverride, false) },
                        enabled = qty > 0.0,
                        shape = RoundedCornerShape(999.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("scan_add_to_bill_button")
                    ) {
                        Text("Add to Bill • ${formatMoney(lineTotal, currency)}")
                    }
                    if (showScanNext) {
                        OutlinedButton(
                            onClick = { onAdd(qty, discount, priceOverride, true) },
                            enabled = qty > 0.0,
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("scan_add_and_next_button")
                        ) {
                            Icon(
                                Icons.Default.QrCodeScanner,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Add & Scan Next")
                        }
                    }
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("scan_cancel_button")
                    ) {
                        Text(strings.cancel)
                    }
                }
            }
        }
    }
}
