package com.tomas.lanueva.data.sales

import com.tomas.lanueva.data.catalog.UnitType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SaleDraftTest {
    private val factura = DraftItem(1, "Facturas", UnitType.UNIT, null, 0, 500)
    private val bizcocho = DraftItem(2, "Bizcochos", UnitType.GRAM, null, 0, 12_000)

    @Test
    fun `los productos calculan el monto`() {
        val draft = SaleDraft()
            .add(factura, 1).add(factura, 1).add(factura, 1)
            .setQuantity(bizcocho, 250)
        assertEquals(1_500 + 3_000, draft.amount)
        assertFalse(draft.amountTyped)
        assertNull(draft.difference)
    }

    @Test
    fun `el monto escrito manda y se ve la diferencia`() {
        val draft = SaleDraft().add(factura, 1).appendDigits("1").appendDigits("000")
        assertEquals(1_000, draft.amount)
        assertTrue(draft.amountTyped)
        assertEquals(500L, draft.difference)
    }

    @Test
    fun `borrar todos los digitos vuelve al monto de los productos`() {
        val draft = SaleDraft().add(factura, 1).appendDigits("12").backspace().backspace()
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
        val draft = SaleDraft().add(factura, 1).add(factura, -1)
        assertTrue(draft.items.isEmpty())
        assertTrue(draft.isEmpty)
    }

    @Test
    fun `elegir el tipo despues de la cantidad no cambia el monto`() {
        val three = SaleDraft().add(factura, 3)
        val draft = three.changeType(three.untypedLine(1)!!, 10, "Tortas negras")
        assertEquals(1, draft.items.size)
        assertEquals("Tortas negras", draft.items.single().typeName)
        assertEquals(3, draft.quantityOfType(10))
        assertNull(draft.untypedLine(1))
        assertEquals(three.amount, draft.amount)
    }

    @Test
    fun `mezcla de tipos del mismo producto`() {
        val tortas = factura.copy(typeId = 10, typeName = "Tortas negras")
        val draft = SaleDraft().add(tortas, 2).add(factura, 1)
        assertEquals(2, draft.items.size)
        assertEquals(3, draft.quantityOfProduct(1))
        assertEquals(1_500, draft.amount)
        // Al ponerle el mismo tipo a la que faltaba, se juntan en una línea.
        val merged = draft.changeType(factura, 10, "Tortas negras")
        assertEquals(3, merged.items.single().quantity)
    }

    @Test
    fun `sacar el tipo vuelve la linea a sin tipo`() {
        val tortas = factura.copy(typeId = 10, typeName = "Tortas negras")
        val draft = SaleDraft().add(tortas, 2).changeType(tortas, null, null)
        assertEquals(2L, draft.untypedLine(1)?.quantity)
        assertEquals(0, draft.quantityOfType(10))
    }

    @Test
    fun `gramos redondean al peso`() {
        assertEquals(3_000, lineTotal(UnitType.GRAM, 250, 12_000))
        assertEquals(1_563, lineTotal(UnitType.GRAM, 125, 12_500)) // 1562,5 → 1563
        assertEquals(1_500, lineTotal(UnitType.UNIT, 3, 500))
    }
}
