package com.example.ui.components

import java.text.DecimalFormat
import kotlin.math.roundToLong

object UnitUtils {
    val STANDARD_UNITS: List<String> = listOf(
        "pcs",
        "kg",
        "g",
        "L",
        "ml",
        "unit",
        "m",
        "pack",
        "box",
        "dozen"
    )

    fun normalizeUnit(unit: String): String = unit.trim().ifBlank { "pcs" }

    fun isWeightOrVolumeOrLength(unit: String): Boolean = when (normalizeUnit(unit).lowercase()) {
        "kg", "g", "gm", "gms", "l", "lt", "ltr", "ml", "m", "meter", "metre", "cm", "ft" -> true
        else -> false
    }

    fun defaultStepForUnit(unit: String): Double = when (normalizeUnit(unit).lowercase()) {
        "kg", "l", "lt", "ltr" -> 0.25
        "g", "gm", "gms", "ml" -> 50.0
        "m", "meter", "metre" -> 0.5
        "cm", "ft" -> 1.0
        else -> 1.0
    }

    fun quickQtyPresetsForUnit(unit: String): List<Pair<String, Double>> =
        when (normalizeUnit(unit).lowercase()) {
            "kg" -> listOf(
                "250g" to 0.25,
                "500g" to 0.5,
                "750g" to 0.75,
                "1kg" to 1.0,
                "2kg" to 2.0,
                "5kg" to 5.0
            )
            "l", "lt", "ltr" -> listOf(
                "250ml" to 0.25,
                "500ml" to 0.5,
                "1L" to 1.0,
                "1.5L" to 1.5,
                "2L" to 2.0,
                "5L" to 5.0
            )
            "g", "gm", "gms" -> listOf(
                "50g" to 50.0,
                "100g" to 100.0,
                "250g" to 250.0,
                "500g" to 500.0,
                "1kg" to 1000.0
            )
            "ml" -> listOf(
                "50ml" to 50.0,
                "100ml" to 100.0,
                "250ml" to 250.0,
                "500ml" to 500.0,
                "1L" to 1000.0
            )
            "m", "meter", "metre" -> listOf(
                "0.5m" to 0.5,
                "1m" to 1.0,
                "1.5m" to 1.5,
                "2m" to 2.0,
                "5m" to 5.0
            )
            else -> listOf(
                "×1" to 1.0,
                "×2" to 2.0,
                "×5" to 5.0,
                "×10" to 10.0
            )
        }

    fun subUnitHint(qty: Double, unit: String): String? {
        if (qty <= 0.0) return null
        return when (normalizeUnit(unit).lowercase()) {
            "kg" -> if (qty < 1.0) "${formatQtyClean(qty * 1000.0)} g" else if (qty % 1.0 != 0.0) "${qty.toLong()} kg ${formatQtyClean((qty % 1.0) * 1000.0)} g" else null
            "l", "lt", "ltr" -> if (qty < 1.0) "${formatQtyClean(qty * 1000.0)} ml" else if (qty % 1.0 != 0.0) "${qty.toLong()} L ${formatQtyClean((qty % 1.0) * 1000.0)} ml" else null
            "g", "gm", "gms" -> if (qty >= 1000.0) "${formatQtyClean(qty / 1000.0)} kg" else null
            "ml" -> if (qty >= 1000.0) "${formatQtyClean(qty / 1000.0)} L" else null
            else -> null
        }
    }

    fun roundQty(value: Double): Double = (value * 1000.0).roundToLong() / 1000.0

    fun roundMoney(value: Double): Double = com.example.util.MoneyUtils.roundMoney(value)

    private val qtyFormat = object : ThreadLocal<DecimalFormat>() {
        override fun initialValue(): DecimalFormat = DecimalFormat("#,##0.###")
    }

    fun formatQtyClean(value: Double): String = qtyFormat.get()!!.format(roundQty(value))

    fun formatQtyPlain(value: Double): String {
        val r = roundQty(value)
        return if (r % 1.0 == 0.0) r.toLong().toString()
        else "%.3f".format(java.util.Locale.US, r).trimEnd('0').trimEnd('.')
    }
}
