package com.tomas.lanueva.data.sales

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Hasta esta hora una venta cuenta como turno mañana (el local cierra de 13 a 16:30). */
val AFTERNOON_START: LocalTime = LocalTime.of(15, 0)

data class CashStats(
    val total: Long,
    val cash: Long,
    val transfer: Long,
    val salesCount: Int,
    val transferCount: Int,
    val transfersChecked: Int,
    val morning: Long,
    val afternoon: Long,
    val annulledCount: Int,
) {
    val averageTicket: Long get() = if (salesCount == 0) 0 else total / salesCount
}

/** Estadísticas de una caja. Las ventas anuladas no suman, solo se cuentan aparte. */
fun cashStats(sales: List<Sale>, zone: ZoneId): CashStats {
    val valid = sales.filter { it.annulledAt == null }
    val transfers = valid.filter { it.paymentMethod == PaymentMethod.TRANSFER }
    val (morning, afternoon) = valid.partition { isMorning(it.createdAt, zone) }
    return CashStats(
        total = valid.sumOf { it.amount },
        cash = valid.filter { it.paymentMethod == PaymentMethod.CASH }.sumOf { it.amount },
        transfer = transfers.sumOf { it.amount },
        salesCount = valid.size,
        transferCount = transfers.size,
        transfersChecked = transfers.count { it.transferChecked },
        morning = morning.sumOf { it.amount },
        afternoon = afternoon.sumOf { it.amount },
        annulledCount = sales.size - valid.size,
    )
}

fun isMorning(at: Instant, zone: ZoneId): Boolean = at.atZone(zone).toLocalTime() < AFTERNOON_START

/** Variación porcentual contra otra caja; null si no hay con qué comparar. */
fun percentChange(current: Long, previous: Long?): Double? {
    if (previous == null || previous == 0L) return null
    return (current - previous) * 100.0 / previous
}
