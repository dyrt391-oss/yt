package com.yt.App.yt.survey.gimt.calculation

import java.math.BigDecimal
import java.math.BigInteger
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

enum class EstimationMode {
    AUTO,
    MANUAL
}

data class EstimationWorkItem(
    val id: String,
    val code: String,
    val title: String,
    val originalAmount: String = "",
    val displayAmount: String = ""
)

data class ComputedEstimationResult(
    val sectionATotal: BigDecimal,
    val sectionBTotal: BigDecimal,
    val totalSum: BigDecimal,
    val originalTotal: BigDecimal,
    val percentageValue: BigDecimal,
    val percentageFormatted: String,
    val finalResult: BigDecimal,
    val sectionATotalFormatted: String,
    val sectionBTotalFormatted: String,
    val totalSumFormatted: String,
    val finalResultFormatted: String,
    val finalResultAmharicWords: String,
    val weightsPct: List<Double>,
    val manualAllocationWarning: String?,
    val displayAmountsA: List<String>,
    val displayAmountsB: List<String>
)

data class ProportionalAllocationResult(
    val ok: Boolean,
    val warning: String?,
    val allocatedAmounts: List<BigDecimal>,
    val weightsPct: List<Double>
)

object EstimationCalculator {

    private val CURRENCY_FORMAT = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US))
    private val HUNDRED = BigDecimal(100)

    /**
     * Live input sanitizer: strips commas, rejects negative signs and non-numeric chars,
     * preserves digits and at most one decimal point capped to maxDecimals places.
     */
    fun sanitizeNumericInput(raw: String, maxDecimals: Int = 2): String {
        val cleaned = raw.replace(",", "").filter { it.isDigit() || it == '.' }
        val dotIdx = cleaned.indexOf('.')
        if (dotIdx == -1) return cleaned
        val intPart = cleaned.substring(0, dotIdx)
        val fracPart = cleaned.substring(dotIdx + 1).replace(".", "").take(maxDecimals)
        return "$intPart.$fracPart"
    }

    fun parseDecimal(raw: String): BigDecimal {
        val clean = sanitizeNumericInput(raw, 4)
        if (clean.isBlank() || clean == ".") return BigDecimal.ZERO
        return runCatching { BigDecimal(clean) }.getOrDefault(BigDecimal.ZERO)
            .max(BigDecimal.ZERO)
    }

    fun parseToCents(raw: String): BigInteger {
        val bd = parseDecimal(raw)
        return bd.multiply(HUNDRED).setScale(0, RoundingMode.HALF_UP).toBigInteger()
    }

    fun centsToBigDecimal(cents: BigInteger): BigDecimal =
        BigDecimal(cents).divide(HUNDRED, 2, RoundingMode.HALF_UP)

    fun centsToEditableString(cents: BigInteger): String {
        if (cents <= BigInteger.ZERO) return "0.00"
        return centsToBigDecimal(cents).setScale(2, RoundingMode.HALF_UP).toPlainString()
    }

    fun formatEtb(value: BigDecimal): String =
        CURRENCY_FORMAT.format(value.setScale(2, RoundingMode.HALF_UP))

    fun formatEtb(value: Double): String =
        if (value.isFinite()) CURRENCY_FORMAT.format(value) else "0.00"

    private val DEFAULT_ENGINEERING_WEIGHTS_BPS = listOf(
        600L, 1000L, 900L, // ሀ/ 1..3 (25%)
        1800L, 1400L, 1200L, 600L, 800L, 500L, 500L, 400L, 300L // ለ/ 1..9 (75%)
    )

    fun allocateProportionally(
        originalItemAmounts: List<BigDecimal>,
        manualTotal: BigDecimal
    ): ProportionalAllocationResult {
        val origCents = originalItemAmounts.map {
            it.max(BigDecimal.ZERO).multiply(HUNDRED).setScale(0, RoundingMode.HALF_UP).toBigInteger()
        }
        val origTotalCents = origCents.fold(BigInteger.ZERO) { acc, v -> acc + v }

        val effectiveWeights = if (origTotalCents > BigInteger.ZERO) {
            origCents
        } else {
            origCents.indices.map { idx ->
                BigInteger.valueOf(DEFAULT_ENGINEERING_WEIGHTS_BPS.getOrElse(idx) { 100L })
            }
        }
        val weightSum = effectiveWeights.fold(BigInteger.ZERO) { acc, v -> acc + v }

        if (weightSum <= BigInteger.ZERO) {
            return ProportionalAllocationResult(
                ok = false,
                warning = "የሥራ ዝርዝር ድርሻ ማስላት አልተቻለም።",
                allocatedAmounts = originalItemAmounts.map { BigDecimal.ZERO.setScale(2) },
                weightsPct = originalItemAmounts.map { 0.0 }
            )
        }

        val weightsPct = effectiveWeights.map { w ->
            w.multiply(BigInteger.valueOf(10000L))
                .divide(weightSum)
                .toDouble() / 100.0
        }

        val manualCents = manualTotal.max(BigDecimal.ZERO)
            .multiply(HUNDRED)
            .setScale(0, RoundingMode.HALF_UP)
            .toBigInteger()

        if (manualCents <= BigInteger.ZERO) {
            return ProportionalAllocationResult(
                ok = true,
                warning = null,
                allocatedAmounts = originalItemAmounts.map { BigDecimal.ZERO.setScale(2) },
                weightsPct = weightsPct
            )
        }

        val floorCents = ArrayList<BigInteger>(effectiveWeights.size)
        val remainders = ArrayList<Pair<Int, BigInteger>>()
        var sumFloor = BigInteger.ZERO

        for (i in effectiveWeights.indices) {
            val w = effectiveWeights[i]
            if (w <= BigInteger.ZERO) {
                floorCents.add(BigInteger.ZERO)
                continue
            }
            val prod = manualCents.multiply(w)
            val base = prod.divide(weightSum)
            val rem = prod.mod(weightSum)
            floorCents.add(base)
            sumFloor = sumFloor.add(base)
            remainders.add(i to rem)
        }

        var remLeft = manualCents.subtract(sumFloor).toInt()
        remainders.sortWith { a, b ->
            val cmp = b.second.compareTo(a.second)
            if (cmp != 0) cmp else b.first.compareTo(a.first)
        }

        val allocated = floorCents.toMutableList()
        var cursor = 0
        while (remLeft > 0 && remainders.isNotEmpty()) {
            val targetIdx = remainders[cursor % remainders.size].first
            allocated[targetIdx] = allocated[targetIdx].add(BigInteger.ONE)
            remLeft--
            cursor++
        }

        return ProportionalAllocationResult(
            ok = true,
            warning = null,
            allocatedAmounts = allocated.map { centsToBigDecimal(it) },
            weightsPct = weightsPct
        )
    }

    fun computeEstimation(
        sectionA: List<EstimationWorkItem>,
        sectionB: List<EstimationWorkItem>,
        mode: EstimationMode,
        manualTotalInput: String,
        percentageText: String
    ): ComputedEstimationResult {
        val allItems = sectionA + sectionB
        val origDecimals = allItems.map { parseDecimal(it.originalAmount) }
        val origTotal = origDecimals.fold(BigDecimal.ZERO) { a, b -> a.add(b) }

        val activeAmountsA: List<BigDecimal>
        val activeAmountsB: List<BigDecimal>
        val weightsPct: List<Double>
        val warning: String?
        val displayA: List<String>
        val displayB: List<String>

        if (mode == EstimationMode.MANUAL) {
            val manualBd = parseDecimal(manualTotalInput)
            val alloc = allocateProportionally(origDecimals, manualBd)
            warning = alloc.warning
            weightsPct = alloc.weightsPct
            activeAmountsA = alloc.allocatedAmounts.take(sectionA.size)
            activeAmountsB = alloc.allocatedAmounts.drop(sectionA.size)
            displayA = activeAmountsA.map { it.setScale(2, RoundingMode.HALF_UP).toPlainString() }
            displayB = activeAmountsB.map { it.setScale(2, RoundingMode.HALF_UP).toPlainString() }
        } else {
            warning = null
            weightsPct = if (origTotal > BigDecimal.ZERO) {
                origDecimals.map {
                    it.multiply(HUNDRED).divide(origTotal, 4, RoundingMode.HALF_UP).toDouble()
                }
            } else {
                origDecimals.indices.map { idx ->
                    DEFAULT_ENGINEERING_WEIGHTS_BPS.getOrElse(idx) { 0L } / 100.0
                }
            }
            activeAmountsA = sectionA.map { parseDecimal(it.displayAmount).setScale(2, RoundingMode.HALF_UP) }
            activeAmountsB = sectionB.map { parseDecimal(it.displayAmount).setScale(2, RoundingMode.HALF_UP) }
            displayA = sectionA.map { it.displayAmount }
            displayB = sectionB.map { it.displayAmount }
        }

        val totalA = activeAmountsA.fold(BigDecimal.ZERO) { a, b -> a.add(b) }.setScale(2, RoundingMode.HALF_UP)
        val totalB = activeAmountsB.fold(BigDecimal.ZERO) { a, b -> a.add(b) }.setScale(2, RoundingMode.HALF_UP)
        val totalSum = totalA.add(totalB).setScale(2, RoundingMode.HALF_UP)

        val pctDecimal = parseDecimal(percentageText)
        val finalResult = totalSum.multiply(pctDecimal)
            .divide(HUNDRED, 2, RoundingMode.HALF_UP)
            .max(BigDecimal.ZERO)

        val cleanPctStr = sanitizeNumericInput(percentageText, 2).ifBlank { "0" }
        val words = AmharicNumberToWords.toAmharicBirrWords(finalResult)

        return ComputedEstimationResult(
            sectionATotal = totalA,
            sectionBTotal = totalB,
            totalSum = totalSum,
            originalTotal = origTotal.setScale(2, RoundingMode.HALF_UP),
            percentageValue = pctDecimal,
            percentageFormatted = cleanPctStr,
            finalResult = finalResult,
            sectionATotalFormatted = formatEtb(totalA),
            sectionBTotalFormatted = formatEtb(totalB),
            totalSumFormatted = formatEtb(totalSum),
            finalResultFormatted = formatEtb(finalResult),
            finalResultAmharicWords = words,
            weightsPct = weightsPct,
            manualAllocationWarning = warning,
            displayAmountsA = displayA,
            displayAmountsB = displayB
        )
    }
}
