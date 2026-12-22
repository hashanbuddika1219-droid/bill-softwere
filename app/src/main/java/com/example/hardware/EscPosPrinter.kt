package com.example.hardware

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.Customer
import com.example.data.Invoice
import com.example.data.LedgerEntry
import com.example.data.PrinterType
import com.example.data.Shop
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class PairedPrinterDevice(
    val name: String,
    val address: String
)

object EscPosPrinter {
    private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    @SuppressLint("MissingPermission")
    fun listPairedBluetoothDevices(context: Context): Result<List<PairedPrinterDevice>> = try {
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter? = manager?.adapter
        if (adapter == null) {
            Result.failure(IllegalStateException("Bluetooth hardware not available on this device."))
        } else if (!adapter.isEnabled) {
            Result.failure(IllegalStateException("Please turn on Bluetooth to list paired thermal printers."))
        } else {
            val devices = adapter.bondedDevices
                ?.map { PairedPrinterDevice(it.name ?: "Printer", it.address) }
                ?.sortedBy { it.name.lowercase(Locale.getDefault()) }
                .orEmpty()
            Result.success(devices)
        }
    } catch (e: SecurityException) {
        Result.failure(IllegalStateException("Bluetooth Connect permission is required."))
    } catch (e: Exception) {
        Result.failure(e)
    }

    suspend fun sendRawBytes(
        context: Context,
        printerType: PrinterType,
        address: String,
        port: Int,
        payload: ByteArray
    ): Result<Unit> = withContext(Dispatchers.IO) {
        when (printerType) {
            PrinterType.NONE -> Result.failure(IllegalStateException("No thermal printer configured. Open More > Thermal Printer."))
            PrinterType.BLUETOOTH -> sendViaBluetooth(context, address, payload)
            PrinterType.WIFI -> sendViaWifi(address, port, payload)
        }
    }

    @SuppressLint("MissingPermission")
    private fun sendViaBluetooth(context: Context, macAddress: String, payload: ByteArray): Result<Unit> {
        if (macAddress.isBlank()) {
            return Result.failure(IllegalStateException("No Bluetooth printer selected."))
        }
        var socket: BluetoothSocket? = null
        return try {
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = manager?.adapter
                ?: return Result.failure(IllegalStateException("Bluetooth not supported."))
            if (!adapter.isEnabled) {
                return Result.failure(IllegalStateException("Bluetooth is turned off."))
            }
            val device = adapter.getRemoteDevice(macAddress.trim())
            socket = device.createRfcommSocketToServiceRecord(SPP_UUID)
            try { adapter.cancelDiscovery() } catch (_: Exception) {}
            socket.connect()
            val out = socket.outputStream
            // Chunk writes so low-buffer 58mm printers never drop bytes
            var offset = 0
            while (offset < payload.size) {
                val len = minOf(1024, payload.size - offset)
                out.write(payload, offset, len)
                out.flush()
                offset += len
            }
            Thread.sleep(150)
            Result.success(Unit)
        } catch (e: SecurityException) {
            Result.failure(IllegalStateException("Bluetooth permission denied."))
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Bluetooth print failed: ${e.message ?: "Unable to connect"}"))
        } finally {
            try { socket?.close() } catch (_: Exception) {}
        }
    }

    private fun sendViaWifi(ipAddress: String, port: Int, payload: ByteArray): Result<Unit> {
        val host = ipAddress.trim()
        if (host.isEmpty()) {
            return Result.failure(IllegalStateException("Enter the printer Wi-Fi IP address."))
        }
        val socket = Socket()
        return try {
            socket.connect(InetSocketAddress(host, port.coerceIn(1, 65535)), 4000)
            socket.soTimeout = 5000
            val out = socket.getOutputStream()
            out.write(payload)
            out.flush()
            Thread.sleep(100)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Wi-Fi print failed ($host:$port): ${e.message ?: "Connection refused"}"))
        } finally {
            try { socket.close() } catch (_: Exception) {}
        }
    }

    // ---------- ESC/POS Command Builders ----------
    fun buildCashDrawerKick(): ByteArray = byteArrayOf(0x1B, 0x70, 0x00, 0x19, 0xFA.toByte())

    fun buildTestPrint(shop: Shop): ByteArray {
        val bmp = renderLinesToBitmap(
            paperWidthMm = shop.paperWidthMm.toInt(),
            lines = listOf(
                ReceiptLine(shop.name.ifBlank { "SmartShop POS" }, bold = true, center = true, scale = 1.25f),
                ReceiptLine(shop.address, center = true),
                ReceiptLine(shop.phone, center = true),
                ReceiptLine("--------------------------------", center = true),
                ReceiptLine("TEST PRINT / පරීක්ෂණ මුද්‍රණය", bold = true, center = true),
                ReceiptLine("Paper: ${shop.paperWidthMm}mm ESC/POS", center = true),
                ReceiptLine("Date: ${SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())}", center = true),
                ReceiptLine("Sinhala & English Raster Mode OK", center = true),
                ReceiptLine("--------------------------------", center = true),
                ReceiptLine(shop.receiptFooter, center = true)
            )
        )
        val bytes = bitmapToEscPosRaster(bmp)
        bmp.recycle()
        return bytes
    }

