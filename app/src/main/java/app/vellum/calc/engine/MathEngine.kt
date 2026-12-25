package app.vellum.calc.engine

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cbrt
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

sealed class EvalResult {
    data class Ok(val value: Double) : EvalResult()
    data class Error(val message: String) : EvalResult()
}

/**
 * Lightweight, zero-dependency recursive-descent scientific expression engine.
 * Designed for JEE Physics, Chemistry & Mathematics:
 * - Proper precedence & right-associative ^  (2^3^2 = 512, -2^2 = -4)
 * - Implicit multiplication (2π, 3(4+5), 2sin(30), 2√9)
 * - DEG/RAD trig with clean IEEE noise snapping (sin(180°) = 0, cos(90°) = 0)
 * - Scientific E notation (6.022E23, 1.602E-19)
 * - Factorial (n!), ln, log10, √, ∛, %, Ans
 */
object MathEngine {

    private val sciDigits = mapOf(
        '-' to '⁻', '0' to '⁰', '1' to '¹', '2' to '²', '3' to '³',
        '4' to '⁴', '5' to '⁵', '6' to '⁶', '7' to '⁷', '8' to '⁸', '9' to '⁹'
    )

    private val standardFmt = DecimalFormat("#,##0.##########", DecimalFormatSymbols(Locale.US))
    private val plainFmt = DecimalFormat("0.##########", DecimalFormatSymbols(Locale.US))

    fun evaluate(rawExpr: String, useDegrees: Boolean, lastAns: Double = 0.0): EvalResult {
        val cleaned = normalize(rawExpr)
        if (cleaned.isEmpty()) return EvalResult.Error("Empty")

        return try {
            val tokens = tokenize(cleaned)
            if (tokens.isEmpty()) return EvalResult.Error("Empty")
            val balanced = autoCloseParens(tokens)
            val parser = Parser(balanced, useDegrees, lastAns)
            val value = parser.parseExpression()
            if (!parser.isAtEnd()) {
                return EvalResult.Error("Syntax error")
            }
            if (value.isNaN() || value.isInfinite()) {
                return EvalResult.Error("Math error")
            }
            val snapped = if (abs(value) < 1e-12 && !rawExpr.contains('E', ignoreCase = true) && !rawExpr.contains("10^")) {
                0.0
            } else {
                value
            }
            EvalResult.Ok(snapped)
        } catch (e: CalcException) {
            EvalResult.Error(e.message ?: "Error")
        } catch (_: Exception) {
            EvalResult.Error("Syntax error")
        }
    }

    fun format(value: Double, forceScientific: Boolean = false): String {
        if (value.isNaN() || value.isInfinite()) return "Error"
        val clean = if (value == -0.0) 0.0 else value
        val a = abs(clean)
        if (a == 0.0) return "0"

        if (forceScientific || a >= 1e10 || a < 1e-4) {
            val sci = String.format(Locale.US, "%.6E", clean)
            val parts = sci.split("E")
            if (parts.size == 2) {
                val mantissa = parts[0].trimEnd('0').trimEnd('.')
                val expInt = parts[1].toIntOrNull() ?: 0
                val expStr = expInt.toString().map { sciDigits[it] ?: it }.joinToString("")
                return "$mantissa × 10$expStr"
            }
        }
        return standardFmt.format(clean)
    }

    fun formatPlainForInput(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "0"
        val clean = if (value == -0.0) 0.0 else value
        val a = abs(clean)
        if (a == 0.0) return "0"
        if (a >= 1e10 || a < 1e-5) {
            val sci = String.format(Locale.US, "%.8E", clean)
            val parts = sci.split("E")
            val mantissa = parts[0].trimEnd('0').trimEnd('.')
            val exp = parts[1].toIntOrNull() ?: 0
            return "${mantissa}E$exp"
        }
        return plainFmt.format(clean)
    }

    private fun normalize(input: String): String {
        return input
            .replace(",", "")
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace("–", "-")
            .replace(" ", "")
            .replace("²", "^2")
            .replace("³", "^3")
            .replace("×10^", "E")
    }

    private class CalcException(message: String) : RuntimeException(message)

    private sealed class Token {
        data class Number(val value: Double) : Token()
        data class Op(val symbol: Char) : Token()
        data class Func(val name: String) : Token()
        data class Const(val name: String) : Token()
        object LParen : Token()
        object RParen : Token()
    }

