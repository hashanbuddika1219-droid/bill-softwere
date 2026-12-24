package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.Invoice
import com.example.data.Shop
import com.example.hardware.LocalMediaHelper

private val PaperBg = Color(0xFFFFFFFF)
private val PaperInk = Color(0xFF111827)
private val PaperMuted = Color(0xFF4B5563)
private val PaperSubtle = Color(0xFF6B7280)
private val PaperDivider = Color(0xFFD1D5DB)

/**
 * Clean thermal-paper-style receipt preview showing the owner's logo, shop profile,
 * BRN/TIN, items, totals, split payment breakdown, thank-you footer, and LankaPOS line.
 */
@Composable
fun ReceiptPreviewCard(
    shop: Shop,
    logoBitmap: Bitmap?,
    invoice: Invoice? = null,
    customerBalance: Double? = null,
    modifier: Modifier = Modifier
) {
    val cur = shop.currency.ifBlank { "LKR" }
    val footerText = shop.receiptFooter.trim().ifBlank { LocalMediaHelper.DEFAULT_RECEIPT_FOOTER }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = PaperBg,
        border = BorderStroke(1.dp, PaperDivider),
        shadowElevation = 2.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (logoBitmap != null && !logoBitmap.isRecycled) {
                Image(
                    bitmap = logoBitmap.asImageBitmap(),
                    contentDescription = "Shop Logo",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .heightIn(max = 58.dp)
                        .widthIn(max = 160.dp)
                )
                Spacer(Modifier.height(6.dp))
            }

            Text(
                text = shop.name.ifBlank { "Your Shop Name" },
                color = PaperInk,
                fontSize = 16.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            if (shop.receiptHeader.isNotBlank() && shop.receiptHeader.trim() != shop.name.trim()) {
                Text(
                    text = shop.receiptHeader.trim(),
                    color = PaperMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
            if (shop.address.isNotBlank()) {
                Text(
                    text = shop.address.trim(),
                    color = PaperMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
            if (shop.phone.isNotBlank()) {
                Text(
                    text = "Tel: ${shop.phone.trim()}",
                    color = PaperMuted,
                    fontSize = 11.sp,
                    textAlign = TextAlign.Center
                )
            }
            if (shop.brn.isNotBlank()) {
                Text(text = "BRN: ${shop.brn.trim()}", color = PaperMuted, fontSize = 10.sp, textAlign = TextAlign.Center)
            }
            if (shop.tin.isNotBlank()) {
                Text(text = "TIN: ${shop.tin.trim()}", color = PaperMuted, fontSize = 10.sp, textAlign = TextAlign.Center)
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = PaperDivider, thickness = 1.dp)
            Spacer(Modifier.height(6.dp))

            if (invoice != null) {
                ReceiptMetaRow("Bill #", invoice.invoiceNumber)
                ReceiptMetaRow("Date", formatDateTime(invoice.createdAt?.toDate()))
                if (invoice.cashierName.isNotBlank()) {
                    ReceiptMetaRow("Cashier", invoice.cashierName)
                }
                if (invoice.customerName.isNotBlank()) {
                    ReceiptMetaRow("Customer", invoice.customerName)
                }

                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = PaperDivider, thickness = 1.dp)
                Spacer(Modifier.height(6.dp))

                invoice.parsedItems().forEach { item ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp)
                    ) {
                        Text(
                            text = item.name,
                            color = PaperInk,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            val qtyStr = UnitUtils.formatQtyClean(item.qty)
                            Text(
                                text = "$qtyStr ${item.unit} × ${formatPlainMoney(item.unitPrice)}",
                                color = PaperMuted,
                                fontSize = 11.sp,
                                fontFamily = FontFamily.Monospace
                            )
                            Text(
                                text = "$cur ${formatPlainMoney(item.total)}",
                                color = PaperInk,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))
                HorizontalDivider(color = PaperDivider, thickness = 1.dp)
                Spacer(Modifier.height(6.dp))

                val discTotal = invoice.itemDiscountTotal + invoice.billDiscount
                if (discTotal > 0.0) {
                    ReceiptMoneyRow("Subtotal", formatMoney(invoice.subtotal, cur))
                    ReceiptMoneyRow("Discount", "-${formatMoney(discTotal, cur)}")
                }
                if (invoice.taxAmount > 0.0) {
                    ReceiptMoneyRow("Tax", formatMoney(invoice.taxAmount, cur))
                }
                ReceiptMoneyRow(
                    label = "TOTAL",
                    value = formatMoney(invoice.grandTotal, cur),
                    bold = true
                )
                if (invoice.paymentMethod == "SPLIT") {
                    if (invoice.cashPaid > 0.0) ReceiptMoneyRow("Cash", formatMoney(invoice.cashPaid, cur))
                    if (invoice.cardPaid > 0.0) ReceiptMoneyRow("Card", formatMoney(invoice.cardPaid, cur))
                    if (invoice.bankPaid > 0.0) ReceiptMoneyRow("Bank", formatMoney(invoice.bankPaid, cur))
                } else {
                    val totalGiven = (invoice.cashPaid + invoice.cardPaid + invoice.bankPaid)
                        .takeIf { it > 0.0 } ?: invoice.paidAmount
                    val paidLabel = when {
                        invoice.paymentMethod == "CASH" && invoice.changeAmount > 0.0 -> "Cash Given"
                        else -> "Paid (${invoice.paymentMethod})"
                    }
                    ReceiptMoneyRow(paidLabel, formatMoney(totalGiven, cur))
                }
                if (invoice.changeAmount > 0.0) {
                    ReceiptMoneyRow("Change", formatMoney(invoice.changeAmount, cur), bold = true)
                }
                if (invoice.creditAmount > 0.0) {
                    ReceiptMoneyRow("Bill Credit", formatMoney(invoice.creditAmount, cur), bold = true)
                }
                if (customerBalance != null && customerBalance > 0.0) {
                    ReceiptMoneyRow("Total Balance", formatMoney(customerBalance, cur), bold = true)
                }
            } else {
                // Compact sample layout for live preview in Shop Settings
                ReceiptMetaRow("Bill #", "INV-0001")
                Spacer(Modifier.height(4.dp))
                ReceiptMoneyRow("Sample Item × 2", "$cur 500.00")
                Spacer(Modifier.height(4.dp))
                ReceiptMoneyRow("TOTAL", "$cur 500.00", bold = true)
            }

            Spacer(Modifier.height(8.dp))
            HorizontalDivider(color = PaperDivider, thickness = 1.dp)
            Spacer(Modifier.height(8.dp))

            Text(
                text = footerText,
                color = PaperInk,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                lineHeight = 16.sp
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = LocalMediaHelper.SYSTEM_BRANDING_LINE,
                color = PaperSubtle,
                fontSize = 9.5.sp,
                letterSpacing = 0.4.sp,
                style = MaterialTheme.typography.labelSmall,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun ReceiptMetaRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = PaperMuted, fontSize = 11.sp)
        Text(text = value, color = PaperInk, fontSize = 11.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun ReceiptMoneyRow(label: String, value: String, bold: Boolean = false) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = if (bold) 3.dp else 1.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = if (bold) PaperInk else PaperMuted,
            fontSize = if (bold) 13.sp else 11.sp,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Normal
        )
        Text(
            text = value,
            color = PaperInk,
            fontSize = if (bold) 13.sp else 11.sp,
            fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Medium,
            fontFamily = FontFamily.Monospace
        )
    }
}
