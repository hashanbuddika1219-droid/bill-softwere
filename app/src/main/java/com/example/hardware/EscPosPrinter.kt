package com.example.hardware

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import com.example.data.Customer
import com.example.data.Invoice
import com.example.data.LedgerEntry
import com.example.data.PrinterType
import com.example.data.Shop
import com.example.ui.components.UnitUtils
import com.example.ui.components.formatPlainMoney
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
    private const val ACTION_USB_PERMISSION = "com.aistudio.smartshoppos.USB_PERMISSION"

    private val receiptDateFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    }
    private val shortDateFmt = object : ThreadLocal<SimpleDateFormat>() {
        override fun initialValue(): SimpleDateFormat = SimpleDateFormat("MM/dd", Locale.US)
    }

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

    fun listUsbPrinters(context: Context): Result<List<PairedPrinterDevice>> = try {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            ?: return Result.failure(IllegalStateException("USB host mode is not available on this device."))
        val printers = usbManager.deviceList.values
            .filter { dev ->
                val isPrinterClass = dev.deviceClass == UsbConstants.USB_CLASS_PRINTER
                val hasPrinterInterface = (0 until dev.interfaceCount).any { i ->
                    dev.getInterface(i).interfaceClass == UsbConstants.USB_CLASS_PRINTER
                }
                isPrinterClass || hasPrinterInterface || dev.interfaceCount > 0
            }
            .map { dev ->
                val title = listOfNotNull(dev.manufacturerName, dev.productName)
                    .joinToString(" ")
                    .trim()
                    .ifBlank { "USB Printer (${dev.vendorId}:${dev.productId})" }
                PairedPrinterDevice(name = title, address = dev.deviceName)
            }
            .sortedBy { it.name.lowercase(Locale.getDefault()) }
        Result.success(printers)
    } catch (e: Exception) {
        Result.failure(e)
    }

    fun requestUsbPermission(context: Context, deviceName: String): Boolean {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager ?: return false
        val device = usbManager.deviceList[deviceName] ?: return false
        if (usbManager.hasPermission(device)) return true
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_IMMUTABLE
        } else {
            0
        }
        val pi = PendingIntent.getBroadcast(context, 0, Intent(ACTION_USB_PERMISSION), flags)
        usbManager.requestPermission(device, pi)
        return false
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
            PrinterType.USB -> sendViaUsb(context, address, payload)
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
            var offset = 0
            while (offset < payload.size) {
                val len = minOf(1024, payload.size - offset)
                out.write(payload, offset, len)
                out.flush()
                offset += len
            }
            Thread.sleep(120)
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
            Thread.sleep(80)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Wi-Fi print failed ($host:$port): ${e.message ?: "Connection refused"}"))
        } finally {
            try { socket.close() } catch (_: Exception) {}
        }
    }

    private fun sendViaUsb(context: Context, deviceName: String, payload: ByteArray): Result<Unit> {
        val usbManager = context.getSystemService(Context.USB_SERVICE) as? UsbManager
            ?: return Result.failure(IllegalStateException("USB host mode not available."))
        val device: UsbDevice = usbManager.deviceList[deviceName]
            ?: usbManager.deviceList.values.firstOrNull { dev ->
                (0 until dev.interfaceCount).any { dev.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_PRINTER }
            }
            ?: return Result.failure(IllegalStateException("No USB thermal printer connected."))

        if (!usbManager.hasPermission(device)) {
            requestUsbPermission(context, device.deviceName)
            return Result.failure(IllegalStateException("Grant USB permission when prompted and tap Print again."))
        }

        val intf = (0 until device.interfaceCount)
            .map { device.getInterface(it) }
            .firstOrNull { it.interfaceClass == UsbConstants.USB_CLASS_PRINTER }
            ?: if (device.interfaceCount > 0) device.getInterface(0) else null
            ?: return Result.failure(IllegalStateException("USB printer interface not found."))

        val outEndpoint = (0 until intf.endpointCount)
            .map { intf.getEndpoint(it) }
            .firstOrNull { it.direction == UsbConstants.USB_DIR_OUT && it.type == UsbConstants.USB_ENDPOINT_XFER_BULK }
            ?: return Result.failure(IllegalStateException("USB bulk OUT endpoint not found."))

        val connection = usbManager.openDevice(device)
            ?: return Result.failure(IllegalStateException("Could not open USB printer connection."))

        return try {
            if (!connection.claimInterface(intf, true)) {
                return Result.failure(IllegalStateException("Could not claim USB printer interface."))
            }
            var offset = 0
            while (offset < payload.size) {
                val len = minOf(4096, payload.size - offset)
                val chunk = payload.copyOfRange(offset, offset + len)
                val sent = connection.bulkTransfer(outEndpoint, chunk, chunk.size, 4000)
                if (sent < 0) {
                    return Result.failure(IllegalStateException("USB transfer failed."))
                }
                offset += len
            }
            Result.success(Unit)
        } finally {
            try { connection.releaseInterface(intf) } catch (_: Exception) {}
            try { connection.close() } catch (_: Exception) {}
        }
    }

    // ---------- ESC/POS Command Builders ----------
    fun buildCashDrawerKick(): ByteArray = byteArrayOf(0x1B, 0x70, 0x00, 0x19, 0xFA.toByte())

    fun buildTestPrint(shop: Shop, logoBitmap: Bitmap? = null): ByteArray {
        val bmp = renderLinesToBitmap(
            paperWidthMm = shop.paperWidthMm.toInt(),
            lines = listOf(
                ReceiptLine(shop.name.ifBlank { "ZELVO" }, bold = true, center = true, scale = 1.25f),
                ReceiptLine(shop.address, center = true),
                ReceiptLine(shop.phone, center = true),
                ReceiptLine("--------------------------------", center = true),
                ReceiptLine("TEST PRINT / පරීක්ෂණ මුද්‍රණය", bold = true, center = true),
                ReceiptLine("Paper: ${shop.paperWidthMm}mm ESC/POS", center = true),
                ReceiptLine("Date: ${receiptDateFmt.get()!!.format(Date())}", center = true),
                ReceiptLine("Sinhala & English Raster Mode OK", center = true),
                ReceiptLine("--------------------------------", center = true),
                ReceiptLine(shop.receiptFooter.trim().ifBlank { LocalMediaHelper.DEFAULT_RECEIPT_FOOTER }, center = true),
                ReceiptLine(LocalMediaHelper.SYSTEM_BRANDING_LINE, center = true, scale = 0.78f)
            ),
            logoBitmap = logoBitmap
        )
        val bytes = bitmapToEscPosRaster(bmp)
        bmp.recycle()
        return bytes
    }

    fun buildInvoiceBytes(
        shop: Shop,
        invoice: Invoice,
        customerBalance: Double? = null,
        logoBitmap: Bitmap? = null
    ): ByteArray {
        val cur = shop.currency
        val dateStr = receiptDateFmt.get()!!.format(invoice.createdAt?.toDate() ?: Date())
        val lines = mutableListOf<ReceiptLine>()
        lines.add(ReceiptLine(shop.name.ifBlank { "ZELVO" }, bold = true, center = true, scale = 1.3f))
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
            val qtyStr = UnitUtils.formatQtyClean(item.qty)
            val right = "$cur ${formatPlainMoney(item.total)}"
            val left = "$qtyStr ${item.unit} x ${formatPlainMoney(item.unitPrice)}"
            lines.add(ReceiptLine(left = left, right = right))
            if (item.discount > 0.0) {
                lines.add(ReceiptLine(left = "  Item Disc", right = "-$cur ${formatPlainMoney(item.discount)}"))
            }
        }
        lines.add(ReceiptLine("--------------------------------", center = true))
        lines.add(ReceiptLine(left = "Subtotal", right = "$cur ${formatPlainMoney(invoice.subtotal)}"))
        if (invoice.itemDiscountTotal + invoice.billDiscount > 0.0) {
            lines.add(
                ReceiptLine(
                    left = "Discount",
                    right = "-$cur ${formatPlainMoney(invoice.itemDiscountTotal + invoice.billDiscount)}"
                )
            )
        }
        if (invoice.taxAmount > 0.0) {
            lines.add(ReceiptLine(left = "Tax", right = "$cur ${formatPlainMoney(invoice.taxAmount)}"))
        }
        lines.add(ReceiptLine(left = "TOTAL", right = "$cur ${formatPlainMoney(invoice.grandTotal)}", bold = true, scale = 1.2f))
        val totalGiven = (invoice.cashPaid + invoice.cardPaid + invoice.bankPaid)
            .takeIf { it > 0.0 } ?: invoice.paidAmount
        val paidLabel = if (invoice.paymentMethod == "CASH" && invoice.changeAmount > 0.0) "Cash Given" else "Paid (${invoice.paymentMethod})"
        lines.add(ReceiptLine(left = paidLabel, right = "$cur ${formatPlainMoney(totalGiven)}"))
        if (invoice.changeAmount > 0.0) {
            lines.add(ReceiptLine(left = "Change", right = "$cur ${formatPlainMoney(invoice.changeAmount)}", bold = true))
        }
        if (invoice.creditAmount > 0.0) {
            lines.add(ReceiptLine(left = "Bill Credit", right = "$cur ${formatPlainMoney(invoice.creditAmount)}", bold = true))
        }
        if (customerBalance != null && customerBalance > 0.0) {
            lines.add(ReceiptLine(left = "Total Debt Balance", right = "$cur ${formatPlainMoney(customerBalance)}", bold = true))
        }
        lines.add(ReceiptLine("--------------------------------", center = true))
        val footerText = shop.receiptFooter.trim().ifBlank { LocalMediaHelper.DEFAULT_RECEIPT_FOOTER }
        lines.add(ReceiptLine(footerText, center = true))
        lines.add(ReceiptLine(LocalMediaHelper.SYSTEM_BRANDING_LINE, center = true, scale = 0.78f))
        val bmp = renderLinesToBitmap(shop.paperWidthMm.toInt(), lines, logoBitmap)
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
        val fmt = shortDateFmt.get()!!
        val lines = mutableListOf(
            ReceiptLine(shop.name, bold = true, center = true, scale = 1.2f),
            ReceiptLine("CUSTOMER STATEMENT", bold = true, center = true),
            ReceiptLine("--------------------------------", center = true),
            ReceiptLine("Name: ${customer.name}", bold = true),
            ReceiptLine("Phone: ${customer.phone}"),
            ReceiptLine(left = "Total Purchases", right = "$cur ${formatPlainMoney(customer.totalPurchases)}"),
            ReceiptLine(left = "Total Paid", right = "$cur ${formatPlainMoney(customer.totalPaid)}"),
            ReceiptLine(left = "OUTSTANDING", right = "$cur ${formatPlainMoney(customer.outstandingBalance)}", bold = true),
            ReceiptLine("--------------------------------", center = true)
        )
        entries.take(25).forEach { entry ->
            val d = fmt.format(entry.createdAt?.toDate() ?: Date())
            lines.add(ReceiptLine(left = "$d ${entry.entryType}", right = "$cur ${formatPlainMoney(entry.amount)}"))
        }
        lines.add(ReceiptLine("--------------------------------", center = true))
        lines.add(ReceiptLine(shop.receiptFooter.trim().ifBlank { LocalMediaHelper.DEFAULT_RECEIPT_FOOTER }, center = true))
        lines.add(ReceiptLine(LocalMediaHelper.SYSTEM_BRANDING_LINE, center = true, scale = 0.78f))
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

    private fun renderLinesToBitmap(
        paperWidthMm: Int,
        lines: List<ReceiptLine>,
        logoBitmap: Bitmap? = null
    ): Bitmap {
        val widthPx = if (paperWidthMm >= 80) 576 else 384
        val baseSize = if (paperWidthMm >= 80) 24f else 21f
        val padX = 12
        val usableWidth = widthPx - padX * 2

        val scaledLogo = logoBitmap?.let { src ->
            val maxLogoW = (widthPx * 0.55f).toInt().coerceAtLeast(100)
            val maxLogoH = 120
            val ratio = minOf(maxLogoW.toFloat() / src.width, maxLogoH.toFloat() / src.height, 1f)
            val nw = (src.width * ratio).toInt().coerceAtLeast(1)
            val nh = (src.height * ratio).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(src, nw, nh, true)
        }
        val logoBlockHeight = if (scaledLogo != null) scaledLogo.height + 14 else 0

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

        val totalHeight = logoBlockHeight + layouts.sumOf { (_, paint, layout) ->
            layout?.height ?: (paint.textSize * 1.45f).toInt()
        } + 36

        val bmp = Bitmap.createBitmap(widthPx, totalHeight.coerceAtLeast(80), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)

        var y = 12f
        if (scaledLogo != null) {
            val lx = (widthPx - scaledLogo.width) / 2f
            canvas.drawBitmap(scaledLogo, lx, y, null)
            y += scaledLogo.height + 14f
            if (scaledLogo !== logoBitmap) scaledLogo.recycle()
        }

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
     * Fast bulk-pixel conversion of any Bitmap (Sinhala/English/Logo) to ESC/POS GS v 0 raster strips.
     */
    private fun bitmapToEscPosRaster(source: Bitmap): ByteArray {
        val width = source.width
        val height = source.height
        val widthBytes = (width + 7) / 8
        val pixels = IntArray(width * height)
        source.getPixels(pixels, 0, width, 0, 0, width, height)

        val out = ByteArrayOutputStream(widthBytes * height + 64)
        // ESC @ Initialize
        out.write(byteArrayOf(0x1B, 0x40))
        val stripHeight = 24
        var yOffset = 0
        while (yOffset < height) {
            val h = minOf(stripHeight, height - yOffset)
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
                val rowStart = (yOffset + dy) * width
                for (bx in 0 until widthBytes) {
                    var b = 0
                    val baseCol = bx * 8
                    for (bit in 0 until 8) {
                        val x = baseCol + bit
                        if (x < width) {
                            val px = pixels[rowStart + x]
                            val r = (px shr 16) and 0xFF
                            val g = (px shr 8) and 0xFF
                            val bl = px and 0xFF
                            val lum = (r * 77 + g * 150 + bl * 29) shr 8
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
        // Feed 4 lines + partial cut
        out.write(byteArrayOf(0x1B, 0x64, 0x04))
        out.write(byteArrayOf(0x1D, 0x56, 0x42, 0x00))
        return out.toByteArray()
    }
}
