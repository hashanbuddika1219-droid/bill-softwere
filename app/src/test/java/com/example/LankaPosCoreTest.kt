package com.example

import com.example.export.CsvImportHelper
import com.example.hardware.BarcodeGenerator
import com.example.security.PinSecurity
import com.example.ui.components.UnitUtils
import com.example.util.MoneyUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Date

/**
 * Pure JVM unit tests for LankaPOS financial accuracy, PIN security,
 * CSV bulk import/export, barcode generation, and unit helpers.
 * Runs quickly without Robolectric native runtime downloads.
 */
class LankaPosCoreTest {

    @Test
    fun moneyUtils_avoidsFloatingPointDrift() {
        val sum = MoneyUtils.add(0.1, 0.2)
        assertEquals(0.3, sum, 0.0)
        assertEquals(30L, MoneyUtils.toCents(sum))
        assertEquals(0.3, MoneyUtils.fromCents(30L), 0.0)
        assertEquals(100.0, MoneyUtils.sumCents(List(1000) { 0.1 }), 0.0)
    }

    @Test
    fun moneyUtils_discountsTaxChangeCreditAndProfit() {
        val line = MoneyUtils.lineTotal(qty = 3.0, unitPrice = 150.50, discountAmount = 1.50)
        assertEquals(450.0, line, 0.0)

        val pctDisc = MoneyUtils.computeDiscountAmount(baseAmount = 1000.0, rawValue = 12.5, isPercent = true)
        assertEquals(125.0, pctDisc, 0.0)

        val fixedDisc = MoneyUtils.computeDiscountAmount(baseAmount = 100.0, rawValue = 250.0, isPercent = false)
        assertEquals(100.0, fixedDisc, 0.0) // clamped to subtotal

        // Tax disabled by default
        assertEquals(0.0, MoneyUtils.computeTax(netBeforeTax = 1000.0, taxRatePercent = 18.0, taxEnabled = false), 0.0)
        assertEquals(0.0, MoneyUtils.computeTax(netBeforeTax = 1000.0, taxRatePercent = 0.0, taxEnabled = true), 0.0)
        // Tax enabled (e.g., 18% VAT)
        assertEquals(180.0, MoneyUtils.computeTax(netBeforeTax = 1000.0, taxRatePercent = 18.0, taxEnabled = true), 0.0)

        // Split payment change & credit due
        assertEquals(200.0, MoneyUtils.computeChange(tenderedTotal = 1200.0, grandTotal = 1000.0), 0.0)
        assertEquals(0.0, MoneyUtils.computeCreditDue(tenderedTotal = 1200.0, grandTotal = 1000.0), 0.0)
        assertEquals(1000.0, MoneyUtils.computePaidTowardBill(tenderedTotal = 1200.0, grandTotal = 1000.0), 0.0)

        assertEquals(0.0, MoneyUtils.computeChange(tenderedTotal = 600.0, grandTotal = 1000.0), 0.0)
        assertEquals(400.0, MoneyUtils.computeCreditDue(tenderedTotal = 600.0, grandTotal = 1000.0), 0.0)
        assertEquals(600.0, MoneyUtils.computePaidTowardBill(tenderedTotal = 600.0, grandTotal = 1000.0), 0.0)

        // Profit must be netRevenue - cost, NOT total sales
        assertEquals(250.0, MoneyUtils.computeProfit(netRevenueBeforeTax = 1000.0, totalCost = 750.0), 0.0)
        assertEquals(-50.0, MoneyUtils.computeProfit(netRevenueBeforeTax = 700.0, totalCost = 750.0), 0.0)
    }

    @Test
    fun moneyUtils_invoiceNumberGenerationUsesPrefixAndDate() {
        val fixedDate = Date(1_766_580_000_000L)
        val inv1 = MoneyUtils.generateInvoiceNumber(
            prefix = "INV",
            sequenceNumber = 42L,
            date = fixedDate,
            timeZoneId = "Asia/Colombo",
            includeDateToken = true,
            uniqueSuffix = "A1B"
        )
        val inv2 = MoneyUtils.generateInvoiceNumber(
            prefix = "INV",
            sequenceNumber = 43L,
            date = fixedDate,
            timeZoneId = "Asia/Colombo",
            includeDateToken = true,
            uniqueSuffix = "C2D"
        )
        assertTrue(inv1.startsWith("INV-"))
        assertTrue(inv1.endsWith("-0042-A1B"))
        assertNotEquals(inv1, inv2)
    }

