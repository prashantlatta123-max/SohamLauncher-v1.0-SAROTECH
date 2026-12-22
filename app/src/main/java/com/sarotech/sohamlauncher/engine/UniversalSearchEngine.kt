package com.sarotech.sohamlauncher.engine

import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.sarotech.sohamlauncher.model.AppInfo
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.round

data class InstantSearchResult(
    val typeLabel: String,
    val primaryText: String,
    val actionIntent: Intent? = null,
    val openVault: Boolean = false
)

object UniversalSearchEngine {

    private val t9Map = mapOf(
        '2' to "abc", '3' to "def", '4' to "ghi", '5' to "jkl",
        '6' to "mno", '7' to "pqrs", '8' to "tuv", '9' to "wxyz"
    )

    fun evaluateInstant(rawQuery: String): InstantSearchResult? {
        val q = rawQuery.trim()
        if (q.isEmpty()) return null
        val lower = q.lowercase()

        if (lower == ".vault" || lower == "vault" || lower == "soham vault") {
            return InstantSearchResult(
                typeLabel = "PRIVATE VAULT",
                primaryText = "Tap to unlock Private Space (Biometric)",
                openVault = true
            )
        }

        if (lower.startsWith("@g ") && q.length > 3) {
            val term = q.substring(3).trim()
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(term)}"))
            return InstantSearchResult("WEB SEARCH (@g)", "Search Google: $term", intent)
        }
        if (lower.startsWith("@yt ") && q.length > 4) {
            val term = q.substring(4).trim()
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(term)}"))
            return InstantSearchResult("YOUTUBE (@yt)", "Search YouTube: $term", intent)
        }

        when (lower) {
            "wifi", "wi-fi" -> return InstantSearchResult("SYSTEM SHORTCUT", "Open Wi-Fi Settings", Intent(Settings.ACTION_WIFI_SETTINGS))
            "bt", "bluetooth" -> return InstantSearchResult("SYSTEM SHORTCUT", "Open Bluetooth Settings", Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
            "battery" -> return InstantSearchResult("SYSTEM SHORTCUT", "Open Battery Settings", Intent(Settings.ACTION_BATTERY_SAVER_SETTINGS))
            "display" -> return InstantSearchResult("SYSTEM SHORTCUT", "Open Display Settings", Intent(Settings.ACTION_DISPLAY_SETTINGS))
            "usage" -> return InstantSearchResult("SYSTEM SHORTCUT", "Open Usage Access", Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
        }

        tryConvertUnit(lower)?.let { converted ->
            return InstantSearchResult("UNIT CONVERTER", converted)
        }

        val pctRegex = Regex("""^(\d+(?:\.\d+)?)\s*%\s*of\s*(\d+(?:\.\d+)?)$""")
        pctRegex.matchEntire(lower)?.let { m ->
            val pct = m.groupValues[1].toDoubleOrNull()
            val total = m.groupValues[2].toDoubleOrNull()
            if (pct != null && total != null) {
                return InstantSearchResult("CALCULATOR", "= ${formatNumber(pct * total / 100.0)}")
            }
        }

        if (q.any { it in "+-*/^" } && q.all { it.isDigit() || it in "+-*/^(). % " }) {
            evaluateMath(q.replace(" ", ""))?.let { value ->
                return InstantSearchResult("CALCULATOR", "= ${formatNumber(value)}")
            }
        }

        return null
    }

    fun filterApps(
        apps: List<AppInfo>,
        rawQuery: String,
        labelResolver: (AppInfo) -> String
    ): List<AppInfo> {
        val q = rawQuery.trim().lowercase()
        if (q.isEmpty()) return apps

        val isT9 = q.all { it in '2'..'9' }
        val scored = mutableListOf<Pair<AppInfo, Int>>()

        for (app in apps) {
            val label = labelResolver(app).lowercase()
            val score = when {
                label.startsWith(q) -> 100
                label.contains(q) -> 80
                app.packageName.lowercase().contains(q) -> 60
                isT9 && matchesT9(label, q) -> 70
                fuzzySubsequence(label, q) -> 45
                else -> 0
            }
            if (score > 0) scored.add(app to score)
        }
        return scored.sortedWith(
            compareByDescending<Pair<AppInfo, Int>> { it.second }
                .thenByDescending { it.first.launchCount }
                .thenBy { labelResolver(it.first).lowercase() }
        ).map { it.first }
    }

    private fun fuzzySubsequence(target: String, query: String): Boolean {
        if (query.length < 2) return false
        var qi = 0
        for (ch in target) {
            if (ch == query[qi]) {
                qi++
                if (qi == query.length) return true
            }
        }
        return false
    }

    private fun matchesT9(label: String, digits: String): Boolean {
        val letters = label.filter { it.isLetter() }
        if (letters.length < digits.length) return false
        for (i in digits.indices) {
            val allowed = t9Map[digits[i]] ?: return false
            if (letters[i] !in allowed) return false
        }
        return true
    }

    private fun tryConvertUnit(lower: String): String? {
        val regex = Regex("""^(\d+(?:\.\d+)?)\s*([a-z]+)\s+(?:to|in)\s+([a-z]+)$""")
        val m = regex.matchEntire(lower) ?: return null
        val v = m.groupValues[1].toDoubleOrNull() ?: return null
        val from = m.groupValues[2]
        val to = m.groupValues[3]

        if (from == "c" && to == "f") return "${formatNumber(v * 9.0 / 5.0 + 32.0)} °F"
        if (from == "f" && to == "c") return "${formatNumber((v - 32.0) * 5.0 / 9.0)} °C"

        val lengthMap = mapOf("km" to 1000.0, "m" to 1.0, "cm" to 0.01, "mm" to 0.001, "mi" to 1609.344, "ft" to 0.3048, "in" to 0.0254)
        if (from in lengthMap && to in lengthMap) {
            val res = v * lengthMap[from]!! / lengthMap[to]!!
            return "${formatNumber(res)} $to"
        }

        val massMap = mapOf("kg" to 1000.0, "g" to 1.0, "mg" to 0.001, "lb" to 453.59237, "oz" to 28.3495)
        if (from in massMap && to in massMap) {
            val res = v * massMap[from]!! / massMap[to]!!
            return "${formatNumber(res)} $to"
        }

        val dataMap = mapOf("tb" to 1048576.0, "gb" to 1024.0, "mb" to 1.0, "kb" to (1.0 / 1024.0))
        if (from in dataMap && to in dataMap) {
            val res = v * dataMap[from]!! / dataMap[to]!!
            return "${formatNumber(res)} ${to.uppercase()}"
        }

        val timeMap = mapOf("d" to 86400.0, "hr" to 3600.0, "h" to 3600.0, "min" to 60.0, "s" to 1.0, "sec" to 1.0)
        if (from in timeMap && to in timeMap) {
            val res = v * timeMap[from]!! / timeMap[to]!!
            return "${formatNumber(res)} $to"
        }
        return null
    }

    private fun evaluateMath(expr: String): Double? {
        return try {
            MathParser(expr).parse()
        } catch (_: Throwable) {
            null
        }
    }

    private class MathParser(private val expr: String) {
        private var pos = 0

        fun parse(): Double? {
            val result = parseExpression()
            return if (pos == expr.length && !result.isNaN() && !result.isInfinite()) result else null
        }

        private fun peek(): Char? = if (pos < expr.length) expr[pos] else null

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                x = when (peek()) {
                    '+' -> { pos++; x + parseTerm() }
                    '-' -> { pos++; x - parseTerm() }
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (true) {
                x = when (peek()) {
                    '*' -> { pos++; x * parsePower() }
                    '/' -> {
                        pos++
                        val d = parsePower()
                        if (d == 0.0) throw ArithmeticException("div0")
                        x / d
                    }
                    else -> return x
                }
            }
        }

        private fun parsePower(): Double {
            val base = parseFactor()
            return if (peek() == '^') {
                pos++
                base.pow(parsePower())
            } else {
                base
            }
        }

        private fun parseFactor(): Double {
            if (peek() == '+') { pos++; return parseFactor() }
            if (peek() == '-') { pos++; return -parseFactor() }
            var v: Double
            if (peek() == '(') {
                pos++
                v = parseExpression()
                if (peek() == ')') pos++
            } else {
                val start = pos
                while (peek()?.isDigit() == true || peek() == '.') pos++
                if (start == pos) throw IllegalArgumentException("bad token")
                v = expr.substring(start, pos).toDouble()
            }
            if (peek() == '%') {
                pos++
                v /= 100.0
            }
            return v
        }
    }

    private fun formatNumber(value: Double): String {
        val rounded = round(value * 10000.0) / 10000.0
        return if (abs(rounded - rounded.toLong().toDouble()) < 1e-9) {
            rounded.toLong().toString()
        } else {
            rounded.toString()
        }
    }
}
