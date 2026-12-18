package com.tomas.lanueva.data.sales

import com.tomas.lanueva.data.catalog.UnitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaleDraftTest {
    private val factura = DraftItem(1, "Hojaldre", UnitType.UNIT, null, 0, 500)
    private val bizcocho = DraftItem(2, "Membrillo", UnitType.GRAM, null, 0, 12_000)

    @Test
    fun `los productos calculan el monto`() {
        val draft = SaleDraft()
            .addUnit(factura).addUnit(factura).addUnit(factura)
            .setQuantity(bizcocho, 250)
        assertEquals(1_500 + 3_000, draft.amount)
        assertFalse(draft.amountTyped)
        assertNull(draft.difference)
    }

    @Test
    fun `el monto escrito manda y se ve la diferencia`() {
        val draft = SaleDraft().addUnit(factura).appendDigits("1").appendDigits("000")
        assertEquals(1_000, draft.amount)
        assertTrue(draft.amountTyped)
        assertEquals(500L, draft.difference)
    }

    @Test
    fun `borrar todos los digitos vuelve al monto de los productos`() {
        val draft = SaleDraft().addUnit(factura).appendDigits("12").backspace().backspace()
        assertFalse(draft.amountTyped)
        assertEquals(500, draft.amount)
    }

    @Test
    fun `ceros sin numero antes no hacen nada`() {
        val draft = SaleDraft().appendDigits("000").appendDigits("0")
        assertNull(draft.typed)
        assertFalse(draft.canPay)
    }

    @Test
    fun `00 y 000 agregan miles`() {
        assertEquals(4_500, SaleDraft().appendDigits("45").appendDigits("00").amount)
        assertEquals(3_000, SaleDraft().appendDigits("3").appendDigits("000").amount)
    }

    @Test
    fun `tope de digitos`() {
        val draft = SaleDraft().appendDigits("999999999").appendDigits("1")
        assertEquals(999_999_999, draft.amount)
    }

    @Test
    fun `restar la ultima unidad saca la linea`() {
        val draft = SaleDraft().addUnit(factura).decrement(1)
        assertTrue(draft.items.isEmpty())
        assertTrue(draft.isEmpty)
    }

    @Test
    fun `gramos redondean al peso`() {
        assertEquals(3_000, lineTotal(UnitType.GRAM, 250, 12_000))
        assertEquals(1_563, lineTotal(UnitType.GRAM, 125, 12_500)) // 1562,5 → 1563
        assertEquals(1_500, lineTotal(UnitType.UNIT, 3, 500))
    }
}
