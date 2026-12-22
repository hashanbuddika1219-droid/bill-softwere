package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.example.data.Product
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanPillChip
import com.example.ui.components.UnitUtils
import com.example.ui.components.formatMoney
import com.example.ui.components.formatPlainMoney
import com.example.ui.components.formatQty
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.BrandTealContainer
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusWarning

@Composable
fun QuickSaleGridTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val strokeColor = InkSecondary.copy(alpha = 0.55f)
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .drawWithCache {
                val radius = CornerRadius(14.dp.toPx(), 14.dp.toPx())
                val stroke = Stroke(
                    width = 1.4.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 9f), 0f)
                )
                onDrawWithContent {
                    drawContent()
                    drawRoundRect(
                        color = strokeColor,
                        style = stroke,
                        cornerRadius = radius
                    )
                }
            }
            .testTag("pos_quick_sale_tile")
    ) {
        Box(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = strings.quickSale,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = InkPrimary,
                    maxLines = 1
                )
                Text(
                    text = strings.typePrice,
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary,
                    maxLines = 2
                )
            }
        }
    }
}

@Composable
fun PosProductGridCard(
    product: Product,
    price: Double,
    currency: String,
    inCartQty: Double,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val cleanUnit = UnitUtils.normalizeUnit(product.unit)
    val isMeasured = UnitUtils.isWeightOrVolumeOrLength(cleanUnit)
    val stockColor = when {
        product.stockQty <= 0 -> StatusDanger
        product.stockQty <= product.minStock -> StatusWarning
        else -> InkSecondary
    }
    val borderColor = if (inCartQty > 0) BrandTeal else BorderHairline
    val bgColor = if (inCartQty > 0) BrandTealContainer else MaterialTheme.colorScheme.surface
    val priceText = if (isMeasured) "${formatPlainMoney(price)}/$cleanUnit" else formatPlainMoney(price)
    val stockText = "${formatQty(product.stockQty)} ${strings.leftLabel}"

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(if (inCartQty > 0) 1.5.dp else 1.dp, borderColor),
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 96.dp)
            .testTag("pos_grid_product_${product.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Text(
                    text = product.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = InkPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (inCartQty > 0) {
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "×${formatQty(inCartQty)}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = BrandTeal,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Text(
                    text = priceText,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = BrandTeal,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stockText,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (product.stockQty <= 0) FontWeight.SemiBold else FontWeight.Normal,
                        fontFeatureSettings = "tnum"
                    ),
                    color = stockColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}

@Composable
fun QuickSaleDialog(
    currency: String,
    onDismiss: () -> Unit,
    onAdd: (name: String, price: Double) -> Unit
) {
    val strings = LocalAppStrings.current
    var priceStr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    val priceVal = priceStr.toDoubleOrNull() ?: 0.0
    val quickAmounts = remember { listOf(50.0, 100.0, 200.0, 500.0, 1000.0) }

    AlertDialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(dismissOnClickOutside = false),
        title = { Text(strings.quickSale) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${strings.typePrice} to add an instant item to the bill.",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
                OutlinedTextField(
                    value = priceStr,
                    onValueChange = { priceStr = it },
                    label = { Text("Amount ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_sale_amount_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickAmounts) { amt ->
                        val label = amt.toLong().toString()
                        CleanPillChip(
                            label = label,
                            selected = priceVal == amt,
                            onClick = { priceStr = label }
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Item label (optional)") },
                    placeholder = { Text(strings.quickSale) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (priceVal > 0.0) {
                    Text(
                        text = "Adds: ${formatMoney(priceVal, currency)}",
                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                        color = BrandTeal
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val label = note.trim().ifBlank { strings.quickSale }
                    onAdd(label, priceVal)
                },
                enabled = priceVal > 0.0,
                modifier = Modifier.testTag("confirm_quick_sale_button")
            ) {
                Text(strings.add)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancel) }
        }
    )
}
