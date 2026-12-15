package com.yt.App.yt.survey.gimt.calculation

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode

/**
 * Pure Amharic Ethiopian Birr Number-to-Words Engine for Yt/survey/ግምት/.
 * Uses exact BigDecimal / BigInteger cent arithmetic with zero floating-point error.
 * Strictly emits Amharic words only (never digits or non-Amharic words), ending with "ብቻ".
 */
object AmharicNumberToWords {
    private val ONES = arrayOf(
        "", "አንድ", "ሁለት", "ሶስት", "አራት", "አምስት",
        "ስድስት", "ሰባት", "ስምንት", "ዘጠኝ"
    )

    private val TENS = arrayOf(
        "", "አስር", "ሃያ", "ሰላሳ", "አርባ", "ሃምሳ",
        "ስልሳ", "ሰባ", "ሰማንያ", "ዘጠና"
    )

    private val SCALES = arrayOf(
        "", "ሺህ", "ሚሊየን", "ቢሊየን", "ትሪሊየን", "ኳድሪሊየን"
    )

    private fun convertBelow1000(num: Int): String {
        if (num <= 0) return ""
        val sb = StringBuilder()
        val hundreds = num / 100
        val rem = num % 100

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
        return sb.toString().trim()
    }

    fun bigIntegerToAmharicWords(value: BigInteger): String {
        if (value == BigInteger.ZERO) return "ዜሮ"
        if (value < BigInteger.ZERO) return "አሉታዊ ${bigIntegerToAmharicWords(value.abs())}"

        val thousand = BigInteger.valueOf(1000L)
        var current = value
        val groups = mutableListOf<Int>()
        while (current > BigInteger.ZERO) {
            groups.add(current.mod(thousand).toInt())
            current = current.divide(thousand)
        }
        if (groups.size > SCALES.size) return "እጅግ ትልቅ ቁጥር"

        val parts = mutableListOf<String>()
        for (idx in groups.indices.reversed()) {
            val g = groups[idx]
            if (g <= 0) continue
            val chunk = convertBelow1000(g)
            val scale = SCALES[idx]
            parts.add(if (scale.isEmpty()) chunk else "$chunk $scale")
        }
        return parts.joinToString(" ").trim()
    }

    /**
     * Converts a monetary ETB BigDecimal amount to pure Amharic words ending in "ብቻ".
     * Examples:
     *  - 75000.00 -> "ሰባ አምስት ሺህ ብር ብቻ"
     *  - 75000.50 -> "ሰባ አምስት ሺህ ብር ከሃምሳ ሳንቲም ብቻ"
     *  - 0.00     -> "ዜሮ ብር ብቻ"
     */
    fun toAmharicBirrWords(amount: BigDecimal): String {
        val safe = if (amount < BigDecimal.ZERO) BigDecimal.ZERO else amount
        val totalCents = safe.multiply(BigDecimal(100))
            .setScale(0, RoundingMode.HALF_UP)
            .toBigInteger()
        val hundred = BigInteger.valueOf(100L)
        val birr = totalCents.divide(hundred)
        val santim = totalCents.mod(hundred).toInt()

        val birrWords = bigIntegerToAmharicWords(birr)
        return if (santim > 0) {
            val santimWords = convertBelow1000(santim)
            "$birrWords ብር ከ$santimWords ሳንቲም ብቻ"
        } else {
            "$birrWords ብር ብቻ"
        }
    }

    fun toAmharicBirrWords(amount: Double): String {
        if (!amount.isFinite() || amount <= 0.0) return "ዜሮ ብር ብቻ"
        return toAmharicBirrWords(BigDecimal.valueOf(amount))
    }
}
