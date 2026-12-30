package com.tomas.lanueva.data.catalog

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.Instant

// El precio vigente es la fila de historial más nueva de cada producto.
private const val PRODUCT_WITH_PRICE =
    "SELECT p.*, " +
        "(SELECT pp.price FROM product_prices pp WHERE pp.productId = p.id " +
        "ORDER BY pp.validFrom DESC, pp.id DESC LIMIT 1) AS currentPrice, " +
        "(SELECT COUNT(*) FROM product_types t WHERE t.productId = p.id AND t.archived = 0) AS typeCount " +
        "FROM products p "

@Dao
abstract class CatalogDao {
    @Query("$PRODUCT_WITH_PRICE WHERE p.archived = 0 ORDER BY p.name COLLATE NOCASE")
    abstract fun observeProducts(): Flow<List<ProductWithPrice>>

    @Query("$PRODUCT_WITH_PRICE WHERE p.id = :id")
    abstract suspend fun getProduct(id: Long): ProductWithPrice?

    @Query("SELECT * FROM product_types WHERE productId = :productId AND archived = 0 ORDER BY name COLLATE NOCASE")
    abstract fun observeTypes(productId: Long): Flow<List<ProductType>>

    @Query("SELECT * FROM product_prices WHERE productId = :productId ORDER BY validFrom DESC, id DESC")
    abstract fun observePriceHistory(productId: Long): Flow<List<ProductPrice>>

    @Insert
    abstract suspend fun insertType(type: ProductType): Long

    @Update
    abstract suspend fun updateType(type: ProductType)

    @Query("UPDATE product_types SET archived = 1 WHERE id = :typeId")
    abstract suspend fun archiveType(typeId: Long)

    // Alcanza con ocultar el producto: sus tipos solo se ven a través de él.
    @Query("UPDATE products SET archived = 1 WHERE id = :productId")
    abstract suspend fun archiveProduct(productId: Long)

    @Insert
    protected abstract suspend fun insertProduct(product: Product): Long

    @Update
    protected abstract suspend fun updateProduct(product: Product)

    @Insert
    protected abstract suspend fun insertPrice(price: ProductPrice)

    @Query("SELECT price FROM product_prices WHERE productId = :productId ORDER BY validFrom DESC, id DESC LIMIT 1")
    protected abstract suspend fun currentPrice(productId: Long): Long?

    /** Crea o actualiza el producto y suma una fila al historial solo si el precio cambió. */
    @Transaction
    open suspend fun saveProduct(product: Product, price: Long, now: Instant): Long {
        val id = if (product.id == 0L) insertProduct(product) else product.id.also { updateProduct(product) }
        if (currentPrice(id) != price) insertPrice(ProductPrice(productId = id, price = price, validFrom = now))
        return id
    }
}
