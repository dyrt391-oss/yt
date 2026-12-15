package com.yt.App.util

import java.util.Locale
import kotlin.math.*

sealed interface CalcEvalResult {
    data class Success(val value: Double, val formatted: String) : CalcEvalResult
    data class Error(val message: String) : CalcEvalResult
}

data class CalcLiveResult(
    val ok: Boolean,
    val value: Double = 0.0,
    val formatted: String = "0",
    val formattedWithCommas: String = "0",
    val isPartial: Boolean = false,
    val error: String? = null
)

object ScientificCalculator {
    private sealed interface Token {
        data class Num(val v: Double) : Token
        data class Op(val symbol: String) : Token
        data class Func(val name: String) : Token
        object LParen : Token
        object RParen : Token
    }

    private fun isUnaryContext(tokens: List<Token>): Boolean {
        if (tokens.isEmpty()) return true
        return when (val last = tokens.last()) {
            is Token.Op -> last.symbol != "!" && last.symbol != "%"
            Token.LParen, is Token.Func -> true
            else -> false
        }
    }

    private fun needsImplicitMult(tokens: List<Token>): Boolean {
        val last = tokens.lastOrNull() ?: return false
        return last is Token.Num ||
            last == Token.RParen ||
            (last is Token.Op && (last.symbol == "!" || last.symbol == "%"))
    }

    private fun factorial(n: Double): Double {
        if (n < 0.0 || abs(n - n.roundToLong()) > 1e-10) {
            throw IllegalArgumentException("Factorial requires non-negative integer")
        }
        val k = n.roundToInt()
        if (k > 170) throw IllegalArgumentException("Factorial overflow (>170)")
        var res = 1.0
        for (i in 2..k) res *= i
        return res
    }

