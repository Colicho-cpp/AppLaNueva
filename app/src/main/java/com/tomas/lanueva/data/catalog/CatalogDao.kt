package com.tomas.lanueva.data.catalog

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow
import java.time.Instant

// Subconsulta del precio vigente: la fila de historial más nueva de cada producto.
private const val CURRENT_PRICE =
    "(SELECT pp.price FROM product_prices pp WHERE pp.productId = p.id " +
        "ORDER BY pp.validFrom DESC, pp.id DESC LIMIT 1)"

@Dao
abstract class CatalogDao {
    @Query("SELECT * FROM categories WHERE archived = 0 ORDER BY name COLLATE NOCASE")
    abstract fun observeCategories(): Flow<List<Category>>

    @Query("SELECT * FROM categories WHERE id = :id")
    abstract suspend fun getCategory(id: Long): Category?

    @Insert
    abstract suspend fun insertCategory(category: Category): Long

    @Update
    abstract suspend fun updateCategory(category: Category)

    @Query(
        "SELECT p.*, $CURRENT_PRICE AS currentPrice FROM products p " +
            "WHERE p.categoryId = :categoryId AND p.archived = 0 ORDER BY p.name COLLATE NOCASE",
    )
    abstract fun observeProducts(categoryId: Long): Flow<List<ProductWithPrice>>

    @Query("SELECT p.*, $CURRENT_PRICE AS currentPrice FROM products p WHERE p.id = :id")
    abstract suspend fun getProduct(id: Long): ProductWithPrice?

    @Query("SELECT * FROM product_prices WHERE productId = :productId ORDER BY validFrom DESC, id DESC")
    abstract fun observePriceHistory(productId: Long): Flow<List<ProductPrice>>

    @Insert
    protected abstract suspend fun insertProduct(product: Product): Long

    @Update
    protected abstract suspend fun updateProduct(product: Product)

    @Insert
    protected abstract suspend fun insertPrice(price: ProductPrice)

    @Query("SELECT price FROM product_prices WHERE productId = :productId ORDER BY validFrom DESC, id DESC LIMIT 1")
    protected abstract suspend fun currentPrice(productId: Long): Long?

    @Query("UPDATE products SET archived = 1 WHERE id = :productId")
    abstract suspend fun archiveProduct(productId: Long)

    @Query("UPDATE products SET archived = 1 WHERE categoryId = :categoryId")
    protected abstract suspend fun archiveProductsOf(categoryId: Long)

    @Query("UPDATE categories SET archived = 1 WHERE id = :categoryId")
    protected abstract suspend fun archiveCategoryRow(categoryId: Long)

    /** Crea o actualiza el producto y suma una fila al historial solo si el precio cambió. */
    @Transaction
    open suspend fun saveProduct(product: Product, price: Long, now: Instant): Long {
        val id = if (product.id == 0L) insertProduct(product) else product.id.also { updateProduct(product) }
        if (currentPrice(id) != price) insertPrice(ProductPrice(productId = id, price = price, validFrom = now))
        return id
    }

    @Transaction
    open suspend fun archiveCategory(categoryId: Long) {
        archiveProductsOf(categoryId)
        archiveCategoryRow(categoryId)
    }
}
