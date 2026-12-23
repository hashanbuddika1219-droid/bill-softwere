package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddBox
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.PersonOutline
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.RemoveShoppingCart
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Store
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.ui.platform.LocalContext
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PrinterType
import com.example.data.Shift
import com.example.data.Shop
import com.example.localization.LocalAppStrings
import com.example.ui.components.CleanCard
import com.example.ui.components.KpiCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.formatMoney
import com.example.ui.components.formatQty
import com.example.ui.theme.ActionGreen
import com.example.ui.theme.BorderHairline
import com.example.ui.theme.BrandTeal
import com.example.ui.theme.BrandTealContainer
import com.example.ui.theme.HeroBlueEnd
import com.example.ui.theme.HeroBlueStart
import com.example.ui.theme.HeroBlueTrack
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.InkTertiary
import com.example.ui.theme.StatusDanger
import com.example.ui.theme.StatusDangerBg
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.ui.theme.StatusWarningBg
import com.example.ui.theme.SurfaceMuted
import com.example.ui.viewmodel.DailySalePoint
import com.example.ui.viewmodel.DashboardMetrics
import java.util.Calendar

private data class ChecklistStep(
    val id: String,
    val title: String,
    val done: Boolean,
    val onClick: () -> Unit
)

@Composable
fun DashboardScreen(
    shop: Shop,
    metrics: DashboardMetrics,
    openShift: Shift? = null,
    receiptShared: Boolean = false,
    hideGetStarted: Boolean = false,
    onHideGetStarted: (Boolean) -> Unit = {},
    onOpenPos: () -> Unit,
    onOpenScanner: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenExpenses: () -> Unit,
    onOpenReports: () -> Unit = {},
    onOpenShifts: () -> Unit = {},
    onOpenPrinter: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onSwitchShop: () -> Unit,
    onNotify: (String) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val cur = shop.currency
    var showProfitTab by remember { mutableStateOf(false) }

    val greeting = remember(strings) {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> strings.goodMorning
            in 12..16 -> strings.goodAfternoon
            else -> strings.goodEvening
        }
    }

    val receiptDone = receiptShared || PrinterType.safeValueOf(shop.printerType) != PrinterType.NONE
    val businessDetailsDone = shop.address.isNotBlank() || shop.phone.isNotBlank()
    val checklistSteps = remember(
        strings,
        metrics.totalProducts,
        metrics.totalInvoices,
        receiptDone,
        businessDetailsDone
    ) {
        listOf(
            ChecklistStep("item", strings.addAnItem, metrics.totalProducts > 0, onOpenInventory),
            ChecklistStep("sale", strings.makeFirstSale, metrics.totalInvoices > 0, onOpenPos),
            ChecklistStep("receipt", strings.printOrShareReceipt, receiptDone, onOpenPrinter),
            ChecklistStep("details", strings.addBusinessDetails, businessDetailsDone, onOpenSettings)
        )
    }
    val completedStepsCount = checklistSteps.count { it.done }

    val cashInHand = remember(openShift, metrics.todayCashSales, metrics.todayExpenses) {
        val base = openShift?.openingCash ?: 0.0
        (base + metrics.todayCashSales - metrics.todayExpenses).coerceAtLeast(0.0)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Greeting & Shop Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = greeting,
                        style = MaterialTheme.typography.labelLarge,
                        color = InkSecondary
                    )
                    Text(
                        text = shop.name,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = {
                            openWhatsAppSupport(context, shop.name).onFailure {
                                onNotify("WhatsApp support: $SUPPORT_WHATSAPP_LOCAL")
                            }
                        },
                        modifier = Modifier.testTag("dashboard_help_button")
                    ) {
                        Icon(
                            Icons.Default.SupportAgent,
                            contentDescription = strings.helpSupport,
                            tint = InkPrimary
                        )
                    }
                    IconButton(
                        onClick = onSwitchShop,
                        modifier = Modifier.testTag("dashboard_switch_shop_button")
                    ) {
                        Icon(
                            Icons.Default.SwapHoriz,
                            contentDescription = strings.switchShop,
                            tint = InkPrimary
                        )
                    }
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier.testTag("dashboard_settings_button")
                    ) {
                        Icon(
                            Icons.Default.Settings,
                            contentDescription = strings.shopSettings,
                            tint = InkPrimary
                        )
                    }
                }
            }
        }

        // Animated Sales | Profit Toggle Hero Card
        item {
            HeroSalesProfitCard(
                currency = cur,
                metrics = metrics,
                showProfit = showProfitTab,
                onSelectTab = { showProfitTab = it }
            )
        }

        // Primary Emerald "+ New sale" & quick Scan button side-by-side
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenPos,
                    modifier = Modifier
                        .weight(1f)
                        .height(54.dp)
                        .testTag("quick_new_bill_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ActionGreen,
                        contentColor = Color(0xFF052E16)
                    ),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = strings.newSale,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                        maxLines = 1
                    )
                }
                Button(
                    onClick = onOpenScanner,
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("quick_scan_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = Color.White
                    ),
                    contentPadding = PaddingValues(horizontal = 18.dp),
                    elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
                ) {
                    Icon(Icons.Default.QrCodeScanner, contentDescription = strings.scanItem, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Scan",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        maxLines = 1
                    )
                }
            }
        }

        // "Get started" Checklist Card (auto-hides once all steps are complete!)
        if (!hideGetStarted && completedStepsCount < checklistSteps.size) {
            item(key = "get_started_card") {
                GetStartedChecklistCard(
                    steps = checklistSteps,
                    completedCount = completedStepsCount,
                    onHide = { onHideGetStarted(true) }
                )
            }
        }

        // Cash Register Card (compact & balanced side-by-side layout)
        item {
            CleanCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dashboard_cash_register_card"),
                onClick = onOpenShifts
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.cashRegister,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = if (openShift != null) "${strings.cashInHand} • Shift open" else strings.cashInHand,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (openShift != null) StatusSuccess else InkSecondary
                            )
                        }
                        Text(
                            text = strings.viewCashLedger,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = BrandTeal,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onOpenShifts() }
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = formatMoney(cashInHand, cur),
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = InkPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "In: ${formatMoney(metrics.todayCashSales, cur)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = StatusSuccess,
                                maxLines = 1
                            )
                            Text(
                                text = "Exp: ${formatMoney(metrics.todayExpenses, cur)}",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = if (metrics.todayExpenses > 0) StatusDanger else InkSecondary,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Quick Actions Strip (clean 4 shortcuts with distinct meaning)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    icon = Icons.Default.AddBox,
                    label = "Items",
                    onClick = onOpenInventory,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Default.MoneyOff,
                    label = "Expense",
                    onClick = onOpenExpenses,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Default.ReceiptLong,
                    label = "Shift",
                    onClick = onOpenShifts,
                    modifier = Modifier.weight(1f)
                )
                QuickActionTile(
                    icon = Icons.Default.Assessment,
                    label = strings.reports,
                    onClick = onOpenReports,
                    modifier = Modifier.weight(1f).testTag("quick_reports_button")
                )
            }
        }

        // Inventory & Debts Overview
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

        // Stock Alert Banner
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

        // Animated Weekly Sales Bar Chart
        item {
            CleanCard(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp)) {
                    SectionHeader(
                        title = strings.weeklySalesChart,
                        trailing = {
                            Text(
                                text = formatMoney(metrics.weeklySales.sumOf { it.amount }, cur),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = BrandTeal
                            )
                        }
                    )
                    Spacer(Modifier.height(10.dp))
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun HeroSalesProfitCard(
    currency: String,
    metrics: DashboardMetrics,
    showProfit: Boolean,
    onSelectTab: (Boolean) -> Unit
) {
    val strings = LocalAppStrings.current
    val billWord = if (metrics.todayBillCount == 1) "BILL" else "BILLS"

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Segmented Sales | Profit Pill Toggle
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(999.dp),
                color = SurfaceMuted
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp)
                ) {
                    SegmentedHeroTab(
                        label = strings.salesTab,
                        selected = !showProfit,
                        onClick = { onSelectTab(false) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_tab_sales")
                    )
                    SegmentedHeroTab(
                        label = strings.profitTab,
                        selected = showProfit,
                        onClick = { onSelectTab(true) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("hero_tab_profit")
                    )
                }
            }

            // Glowing Royal Blue Gradient Display Box with subtle grid lines
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(HeroBlueStart, HeroBlueEnd)
                        )
                    )
                    .border(
                        width = 1.dp,
                        color = HeroBlueTrack.copy(alpha = 0.45f),
                        shape = RoundedCornerShape(16.dp)
                    )
                    .drawWithCache {
                        val step = 28.dp.toPx()
                        val gridColor = Color.White.copy(alpha = 0.055f)
                        onDrawWithContent {
                            var x = step
                            while (x < size.width) {
                                drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                                x += step
                            }
                            var y = step
                            while (y < size.height) {
                                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                                y += step
                            }
                            drawContent()
                        }
                    }
            ) {
                val isProfit = showProfit
                val displayValue = if (isProfit) metrics.todayNetProfit else metrics.todaySales
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (isProfit) strings.todaysProfitHeader else strings.todaysSalesHeader,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    letterSpacing = 1.1.sp,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = Color.White.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = if (isProfit) {
                                        if (metrics.todayExpenses > 0) "EXP ${formatMoney(metrics.todayExpenses, currency)}" else "NO EXP"
                                    } else {
                                        "${metrics.todayBillCount} $billWord"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                        Text(
                            text = formatMoney(displayValue, currency),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = Color.White,
                            maxLines = 2
                        )
                    }
            }

            // Progress accent line (drawn in draw phase — zero recomposition)
            val ratio = remember(metrics.todaySales, metrics.todayNetProfit, metrics.todayCashSales, showProfit) {
                if (showProfit) {
                    if (metrics.todaySales <= 0.0) 0.15f
                    else (metrics.todayNetProfit / metrics.todaySales).toFloat().coerceIn(0.08f, 1f)
                } else {
                    if (metrics.todaySales <= 0.0) 0.15f
                    else (metrics.todayCashSales / metrics.todaySales).toFloat().coerceIn(0.15f, 1f)
                }
            }
            val barState = animateFloatAsState(
                targetValue = ratio,
                animationSpec = tween(280, easing = FastOutSlowInEasing),
                label = "hero_bar"
            )
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
            ) {
                val r = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(color = BrandTealContainer, cornerRadius = r)
                drawRoundRect(
                    color = BrandTeal,
                    size = Size(size.width * barState.value, size.height),
                    cornerRadius = r
                )
            }

            // Payment Breakdown Dots (wraps cleanly on narrow screens — nothing clips)
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!showProfit) {
                    BreakdownDot(color = BrandTeal, text = "Cash ${formatMoney(metrics.todayCashSales, currency)}")
                    if (metrics.todayCardSales > 0) {
                        BreakdownDot(color = ActionGreen, text = "Card ${formatMoney(metrics.todayCardSales, currency)}")
                    }
                    if (metrics.todayBankSales > 0) {
                        BreakdownDot(color = StatusWarning, text = "Bank ${formatMoney(metrics.todayBankSales, currency)}")
                    }
                    if (metrics.todayCreditSales > 0) {
                        BreakdownDot(color = StatusDanger, text = "Due ${formatMoney(metrics.todayCreditSales, currency)}")
                    }
                } else {
                    BreakdownDot(color = StatusSuccess, text = "Gross ${formatMoney(metrics.todayProfit, currency)}")
                    BreakdownDot(color = StatusDanger, text = "Exp ${formatMoney(metrics.todayExpenses, currency)}")
                }
            }
        }
    }
}

