package com.tomas.lanueva.util

import org.junit.Assert.assertEquals
import org.junit.Test

class FormatTest {
    @Test
    fun pesos() {
        assertEquals("$ 4.500", formatPesos(4_500))
        assertEquals("$ 0", formatPesos(0))
        assertEquals("$ 1.234.567", formatPesos(1_234_567))
        assertEquals("- $ 300", formatPesos(-300))
    }

    @Test
    fun gramos() {
        assertEquals("250 g", formatGrams(250))
        assertEquals("1 kg", formatGrams(1_000))
        assertEquals("1,25 kg", formatGrams(1_250))
    }

    @Test
    fun porcentaje() {
        assertEquals("+12,5 %", formatPercent(12.5))
        assertEquals("-3 %", formatPercent(-3.0))
    }
}
