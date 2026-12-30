package com.tomas.lanueva.data.sales

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation
import com.tomas.lanueva.data.catalog.Product
import com.tomas.lanueva.data.catalog.ProductType
import com.tomas.lanueva.data.catalog.UnitType
import java.time.Instant
import java.time.LocalDate

enum class PaymentMethod { CASH, TRANSFER }

/**
 * Una caja por día: se abre a la mañana y se cierra a la noche. El corte del mediodía no se
 * registra aparte: el turno sale de la hora de cada venta.
 */
@Entity(tableName = "cash_sessions", indices = [Index("date")])
data class CashSession(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: LocalDate,
    val openedAt: Instant,
    /** null mientras la caja está abierta. */
    val closedAt: Instant? = null,
)

@Entity(
    tableName = "sales",
    foreignKeys = [
        ForeignKey(
            entity = CashSession::class,
            parentColumns = ["id"],
            childColumns = ["cashSessionId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("cashSessionId"), Index("createdAt")],
)
data class Sale(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val cashSessionId: Long,
    val createdAt: Instant,
    /** Lo que realmente se cobró, en pesos. */
    val amount: Long,
    val paymentMethod: PaymentMethod,
    /** Suma de las líneas de productos (0 si la venta no tiene detalle). */
    val itemsTotal: Long,
    /** true si el monto se escribió a mano; false si salió de los productos. */
    val amountTyped: Boolean,
    /** Tilde del control de transferencias al final del día. */
    val transferChecked: Boolean = false,
    /** Última corrección de monto o medio de pago (null si nunca se corrigió). */
    val editedAt: Instant? = null,
    /** Las ventas anuladas no se borran: quedan marcadas y no suman. */
    val annulledAt: Instant? = null,
)

/**
 * Una línea de la venta. Copia los nombres y el precio del momento: si después cambian, la venta
 * vieja no se modifica.
 */
@Entity(
    tableName = "sale_items",
    foreignKeys = [
        ForeignKey(
            entity = Sale::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.SET_NULL,
        ),
        ForeignKey(
            entity = ProductType::class,
            parentColumns = ["id"],
            childColumns = ["typeId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("saleId"), Index("productId"), Index("typeId")],
)
data class SaleItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val productId: Long?,
    val productName: String,
    /** Tipo vendido (ej. Tortas negras), o null si no se eligió. */
    val typeId: Long?,
    val typeName: String?,
    val unitType: UnitType,
    /** Unidades para UNIT, gramos para GRAM. */
    val quantity: Long,
    /** Precio por unidad o por kilo vigente al momento de la venta. */
    val unitPrice: Long,
    val lineTotal: Long,
)

data class SaleWithItems(
    @Embedded val sale: Sale,
    @Relation(parentColumn = "id", entityColumn = "saleId")
    val items: List<SaleItem>,
)
