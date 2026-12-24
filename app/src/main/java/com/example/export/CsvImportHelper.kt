package com.example.export

import android.content.Context
import android.net.Uri
import com.example.data.Product
import java.io.ByteArrayOutputStream
import java.io.OutputStreamWriter

data class CsvImportRow(
    val name: String,
    val barcode: String = "",
    val sku: String = "",
    val category: String = "General",
    val brand: String = "",
    val purchasePrice: Double = 0.0,
    val sellingPrice: Double = 0.0,
    val wholesalePrice: Double = 0.0,
    val stockQty: Double = 0.0,
    val minStock: Double = 5.0,
    val maxStock: Double = 500.0,
    val unit: String = "pcs",
    val variant: String = "",
    val batchNumber: String = "",
    val supplierName: String = ""
)

data class CsvImportResult(
    val rows: List<CsvImportRow>,
    val skippedCount: Int,
    val errors: List<String>
)

/**
 * RFC-4180 CSV parser & Excel-compatible UTF-8 BOM exporter supporting
 * English, Sinhala, and Tamil product catalogs.
 */
object CsvImportHelper {
    private const val UTF8_BOM = "\uFEFF"

    fun parseCsvProducts(rawCsv: String): CsvImportResult {
        val cleaned = rawCsv.removePrefix(UTF8_BOM)
        val records = parseRfc4180(cleaned)
        if (records.isEmpty()) {
            return CsvImportResult(emptyList(), 0, listOf("CSV file is empty."))
        }
        val header = records.first().map { it.trim().lowercase() }
        fun col(vararg aliases: String): Int {
            for (alias in aliases) {
                val exact = header.indexOfFirst { it == alias }
                if (exact >= 0) return exact
            }
            for (alias in aliases) {
                val partial = header.indexOfFirst { it.contains(alias) }
                if (partial >= 0) return partial
            }
            return -1
        }

        val idxName = col("product name", "name", "item")
        if (idxName < 0) {
            return CsvImportResult(
                emptyList(),
                records.size - 1,
                listOf("Missing required 'Name' column in CSV header.")
            )
        }
        val idxBarcode = col("barcode", "ean", "upc")
        val idxSku = col("sku", "code")
        val idxCategory = col("category", "cat")
        val idxBrand = col("brand")
        val idxCost = col("cost", "purchase", "buy")
        val idxSelling = col("selling", "retail", "price")
        val idxWholesale = col("wholesale")
        val idxStock = col("stock", "qty", "quantity")
        val idxMin = col("min")
        val idxMax = col("max")
        val idxUnit = col("unit")
        val idxVariant = col("variant")
        val idxBatch = col("batch")
        val idxSupplier = col("supplier")

        val parsed = mutableListOf<CsvImportRow>()
        val errors = mutableListOf<String>()
        var skipped = 0

        for (i in 1 until records.size) {
            val row = records[i]
            if (row.all { it.isBlank() }) continue
            val name = row.getOrNull(idxName)?.trim().orEmpty()
            if (name.isEmpty()) {
                skipped++
                errors.add("Row ${i + 1}: missing product name")
                continue
            }
            fun str(idx: Int, default: String = "") =
                if (idx >= 0) row.getOrNull(idx)?.trim().orEmpty().ifBlank { default } else default
            fun num(idx: Int, default: Double = 0.0): Double {
                if (idx < 0) return default
                val raw = row.getOrNull(idx)?.trim()?.replace(",", "").orEmpty()
                return raw.toDoubleOrNull() ?: default
            }

            parsed.add(
                CsvImportRow(
                    name = name.take(160),
                    barcode = str(idxBarcode).take(80),
                    sku = str(idxSku).take(80),
                    category = str(idxCategory, "General").take(80),
                    brand = str(idxBrand).take(80),
                    purchasePrice = num(idxCost).coerceAtLeast(0.0),
                    sellingPrice = num(idxSelling).coerceAtLeast(0.0),
                    wholesalePrice = num(idxWholesale).coerceAtLeast(0.0),
                    stockQty = num(idxStock),
                    minStock = num(idxMin, 5.0).coerceAtLeast(0.0),
                    maxStock = num(idxMax, 500.0).coerceAtLeast(0.0),
                    unit = str(idxUnit, "pcs").take(30),
                    variant = str(idxVariant).take(80),
                    batchNumber = str(idxBatch).take(80),
                    supplierName = str(idxSupplier).take(120)
                )
            )
        }
        return CsvImportResult(parsed, skipped, errors)
    }

    fun parseCsvFromUri(context: Context, uri: Uri): Result<CsvImportResult> = runCatching {
        val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
            ?: error("Could not read selected CSV file.")
        parseCsvProducts(text)
    }

    fun parseRfc4180(input: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var row = mutableListOf<String>()
        val field = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                inQuotes -> {
                    if (ch == '"') {
                        if (i + 1 < input.length && input[i + 1] == '"') {
                            field.append('"')
                            i++
                        } else {
                            inQuotes = false
                        }
                    } else {
                        field.append(ch)
                    }
                }
                ch == '"' -> inQuotes = true
                ch == ',' -> {
                    row.add(field.toString())
                    field.setLength(0)
                }
                ch == '\r' -> {
                    row.add(field.toString())
                    field.setLength(0)
                    rows.add(row)
                    row = mutableListOf()
                    if (i + 1 < input.length && input[i + 1] == '\n') i++
                }
                ch == '\n' -> {
                    row.add(field.toString())
                    field.setLength(0)
                    rows.add(row)
                    row = mutableListOf()
                }
                else -> field.append(ch)
            }
            i++
        }
        if (field.isNotEmpty() || row.isNotEmpty()) {
            row.add(field.toString())
            rows.add(row)
        }
        return rows
    }

    fun buildExcelCompatibleCsv(headers: List<String>, rows: List<List<String>>): ByteArray {
        val out = ByteArrayOutputStream()
        OutputStreamWriter(out, Charsets.UTF_8).use { writer ->
            writer.write(UTF8_BOM)
            writer.write(headers.joinToString(",") { escapeCsv(it) })
            writer.write("\r\n")
            rows.forEach { row ->
                writer.write(row.joinToString(",") { escapeCsv(it) })
                writer.write("\r\n")
            }
        }
        return out.toByteArray()
    }

    fun buildInventoryCsv(products: List<Product>): String {
        val headers = listOf(
            "Name", "Barcode", "SKU", "Category", "Brand",
            "Cost", "Selling", "Wholesale", "Stock", "Min", "Max", "Unit", "Variant", "Batch", "Supplier"
        )
        val rows = products.map {
            listOf(
                it.name, it.barcode, it.sku, it.category, it.brand,
                "%.2f".format(it.purchasePrice), "%.2f".format(it.sellingPrice),
                "%.2f".format(it.wholesalePrice), "%.3f".format(it.stockQty),
                "%.2f".format(it.minStock), "%.2f".format(it.maxStock),
                it.unit, it.variant, it.batchNumber, it.supplierName
            )
        }
        return buildExcelCompatibleCsv(headers, rows).toString(Charsets.UTF_8)
    }

    private fun escapeCsv(value: String): String = "\"${value.replace("\"", "\"\"")}\""
}
