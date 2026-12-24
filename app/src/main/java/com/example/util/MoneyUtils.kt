package com.example.util

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.UUID

/**
 * Exact monetary arithmetic using BigDecimal (HALF_UP, scale 2) and integer cents
 * to eliminate IEEE-754 floating-point drift in POS totals, discounts, tax, change, and profit.
 */
object MoneyUtils {
    private val HUNDRED = BigDecimal.valueOf(100)
    private val ZERO = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP)

    const val DEFAULT_TIMEZONE = "Asia/Colombo"
    const val DEFAULT_DATE_FORMAT = "dd/MM/yyyy"

    fun bd(value: Double): BigDecimal =
        if (value.isNaN() || value.isInfinite()) ZERO
        else BigDecimal.valueOf(value).setScale(2, RoundingMode.HALF_UP)

    fun bdExact(value: Double): BigDecimal =
        if (value.isNaN() || value.isInfinite()) BigDecimal.ZERO
        else BigDecimal.valueOf(value)

    fun roundMoney(value: Double): Double = bd(value).toDouble()

    fun toCents(value: Double): Long =
        bd(value).multiply(HUNDRED).setScale(0, RoundingMode.HALF_UP).longValueExact()

    fun fromCents(cents: Long): Double =
        BigDecimal.valueOf(cents).divide(HUNDRED, 2, RoundingMode.HALF_UP).toDouble()

    fun add(a: Double, b: Double): Double = bd(a).add(bd(b)).setScale(2, RoundingMode.HALF_UP).toDouble()

    fun subtract(a: Double, b: Double): Double = bd(a).subtract(bd(b)).setScale(2, RoundingMode.HALF_UP).toDouble()

    fun multiply(qty: Double, unitPrice: Double): Double =
        bdExact(qty).multiply(bdExact(unitPrice)).setScale(2, RoundingMode.HALF_UP).toDouble()

    fun lineTotal(qty: Double, unitPrice: Double, discountAmount: Double): Double {
        val gross = bdExact(qty).multiply(bdExact(unitPrice)).setScale(2, RoundingMode.HALF_UP)
        val disc = bd(discountAmount.coerceAtLeast(0.0))
        return gross.subtract(disc).max(ZERO).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun percentageAmount(baseAmount: Double, percent: Double): Double {
        val clampedPct = percent.coerceIn(0.0, 100.0)
        return bd(baseAmount)
            .multiply(bdExact(clampedPct))
            .divide(HUNDRED, 2, RoundingMode.HALF_UP)
            .max(ZERO)
            .toDouble()
    }

    fun computeDiscountAmount(baseAmount: Double, rawValue: Double, isPercent: Boolean): Double {
        val base = bd(baseAmount.coerceAtLeast(0.0))
        if (rawValue <= 0.0 || base <= ZERO) return 0.0
        val disc = if (isPercent) {
            bd(percentageAmount(base.toDouble(), rawValue))
        } else {
            bd(rawValue)
        }
        return disc.min(base).max(ZERO).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun computeTax(netBeforeTax: Double, taxRatePercent: Double, taxEnabled: Boolean): Double {
        if (!taxEnabled || taxRatePercent <= 0.0 || netBeforeTax <= 0.0) return 0.0
        return percentageAmount(netBeforeTax, taxRatePercent)
    }

    fun computeChange(tenderedTotal: Double, grandTotal: Double): Double {
        val diff = bd(tenderedTotal).subtract(bd(grandTotal))
        return diff.max(ZERO).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun computeCreditDue(tenderedTotal: Double, grandTotal: Double): Double {
        val diff = bd(grandTotal).subtract(bd(tenderedTotal))
        return diff.max(ZERO).setScale(2, RoundingMode.HALF_UP).toDouble()
    }

    fun computePaidTowardBill(tenderedTotal: Double, grandTotal: Double): Double =
        bd(tenderedTotal.coerceAtLeast(0.0)).min(bd(grandTotal.coerceAtLeast(0.0)))
            .setScale(2, RoundingMode.HALF_UP).toDouble()

    fun computeProfit(netRevenueBeforeTax: Double, totalCost: Double): Double =
        bd(netRevenueBeforeTax).subtract(bd(totalCost)).setScale(2, RoundingMode.HALF_UP).toDouble()

    fun sumCents(values: Iterable<Double>): Double {
        var total = 0L
        for (v in values) {
            total += toCents(v)
        }
        return fromCents(total)
    }

    /**
     * Generates a unique, offline-safe invoice number combining prefix, sequence,
     * and short deterministic/random collision guard when offline or rapid billing occurs.
     */
    fun generateInvoiceNumber(
        prefix: String,
        sequenceNumber: Long,
        date: Date = Date(),
        timeZoneId: String = DEFAULT_TIMEZONE,
        includeDateToken: Boolean = true,
        uniqueSuffix: String = UUID.randomUUID().toString().replace("-", "").take(3).uppercase(Locale.US)
    ): String {
        val safePrefix = prefix.trim()
            .uppercase(Locale.US)
            .replace(Regex("[^A-Z0-9-]"), "")
            .ifBlank { "INV" }
        val seq = sequenceNumber.coerceAtLeast(1L).toString().padStart(4, '0')
        return if (includeDateToken) {
            val fmt = SimpleDateFormat("yyMMdd", Locale.US).apply {
                timeZone = runCatching { TimeZone.getTimeZone(timeZoneId) }.getOrDefault(TimeZone.getTimeZone(DEFAULT_TIMEZONE))
            }
            val dateTok = fmt.format(date)
            if (uniqueSuffix.isNotBlank()) "$safePrefix-$dateTok-$seq-$uniqueSuffix" else "$safePrefix-$dateTok-$seq"
        } else {
            if (uniqueSuffix.isNotBlank()) "$safePrefix-$seq-$uniqueSuffix" else "$safePrefix-$seq"
        }
    }

    fun formatDateInZone(
        date: Date?,
        pattern: String = DEFAULT_DATE_FORMAT,
        timeZoneId: String = DEFAULT_TIMEZONE
    ): String {
        if (date == null) return "-"
        return try {
            val fmt = SimpleDateFormat(pattern, Locale.US)
            fmt.timeZone = TimeZone.getTimeZone(timeZoneId.ifBlank { DEFAULT_TIMEZONE })
            fmt.format(date)
        } catch (_: Exception) {
            SimpleDateFormat(DEFAULT_DATE_FORMAT, Locale.US).format(date)
        }
    }

    private val moneyFormatter = object : ThreadLocal<DecimalFormat>() {
        override fun initialValue(): DecimalFormat = DecimalFormat("#,##0.00")
    }

    fun formatAmount(amount: Double): String = moneyFormatter.get()!!.format(roundMoney(amount))
}
