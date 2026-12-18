package com.tomas.lanueva.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.tomas.lanueva.ui.cash.CashHistoryScreen
import com.tomas.lanueva.ui.cash.CashSummaryScreen
import com.tomas.lanueva.ui.cash.DaySalesScreen
import com.tomas.lanueva.ui.catalog.CatalogScreen
import com.tomas.lanueva.ui.catalog.ProductEditScreen
import com.tomas.lanueva.ui.sale.SaleScreen

@Composable
fun AppNavHost() {
    val nav = rememberNavController()
    val back: () -> Unit = { nav.popBackStack() }
    NavHost(navController = nav, startDestination = SaleRoute) {
        composable<SaleRoute> {
            SaleScreen(
                onOpenDaySales = { nav.navigate(DaySalesRoute(it)) },
                onOpenCatalog = { nav.navigate(CatalogRoute) },
                onOpenHistory = { nav.navigate(CashHistoryRoute) },
                onCashClosed = { nav.navigate(CashSummaryRoute(it)) },
            )
        }
        composable<DaySalesRoute> {
            DaySalesScreen(sessionId = it.toRoute<DaySalesRoute>().sessionId, onBack = back)
        }
        composable<CashSummaryRoute> {
            CashSummaryScreen(
                sessionId = it.toRoute<CashSummaryRoute>().sessionId,
                onBack = back,
                onOpenSales = { id -> nav.navigate(DaySalesRoute(id)) },
            )
        }
        composable<CashHistoryRoute> {
            CashHistoryScreen(onBack = back, onOpenSession = { nav.navigate(CashSummaryRoute(it)) })
        }
        composable<CatalogRoute> {
            CatalogScreen(
                onBack = back,
                onAddProduct = { nav.navigate(AddProductRoute(it)) },
                onEditProduct = { nav.navigate(EditProductRoute(it)) },
            )
        }
        composable<AddProductRoute> {
            ProductEditScreen(categoryId = it.toRoute<AddProductRoute>().categoryId, productId = null, onDone = back)
        }
        composable<EditProductRoute> {
            ProductEditScreen(categoryId = null, productId = it.toRoute<EditProductRoute>().productId, onDone = back)
        }
    }
}
