package com.example.hardware

import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class BarcodeLookupResult(
    val barcode: String,
    val name: String,
    val brand: String = "",
    val category: String = "",
    val suggestedUnit: String? = null,
    val source: String = ""
)

/**
 * Zero-dependency HTTPS barcode lookup helper using Android's built-in
 * HttpURLConnection and org.json so the APK stays ultra-light (0 KB added).
 */
object ProductBarcodeLookup {
    private const val CONNECT_TIMEOUT_MS = 3500
    private const val READ_TIMEOUT_MS = 3500
    private const val MAX_BODY_CHARS = 65_536

    private val cache = LruCache<String, BarcodeLookupResult>(120)

    private val unitPatterns: List<Pair<Regex, String>> = listOf(
        Regex("""\b\d+(?:\.\d+)?\s*(?:kg|kgs|kilo|kilogram|kilograms)\b""", RegexOption.IGNORE_CASE) to "kg",
        Regex("""\b\d+(?:\.\d+)?\s*(?:gm|gms|g|gram|grams)\b""", RegexOption.IGNORE_CASE) to "g",
        Regex("""\b\d+(?:\.\d+)?\s*(?:ml|milliliter|millilitre|milliliters)\b""", RegexOption.IGNORE_CASE) to "ml",
        Regex("""\b\d+(?:\.\d+)?\s*(?:ltr|ltrs|l|liter|litre|liters|litres)\b""", RegexOption.IGNORE_CASE) to "L",
        Regex("""\b\d+(?:\.\d+)?\s*(?:pack|packs|pkt|pkts|packet|packets)\b""", RegexOption.IGNORE_CASE) to "pack",
        Regex("""\b\d+(?:\.\d+)?\s*(?:box|boxes)\b""", RegexOption.IGNORE_CASE) to "box",
        Regex("""\b\d+(?:\.\d+)?\s*(?:doz|dozen)\b""", RegexOption.IGNORE_CASE) to "dozen",
        Regex("""\b\d+(?:\.\d+)?\s*(?:m|meter|metre|meters)\b""", RegexOption.IGNORE_CASE) to "m"
    )

    fun detectUnit(text: String): String? {
        if (text.isBlank()) return null
        for ((pattern, unit) in unitPatterns) {
            if (pattern.containsMatchIn(text)) return unit
        }
        return null
    }

    fun isValidLookupBarcode(raw: String): Boolean {
        val clean = raw.trim()
        return clean.length in 8..14 && clean.all { it.isDigit() }
    }

    suspend fun lookup(rawBarcode: String): BarcodeLookupResult? {
        val barcode = rawBarcode.trim()
        if (!isValidLookupBarcode(barcode)) return null

        cache.get(barcode)?.let { return it }

        return withContext(Dispatchers.IO) {
            val result = lookupOpenFoodFacts(barcode) ?: lookupUpcItemDb(barcode)
            if (result != null && result.name.isNotBlank()) {
                cache.put(barcode, result)
            }
            result
        }
    }

    private fun lookupOpenFoodFacts(barcode: String): BarcodeLookupResult? {
        val url = "https://world.openfoodfacts.org/api/v2/product/$barcode.json" +
            "?fields=product_name,product_name_en,brands,quantity,categories_tags"
        val body = httpGet(url) ?: return null
        return try {
            val root = JSONObject(body)
            if (root.optInt("status", 0) != 1) return null
            val product = root.optJSONObject("product") ?: return null
            val rawName = product.optString("product_name_en").trim()
                .ifBlank { product.optString("product_name").trim() }
            if (rawName.isBlank()) return null
            val brand = product.optString("brands")
                .split(",")
                .firstOrNull()
                ?.trim()
                .orEmpty()
                .take(80)
            val qtyText = product.optString("quantity").trim()
            val fullName = buildString {
                if (brand.isNotBlank() && !rawName.contains(brand, ignoreCase = true)) {
                    append(brand).append(' ')
                }
                append(rawName)
                if (qtyText.isNotBlank() && !rawName.contains(qtyText, ignoreCase = true)) {
                    append(' ').append(qtyText)
                }
            }.replace(Regex("""\s+"""), " ").trim().take(120)

            val catTag = product.optJSONArray("categories_tags")
                ?.optString(0)
                .orEmpty()
                .substringAfter(":")
                .replace('-', ' ')
                .trim()
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
                .take(60)

            BarcodeLookupResult(
                barcode = barcode,
                name = fullName,
                brand = brand,
                category = catTag,
                suggestedUnit = detectUnit(qtyText) ?: detectUnit(fullName),
                source = "OpenFoodFacts"
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun lookupUpcItemDb(barcode: String): BarcodeLookupResult? {
        val url = "https://api.upcitemdb.com/prod/trial/lookup?upc=$barcode"
        val body = httpGet(url) ?: return null
        return try {
            val root = JSONObject(body)
            val items = root.optJSONArray("items") ?: return null
            if (items.length() == 0) return null
            val item = items.optJSONObject(0) ?: return null
            val title = item.optString("title").trim().take(120)
            if (title.isBlank()) return null
            val brand = item.optString("brand").trim().take(80)
            val category = item.optString("category")
                .substringAfterLast(">")
                .trim()
                .take(60)

            BarcodeLookupResult(
                barcode = barcode,
                name = title,
                brand = brand,
                category = category,
                suggestedUnit = detectUnit(title),
                source = "UPCitemdb"
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun httpGet(urlString: String): String? {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("User-Agent", "LankaPOS/1.0 (Android)")
                setRequestProperty("Accept", "application/json")
            }
            if (conn.responseCode != HttpURLConnection.HTTP_OK) return null
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                val sb = StringBuilder(4096)
                val buf = CharArray(2048)
                while (sb.length < MAX_BODY_CHARS) {
                    val read = reader.read(buf)
                    if (read <= 0) break
                    sb.append(buf, 0, read)
                }
                sb.toString()
            }
        } catch (_: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }
}
