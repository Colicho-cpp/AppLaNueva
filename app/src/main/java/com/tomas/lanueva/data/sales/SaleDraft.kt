package com.tomas.lanueva.data.sales

import com.tomas.lanueva.data.catalog.UnitType

/** Importe de una línea: unidades × precio, o gramos × precio por kilo redondeado al peso. */
fun lineTotal(unitType: UnitType, quantity: Long, unitPrice: Long): Long = when (unitType) {
    UnitType.UNIT -> quantity * unitPrice
    UnitType.GRAM -> (quantity * unitPrice + 500) / 1000
}

data class DraftItem(
    val productId: Long,
    val name: String,
    val unitType: UnitType,
    val photo: String?,
    /** Unidades o gramos. */
    val quantity: Long,
    val unitPrice: Long,
) {
    val total: Long get() = lineTotal(unitType, quantity, unitPrice)
}

/**
 * La venta que se está armando en pantalla.
 *
 * Los productos calculan el monto, nunca al revés. Mientras no se toque el teclado el monto es la
 * suma de los productos; apenas se escribe un número, manda lo escrito (es lo que se cobró) y la
 * diferencia con los productos queda a la vista.
 */
data class SaleDraft(
    /** Dígitos escritos en el teclado, o null si el monto sale de los productos. */
    val typed: String? = null,
    val items: List<DraftItem> = emptyList(),
) {
    val itemsTotal: Long get() = items.sumOf { it.total }
    val amountTyped: Boolean get() = typed != null
    val amount: Long get() = typed?.toLongOrNull() ?: itemsTotal
    val canPay: Boolean get() = amount > 0
    val isEmpty: Boolean get() = typed == null && items.isEmpty()

    /** Diferencia entre lo cobrado y los productos, solo si se escribió el monto y hay productos. */
    val difference: Long? get() = if (amountTyped && items.isNotEmpty()) amount - itemsTotal else null

    fun appendDigits(digits: String): SaleDraft {
        // Sin ceros a la izquierda: tocar 0, 00 o 000 sin un número antes no hace nada.
        val next = (typed.orEmpty() + digits).trimStart('0')
        if (next.isEmpty() || next.length > MAX_DIGITS) return this
        return copy(typed = next)
    }

    /** Borra el último dígito; si no queda nada, el monto vuelve a salir de los productos. */
    fun backspace(): SaleDraft = copy(typed = typed?.dropLast(1)?.ifEmpty { null })

    fun clearTyped(): SaleDraft = copy(typed = null)

    /** Suma una unidad, o agrega la línea si el producto no estaba. */
    fun addUnit(item: DraftItem): SaleDraft {
        val existing = items.indexOfFirst { it.productId == item.productId }
        if (existing < 0) return copy(items = items + item.copy(quantity = 1))
        return copy(items = items.mapIndexed { i, it -> if (i == existing) it.copy(quantity = it.quantity + 1) else it })
    }

    /** Fija la cantidad de una línea (gramos o unidades); 0 o menos la saca. */
    fun setQuantity(item: DraftItem, quantity: Long): SaleDraft {
        if (quantity <= 0) return remove(item.productId)
        val existing = items.indexOfFirst { it.productId == item.productId }
        if (existing < 0) return copy(items = items + item.copy(quantity = quantity))
        return copy(items = items.mapIndexed { i, it -> if (i == existing) it.copy(quantity = quantity) else it })
    }

    fun decrement(productId: Long): SaleDraft {
        val item = items.find { it.productId == productId } ?: return this
        return setQuantity(item, item.quantity - 1)
    }

    fun remove(productId: Long): SaleDraft = copy(items = items.filterNot { it.productId == productId })

    fun quantityOf(productId: Long): Long = items.find { it.productId == productId }?.quantity ?: 0

    companion object {
        const val MAX_DIGITS = 9
    }
}
