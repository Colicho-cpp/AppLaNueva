package com.tomas.lanueva.data.catalog

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.Instant

/** Cómo se vende un producto: por unidad (facturas) o por peso (bizcochos). */
enum class UnitType { UNIT, GRAM }

/** Una "carpeta" de productos, ej. Facturas o Bizcochos. */
@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    /** Nombre del archivo en filesDir/photos, o null si no tiene foto. */
    val photo: String? = null,
    val createdAt: Instant,
    /**
     * Las categorías y productos no se borran: se archivan, así las ventas viejas y el
     * historial de precios siguen apuntando a algo.
     */
    val archived: Boolean = false,
)

@Entity(
    tableName = "products",
    foreignKeys = [
        ForeignKey(
            entity = Category::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.RESTRICT,
        ),
    ],
    indices = [Index("categoryId")],
)
data class Product(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val name: String,
    val unitType: UnitType,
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

/** Producto con su precio vigente (null si nunca se le cargó uno). */
data class ProductWithPrice(
    @Embedded val product: Product,
    @ColumnInfo(name = "currentPrice") val currentPrice: Long?,
)