    private fun tokenize(expr: String): List<Token> {
        val out = mutableListOf<Token>()
        val clean = expr
            .replace(",", "")
            .replace("×", "*")
            .replace("X", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("π", "pi")
            .replace("√", "sqrt")
            .replace("sin⁻¹", "asin")
            .replace("cos⁻¹", "acos")
            .replace("tan⁻¹", "atan")
            .trim()
        var i = 0
        while (i < clean.length) {
            val ch = clean[i]
            if (ch.isWhitespace()) {
                i++
                continue
            }
            if (ch.isDigit() || ch == '.') {
                val start = i
                var dotCount = 0
                while (i < clean.length && (clean[i].isDigit() || clean[i] == '.')) {
                    if (clean[i] == '.') dotCount++
                    if (dotCount > 1) throw IllegalArgumentException("Invalid decimal number")
                    i++
                }
                val numStr = clean.substring(start, i)
                if (numStr == ".") throw IllegalArgumentException("Invalid decimal number")
                val num = numStr.toDoubleOrNull()
                    ?: throw IllegalArgumentException("Invalid number")
                if (needsImplicitMult(out)) out += Token.Op("*")
                out += Token.Num(num)
                continue
            }
            if (ch.isLetter()) {
                val start = i
                while (i < clean.length && clean[i].isLetter()) i++
                val word = clean.substring(start, i).lowercase(Locale.US)
                if (word == "x" && needsImplicitMult(out)) {
                    out += Token.Op("*")
                    continue
                }
                when (word) {
                    "pi" -> {
                        if (needsImplicitMult(out)) out += Token.Op("*")
                        out += Token.Num(PI)
                    }
                    "e" -> {
                        if (needsImplicitMult(out)) out += Token.Op("*")
                        out += Token.Num(E)
                    }
                    "sin", "cos", "tan", "asin", "acos", "atan", "ln", "log", "sqrt", "abs", "inv" -> {
                        if (needsImplicitMult(out)) out += Token.Op("*")
                        out += Token.Func(word)
                    }
                    else -> throw IllegalArgumentException("Unknown symbol: $word")
                }
                continue
            }
            when (ch) {
                '(' -> {
                    if (needsImplicitMult(out)) out += Token.Op("*")
                    out += Token.LParen
                    i++
                }
                ')' -> {
                    out += Token.RParen
                    i++
                }
                '!', '%' -> {
                    out += Token.Op(ch.toString())
                    i++
                }
                '-' -> {
                    out += Token.Op(if (isUnaryContext(out)) "u-" else "-")
                    i++
                }
                '+' -> {
                    if (!isUnaryContext(out)) out += Token.Op("+")
                    i++
                }
                '*', '/', '^' -> {
                    out += Token.Op(ch.toString())
                    i++
                }
                else -> throw IllegalArgumentException("Unexpected character: $ch")
            }
        }
        return out
    }

    private fun precedence(op: String): Int = when (op) {
        "+", "-" -> 1
        "*", "/" -> 2
        "u-" -> 3
        "^" -> 4
        "!", "%" -> 5
        else -> 0
    }

    private fun isRightAssoc(op: String): Boolean = op == "^" || op == "u-"

    fun formatWithCommas(rawFormatted: String): String {
        val trimmed = rawFormatted.trim()
        if (trimmed.isEmpty() || trimmed.contains("e", ignoreCase = true) || trimmed.contains("error", ignoreCase = true)) {
            return trimmed
        }
        val neg = trimmed.startsWith("-")
        val unsigned = if (neg) trimmed.substring(1) else trimmed
        val parts = unsigned.split(".", limit = 2)
        val intDigits = parts[0]
        val grouped = buildString {
            for (idx in intDigits.indices) {
                if (idx > 0 && (intDigits.length - idx) % 3 == 0) append(',')
                append(intDigits[idx])
            }
        }
        return buildString {
            if (neg) append('-')
            append(grouped)
            if (parts.size > 1) {
                append('.')
                append(parts[1])
            }
        }
    }

    fun formatExpressionForDisplay(expr: String): String {
        if (expr.isEmpty()) return ""
        val regex = Regex("""(\d+)(?:\.(\d*))?""")
        val sb = StringBuilder()
        var lastIdx = 0
        for (match in regex.findAll(expr)) {
            val start = match.range.first
            sb.append(expr, lastIdx, start)
            val prevChar = if (start > 0) expr[start - 1] else '\u0000'
            if (prevChar == '.') {
                sb.append(match.value)
            } else {
                val intDigits = match.groupValues[1]
                val decGroup = match.groups[2]
                val grouped = buildString {
                    for (idx in intDigits.indices) {
                        if (idx > 0 && (intDigits.length - idx) % 3 == 0) append(',')
                        append(intDigits[idx])
                    }
                }
                sb.append(grouped)
                if (decGroup != null) {
                    sb.append('.')
                    sb.append(decGroup.value)
                }
            }
            lastIdx = match.range.last + 1
        }
        if (lastIdx < expr.length) sb.append(expr, lastIdx, expr.length)
        return sb.toString()
    }

    fun evaluateLive(expression: String, useDegrees: Boolean = true): CalcLiveResult {
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) {
            return CalcLiveResult(ok = true, value = 0.0, formatted = "0", formattedWithCommas = "0", isPartial = false)
        }
        when (val strict = evaluate(trimmed, useDegrees)) {
            is CalcEvalResult.Success -> {
                return CalcLiveResult(
                    ok = true,
                    value = strict.value,
                    formatted = strict.formatted,
                    formattedWithCommas = formatWithCommas(strict.formatted),
                    isPartial = false
                )
            }
            is CalcEvalResult.Error -> {
                // Attempt graceful partial evaluation for live keystroke auto-calc
                var candidate = trimmed
                    .replace(Regex("""[+\-*/×÷^−.(]+$"""), "")
                val opens = candidate.count { it == '(' }
                val closes = candidate.count { it == ')' }
                if (opens > closes) {
                    candidate += ")".repeat(opens - closes)
                }
                if (candidate.isNotBlank() && candidate != trimmed) {
                    val partial = evaluate(candidate, useDegrees)
                    if (partial is CalcEvalResult.Success) {
                        return CalcLiveResult(
                            ok = true,
                            value = partial.value,
                            formatted = partial.formatted,
                            formattedWithCommas = formatWithCommas(partial.formatted),
                            isPartial = true
                        )
                    }
                }
                return CalcLiveResult(ok = false, error = strict.message)
            }
        }
    }

