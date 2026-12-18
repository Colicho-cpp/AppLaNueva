package com.tomas.lanueva.data.sales

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.Instant
import java.time.LocalDate

@Dao
abstract class SalesDao {
    @Query("SELECT * FROM cash_sessions WHERE closedAt IS NULL ORDER BY openedAt DESC LIMIT 1")
    abstract fun observeOpenSession(): Flow<CashSession?>

    @Query("SELECT * FROM cash_sessions WHERE closedAt IS NULL ORDER BY openedAt DESC LIMIT 1")
    abstract suspend fun getOpenSession(): CashSession?

    @Query("SELECT * FROM cash_sessions WHERE id = :id")
    abstract suspend fun getSession(id: Long): CashSession?

    @Query("SELECT * FROM cash_sessions WHERE date = :date ORDER BY openedAt DESC LIMIT 1")
    abstract suspend fun getSessionByDate(date: LocalDate): CashSession?

    @Query("SELECT * FROM cash_sessions WHERE date < :date ORDER BY date DESC, openedAt DESC LIMIT 1")
    abstract suspend fun getLastSessionBefore(date: LocalDate): CashSession?

    @Query("SELECT * FROM cash_sessions ORDER BY date DESC, openedAt DESC")
    abstract fun observeSessions(): Flow<List<CashSession>>

    @Insert
    abstract suspend fun insertSession(session: CashSession): Long

    @Update
    abstract suspend fun updateSession(session: CashSession)

    @Transaction
    @Query("SELECT * FROM sales WHERE cashSessionId = :sessionId ORDER BY createdAt DESC")
    abstract fun observeSales(sessionId: Long): Flow<List<SaleWithItems>>

    @Transaction
    @Query("SELECT * FROM sales WHERE cashSessionId = :sessionId ORDER BY createdAt DESC")
    abstract suspend fun getSales(sessionId: Long): List<SaleWithItems>

    /** Totales de varias cajas a la vez, para el historial (sin las anuladas). */
    @Query(
        "SELECT cashSessionId, SUM(amount) AS total, COUNT(*) AS count FROM sales " +
            "WHERE annulledAt IS NULL GROUP BY cashSessionId",
    )
    abstract fun observeSessionTotals(): Flow<List<SessionTotal>>

    @Insert
    protected abstract suspend fun insertSaleRow(sale: Sale): Long

    @Insert
    protected abstract suspend fun insertItems(items: List<SaleItem>)

    @Transaction
    open suspend fun insertSale(sale: Sale, items: List<SaleItem>): Long {
        val id = insertSaleRow(sale)
        insertItems(items.map { it.copy(saleId = id) })
        return id
    }

    /** Solo para "Deshacer" justo después de guardar: las líneas se borran en cascada. */
    @Query("DELETE FROM sales WHERE id = :id")
    abstract suspend fun deleteSale(id: Long)

    @Query("UPDATE sales SET amount = :amount, paymentMethod = :method, editedAt = :now WHERE id = :id")
    abstract suspend fun correctSale(id: Long, amount: Long, method: PaymentMethod, now: Instant)

    @Query("UPDATE sales SET annulledAt = :now WHERE id = :id")
    abstract suspend fun annulSale(id: Long, now: Instant)

    @Query("UPDATE sales SET annulledAt = NULL WHERE id = :id")
    abstract suspend fun restoreSale(id: Long)

    @Query("UPDATE sales SET transferChecked = :checked WHERE id = :id")
    abstract suspend fun setTransferChecked(id: Long, checked: Boolean)
}

data class SessionTotal(val cashSessionId: Long, val total: Long, val count: Int)
