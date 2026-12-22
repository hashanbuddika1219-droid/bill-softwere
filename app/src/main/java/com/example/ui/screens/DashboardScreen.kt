package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RemoveShoppingCart
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Shop
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.components.KpiCard
import com.example.ui.components.SectionHeader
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
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.viewmodel.DailySalePoint
import com.example.ui.viewmodel.DashboardMetrics

@Composable
fun DashboardScreen(
    shop: Shop,
    metrics: DashboardMetrics,
    onOpenPos: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenExpenses: () -> Unit,
    onSwitchShop: () -> Unit
) {
    val strings = LocalAppStrings.current
    val cur = shop.currency

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Shop header card
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = shop.name,
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StatusPill(
                            text = shop.subscriptionStatus,
                            textColor = BrandTeal,
                            backgroundColor = BrandTealContainer
                        )
                        Text(
                            text = "${strings.monthlySales}: ${formatMoney(metrics.monthlySales, cur)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = InkSecondary
                        )
                    }
                }
                OutlinedButton(
                    onClick = onSwitchShop,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.testTag("dashboard_switch_shop_button")
                ) {
                    Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(strings.switchShop, maxLines = 1)
                }
            }
            Spacer(Modifier.height(10.dp))
            HorizontalDivider(color = BorderHairline)
        }

        // Quick Actions Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenPos,
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("quick_new_bill_button"),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Icon(Icons.Default.PointOfSale, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(strings.newBill, maxLines = 1)
                }
                QuickActionTile(
                    icon = Icons.Default.QrCodeScanner,
                    label = strings.scanItem,
                    onClick = onOpenScanner,
                    modifier = Modifier.weight(1f).testTag("quick_scan_button")
                )
                QuickActionTile(
                    icon = Icons.Default.AddBox,
                    label = strings.addProduct,
                    onClick = onOpenInventory,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Default.MoneyOff,
                    label = strings.addExpense,
                    onClick = onOpenExpenses,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Primary Sales & Profit KPIs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard(
                    label = strings.todaySales,
                    value = formatMoney(metrics.todaySales, cur),
                    icon = Icons.Default.AttachMoney,
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = strings.todayProfit,
                    value = formatMoney(metrics.todayProfit, cur),
                    icon = Icons.AutoMirrored.Filled.TrendingUp,
                    valueColor = if (metrics.todayProfit >= 0) StatusSuccess else StatusDanger,
                    iconTint = StatusSuccess,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Expenses & Invoices
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard(
                    label = strings.totalExpenses,
                    value = formatMoney(metrics.todayExpenses, cur),
                    icon = Icons.Default.MoneyOff,
                    iconTint = StatusWarning,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = strings.totalInvoices,
                    value = metrics.totalInvoices.toString(),
                    icon = Icons.Default.ReceiptLong,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Inventory Health KPIs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard(
                    label = strings.totalProducts,
                    value = metrics.totalProducts.toString(),
                    subtitle = "${strings.stockValue}: ${formatMoney(metrics.stockValue, cur)}",
                    icon = Icons.Default.Inventory2,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = strings.lowStockAlerts,
                    value = metrics.lowStockCount.toString(),
                    subtitle = "${strings.outOfStock}: ${metrics.outOfStockCount}",
                    icon = Icons.Default.WarningAmber,
                    valueColor = if (metrics.lowStockCount > 0) StatusWarning else MaterialTheme.colorScheme.onSurface,
                    iconTint = StatusWarning,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Debts Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KpiCard(
                    label = strings.customerDebts,
                    value = formatMoney(metrics.customerDebts, cur),
                    icon = Icons.Default.PersonOutline,
                    valueColor = if (metrics.customerDebts > 0) StatusDanger else MaterialTheme.colorScheme.onSurface,
                    iconTint = StatusDanger,
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = strings.supplierDebts,
                    value = formatMoney(metrics.supplierDebts, cur),
                    icon = Icons.Default.AccountBalanceWallet,
                    iconTint = InkSecondary,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Alert Banner when out-of-stock or low stock exists
        if (metrics.outOfStockCount > 0 || metrics.expiringSoonCount > 0) {
            item {
                CleanCard(onClick = onOpenInventory) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .background(
                                    if (metrics.outOfStockCount > 0) StatusDangerBg else StatusWarningBg,
                                    RoundedCornerShape(10.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                if (metrics.outOfStockCount > 0) Icons.Default.RemoveShoppingCart else Icons.Default.WarningAmber,
                                contentDescription = null,
                                tint = if (metrics.outOfStockCount > 0) StatusDanger else StatusWarning,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${metrics.outOfStockCount} ${strings.outOfStock} • ${metrics.lowStockCount} ${strings.lowStockAlerts}",
                                style = MaterialTheme.typography.titleSmall
                            )
                            Text(
                                text = if (metrics.expiringSoonCount > 0) {
                                    "${metrics.expiringSoonCount} ${strings.expiring} (30 days)"
                                } else {
                                    "Tap to review inventory stock alerts"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = InkSecondary
                            )
                        }
                    }
                }
            }
        }

        // Weekly Sales Bar Chart (Canvas)
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(
                        title = strings.weeklySalesChart,
                        trailing = {
                            Text(
                                text = formatMoney(metrics.weeklySales.sumOf { it.amount }, cur),
                                style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                color = BrandTeal
                            )
                        }
                    )
                    Spacer(Modifier.height(16.dp))
                    WeeklySalesBarChart(points = metrics.weeklySales)
                }
            }
        }

        // Best-Selling Products
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(16.dp)) {
                    SectionHeader(title = strings.bestSelling)
                    Spacer(Modifier.height(10.dp))
                    if (metrics.bestSelling.isEmpty()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            Icon(Icons.Default.Store, contentDescription = null, tint = InkTertiary, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(strings.noData, color = InkTertiary, style = MaterialTheme.typography.bodyMedium)
                        }
                    } else {
                        metrics.bestSelling.forEachIndexed { idx, product ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = BrandTeal,
                                        modifier = Modifier.width(24.dp)
                                    )
                                    Column {
                                        Text(
                                            text = product.name,
                                            style = MaterialTheme.typography.bodyLarge,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = product.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = InkTertiary
                                        )
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${formatQty(product.soldCount)} sold",
                                        style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = formatMoney(product.sellingPrice, cur),
                                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                        color = InkSecondary
                                    )
                                }
                            }
                            if (idx < metrics.bestSelling.lastIndex) {
                                HorizontalDivider(color = BorderHairline)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.height(50.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, BorderHairline)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = BrandTeal, modifier = Modifier.size(18.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WeeklySalesBarChart(points: List<DailySalePoint>) {
    val maxVal = (points.maxOfOrNull { it.amount } ?: 0.0).coerceAtLeast(1.0)
    val barColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(140.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val slotW = size.width / points.size
            val barW = (slotW * 0.56f).coerceAtLeast(16f)
            points.forEachIndexed { idx, point ->
                val x = idx * slotW + (slotW - barW) / 2f
                // Subtle background track
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                val ratio = (point.amount / maxVal).toFloat().coerceIn(0f, 1f)
                val h = if (point.amount > 0) (ratio * size.height).coerceAtLeast(10f) else 0f
                if (h > 0f) {
                    drawRoundRect(
                        color = barColor,
                        topLeft = Offset(x, size.height - h),
                        size = Size(barW, h),
                        cornerRadius = CornerRadius(10f, 10f)
                    )
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceAround
        ) {
            points.forEach { point ->
                Text(
                    text = point.label,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (point.amount > 0) MaterialTheme.colorScheme.onSurface else Color.Gray
                )
            }
        }
    }
}
