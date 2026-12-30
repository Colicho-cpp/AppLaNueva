package com.tomas.lanueva.data.sales

import com.tomas.lanueva.data.catalog.UnitType

/** Importe de una línea: unidades × precio, o gramos × precio por kilo redondeado al peso. */
fun lineTotal(unitType: UnitType, quantity: Long, unitPrice: Long): Long = when (unitType) {
    UnitType.UNIT -> quantity * unitPrice
    UnitType.GRAM -> (quantity * unitPrice + 500) / 1000
}

/** Una línea por producto y tipo; `typeId` null es "sin tipo elegido". */
data class DraftItem(
    val productId: Long,
    val name: String,
    val unitType: UnitType,
    val photo: String?,
    /** Unidades o gramos. */
    val quantity: Long,
    val unitPrice: Long,
    val typeId: Long? = null,
    val typeName: String? = null,
) {
    val total: Long get() = lineTotal(unitType, quantity, unitPrice)

    fun sameLine(other: DraftItem) = productId == other.productId && typeId == other.typeId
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

    /** Fija la cantidad de la línea (la crea si no estaba); 0 o menos la saca. */
    fun setQuantity(line: DraftItem, quantity: Long): SaleDraft = when {
        quantity <= 0 -> remove(line)
        items.none { it.sameLine(line) } -> copy(items = items + line.copy(quantity = quantity))
        else -> copy(items = items.map { if (it.sameLine(line)) it.copy(quantity = quantity) else it })
    }

    /** Suma (o resta) a la línea del mismo producto y tipo. */
    fun add(line: DraftItem, quantity: Long): SaleDraft = setQuantity(line, quantityOf(line) + quantity)

    fun remove(line: DraftItem): SaleDraft = copy(items = items.filterNot { it.sameLine(line) })

    fun quantityOf(line: DraftItem): Long = items.find { it.sameLine(line) }?.quantity ?: 0

    /** Total de un producto, sumando todos sus tipos. */
    fun quantityOfProduct(productId: Long): Long = items.filter { it.productId == productId }.sumOf { it.quantity }

    fun quantityOfType(typeId: Long): Long = items.filter { it.typeId == typeId }.sumOf { it.quantity }

    fun untypedLine(productId: Long): DraftItem? = items.find { it.productId == productId && it.typeId == null }

    /**
     * Le pone (o le saca, con null) el tipo a una línea. Si ya había otra línea con ese tipo se
     * juntan, así "3 facturas" + "2 tortas negras" termina en una sola línea de 5.
     */
    fun changeType(line: DraftItem, typeId: Long?, typeName: String?): SaleDraft {
        val current = items.find { it.sameLine(line) } ?: return this
        val target = current.copy(typeId = typeId, typeName = typeName)
        if (target.sameLine(current)) return this
        if (items.any { it.sameLine(target) }) return remove(current).add(target, current.quantity)
        return copy(items = items.map { if (it.sameLine(current)) target else it })
    }

    companion object {
        const val MAX_DIGITS = 9
    }
}
