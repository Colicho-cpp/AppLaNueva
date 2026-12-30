package com.tomas.lanueva.ui.navigation

import kotlinx.serialization.Serializable

// Rutas tipadas: Navigation Compose las serializa, así un error de ruta falla al compilar.
@Serializable
object SaleRoute

@Serializable
data class DaySalesRoute(val sessionId: Long)

@Serializable
data class CashSummaryRoute(val sessionId: Long)

@Serializable
object CashHistoryRoute

@Serializable
object CatalogRoute

@Serializable
object AddProductRoute

@Serializable
data class EditProductRoute(val productId: Long)
