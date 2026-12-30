package com.tomas.lanueva.di

import android.content.Context
import androidx.room.Room
import com.tomas.lanueva.data.AppDatabase
import com.tomas.lanueva.data.MIGRATION_1_2
import com.tomas.lanueva.data.catalog.CatalogDao
import com.tomas.lanueva.data.catalog.CatalogRepository
import com.tomas.lanueva.data.catalog.RoomCatalogRepository
import com.tomas.lanueva.data.sales.RoomSalesRepository
import com.tomas.lanueva.data.sales.SalesDao
import com.tomas.lanueva.data.sales.SalesRepository
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

// Dependencias que viven mientras viva la app.
@Module
@InstallIn(SingletonComponent::class)
object AppModule {
    // Sin fallbackToDestructiveMigration: si falta una migración, la app falla en vez de borrar los datos.
    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): AppDatabase =
        Room.databaseBuilder(context, AppDatabase::class.java, AppDatabase.NAME)
            .addMigrations(MIGRATION_1_2)
            .build()

    @Provides
    fun provideCatalogDao(database: AppDatabase): CatalogDao = database.catalogDao()

    @Provides
    fun provideSalesDao(database: AppDatabase): SalesDao = database.salesDao()

    // Se inyecta el reloj en vez de llamar a Instant.now() para que los tests puedan fijar "hoy".
    @Provides
    fun provideClock(): Clock = Clock.systemDefaultZone()
}

// @Binds le dice a Hilt qué implementación entregar cuando alguien pide la interfaz.
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {
    @Binds
    @Singleton
    abstract fun bindCatalogRepository(impl: RoomCatalogRepository): CatalogRepository

    @Binds
    @Singleton
    abstract fun bindSalesRepository(impl: RoomSalesRepository): SalesRepository
}
