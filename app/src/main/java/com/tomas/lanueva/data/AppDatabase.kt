package com.tomas.lanueva.data

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.tomas.lanueva.data.catalog.CatalogDao
import com.tomas.lanueva.data.catalog.Product
import com.tomas.lanueva.data.catalog.ProductPrice
import com.tomas.lanueva.data.catalog.ProductType
import com.tomas.lanueva.data.sales.CashSession
import com.tomas.lanueva.data.sales.Sale
import com.tomas.lanueva.data.sales.SaleItem
import com.tomas.lanueva.data.sales.SalesDao

// Al cambiar una entidad: subir `version` y agregar una migración, para no perder datos (ver Migrations.kt).
@Database(
    entities = [
        Product::class,
        ProductType::class,
        ProductPrice::class,
        CashSession::class,
        Sale::class,
        SaleItem::class,
    ],
    version = 2,
    exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class AppDatabase : RoomDatabase() {
    abstract fun catalogDao(): CatalogDao
    abstract fun salesDao(): SalesDao

    companion object {
        const val NAME = "lanueva.db"
    }
}