    fun buildInvoiceBytes(shop: Shop, invoice: Invoice, customerBalance: Double? = null): ByteArray {
        val cur = shop.currency
        val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            .format((invoice.createdAt?.toDate()) ?: Date())
        val lines = mutableListOf<ReceiptLine>()
        lines.add(ReceiptLine(shop.name.ifBlank { "SmartShop POS" }, bold = true, center = true, scale = 1.3f))
        if (shop.receiptHeader.isNotBlank() && shop.receiptHeader != shop.name) {
            lines.add(ReceiptLine(shop.receiptHeader, center = true))
        }
        if (shop.address.isNotBlank()) lines.add(ReceiptLine(shop.address, center = true))
        if (shop.phone.isNotBlank()) lines.add(ReceiptLine("Tel: ${shop.phone}", center = true))
        lines.add(ReceiptLine("================================", center = true))
        lines.add(ReceiptLine("Invoice: ${invoice.invoiceNumber}", bold = true))
        lines.add(ReceiptLine("Date: $dateStr"))
        lines.add(ReceiptLine("Cashier: ${invoice.cashierName}"))
        if (invoice.customerName.isNotBlank()) {
            lines.add(ReceiptLine("Customer: ${invoice.customerName}"))
        }
        lines.add(ReceiptLine("--------------------------------", center = true))
        invoice.parsedItems().forEach { item ->
            lines.add(ReceiptLine(item.name, bold = true))
            val qtyStr = if (item.qty % 1.0 == 0.0) item.qty.toInt().toString() else "%.2f".format(item.qty)
            val right = "$cur ${"%.2f".format(item.total)}"
            val left = "$qtyStr ${item.unit} x ${"%.2f".format(item.unitPrice)}"
            lines.add(ReceiptLine(left = left, right = right))
            if (item.discount > 0.0) {
                lines.add(ReceiptLine(left = "  Item Disc", right = "-$cur ${"%.2f".format(item.discount)}"))
            }
        }
        lines.add(ReceiptLine("--------------------------------", center = true))
        lines.add(ReceiptLine(left = "Subtotal", right = "$cur ${"%.2f".format(invoice.subtotal)}"))
        if (invoice.itemDiscountTotal + invoice.billDiscount > 0.0) {
            lines.add(
                ReceiptLine(
                    left = "Discount",
                    right = "-$cur ${"%.2f".format(invoice.itemDiscountTotal + invoice.billDiscount)}"
                )
            )
        }
        if (invoice.taxAmount > 0.0) {
            lines.add(ReceiptLine(left = "Tax", right = "$cur ${"%.2f".format(invoice.taxAmount)}"))
        }
        lines.add(ReceiptLine(left = "TOTAL", right = "$cur ${"%.2f".format(invoice.grandTotal)}", bold = true, scale = 1.2f))
        lines.add(ReceiptLine(left = "Paid (${invoice.paymentMethod})", right = "$cur ${"%.2f".format(invoice.paidAmount)}"))
        if (invoice.changeAmount > 0.0) {
            lines.add(ReceiptLine(left = "Change", right = "$cur ${"%.2f".format(invoice.changeAmount)}"))
        }
        if (invoice.creditAmount > 0.0) {
            lines.add(ReceiptLine(left = "Bill Credit", right = "$cur ${"%.2f".format(invoice.creditAmount)}", bold = true))
        }
        if (customerBalance != null && customerBalance > 0.0) {
            lines.add(ReceiptLine(left = "Total Debt Balance", right = "$cur ${"%.2f".format(customerBalance)}", bold = true))
        }
        lines.add(ReceiptLine("--------------------------------", center = true))
        if (shop.receiptFooter.isNotBlank()) {
            lines.add(ReceiptLine(shop.receiptFooter, center = true))
        }
        val bmp = renderLinesToBitmap(shop.paperWidthMm.toInt(), lines)
        val bytes = bitmapToEscPosRaster(bmp)
        bmp.recycle()
        return bytes
    }

    fun buildCustomerStatementBytes(
        shop: Shop,
        customer: Customer,
        entries: List<LedgerEntry>
    ): ByteArray {
        val cur = shop.currency
        val fmt = SimpleDateFormat("MM/dd", Locale.US)
        val lines = mutableListOf(
            ReceiptLine(shop.name, bold = true, center = true, scale = 1.2f),
            ReceiptLine("CUSTOMER STATEMENT", bold = true, center = true),
            ReceiptLine("--------------------------------", center = true),
            ReceiptLine("Name: ${customer.name}", bold = true),
            ReceiptLine("Phone: ${customer.phone}"),
            ReceiptLine(left = "Total Purchases", right = "$cur ${"%.2f".format(customer.totalPurchases)}"),
            ReceiptLine(left = "Total Paid", right = "$cur ${"%.2f".format(customer.totalPaid)}"),
            ReceiptLine(left = "OUTSTANDING", right = "$cur ${"%.2f".format(customer.outstandingBalance)}", bold = true),
            ReceiptLine("--------------------------------", center = true)
        )
        entries.take(25).forEach { entry ->
            val d = fmt.format(entry.createdAt?.toDate() ?: Date())
            lines.add(ReceiptLine(left = "$d ${entry.entryType}", right = "$cur ${"%.2f".format(entry.amount)}"))
        }
        lines.add(ReceiptLine("--------------------------------", center = true))
        lines.add(ReceiptLine(shop.receiptFooter, center = true))
        val bmp = renderLinesToBitmap(shop.paperWidthMm.toInt(), lines)
        val bytes = bitmapToEscPosRaster(bmp)
        bmp.recycle()
        return bytes
    }