    private fun tokenize(s: String): List<Token> {
        val raw = ArrayList<Token>()
        var i = 0
        while (i < s.length) {
            val c = s[i]
            when {
                c.isDigit() || c == '.' -> {
                    val start = i
                    var seenDot = false
                    while (i < s.length && (s[i].isDigit() || (!seenDot && s[i] == '.'))) {
                        if (s[i] == '.') seenDot = true
                        i++
                    }
                    // Optional scientific E notation (e.g. 6.022E23 or 1.6E-19)
                    if (i < s.length && (s[i] == 'E' || s[i] == 'e')) {
                        val next = i + 1
                        if (next < s.length && (s[next].isDigit() ||
                                ((s[next] == '+' || s[next] == '-') && next + 1 < s.length && s[next + 1].isDigit()))
                        ) {
                            i = next + 1
                            while (i < s.length && s[i].isDigit()) i++
                        }
                    }
                    val numStr = s.substring(start, i)
                    val parsed = numStr.toDoubleOrNull() ?: throw CalcException("Invalid number")
                    raw.add(Token.Number(parsed))
                }
                c == '(' -> {
                    raw.add(Token.LParen); i++
                }
                c == ')' -> {
                    raw.add(Token.RParen); i++
                }
                c == 'π' -> {
                    raw.add(Token.Const("pi")); i++
                }
                c == '√' -> {
                    raw.add(Token.Func("sqrt")); i++
                }
                c == '∛' -> {
                    raw.add(Token.Func("cbrt")); i++
                }
                c in "+-*/^!%" -> {
                    raw.add(Token.Op(c)); i++
                }
                c.isLetter() -> {
                    val start = i
                    while (i < s.length && s[i].isLetter()) i++
                    val word = s.substring(start, i)
                    val lower = word.lowercase(Locale.ROOT)
                    when (lower) {
                        "pi" -> raw.add(Token.Const("pi"))
                        "e" -> raw.add(Token.Const("e"))
                        "ans" -> raw.add(Token.Const("ans"))
                        "sin", "cos", "tan", "asin", "acos", "atan", "ln", "log", "sqrt", "cbrt", "abs" ->
                            raw.add(Token.Func(lower))
                        else -> throw CalcException("Unknown: $word")
                    }
                }
                else -> throw CalcException("Invalid char")
            }
        }

        // Insert implicit multiplication tokens
        val out = ArrayList<Token>(raw.size + 4)
        for (idx in raw.indices) {
            val cur = raw[idx]
            if (idx > 0) {
                val prev = raw[idx - 1]
                val prevIsValue = prev is Token.Number || prev is Token.Const ||
                    prev is Token.RParen || (prev is Token.Op && (prev.symbol == '!' || prev.symbol == '%'))
                val curStartsValue = cur is Token.Number || cur is Token.Const ||
                    cur is Token.Func || cur is Token.LParen
                if (prevIsValue && curStartsValue) {
                    out.add(Token.Op('*'))
                }
            }
            out.add(cur)
        }
        return out
    }

    private fun autoCloseParens(tokens: List<Token>): List<Token> {
        var open = 0
        for (t in tokens) {
            if (t is Token.LParen) open++
            else if (t is Token.RParen && open > 0) open--
        }
        if (open <= 0) return tokens
        val copy = ArrayList<Token>(tokens.size + open)
        copy.addAll(tokens)
        repeat(open) { copy.add(Token.RParen) }
        return copy
    }

