package com.example.hardware

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import com.example.data.Invoice
import com.example.data.Shop
import com.example.ui.components.UnitUtils
import com.example.ui.components.formatMoney
import com.example.ui.components.formatDateTime
import java.io.File
import java.io.FileOutputStream

object LocalMediaHelper {
    private const val LOGO_DIR = "shop_logos"
    private const val PRODUCT_IMG_DIR = "product_photos"
    const val DEFAULT_RECEIPT_FOOTER = "Thank you! Come again.\nස්තූතියි! නැවත එන්න!"
    const val SYSTEM_BRANDING_LINE = "Powered by LankaPOS"

    private fun logoFile(context: Context, shopId: String): File {
        val dir = File(context.filesDir, LOGO_DIR).apply { mkdirs() }
        val safeId = shopId.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        return File(dir, "logo_$safeId.png")
    }

    fun saveShopLogo(context: Context, shopId: String, sourceUri: Uri): Result<String> = runCatching {
        val raw = context.contentResolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it) }
            ?: error("Could not read selected image.")
        val scaled = scaleBitmapDown(raw, maxWidth = 320, maxHeight = 180)
        val target = logoFile(context, shopId)
        FileOutputStream(target).use { out ->
            scaled.compress(Bitmap.CompressFormat.PNG, 90, out)
        }
        if (scaled !== raw) scaled.recycle()
        raw.recycle()
        target.absolutePath
    }

    fun loadShopLogoBitmap(context: Context, shopId: String): Bitmap? {
        val f = logoFile(context, shopId)
        return if (f.exists() && f.length() > 0L) BitmapFactory.decodeFile(f.absolutePath) else null
    }

    fun hasShopLogo(context: Context, shopId: String): Boolean {
        val f = logoFile(context, shopId)
        return f.exists() && f.length() > 0L
    }

    fun deleteShopLogo(context: Context, shopId: String) {
        val f = logoFile(context, shopId)
        if (f.exists()) f.delete()
    }

    fun saveProductPhoto(context: Context, key: String, sourceUri: Uri): Result<String> = runCatching {
        val raw = context.contentResolver.openInputStream(sourceUri)?.use { BitmapFactory.decodeStream(it) }
            ?: error("Could not read selected photo.")
        val scaled = scaleBitmapDown(raw, maxWidth = 260, maxHeight = 260)
        val dir = File(context.filesDir, PRODUCT_IMG_DIR).apply { mkdirs() }
        val safeKey = key.replace(Regex("[^a-zA-Z0-9_-]"), "_")
        val target = File(dir, "prod_${safeKey}_${System.currentTimeMillis()}.jpg")
        FileOutputStream(target).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 72, out)
        }
        if (scaled !== raw) scaled.recycle()
        raw.recycle()
        target.absolutePath
    }

    private val productThumbCache = android.util.LruCache<String, Bitmap>(48)

    fun loadProductPhotoBitmap(path: String): Bitmap? {
        if (path.isBlank()) return null
        productThumbCache.get(path)?.let { if (!it.isRecycled) return it }
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            var sample = 1
            while (bounds.outWidth / sample > 260 || bounds.outHeight / sample > 260) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.also { bmp ->
                productThumbCache.put(path, bmp)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun scaleBitmapDown(src: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        val w = src.width
        val h = src.height
        if (w <= maxWidth && h <= maxHeight) return src
        val ratio = minOf(maxWidth.toFloat() / w, maxHeight.toFloat() / h)
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(src, nw, nh, true)
    }

    fun formatReceiptText(shop: Shop, invoice: Invoice): String {
        val cur = shop.currency
        val sb = StringBuilder()
        sb.appendLine("*${shop.name.ifBlank { "LankaPOS" }}*")
        if (shop.receiptHeader.isNotBlank() && shop.receiptHeader.trim() != shop.name.trim()) {
            sb.appendLine(shop.receiptHeader.trim())
        }
        if (shop.address.isNotBlank()) sb.appendLine(shop.address)
        if (shop.phone.isNotBlank()) sb.appendLine("Tel: ${shop.phone}")
        if (shop.brn.isNotBlank()) sb.appendLine("BRN: ${shop.brn}")
        if (shop.tin.isNotBlank()) sb.appendLine("TIN: ${shop.tin}")
        sb.appendLine("━━━━━━━━━━━━━━")
        sb.appendLine("Bill: *${invoice.invoiceNumber}*")
        sb.appendLine("Date: ${formatDateTime(invoice.createdAt?.toDate())}")
        if (invoice.customerName.isNotBlank()) sb.appendLine("Customer: ${invoice.customerName}")
        sb.appendLine("──────────────")
        invoice.parsedItems().forEach { item ->
            val q = UnitUtils.formatQtyClean(item.qty)
            sb.appendLine(item.name)
            sb.appendLine("  $q ${item.unit} × ${formatMoney(item.unitPrice, cur)} = ${formatMoney(item.total, cur)}")
        }
        sb.appendLine("──────────────")
        if (invoice.itemDiscountTotal + invoice.billDiscount > 0.0) {
            sb.appendLine("Discount: -${formatMoney(invoice.itemDiscountTotal + invoice.billDiscount, cur)}")
        }
        if (invoice.taxAmount > 0.0) {
            sb.appendLine("Tax: ${formatMoney(invoice.taxAmount, cur)}")
        }
        sb.appendLine("*TOTAL: ${formatMoney(invoice.grandTotal, cur)}*")
        val totalGiven = (invoice.cashPaid + invoice.cardPaid + invoice.bankPaid)
            .takeIf { it > 0.0 } ?: invoice.paidAmount
        val paidLabel = if (invoice.paymentMethod == "CASH" && invoice.changeAmount > 0.0) "Cash Given" else "Paid (${invoice.paymentMethod})"
        sb.appendLine("$paidLabel: ${formatMoney(totalGiven, cur)}")
        if (invoice.changeAmount > 0.0) sb.appendLine("Change: ${formatMoney(invoice.changeAmount, cur)}")
        if (invoice.creditAmount > 0.0) sb.appendLine("Credit Due: ${formatMoney(invoice.creditAmount, cur)}")
        sb.appendLine("━━━━━━━━━━━━━━")
        val footerText = shop.receiptFooter.trim().ifBlank { DEFAULT_RECEIPT_FOOTER }
        sb.appendLine(footerText)
        sb.append("_${SYSTEM_BRANDING_LINE}_")
        return sb.toString()
    }

    fun normalizeWhatsAppPhone(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 && digits.startsWith("0") -> "94" + digits.drop(1)
            digits.length == 9 && digits.startsWith("7") -> "94$digits"
            else -> digits
        }
    }

    fun shareReceiptViaWhatsApp(
        context: Context,
        shop: Shop,
        invoice: Invoice,
        customerPhone: String? = null
    ): Result<Unit> = runCatching {
        val text = formatReceiptText(shop, invoice)
        val encoded = Uri.encode(text)
        val intl = normalizeWhatsAppPhone(customerPhone.orEmpty())
        val uri = if (intl.length >= 9) {
            Uri.parse("https://wa.me/$intl?text=$encoded")
        } else {
            Uri.parse("https://wa.me/?text=$encoded")
        }
        val intent = Intent(Intent.ACTION_VIEW, uri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