    fun buildBitmapPrintBytes(bitmap: Bitmap): ByteArray = bitmapToEscPosRaster(bitmap)

    private data class ReceiptLine(
        val text: String = "",
        val left: String = "",
        val right: String = "",
        val bold: Boolean = false,
        val center: Boolean = false,
        val scale: Float = 1.0f
    )

    private fun renderLinesToBitmap(paperWidthMm: Int, lines: List<ReceiptLine>): Bitmap {
        val widthPx = if (paperWidthMm >= 80) 576 else 384
        val baseSize = if (paperWidthMm >= 80) 24f else 21f
        val padX = 12
        val usableWidth = widthPx - padX * 2

        val layouts = lines.map { line ->
            val paint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.BLACK
                textSize = baseSize * line.scale
                typeface = Typeface.create(Typeface.SANS_SERIF, if (line.bold) Typeface.BOLD else Typeface.NORMAL)
            }
            if (line.left.isNotEmpty() || line.right.isNotEmpty()) {
                Triple(line, paint, null)
            } else {
                val align = if (line.center) Layout.Alignment.ALIGN_CENTER else Layout.Alignment.ALIGN_NORMAL
                val layout = StaticLayout.Builder
                    .obtain(line.text, 0, line.text.length, paint, usableWidth)
                    .setAlignment(align)
                    .setLineSpacing(2f, 1.05f)
                    .build()
                Triple(line, paint, layout)
            }
        }

        val totalHeight = layouts.sumOf { (_, paint, layout) ->
            layout?.height ?: (paint.textSize * 1.45f).toInt()
        } + 36

        val bmp = Bitmap.createBitmap(widthPx, totalHeight.coerceAtLeast(80), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        var y = 12f
        layouts.forEach { (line, paint, layout) ->
            if (layout != null) {
                canvas.save()
                canvas.translate(padX.toFloat(), y)
                layout.draw(canvas)
                canvas.restore()
                y += layout.height
            } else {
                val baseline = y + paint.textSize
                paint.textAlign = Paint.Align.LEFT
                canvas.drawText(line.left, padX.toFloat(), baseline, paint)
                paint.textAlign = Paint.Align.RIGHT
                canvas.drawText(line.right, (widthPx - padX).toFloat(), baseline, paint)
                y += paint.textSize * 1.45f
            }
        }
        return bmp
    }

    /**
     * Converts any Android Bitmap (including Sinhala Unicode text and barcode graphics)
     * into standard ESC/POS GS v 0 monochrome raster bit-image commands.
     */
    private fun bitmapToEscPosRaster(source: Bitmap): ByteArray {
        val width = source.width
        val height = source.height
        val widthBytes = (width + 7) / 8

        val out = ByteArrayOutputStream()
        // ESC @ Initialize
        out.write(byteArrayOf(0x1B, 0x40))
        // Process in strips of 24 rows so even tall receipts stay safe for printer RAM
        val stripHeight = 24
        var yOffset = 0
        while (yOffset < height) {
            val h = minOf(stripHeight, height - yOffset)
            // GS v 0 m xL xH yL yH
            out.write(
                byteArrayOf(
                    0x1D, 0x76, 0x30, 0x00,
                    (widthBytes and 0xFF).toByte(),
                    ((widthBytes shr 8) and 0xFF).toByte(),
                    (h and 0xFF).toByte(),
                    ((h shr 8) and 0xFF).toByte()
                )
            )
            for (dy in 0 until h) {
                val y = yOffset + dy
                for (bx in 0 until widthBytes) {
                    var b = 0
                    for (bit in 0 until 8) {
                        val x = bx * 8 + bit
                        if (x < width) {
                            val pixel = source.getPixel(x, y)
                            val lum = (Color.red(pixel) * 0.299 + Color.green(pixel) * 0.587 + Color.blue(pixel) * 0.114)
                            if (lum < 170) {
                                b = b or (1 shl (7 - bit))
                            }
                        }
                    }
                    out.write(b)
                }
            }
            yOffset += h
        }
        // Feed 4 lines + partial cut (GS V 66 0)
        out.write(byteArrayOf(0x1B, 0x64, 0x04))
        out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        return out.toByteArray()
    }
}