@Composable
private fun SegmentedHeroTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(999.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = modifier.height(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) Color.White else InkSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BreakdownDot(color: Color, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
            color = InkSecondary,
            maxLines = 1
        )
    }
}

@Composable
private fun GetStartedChecklistCard(
    steps: List<ChecklistStep>,
    completedCount: Int,
    onHide: () -> Unit
) {
    val strings = LocalAppStrings.current
    val targetSweep = if (steps.isEmpty()) 0f else (completedCount.toFloat() / steps.size.toFloat()) * 360f
    val animatedSweep by animateFloatAsState(
        targetValue = targetSweep,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "ring_sweep"
    )
    val firstIncompleteId = steps.firstOrNull { !it.done }?.id

    CleanCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier.size(52.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val strokeW = 5.dp.toPx()
                        drawArc(
                            color = BorderHairline,
                            startAngle = 0f,
                            sweepAngle = 360f,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                        drawArc(
                            color = BrandTeal,
                            startAngle = -90f,
                            sweepAngle = animatedSweep,
                            useCenter = false,
                            style = Stroke(width = strokeW, cap = StrokeCap.Round)
                        )
                    }
                    Text(
                        text = "$completedCount/${steps.size}",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = InkPrimary
                    )
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.getStarted,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "$completedCount of ${steps.size} done",
                        style = MaterialTheme.typography.bodySmall,
                        color = InkSecondary
                    )
                }
                TextButton(onClick = onHide, modifier = Modifier.testTag("hide_get_started_button")) {
                    Text(strings.hideLabel, color = BrandTeal)
                }
            }

            Spacer(Modifier.height(10.dp))
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                steps.forEach { step ->
                    val isNext = step.id == firstIncompleteId
                    val rowBg = if (isNext) BrandTealContainer.copy(alpha = 0.7f) else Color.Transparent
                    Surface(
                        onClick = step.onClick,
                        shape = RoundedCornerShape(12.dp),
                        color = rowBg,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("checklist_${step.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (step.done) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(BrandTeal),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        Icons.Default.Check,
                                        contentDescription = "Done",
                                        tint = Color.White,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .border(2.dp, if (isNext) BrandTeal else InkTertiary, CircleShape)
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = step.title,
                                style = MaterialTheme.typography.bodyLarge.copy(
                                    fontWeight = if (isNext) FontWeight.SemiBold else FontWeight.Normal,
                                    textDecoration = if (step.done) TextDecoration.LineThrough else TextDecoration.None
                                ),
                                color = if (step.done) InkSecondary else InkPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            if (!step.done) {
                                Icon(
                                    Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = null,
                                    tint = if (isNext) BrandTeal else InkTertiary
                                )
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
        modifier = modifier.height(64.dp),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, BorderHairline)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 4.dp)
        ) {
            Icon(icon, contentDescription = label, tint = BrandTeal, modifier = Modifier.size(22.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = InkPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WeeklySalesBarChart(points: List<DailySalePoint>) {
    val maxVal = remember(points) { (points.maxOfOrNull { it.amount } ?: 0.0).coerceAtLeast(1.0) }
    val barColor = BrandTeal
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val progress = animateFloatAsState(
        targetValue = 1f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "bars_progress"
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(112.dp)
        ) {
            if (points.isEmpty()) return@Canvas
            val slotW = size.width / points.size
            val barW = (slotW * 0.56f).coerceAtLeast(16f)
            val anim = progress.value
            points.forEachIndexed { idx, point ->
                val x = idx * slotW + (slotW - barW) / 2f
                drawRoundRect(
                    color = trackColor,
                    topLeft = Offset(x, 0f),
                    size = Size(barW, size.height),
                    cornerRadius = CornerRadius(10f, 10f)
                )
                if (point.amount > 0) {
                    val ratio = (point.amount / maxVal).toFloat().coerceIn(0f, 1f) * anim
                    val h = (ratio * size.height).coerceAtLeast(10f)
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
                    color = if (point.amount > 0) MaterialTheme.colorScheme.onSurface else InkTertiary
                )
            }
        }
    }
}