    fun evaluate(expression: String, useDegrees: Boolean = true): CalcEvalResult {
        if (expression.isBlank()) return CalcEvalResult.Error("Enter an expression")
        return try {
            val tokens = tokenize(expression)
            val rpn = mutableListOf<Token>()
            val ops = ArrayDeque<Token>()

            for (t in tokens) {
                when (t) {
                    is Token.Num -> rpn += t
                    is Token.Func -> ops.addLast(t)
                    is Token.Op -> {
                        while (ops.isNotEmpty()) {
                            val top = ops.last()
                            if (top is Token.Op) {
                                val p1 = precedence(t.symbol)
                                val p2 = precedence(top.symbol)
                                if ((!isRightAssoc(t.symbol) && p1 <= p2) || (isRightAssoc(t.symbol) && p1 < p2)) {
                                    rpn += ops.removeLast()
                                    continue
                                }
                            } else if (top is Token.Func) {
                                rpn += ops.removeLast()
                                continue
                            }
                            break
                        }
                        ops.addLast(t)
                    }
                    Token.LParen -> ops.addLast(t)
                    Token.RParen -> {
                        var foundLeft = false
                        while (ops.isNotEmpty()) {
                            val top = ops.removeLast()
                            if (top == Token.LParen) {
                                foundLeft = true
                                break
                            }
                            rpn += top
                        }
                        if (!foundLeft) return CalcEvalResult.Error("Mismatched parentheses")
                        if (ops.isNotEmpty() && ops.last() is Token.Func) {
                            rpn += ops.removeLast()
                        }
                    }
                }
            }

            while (ops.isNotEmpty()) {
                val top = ops.removeLast()
                if (top == Token.LParen || top == Token.RParen) {
                    return CalcEvalResult.Error("Mismatched parentheses")
                }
                rpn += top
            }

            val stack = ArrayDeque<Double>()
            for (t in rpn) {
                when (t) {
                    is Token.Num -> stack.addLast(t.v)
                    is Token.Op -> {
                        when (t.symbol) {
                            "u-" -> {
                                val a = stack.removeLastOrNull() ?: return CalcEvalResult.Error("Syntax error")
                                stack.addLast(-a)
                            }
                            "!" -> {
                                val a = stack.removeLastOrNull() ?: return CalcEvalResult.Error("Syntax error")
                                stack.addLast(factorial(a))
                            }
                            "%" -> {
                                val a = stack.removeLastOrNull() ?: return CalcEvalResult.Error("Syntax error")
                                stack.addLast(a / 100.0)
                            }
                            else -> {
                                val b = stack.removeLastOrNull() ?: return CalcEvalResult.Error("Syntax error")
                                val a = stack.removeLastOrNull() ?: return CalcEvalResult.Error("Syntax error")
                                val res = when (t.symbol) {
                                    "+" -> a + b
                                    "-" -> a - b
                                    "*" -> a * b
                                    "/" -> {
                                        if (b == 0.0) return CalcEvalResult.Error("Division by zero")
                                        a / b
                                    }
                                    "^" -> a.pow(b)
                                    else -> return CalcEvalResult.Error("Unknown operator")
                                }
                                stack.addLast(res)
                            }
                        }
                    }
                    is Token.Func -> {
                        val a = stack.removeLastOrNull() ?: return CalcEvalResult.Error("Syntax error")
                        val rad = if (useDegrees) Math.toRadians(a) else a
                        val res = when (t.name) {
                            "sin" -> sin(rad)
                            "cos" -> cos(rad)
                            "tan" -> {
                                if (abs(cos(rad)) < 1e-12) return CalcEvalResult.Error("tan domain error")
                                tan(rad)
                            }
                            "asin" -> {
                                if (a < -1.0 || a > 1.0) return CalcEvalResult.Error("asin domain [-1, 1]")
                                val v = asin(a)
                                if (useDegrees) Math.toDegrees(v) else v
                            }
                            "acos" -> {
                                if (a < -1.0 || a > 1.0) return CalcEvalResult.Error("acos domain [-1, 1]")
                                val v = acos(a)
                                if (useDegrees) Math.toDegrees(v) else v
                            }
                            "atan" -> {
                                val v = atan(a)
                                if (useDegrees) Math.toDegrees(v) else v
                            }
                            "ln" -> {
                                if (a <= 0.0) return CalcEvalResult.Error("ln domain > 0")
                                ln(a)
                            }
                            "log" -> {
                                if (a <= 0.0) return CalcEvalResult.Error("log domain > 0")
                                log10(a)
                            }
                            "sqrt" -> {
                                if (a < 0.0) return CalcEvalResult.Error("sqrt domain >= 0")
                                sqrt(a)
                            }
                            "inv" -> {
                                if (a == 0.0) return CalcEvalResult.Error("Cannot divide by zero")
                                1.0 / a
                            }
                            "abs" -> abs(a)
                            else -> return CalcEvalResult.Error("Unknown function")
                        }
                        stack.addLast(res)
                    }
                    else -> {}
                }
            }

            if (stack.size != 1) return CalcEvalResult.Error("Invalid expression")
            val finalVal = stack.last()
            if (finalVal.isNaN() || finalVal.isInfinite()) {
                return CalcEvalResult.Error("Math overflow / undefined")
            }
            val cleaned = if (abs(finalVal) < 1e-12) 0.0 else finalVal
            val formatted = if (abs(cleaned) < 1e15 && abs(cleaned - cleaned.roundToLong()) < 1e-10) {
                cleaned.roundToLong().toString()
            } else {
                String.format(Locale.US, "%.8f", cleaned).trimEnd('0').trimEnd('.')
            }
            CalcEvalResult.Success(cleaned, formatted)
        } catch (ex: Exception) {
            CalcEvalResult.Error(ex.message ?: "Invalid expression")
        }
    }
}
