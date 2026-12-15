package com.yt.App.util

import java.math.BigInteger
import kotlin.math.abs
import kotlin.math.roundToLong

enum class CalcCurrencyMode(val labelAm: String, val labelEn: String) {
    NONE("ቁጥር ብቻ", "Number Only"),
    ETB("ብር (ETB)", "Birr (ETB)"),
    USD("ዶላር (USD)", "Dollar (USD)"),
    EUR("ዩሮ (EUR)", "Euro (EUR)")
}

object AmharicNumberUtil {
    private val ONES = arrayOf(
        "", "አንድ", "ሁለት", "ሶስት", "አራት", "አምስት",
        "ስድስት", "ሰባት", "ስምንት", "ዘጠኝ"
    )

    private val TENS = arrayOf(
        "", "አስር", "ሃያ", "ሰላሳ", "አርባ", "ሀምሳ",
        "ስልሳ", "ሰባ", "ሰማንያ", "ዘጠና"
    )

    private val SCALES = arrayOf(
        "", "ሺህ", "ሚሊየን", "ቢሊየን", "ትሪሊየን", "ኳድሪሊዮን"
    )

    private fun convertBelow1000(num: Long): String {
        if (num <= 0L) return ""
        val sb = StringBuilder()
        val hundreds = (num / 100L).toInt()
        val rem = (num % 100L).toInt()

        if (hundreds > 0) {
            sb.append("${ONES[hundreds]} መቶ")
        }
        if (rem > 0) {
            if (sb.isNotEmpty()) sb.append(" ")
            when {
                rem < 10 -> sb.append(ONES[rem])
                rem == 10 -> sb.append("አስር")
                rem in 11..19 -> sb.append("አስራ ${ONES[rem - 10]}")
                else -> {
                    val t = rem / 10
                    val u = rem % 10
                    sb.append(TENS[t])
                    if (u > 0) sb.append(" ${ONES[u]}")
                }
            }
        }
        return sb.toString()
    }

    fun bigIntegerToAmharicWords(value: BigInteger): String {
        if (value == BigInteger.ZERO) return "ዜሮ"
        if (value < BigInteger.ZERO) return "አሉታዊ ${bigIntegerToAmharicWords(value.abs())}"

        val thousand = BigInteger.valueOf(1000L)
        var current = value
        val groups = mutableListOf<Long>()
        while (current > BigInteger.ZERO) {
            groups.add(current.mod(thousand).toLong())
            current = current.divide(thousand)
        }
        if (groups.size > SCALES.size) {
            return "እጅግ ትልቅ ቁጥር"
        }
        val parts = mutableListOf<String>()
        for (idx in groups.indices.reversed()) {
            val g = groups[idx]
            if (g <= 0L) continue
            val chunk = convertBelow1000(g)
            val scale = SCALES[idx]
            parts.add(if (scale.isEmpty()) chunk else "$chunk $scale")
        }
        return parts.joinToString(" ").trim()
    }

    fun toAmharicWords(n: Long): String = bigIntegerToAmharicWords(BigInteger.valueOf(n))

    fun toAmharicWords(rawValue: String, currency: CalcCurrencyMode = CalcCurrencyMode.NONE): String {
        val cleaned = rawValue.trim().replace(",", "")
        if (cleaned.isEmpty() || cleaned == "Error" || cleaned == "NaN" || cleaned == "Infinity") {
            return ""
        }
        val numeric = cleaned.toDoubleOrNull() ?: return ""
        if (!numeric.isFinite()) return ""

        if (currency != CalcCurrencyMode.NONE) {
            val totalCents = (abs(numeric) * 100.0).roundToLong()
            val whole = totalCents / 100L
            val sub = totalCents % 100L
            val prefix = if (numeric < 0) "አሉታዊ " else ""
            val unitWord = when (currency) {
                CalcCurrencyMode.ETB -> "ብር"
                CalcCurrencyMode.USD -> "ዶላር"
                CalcCurrencyMode.EUR -> "ዩሮ"
                CalcCurrencyMode.NONE -> ""
            }
            val subUnit = if (currency == CalcCurrencyMode.ETB) "ሳንቲም" else "ሴንት"
            return if (sub > 0L) {
                "$prefix${toAmharicWords(whole)} $unitWord ከ${toAmharicWords(sub)} $subUnit"
            } else {
                "$prefix${toAmharicWords(whole)} $unitWord"
            }
        }

        // Pure numeric words supporting negatives and arbitrary decimals without forced currency
        val expanded = try {
            java.math.BigDecimal(cleaned).stripTrailingZeros().toPlainString()
        } catch (_: Exception) {
            cleaned
        }
        val isNegative = expanded.startsWith("-")
        val unsigned = if (isNegative) expanded.substring(1) else expanded
        val dotParts = unsigned.split(".", limit = 2)
        val intPart = dotParts[0].toBigIntegerOrNull() ?: BigInteger.ZERO
        val intWords = bigIntegerToAmharicWords(intPart)
        val prefix = if (isNegative && (intPart > BigInteger.ZERO || (dotParts.size > 1 && dotParts[1].any { it != '0' }))) "አሉታዊ " else ""

        if (dotParts.size == 1 || dotParts[1].isEmpty() || dotParts[1].all { it == '0' }) {
            return "$prefix$intWords".trim()
        }
        val fracDigits = dotParts[1].trimEnd('0')
        val fracWords = fracDigits.mapNotNull { ch ->
            when (ch) {
                '0' -> "ዜሮ"
                in '1'..'9' -> ONES[ch - '0']
                else -> null
            }
        }.joinToString(" ")
        return "$prefix$intWords ነጥብ $fracWords".trim()
    }

    fun toAmharicBirrWords(amount: Double): String {
        if (!amount.isFinite()) return "ዜሮ ብር"
        val totalCents = (abs(amount) * 100.0).roundToLong()
        val birr = totalCents / 100L
        val santim = totalCents % 100L
        val prefix = if (amount < 0) "አሉታዊ " else ""
        return if (santim > 0L) {
            val santimTwo = santim.toString().padStart(2, '0')
            "$prefix${toAmharicWords(birr)} ብር ከ$santimTwo ሳንቲም"
        } else {
            "$prefix${toAmharicWords(birr)} ብር"
        }
    }
}