    private class Parser(
        private val tokens: List<Token>,
        private val useDegrees: Boolean,
        private val lastAns: Double
    ) {
        private var pos = 0

        fun isAtEnd(): Boolean = pos >= tokens.size

        private fun peek(): Token? = if (pos < tokens.size) tokens[pos] else null

        private fun consume(): Token = tokens[pos++]

        private fun matchOp(vararg ops: Char): Char? {
            val t = peek()
            if (t is Token.Op && t.symbol in ops) {
                pos++
                return t.symbol
            }
            return null
        }

        fun parseExpression(): Double = parseAddSub()

        private fun parseAddSub(): Double {
            var left = parseMulDiv()
            while (true) {
                val op = matchOp('+', '-') ?: break
                val right = parseMulDiv()
                left = if (op == '+') left + right else left - right
            }
            return left
        }

        private fun parseMulDiv(): Double {
            var left = parseUnary()
            while (true) {
                val op = matchOp('*', '/') ?: break
                val right = parseUnary()
                if (op == '*') {
                    left *= right
                } else {
                    if (right == 0.0) throw CalcException("Divide by 0")
                    left /= right
                }
            }
            return left
        }

        // Unary minus has LOWER precedence than ^ so -2^2 = -4 (standard math convention)
        private fun parseUnary(): Double {
            val op = matchOp('+', '-')
            return if (op == '-') -parseUnary()
            else if (op == '+') parseUnary()
            else parsePower()
        }

        // Right-associative power: 2^3^2 = 2^(3^2) = 512
        private fun parsePower(): Double {
            val base = parsePostfix()
            val op = matchOp('^')
            return if (op != null) {
                val exp = parseUnary()
                val res = base.pow(exp)
                if (res.isNaN()) throw CalcException("Domain error")
                res
            } else {
                base
            }
        }

        private fun parsePostfix(): Double {
            var value = parsePrimary()
            while (true) {
                val op = matchOp('!', '%') ?: break
                value = when (op) {
                    '%' -> value / 100.0
                    '!' -> factorial(value)
                    else -> value
                }
            }
            return value
        }

        private fun parsePrimary(): Double {
            val t = peek() ?: throw CalcException("Incomplete")
            return when (t) {
                is Token.Number -> {
                    consume()
                    t.value
                }
                is Token.Const -> {
                    consume()
                    when (t.name) {
                        "pi" -> PI
                        "e" -> kotlin.math.E
                        "ans" -> lastAns
                        else -> throw CalcException("Unknown const")
                    }
                }
                is Token.LParen -> {
                    consume()
                    val inside = parseExpression()
                    if (peek() !is Token.RParen) throw CalcException("Missing )")
                    consume()
                    inside
                }
                is Token.Func -> {
                    consume()
                    val arg = if (peek() is Token.LParen) {
                        consume()
                        val inside = parseExpression()
                        if (peek() !is Token.RParen) throw CalcException("Missing )")
                        consume()
                        inside
                    } else {
                        parseUnary()
                    }
                    evalFunc(t.name, arg)
                }
                else -> throw CalcException("Syntax error")
            }
        }

        private fun evalFunc(name: String, arg: Double): Double {
            return when (name) {
                "sin" -> cleanTrig(sin(toRad(arg)))
                "cos" -> cleanTrig(cos(toRad(arg)))
                "tan" -> {
                    if (useDegrees && abs((arg % 180.0 + 180.0) % 180.0 - 90.0) < 1e-10) {
                        throw CalcException("Undefined")
                    }
                    cleanTrig(tan(toRad(arg)))
                }
                "asin" -> {
                    if (arg < -1.0 || arg > 1.0) throw CalcException("Domain error")
                    fromRad(asin(arg))
                }
                "acos" -> {
                    if (arg < -1.0 || arg > 1.0) throw CalcException("Domain error")
                    fromRad(acos(arg))
                }
                "atan" -> fromRad(atan(arg))
                "ln" -> {
                    if (arg <= 0.0) throw CalcException("Domain error")
                    ln(arg)
                }
                "log" -> {
                    if (arg <= 0.0) throw CalcException("Domain error")
                    log10(arg)
                }
                "sqrt" -> {
                    if (arg < 0.0) throw CalcException("Imaginary")
                    sqrt(arg)
                }
                "cbrt" -> cbrt(arg)
                "abs" -> abs(arg)
                else -> throw CalcException("Unknown func")
            }
        }

        private fun toRad(x: Double): Double = if (useDegrees) Math.toRadians(x) else x
        private fun fromRad(x: Double): Double = if (useDegrees) Math.toDegrees(x) else x

        private fun cleanTrig(v: Double): Double {
            return when {
                abs(v) < 1e-12 -> 0.0
                abs(v - 1.0) < 1e-12 -> 1.0
                abs(v + 1.0) < 1e-12 -> -1.0
                else -> v
            }
        }

        private fun factorial(x: Double): Double {
            if (x < 0.0 || abs(x - round(x)) > 1e-10) throw CalcException("Domain error")
            val n = round(x).toInt()
            if (n > 170) throw CalcException("Overflow")
            var acc = 1.0
            for (k in 2..n) acc *= k
            return acc
        }
    }
}
