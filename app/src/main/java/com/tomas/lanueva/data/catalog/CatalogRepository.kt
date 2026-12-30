package com.tomas.lanueva.data.catalog

import kotlinx.coroutines.flow.Flow
import java.time.Clock
import javax.inject.Inject

interface CatalogRepository {
    fun observeProducts(): Flow<List<ProductWithPrice>>
    fun observeTypes(productId: Long): Flow<List<ProductType>>
    fun observePriceHistory(productId: Long): Flow<List<ProductPrice>>
    suspend fun getProduct(id: Long): ProductWithPrice?

    /** Crea (id 0) o actualiza un producto; el precio entra al historial solo si cambió. */
    suspend fun saveProduct(product: Product, price: Long): Long

    /** Crea (id 0) o actualiza un tipo de producto. */
    suspend fun saveType(type: ProductType)
    suspend fun archiveProduct(productId: Long)
    suspend fun archiveType(typeId: Long)
}

class RoomCatalogRepository @Inject constructor(
    private val dao: CatalogDao,
    private val clock: Clock,
) : CatalogRepository {
    override fun observeProducts() = dao.observeProducts()
    override fun observeTypes(productId: Long) = dao.observeTypes(productId)
    override fun observePriceHistory(productId: Long) = dao.observePriceHistory(productId)
    override suspend fun getProduct(id: Long) = dao.getProduct(id)

    override suspend fun saveProduct(product: Product, price: Long): Long {
        val now = clock.instant()
        return dao.saveProduct(if (product.id == 0L) product.copy(createdAt = now) else product, price, now)
    }

    override suspend fun saveType(type: ProductType) {
        if (type.id == 0L) dao.insertType(type.copy(createdAt = clock.instant())) else dao.updateType(type)
    }

    override suspend fun archiveProduct(productId: Long) = dao.archiveProduct(productId)
    override suspend fun archiveType(typeId: Long) = dao.archiveType(typeId)
}
