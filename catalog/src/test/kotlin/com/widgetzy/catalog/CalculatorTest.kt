package com.widgetzy.catalog

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorTest {
    private fun type(vararg keys: String) = keys.fold(CalcState(), Calculator::press)
    private fun sum(text: String) = type(*text.map { it.toString() }.toTypedArray(), "=").input

    @Test fun precedence() = assertEquals("14", sum("2+3×4"))
    @Test fun decimalsAreExact() = assertEquals("0.3", sum("0.1+0.2"))
    @Test fun thirds() = assertEquals("0.333333333333", sum("1÷3"))
    @Test fun thirdsRoundTrip() = assertEquals("1", sum("1÷3×3"))
    @Test fun percentOfLeftSide() = assertEquals("220", sum("200+10%"))
    @Test fun plainPercent() = assertEquals("20", sum("200×10%"))
    @Test fun negatives() = assertEquals("−6", sum("2×−3"))
    @Test fun squareRootAndPower() = assertEquals("13", sum("√9²+4"))
    @Test fun rootTwo() = assertEquals("1.41421356237", sum("√2"))
    @Test fun trailingOperatorIsIgnored() = assertEquals("5", sum("5+"))
    @Test fun bigNumbersCarryOn() {
        val big = type(*"999999999999×999999999999".map { it.toString() }.toTypedArray(), "=")
        assertTrue(big.input, 'E' in big.input)
        assertTrue(Calculator.press(Calculator.press(Calculator.press(big, "÷"), "2"), "=").solved)
    }

    @Test fun divideByZero() {
        val state = type("1", "÷", "0", "=")
        assertTrue(state.error)
        assertEquals("7", Calculator.press(state, "7").input)
    }

    @Test fun bracketsKey() = assertEquals("14", type("2", "()", "3", "+", "4", "()", "=").input)
    @Test fun operatorReplaces() = assertEquals("2×", type("2", "+", "×").input)
    @Test fun oneDecimalPoint() = assertEquals("0.5", type(".", "5", ".").input)
    @Test fun resultCarriesOn() = assertEquals("10", type("2", "+", "3", "=", "×", "2", "=").input)
    @Test fun digitStartsAfresh() = assertEquals("7", type("2", "+", "3", "=", "7").input)
    @Test fun preview() = assertEquals("5", Calculator.preview(type("2", "+", "3")))
}
