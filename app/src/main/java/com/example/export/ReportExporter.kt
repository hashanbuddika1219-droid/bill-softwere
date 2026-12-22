package com.example.export

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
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

    fun exportInvoicePdf(context: Context, shop: Shop, invoice: Invoice): Result<Unit> {
        val cur = shop.currency
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            .format(invoice.createdAt?.toDate() ?: Date())
        val rows = mutableListOf(
            "Date" to dateStr,
            "Cashier" to invoice.cashierName,
            "Customer" to invoice.customerName.ifBlank { "Walk-in" },
            "Payment Method" to invoice.paymentMethod,
            "--- ITEMS ---" to ""
        )
        invoice.parsedItems().forEach {
            val qtyStr = com.example.ui.components.UnitUtils.formatQtyClean(it.qty)
            rows.add("${it.name} ($qtyStr ${it.unit} x ${"%.2f".format(it.unitPrice)})" to "$cur ${"%.2f".format(it.total)}")
        }
        rows.add("--- SUMMARY ---" to "")
        rows.add("Subtotal" to "$cur ${"%.2f".format(invoice.subtotal)}")
        rows.add("Discounts" to "-$cur ${"%.2f".format(invoice.itemDiscountTotal + invoice.billDiscount)}")
        rows.add("Tax" to "$cur ${"%.2f".format(invoice.taxAmount)}")
        rows.add("GRAND TOTAL" to "$cur ${"%.2f".format(invoice.grandTotal)}")
        rows.add("Paid" to "$cur ${"%.2f".format(invoice.paidAmount)}")
        if (invoice.creditAmount > 0.0) rows.add("Credit Balance" to "$cur ${"%.2f".format(invoice.creditAmount)}")
        return exportTextReportPdf(
            context = context,
            fileName = invoice.invoiceNumber.replace("[^a-zA-Z0-9_-]".toRegex(), "_"),
            title = "${shop.name} — ${invoice.invoiceNumber}",
            subtitle = "${shop.address}  ${shop.phone}",
            rows = rows
        )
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
