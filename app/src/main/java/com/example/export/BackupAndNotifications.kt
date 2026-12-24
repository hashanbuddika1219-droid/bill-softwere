package com.example.export

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.Customer
import com.example.data.Expense
import com.example.data.Invoice
import com.example.data.Product
import com.example.data.Purchase
import com.example.data.Shift
import com.example.data.Shop
import com.example.data.Supplier
import com.example.ui.components.formatMoney
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class BackupRestoreData(
    val products: List<Product>,
    val customers: List<Customer>,
    val suppliers: List<Supplier>
)

object ShopBackupHelper {
    fun exportFullBackupJson(
        context: Context,
        shop: Shop,
        products: List<Product>,
        customers: List<Customer>,
        suppliers: List<Supplier>,
        invoices: List<Invoice>,
        purchases: List<Purchase>,
        expenses: List<Expense>,
        shifts: List<Shift>
    ): Result<Unit> = runCatching {
        val root = JSONObject().apply {
            put("app", "LankaPOS")
            put("exportedAt", System.currentTimeMillis())
            put("shop", JSONObject().apply {
                put("name", shop.name)
                put("businessType", shop.businessType)
                put("address", shop.address)
                put("phone", shop.phone)
                put("brn", shop.brn)
                put("tin", shop.tin)
                put("currency", shop.currency)
                put("taxEnabled", shop.taxEnabled)
                put("taxRate", shop.taxRate)
                put("timeZone", shop.timeZone)
                put("dateFormat", shop.dateFormat)
                put("invoicePrefix", shop.invoicePrefix)
                put("lastBillNumber", shop.lastBillNumber)
            })
            put("products", JSONArray().apply {
                products.forEach { p ->
                    put(JSONObject().apply {
                        put("name", p.name)
                        put("barcode", p.barcode)
                        put("sku", p.sku)
                        put("category", p.category)
                        put("brand", p.brand)
                        put("description", p.description)
                        put("purchasePrice", p.purchasePrice)
                        put("sellingPrice", p.sellingPrice)
                        put("wholesalePrice", p.wholesalePrice)
                        put("specialPrice", p.specialPrice)
                        put("stockQty", p.stockQty)
                        put("minStock", p.minStock)
                        put("maxStock", p.maxStock)
                        put("unit", p.unit)
                        put("conversionUnit", p.conversionUnit)
                        put("conversionFactor", p.conversionFactor)
                        put("variant", p.variant)
                        put("batchNumber", p.batchNumber)
                        put("expiryDateMillis", p.expiryDateMillis ?: 0L)
                        put("supplierName", p.supplierName)
                    })
                }
            })
            put("customers", JSONArray().apply {
                customers.forEach { c ->
                    put(JSONObject().apply {
                        put("name", c.name)
                        put("phone", c.phone)
                        put("address", c.address)
                        put("creditLimit", c.creditLimit)
                        put("discountPercent", c.discountPercent)
                        put("outstandingBalance", c.outstandingBalance)
                    })
                }
            })
            put("suppliers", JSONArray().apply {
                suppliers.forEach { s ->
                    put(JSONObject().apply {
                        put("name", s.name)
                        put("phone", s.phone)
                        put("address", s.address)
                        put("outstandingBalance", s.outstandingBalance)
                    })
                }
            })
            put("invoices", JSONArray().apply {
                invoices.forEach { inv ->
                    put(JSONObject().apply {
                        put("invoiceNumber", inv.invoiceNumber)
                        put("status", inv.status)
                        put("customerName", inv.customerName)
                        put("cashierName", inv.cashierName)
                        put("subtotal", inv.subtotal)
                        put("itemDiscountTotal", inv.itemDiscountTotal)
                        put("billDiscount", inv.billDiscount)
                        put("taxAmount", inv.taxAmount)
                        put("grandTotal", inv.grandTotal)
                        put("totalCost", inv.totalCost)
                        put("profit", inv.profit)
                        put("paymentMethod", inv.paymentMethod)
                        put("paidAmount", inv.paidAmount)
                        put("creditAmount", inv.creditAmount)
                        put("createdAtMillis", inv.createdAt?.toDate()?.time ?: 0L)
                    })
                }
            })
            put("purchases", JSONArray().apply {
                purchases.forEach { po ->
                    put(JSONObject().apply {
                        put("purchaseNumber", po.purchaseNumber)
                        put("supplierName", po.supplierName)
                        put("totalAmount", po.totalAmount)
                        put("paidAmount", po.paidAmount)
                        put("outstandingAmount", po.outstandingAmount)
                        put("status", po.status)
                    })
                }
            })
            put("expenses", JSONArray().apply {
                expenses.forEach { ex ->
                    put(JSONObject().apply {
                        put("category", ex.category)
                        put("title", ex.title)
                        put("amount", ex.amount)
                        put("notes", ex.notes)
                        put("recordedBy", ex.recordedBy)
                    })
                }
            })
            put("shifts", JSONArray().apply {
                shifts.forEach { sh ->
                    put(JSONObject().apply {
                        put("cashierName", sh.cashierName)
                        put("status", sh.status)
                        put("openingCash", sh.openingCash)
                        put("cashSales", sh.cashSales)
                        put("cashIn", sh.cashIn)
                        put("cashOut", sh.cashOut)
                        put("closingCash", sh.closingCash ?: 0.0)
                        put("variance", sh.variance)
                    })
                }
            })
            put("invoicesCount", invoices.size)
            put("purchasesCount", purchases.size)
            put("expensesCount", expenses.size)
            put("shiftsCount", shifts.size)
        }
        val safeName = shop.name.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "lankapos" }
        val file = File(context.cacheDir, "backup_${safeName}_${System.currentTimeMillis()}.json")
        file.writeText(root.toString())
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${shop.name} Full Backup")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Share Shop Backup (JSON)"))
    }

    fun parseBackupJson(context: Context, uri: Uri): Result<BackupRestoreData> = runCatching {
        val raw = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            ?: error("Could not read backup file.")
        val root = JSONObject(raw)
        val products = mutableListOf<Product>()
        val prodArr = root.optJSONArray("products") ?: JSONArray()
        for (i in 0 until prodArr.length()) {
            val o = prodArr.getJSONObject(i)
            val name = o.optString("name").trim()
            if (name.isEmpty()) continue
            products.add(
                Product(
                    name = name,
                    barcode = o.optString("barcode"),
                    sku = o.optString("sku"),
                    category = o.optString("category", "General"),
                    brand = o.optString("brand"),
                    purchasePrice = o.optDouble("purchasePrice", 0.0),
                    sellingPrice = o.optDouble("sellingPrice", 0.0),
                    wholesalePrice = o.optDouble("wholesalePrice", 0.0),
                    stockQty = o.optDouble("stockQty", 0.0),
                    minStock = o.optDouble("minStock", 5.0),
                    maxStock = o.optDouble("maxStock", 500.0),
                    unit = o.optString("unit", "pcs"),
                    variant = o.optString("variant"),
                    batchNumber = o.optString("batchNumber"),
                    supplierName = o.optString("supplierName")
                )
            )
        }
        val customers = mutableListOf<Customer>()
        val custArr = root.optJSONArray("customers") ?: JSONArray()
        for (i in 0 until custArr.length()) {
            val o = custArr.getJSONObject(i)
            val name = o.optString("name").trim()
            if (name.isEmpty()) continue
            customers.add(
                Customer(
                    name = name,
                    phone = o.optString("phone"),
                    address = o.optString("address"),
                    creditLimit = o.optDouble("creditLimit", 0.0)
                )
            )
        }
        val suppliers = mutableListOf<Supplier>()
        val supArr = root.optJSONArray("suppliers") ?: JSONArray()
        for (i in 0 until supArr.length()) {
            val o = supArr.getJSONObject(i)
            val name = o.optString("name").trim()
            if (name.isEmpty()) continue
            suppliers.add(
                Supplier(
                    name = name,
                    phone = o.optString("phone"),
                    address = o.optString("address")
                )
            )
        }
        BackupRestoreData(products, customers, suppliers)
    }
}

object DailySummaryNotifier {
    private const val CHANNEL_ID = "daily_sales_summary"
    private const val NOTIFICATION_ID = 4102

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Daily Sales Summary",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Shows daily sales, bill count, expenses, and net profit summary."
            }
            nm.createNotificationChannel(channel)
        }
    }

    fun showSummary(
        context: Context,
        shopName: String,
        currency: String,
        todaySales: Double,
        billCount: Int,
        todayExpenses: Double,
        netProfit: Double
    ): Result<Unit> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) error("Notification permission is required.")
        }
        ensureChannel(context)
        val body = "Sales: ${formatMoney(todaySales, currency)} ($billCount bills) • " +
            "Exp: ${formatMoney(todayExpenses, currency)} • Net Profit: ${formatMoney(netProfit, currency)}"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("$shopName — Daily Summary")
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
    }
}
