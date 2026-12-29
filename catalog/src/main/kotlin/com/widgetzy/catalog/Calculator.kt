package com.widgetzy.catalog

import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode
import kotlinx.serialization.Serializable

/** [input] is what is being typed; [last] is the sum that produced it, shown small above. */
@Serializable
data class CalcState(val input: String = "", val last: String = "", val solved: Boolean = false, val error: Boolean = false)

object Calculator {
    private val context = MathContext(20, RoundingMode.HALF_UP)
    private val PI = BigDecimal("3.1415926535897932385")
    private const val OPERATORS = "+−×÷"
    private const val MAX_LENGTH = 60

    fun press(state: CalcState, key: String): CalcState = when (key) {
        "C" -> CalcState()

        "⌫" -> if (state.solved || state.error) CalcState() else state.copy(input = state.input.dropLast(1))

        "=" -> solve(state)

        else -> {
            // After a result, an operator carries on from it and anything else starts afresh.
            val continues = key in listOf("+", "−", "×", "÷", "%", "²")
            val base = if (state.error || (state.solved && !continues)) "" else state.input
            val next = append(base, key)
            if (next.length > MAX_LENGTH) state else CalcState(next, if (state.solved) state.last else "")
        }
    }

    private fun append(text: String, key: String): String {
        val last = text.lastOrNull()
        val open = last == null || last in OPERATORS || last == '(' || last == '√'
        return when (key) {
            "+", "×", "÷" -> when {
                last == null || last == '(' || last == '√' -> text
                last in OPERATORS -> text.trimEnd { it in OPERATORS } + key
                else -> text + key
            }

            "−" -> if (last == '−' || last == '+') text.dropLast(1) + key else text + key

            "." -> {
                val number = text.takeLastWhile { it.isDigit() || it == '.' }
                if ('.' in number) text else if (number.isEmpty()) text + "0." else "$text."
            }

            "()" -> if (open || text.count { it == '(' } == text.count { it == ')' }) "$text(" else "$text)"

            "%", "²" -> if (open) text else text + key

            else -> text + key
        }
    }

    private fun solve(state: CalcState): CalcState {
        val sum = state.input.trimEnd { it in OPERATORS || it == '(' || it == '√' }
        if (state.solved || state.error || sum.isEmpty()) return state
        return try {
            CalcState(format(Parser(sum).parse()), sum, solved = true)
        } catch (_: ArithmeticException) {
            CalcState("Can't divide by zero", sum, error = true)
        } catch (_: IllegalArgumentException) {
            CalcState("Not a valid sum", sum, error = true)
        }
    }

    /** The answer so far, or null while there is nothing to work out yet. */
    fun preview(state: CalcState): String? {
        if (state.solved || state.error || state.input.none { it in "$OPERATORS%²√" }) return null
        val sum = state.input.trimEnd { it in OPERATORS || it == '(' || it == '√' }
        return runCatching { format(Parser(sum).parse()) }.getOrNull()
    }

    private fun format(value: BigDecimal): String {
        val rounded = value.round(MathContext(12, RoundingMode.HALF_UP)).stripTrailingZeros()
        if (rounded.signum() == 0) return "0"
        val digits = rounded.precision() - rounded.scale()
        val text = if (digits > 15 || digits < -8) rounded.toString() else rounded.toPlainString()
        return text.replace('-', '−')
    }

    /** Usual precedence, unary minus, postfix percent and square, and implied multiplication as in 2(3). */
    private class Parser(private val text: String) {
        private var at = 0

        fun parse(): BigDecimal {
            val value = sum()
            require(at == text.length)
            return value
        }

        private fun take(char: Char) = (text.getOrNull(at) == char).also { if (it) at++ }

        private fun sum(): BigDecimal {
            var value = product()
            while (true) {
                val sign = text.getOrNull(at)
                if (sign != '+' && sign != '−') return value
                at++
                val start = at
                val right = product()
                // As on a pocket calculator, 200 + 10% adds a tenth of 200.
                val term = text.substring(start, at)
                val relative = term.endsWith('%') && term.dropLast(1).all { it.isDigit() || it == '.' }
                val change = if (relative) value.multiply(right, context) else right
                value = if (sign == '+') value.add(change, context) else value.subtract(change, context)
            }
        }

        private fun product(): BigDecimal {
            var value = signed()
            while (true) {
                value = when {
                    take('×') -> value.multiply(signed(), context)
                    take('÷') -> value.divide(signed(), context)
                    text.getOrNull(at)?.let { it == '(' || it == '√' || it == 'π' || it.isDigit() } == true ->
                        value.multiply(signed(), context)
                    else -> return value
                }
            }
        }

        private fun signed(): BigDecimal = if (take('−')) signed().negate() else postfix()

        private fun postfix(): BigDecimal {
            var value = atom()
            while (true) {
                value = when {
                    take('%') -> value.divide(BigDecimal(100), context)
                    take('²') -> value.multiply(value, context)
                    else -> return value
                }
            }
        }

        private fun atom(): BigDecimal {
            if (take('√')) {
                val value = postfix()
                require(value.signum() >= 0)
                return sqrt(value)
            }
            if (take('π')) return PI
            if (take('(')) {
                val value = sum()
                // A bracket left open at the end is closed for you.
                require(take(')') || at == text.length)
                return value
            }
            val start = at
            while (text.getOrNull(at)?.let { it.isDigit() || it == '.' } == true) at++
            // Results in scientific notation can be carried on from.
            if (at > start && text.getOrNull(at) == 'E') {
                at++
                if (text.getOrNull(at) == '+' || text.getOrNull(at) == '−') at++
                while (text.getOrNull(at)?.isDigit() == true) at++
            }
            return text.substring(start, at).replace('−', '-').toBigDecimalOrNull() ?: throw IllegalArgumentException()
        }

        /** Newton's method: BigDecimal.sqrt is missing before Android 13. */
        private fun sqrt(value: BigDecimal): BigDecimal {
            if (value.signum() == 0) return value
            var guess = BigDecimal(kotlin.math.sqrt(value.toDouble()))
            repeat(4) { guess = guess.add(value.divide(guess, context), context).divide(BigDecimal(2), context) }
            return guess
        }
    }
}