    @Test
    fun pinSecurity_hashesAndVerifiesWithoutPlaintext() {
        assertTrue(PinSecurity.isValidPinFormat("1234"))
        assertTrue(PinSecurity.isValidPinFormat("98765432"))
        assertFalse(PinSecurity.isValidPinFormat("123"))
        assertFalse(PinSecurity.isValidPinFormat("12a4"))
        assertFalse(PinSecurity.isValidPinFormat("123456789"))

        val hashed = PinSecurity.hashPin("4321")
        assertFalse(hashed.hash.contains("4321"))
        assertTrue(hashed.salt.isNotBlank())
        assertTrue(PinSecurity.verifyPin("4321", hashed.hash, hashed.salt))
        assertFalse(PinSecurity.verifyPin("4322", hashed.hash, hashed.salt))
        assertFalse(PinSecurity.verifyPin("", hashed.hash, hashed.salt))
        assertFalse(PinSecurity.verifyPin("4321", "", ""))
    }

    @Test
    fun csvImportHelper_parsesRfc4180WithUtf8BomAndSinhalaTamil() {
        val csv = "\uFEFFName,Barcode,SKU,Category,Purchase Price,Selling Price,Wholesale Price,Stock,Unit\n" +
            "\"Rice, Samba 5kg\",4791234567890,RICE-5,Groceries,1100.00,1350.00,1280.00,25,bag\n" +
            "\"කිරි පිටි 400g\",4799876543210,MILK-400,Dairy,850,990,940,12,pcs\n" +
            "\"தேநீர் தூள் 200g\",4790001112223,TEA-200,Beverages,400,520,480,40,pkt\n"

        val parsed = CsvImportHelper.parseCsvProducts(csv)
        assertEquals(3, parsed.rows.size)
        assertEquals("Rice, Samba 5kg", parsed.rows[0].name)
        assertEquals(1350.0, parsed.rows[0].sellingPrice, 0.0)
        assertEquals("කිරි පිටි 400g", parsed.rows[1].name)
        assertEquals("தேநீர் தூள் 200g", parsed.rows[2].name)
        assertEquals(40.0, parsed.rows[2].stockQty, 0.0)

        val exportedBytes = CsvImportHelper.buildExcelCompatibleCsv(
            headers = listOf("Name", "Price"),
            rows = listOf(listOf("Rice, \"Red\"", "250.00"))
        )
        val exported = exportedBytes.toString(Charsets.UTF_8)
        assertTrue(exported.startsWith("\uFEFF"))
        assertTrue(exported.contains("\"Rice, \"\"Red\"\"\""))
    }

    @Test
    fun barcodeGenerator_ean13CheckDigitAndGeneration() {
        assertEquals(1, BarcodeGenerator.calculateEan13CheckDigit("400638133393")) // 4006381333931
        assertEquals(7, BarcodeGenerator.calculateEan13CheckDigit("590123412345")) // 5901234123457
        val code = BarcodeGenerator.generateEan13(123456789L)
        assertEquals(13, code.length)
        assertTrue(code.all { it.isDigit() })
        assertTrue(code.startsWith("200"))
        val expectedCheck = BarcodeGenerator.calculateEan13CheckDigit(code.substring(0, 12))
        assertEquals(expectedCheck, code.last().digitToInt())
    }

    @Test
    fun unitUtils_normalizesAndRoundsQuantities() {
        assertEquals("pcs", UnitUtils.normalizeUnit("   "))
        assertEquals("kg", UnitUtils.normalizeUnit(" kg "))
        assertTrue(UnitUtils.isWeightOrVolumeOrLength("KG"))
        assertEquals(1.25, UnitUtils.roundQty(1.2504), 0.0001)
    }
}
