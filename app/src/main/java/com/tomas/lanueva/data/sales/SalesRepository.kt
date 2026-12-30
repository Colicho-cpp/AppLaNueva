package com.tomas.lanueva.data.sales

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import javax.inject.Inject

/** Cierre de una caja con sus comparaciones. */
data class CashSummary(
    val session: CashSession,
    val stats: CashStats,
    /** La caja anterior (normalmente el día hábil anterior). */
    val previous: CashSession?,
    val previousTotal: Long?,
    /** La caja del mismo día de la semana anterior. */
    val lastWeekTotal: Long?,
)

data class SessionRow(val session: CashSession, val total: Long, val count: Int)

interface SalesRepository {
    fun observeOpenSession(): Flow<CashSession?>
    fun observeSales(sessionId: Long): Flow<List<SaleWithItems>>
    fun observeSessionRows(): Flow<List<SessionRow>>

    /**
     * Abre la caja de hoy. Si ya hay una abierta la devuelve; si la de hoy se había cerrado,
     * la reabre (una sola caja por día).
     */
    suspend fun openCash(): CashSession
    suspend fun closeCash(sessionId: Long)
    suspend fun saveSale(sessionId: Long, draft: SaleDraft, method: PaymentMethod): Long
    suspend fun undoSale(saleId: Long)
    suspend fun correctSale(saleId: Long, amount: Long, method: PaymentMethod)
    suspend fun annulSale(saleId: Long)
    suspend fun restoreSale(saleId: Long)
    suspend fun setTransferChecked(saleId: Long, checked: Boolean)
    suspend fun summary(sessionId: Long): CashSummary?
}

class RoomSalesRepository @Inject constructor(
    private val dao: SalesDao,
    private val clock: Clock,
) : SalesRepository {
    override fun observeOpenSession() = dao.observeOpenSession()
    override fun observeSales(sessionId: Long) = dao.observeSales(sessionId)

    override fun observeSessionRows(): Flow<List<SessionRow>> =
        combine(dao.observeSessions(), dao.observeSessionTotals()) { sessions, totals ->
            val bySession = totals.associateBy { it.cashSessionId }
            sessions.map { SessionRow(it, bySession[it.id]?.total ?: 0, bySession[it.id]?.count ?: 0) }
        }

    override suspend fun openCash(): CashSession {
        dao.getOpenSession()?.let { return it }
        val today = today()
        val todays = dao.getSessionByDate(today)
        if (todays != null) {
            val reopened = todays.copy(closedAt = null)
            dao.updateSession(reopened)
            return reopened
        }
        val session = CashSession(date = today, openedAt = now())
        return session.copy(id = dao.insertSession(session))
    }

    override suspend fun closeCash(sessionId: Long) {
        val session = dao.getSession(sessionId) ?: return
        dao.updateSession(session.copy(closedAt = now()))
    }

    override suspend fun saveSale(sessionId: Long, draft: SaleDraft, method: PaymentMethod): Long {
        val sale = Sale(
            cashSessionId = sessionId,
            createdAt = now(),
            amount = draft.amount,
            paymentMethod = method,
            itemsTotal = draft.itemsTotal,
            amountTyped = draft.amountTyped,
        )
        val items = draft.items.map {
            SaleItem(
                saleId = 0,
                productId = it.productId,
                productName = it.name,
                typeId = it.typeId,
                typeName = it.typeName,
                unitType = it.unitType,
                quantity = it.quantity,
                unitPrice = it.unitPrice,
                lineTotal = it.total,
            )
        }
        return dao.insertSale(sale, items)
    }

    override suspend fun undoSale(saleId: Long) = dao.deleteSale(saleId)
    override suspend fun correctSale(saleId: Long, amount: Long, method: PaymentMethod) =
        dao.correctSale(saleId, amount, method, now())
    override suspend fun annulSale(saleId: Long) = dao.annulSale(saleId, now())
    override suspend fun restoreSale(saleId: Long) = dao.restoreSale(saleId)
    override suspend fun setTransferChecked(saleId: Long, checked: Boolean) =
        dao.setTransferChecked(saleId, checked)

    override suspend fun summary(sessionId: Long): CashSummary? {
        val session = dao.getSession(sessionId) ?: return null
        val stats = cashStats(dao.getSales(sessionId).map { it.sale }, clock.zone)
        val previous = dao.getLastSessionBefore(session.date)
        val lastWeek = dao.getSessionByDate(session.date.minusWeeks(1))
        return CashSummary(
            session = session,
            stats = stats,
            previous = previous,
            previousTotal = previous?.let { totalOf(it.id) },
            lastWeekTotal = lastWeek?.let { totalOf(it.id) },
        )
    }

    private suspend fun totalOf(sessionId: Long): Long =
        cashStats(dao.getSales(sessionId).map { it.sale }, clock.zone).total

    private fun now(): Instant = clock.instant()
    private fun today(): LocalDate = LocalDate.now(clock)
}
