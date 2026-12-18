package com.tomas.lanueva.data.sales

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class CashStatsTest {
    private val zone = ZoneId.of("America/Argentina/Buenos_Aires")

    private fun sale(hour: Int, amount: Long, method: PaymentMethod, checked: Boolean = false, annulled: Boolean = false) = Sale(
        cashSessionId = 1,
        createdAt = LocalDateTime.of(2026, 12, 18, hour, 0).atZone(zone).toInstant(),
        amount = amount,
        paymentMethod = method,
        itemsTotal = 0,
        amountTyped = true,
        transferChecked = checked,
        annulledAt = if (annulled) Instant.EPOCH else null,
    )

    @Test
    fun `totales por medio de pago y turno sin las anuladas`() {
        val stats = cashStats(
            listOf(
                sale(8, 1_000, PaymentMethod.CASH),
                sale(10, 2_000, PaymentMethod.TRANSFER, checked = true),
                sale(17, 3_000, PaymentMethod.TRANSFER),
                sale(18, 9_999, PaymentMethod.CASH, annulled = true),
            ),
            zone,
        )
        assertEquals(6_000, stats.total)
        assertEquals(1_000, stats.cash)
        assertEquals(5_000, stats.transfer)
        assertEquals(3, stats.salesCount)
        assertEquals(2, stats.transferCount)
        assertEquals(1, stats.transfersChecked)
        assertEquals(3_000, stats.morning)
        assertEquals(3_000, stats.afternoon)
        assertEquals(1, stats.annulledCount)
        assertEquals(2_000, stats.averageTicket)
    }

    @Test
    fun `variacion porcentual`() {
        assertEquals(25.0, percentChange(125, 100)!!, 0.001)
        assertEquals(-50.0, percentChange(50, 100)!!, 0.001)
        assertNull(percentChange(100, null))
        assertNull(percentChange(100, 0))
    }
}
