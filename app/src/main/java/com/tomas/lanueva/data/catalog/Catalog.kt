package com.tomas.lanueva.data.catalog

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

/** Cómo se vende un producto: por unidad (facturas) o por peso (bizcochos). */
enum class UnitType { UNIT, GRAM }

/**
 * Lo que se cobra: Facturas, Bizcochos. Tiene el precio y la forma de venta, que valen para todos
 * sus tipos.
 */
@Entity(tableName = "products")
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val unitType: UnitType,
    /** Nombre del archivo en filesDir/photos, o null si no tiene foto. */
    val photo: String? = null,
    val createdAt: Instant,
    /**
     * Los productos y tipos no se borran: se archivan, así las ventas viejas y el historial de
     * precios siguen apuntando a algo.
     */
    val archived: Boolean = false,
)

/** Variante de un producto (Tortas negras, Membrillo). Sirve para saber qué se vendió; no tiene precio. */
@Entity(
    tableName = "product_types",
    foreignKeys = [
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("productId")],
)
data class ProductType(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val name: String,
    val photo: String? = null,
    val createdAt: Instant,
    val archived: Boolean = false,
)

/**
 * Historial de precios: cada cambio agrega una fila. El precio vigente es el de `validFrom` más
 * reciente. Por unidad para UNIT y por kilo para GRAM, en pesos enteros.
 */
@Entity(
    tableName = "product_prices",
    foreignKeys = [
        ForeignKey(
            entity = Product::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("productId")],
)
data class ProductPrice(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val price: Long,
    val validFrom: Instant,
)

/** Producto con su precio vigente (null si nunca se le cargó uno) y cuántos tipos tiene. */
data class ProductWithPrice(
    @Embedded val product: Product,
    val currentPrice: Long?,
    val typeCount: Int,
)
