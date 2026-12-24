package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import com.example.hardware.LocalMediaHelper
import com.example.data.Customer
import com.example.data.Invoice
import com.example.data.LedgerEntry
import com.example.data.Product
import com.example.data.Shop
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ReportExporter {
    private fun exportDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun shareFile(context: Context, file: File, mimeType: String, title: String) {
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, title)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, title))
    }

    fun exportTextReportPdf(
        context: Context,
        fileName: String,
        title: String,
        subtitle: String,
        rows: List<Pair<String, String>>
    ): Result<Unit> = try {
        val doc = PdfDocument()
        val pageWidth = 595
        val pageHeight = 842
        var pageNum = 1
        var page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 12f
        }
        val boldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 12f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        var y = 48f
        canvas.drawText(title, 36f, y, titlePaint)
        y += 20f
        canvas.drawText(subtitle, 36f, y, bodyPaint)
        y += 14f
        canvas.drawLine(36f, y, pageWidth - 36f, y, bodyPaint)
        y += 24f

        rows.forEach { (left, right) ->
            if (y > pageHeight - 60) {
                doc.finishPage(page)
                pageNum++
                page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                canvas = page.canvas
                y = 48f
            }
            canvas.drawText(left.take(55), 36f, y, bodyPaint)
            boldPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(right.take(30), pageWidth - 36f, y, boldPaint)
            boldPaint.textAlign = Paint.Align.LEFT
            y += 20f
        }

        doc.finishPage(page)
        val outFile = File(exportDir(context), "$fileName.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        shareFile(context, outFile, "application/pdf", title)
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun exportInvoicePdf(context: Context, shop: Shop, invoice: Invoice): Result<Unit> = try {
        val cur = shop.currency
        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.US)
            .apply { timeZone = java.util.TimeZone.getTimeZone("Asia/Colombo") }
            .format(invoice.createdAt?.toDate() ?: Date())
        val doc = PdfDocument()
        val pageWidth = 420
        val margin = 28f
        val usableW = (pageWidth - margin * 2).toInt()
        val items = invoice.parsedItems()
        val logoBitmap = LocalMediaHelper.loadShopLogoBitmap(context, shop.id)
        val logoH = logoBitmap?.let { src ->
            val maxW = 140f
            val maxH = 72f
            val ratio = minOf(maxW / src.width, maxH / src.height, 1f)
            (src.height * ratio).toInt() + 12
        } ?: 0
        val pageHeight = maxOf(560, 340 + logoH + items.size * 34)
        val page = doc.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create())
        val canvas = page.canvas
        canvas.drawColor(Color.WHITE)

        val shopTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 18f
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val centerMuted = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 10.5f
            textAlign = Paint.Align.CENTER
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.DKGRAY
            textSize = 10.5f
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 10.5f
            textAlign = Paint.Align.RIGHT
        }
        val boldLeft = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val boldRight = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 12f
            textAlign = Paint.Align.RIGHT
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val rulePaint = Paint().apply {
            color = Color.LTGRAY
            strokeWidth = 1f
        }

        var y = 30f
        if (logoBitmap != null && !logoBitmap.isRecycled) {
            val maxW = 140f
            val maxH = 72f
            val ratio = minOf(maxW / logoBitmap.width, maxH / logoBitmap.height, 1f)
            val nw = (logoBitmap.width * ratio).toInt().coerceAtLeast(1)
            val nh = (logoBitmap.height * ratio).toInt().coerceAtLeast(1)
            val scaled = android.graphics.Bitmap.createScaledBitmap(logoBitmap, nw, nh, true)
            canvas.drawBitmap(scaled, (pageWidth - nw) / 2f, y, null)
            y += nh + 14f
            if (scaled !== logoBitmap) scaled.recycle()
        }

        val cx = pageWidth / 2f
        canvas.drawText(shop.name.ifBlank { "LankaPOS" }, cx, y, shopTitlePaint)
        y += 16f
        if (shop.receiptHeader.isNotBlank() && shop.receiptHeader.trim() != shop.name.trim()) {
            canvas.drawText(shop.receiptHeader.trim(), cx, y, centerMuted)
            y += 13f
        }
        if (shop.address.isNotBlank()) {
            canvas.drawText(shop.address.trim(), cx, y, centerMuted)
            y += 13f
        }
        if (shop.phone.isNotBlank()) {
            canvas.drawText("Tel: ${shop.phone.trim()}", cx, y, centerMuted)
            y += 13f
        }
        if (shop.brn.isNotBlank()) {
            canvas.drawText("BRN: ${shop.brn.trim()}", cx, y, centerMuted)
            y += 12f
        }
        if (shop.tin.isNotBlank()) {
            canvas.drawText("TIN: ${shop.tin.trim()}", cx, y, centerMuted)
            y += 12f
        }

        y += 4f
        canvas.drawLine(margin, y, pageWidth - margin, y, rulePaint)
        y += 16f

        fun meta(k: String, v: String) {
            canvas.drawText(k, margin, y, labelPaint)
            canvas.drawText(v, pageWidth - margin, y, valuePaint)
            y += 15f
        }
        meta("Bill #", invoice.invoiceNumber)
        meta("Date", dateStr)
        if (invoice.cashierName.isNotBlank()) meta("Cashier", invoice.cashierName)
        meta("Customer", invoice.customerName.ifBlank { "Walk-in" })

        y += 2f
        canvas.drawLine(margin, y, pageWidth - margin, y, rulePaint)
        y += 16f

        items.forEach { it ->
            val qtyStr = com.example.ui.components.UnitUtils.formatQtyClean(it.qty)
            canvas.drawText(it.name.take(40), margin, y, boldLeft)
            y += 14f
            canvas.drawText("$qtyStr ${it.unit} x ${"%.2f".format(it.unitPrice)}", margin, y, labelPaint)
            canvas.drawText("$cur ${"%.2f".format(it.total)}", pageWidth - margin, y, valuePaint)
            y += 18f
        }

        canvas.drawLine(margin, y, pageWidth - margin, y, rulePaint)
        y += 16f

        val disc = invoice.itemDiscountTotal + invoice.billDiscount
        if (disc > 0.0) {
            meta("Subtotal", "$cur ${"%.2f".format(invoice.subtotal)}")
            meta("Discount", "-$cur ${"%.2f".format(disc)}")
        }
        if (invoice.taxAmount > 0.0) {
            meta("Tax", "$cur ${"%.2f".format(invoice.taxAmount)}")
        }
        canvas.drawText("TOTAL", margin, y, boldLeft.apply { textSize = 13f })
        canvas.drawText("$cur ${"%.2f".format(invoice.grandTotal)}", pageWidth - margin, y, boldRight.apply { textSize = 13f })
        y += 18f
        val totalGiven = (invoice.cashPaid + invoice.cardPaid + invoice.bankPaid)
            .takeIf { it > 0.0 } ?: invoice.paidAmount
        val paidLabel = if (invoice.paymentMethod == "CASH" && invoice.changeAmount > 0.0) "Cash Given" else "Paid (${invoice.paymentMethod})"
        meta(paidLabel, "$cur ${"%.2f".format(totalGiven)}")
        if (invoice.changeAmount > 0.0) meta("Change", "$cur ${"%.2f".format(invoice.changeAmount)}")
        if (invoice.creditAmount > 0.0) meta("Credit Due", "$cur ${"%.2f".format(invoice.creditAmount)}")

        y += 4f
        canvas.drawLine(margin, y, pageWidth - margin, y, rulePaint)
        y += 16f

        val footerText = shop.receiptFooter.trim().ifBlank { LocalMediaHelper.DEFAULT_RECEIPT_FOOTER }
        val footerPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.BLACK
            textSize = 11f
        }
        val footerLayout = StaticLayout.Builder
            .obtain(footerText, 0, footerText.length, footerPaint, usableW)
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setLineSpacing(2f, 1.1f)
            .build()
        canvas.save()
        canvas.translate(margin, y)
        footerLayout.draw(canvas)
        canvas.restore()
        y += footerLayout.height + 12f

        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.GRAY
            textSize = 8.5f
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(LocalMediaHelper.SYSTEM_BRANDING_LINE, cx, y, brandPaint)

        doc.finishPage(page)
        val safeFile = invoice.invoiceNumber.replace("[^a-zA-Z0-9_-]".toRegex(), "_")
        val outFile = File(exportDir(context), "$safeFile.pdf")
        FileOutputStream(outFile).use { doc.writeTo(it) }
        doc.close()
        shareFile(context, outFile, "application/pdf", "${shop.name} — ${invoice.invoiceNumber}")
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun exportCustomerStatementPdf(
        context: Context,
        shop: Shop,
        customer: Customer,
        entries: List<LedgerEntry>
    ): Result<Unit> {
        val cur = shop.currency
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val rows = mutableListOf(
            "Customer" to customer.name,
            "Phone" to customer.phone,
            "Total Purchases" to "$cur ${"%.2f".format(customer.totalPurchases)}",
            "Total Paid" to "$cur ${"%.2f".format(customer.totalPaid)}",
            "Outstanding Balance" to "$cur ${"%.2f".format(customer.outstandingBalance)}",
            "--- LEDGER ---" to ""
        )
        entries.forEach {
            val d = fmt.format(it.createdAt?.toDate() ?: Date())
            rows.add("$d ${it.entryType} (${it.reference})" to "$cur ${"%.2f".format(it.amount)}")
        }
        return exportTextReportPdf(
            context = context,
            fileName = "statement_${customer.name.replace("[^a-zA-Z0-9]".toRegex(), "_").take(20)}",
            title = "${shop.name} — Customer Statement",
            subtitle = "Generated ${fmt.format(Date())}",
            rows = rows
        )
    }

    fun exportCsv(
        context: Context,
        fileName: String,
        headers: List<String>,
        rows: List<List<String>>,
        shareTitle: String
    ): Result<Unit> = try {
        val sb = StringBuilder()
        sb.appendLine(headers.joinToString(",") { escapeCsv(it) })
        rows.forEach { row ->
            sb.appendLine(row.joinToString(",") { escapeCsv(it) })
        }
        val outFile = File(exportDir(context), "$fileName.csv")
        outFile.writeText(sb.toString())
        shareFile(context, outFile, "text/csv", shareTitle)
        Result.success(Unit)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun exportInventoryCsv(context: Context, shop: Shop, products: List<Product>): Result<Unit> =
        exportCsv(
            context = context,
            fileName = "inventory_${shop.name.take(15).replace("[^a-zA-Z0-9]".toRegex(), "_")}",
            headers = listOf("Name", "Barcode", "SKU", "Category", "Cost", "Selling", "Wholesale", "Stock", "Min", "Unit", "Batch"),
            rows = products.map {
                listOf(
                    it.name, it.barcode, it.sku, it.category,
                    "%.2f".format(it.purchasePrice), "%.2f".format(it.sellingPrice),
                    "%.2f".format(it.wholesalePrice), "%.2f".format(it.stockQty),
                    "%.2f".format(it.minStock), it.unit, it.batchNumber
                )
            },
            shareTitle = "${shop.name} Inventory CSV"
        )

    private fun escapeCsv(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }
}
