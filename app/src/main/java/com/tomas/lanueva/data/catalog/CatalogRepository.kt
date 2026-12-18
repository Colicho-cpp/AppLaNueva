package com.tomas.lanueva.data.catalog

import kotlinx.coroutines.flow.Flow
import java.time.Clock
import java.time.Instant
import javax.inject.Inject

interface CatalogRepository {
    fun observeCategories(): Flow<List<Category>>
    fun observeProducts(categoryId: Long): Flow<List<ProductWithPrice>>
    fun observePriceHistory(productId: Long): Flow<List<ProductPrice>>
    suspend fun getCategory(id: Long): Category?
    suspend fun getProduct(id: Long): ProductWithPrice?

    /** Crea (id 0) o actualiza una categoría. Devuelve el id. */
    suspend fun saveCategory(category: Category): Long

    /** Crea o actualiza un producto; el precio entra al historial solo si cambió. */
    suspend fun saveProduct(product: Product, price: Long): Long
    suspend fun archiveProduct(productId: Long)
    suspend fun archiveCategory(categoryId: Long)
}

class RoomCatalogRepository @Inject constructor(
    private val dao: CatalogDao,
    private val clock: Clock,
) : CatalogRepository {
    override fun observeCategories() = dao.observeCategories()
    override fun observeProducts(categoryId: Long) = dao.observeProducts(categoryId)
    override fun observePriceHistory(productId: Long) = dao.observePriceHistory(productId)
    override suspend fun getCategory(id: Long) = dao.getCategory(id)
    override suspend fun getProduct(id: Long) = dao.getProduct(id)

    override suspend fun saveCategory(category: Category): Long =
        if (category.id == 0L) dao.insertCategory(category.copy(createdAt = now()))
        else category.id.also { dao.updateCategory(category) }

    override suspend fun saveProduct(product: Product, price: Long): Long {
        val toSave = if (product.id == 0L) product.copy(createdAt = now()) else product
        return dao.saveProduct(toSave, price, now())
    }

    override suspend fun archiveProduct(productId: Long) = dao.archiveProduct(productId)

    override suspend fun archiveCategory(categoryId: Long) = dao.archiveCategory(categoryId)

    private fun now(): Instant = clock.instant()
}
