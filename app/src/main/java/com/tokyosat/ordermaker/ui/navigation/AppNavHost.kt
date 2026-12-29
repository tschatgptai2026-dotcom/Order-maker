package com.tokyosat.ordermaker.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.tokyosat.ordermaker.data.OrderRepository
import com.tokyosat.ordermaker.data.PrefsManager
import com.tokyosat.ordermaker.ui.screens.CompanySelectScreen
import com.tokyosat.ordermaker.ui.screens.DashboardScreen
import com.tokyosat.ordermaker.ui.screens.ExportScreen
import com.tokyosat.ordermaker.ui.screens.ItemMasterScreen
import com.tokyosat.ordermaker.ui.screens.NewOrderScreen
import com.tokyosat.ordermaker.ui.screens.OrderHistoryScreen
import com.tokyosat.ordermaker.ui.screens.OrderPreviewScreen
import com.tokyosat.ordermaker.ui.screens.SettingsScreen

object Routes {
    const val COMPANY_SELECT = "company_select"
    const val DASHBOARD = "dashboard/{companyId}"
    const val NEW_ORDER = "new_order/{companyId}?editOrderId={editOrderId}&duplicateOrderId={duplicateOrderId}"
    const val ITEM_MASTER = "item_master/{companyId}"
    const val ORDER_HISTORY = "order_history/{companyId}"
    const val ORDER_PREVIEW = "order_preview/{orderId}"
    const val EXPORT = "export/{companyId}"
    const val SETTINGS = "settings/{companyId}"

    fun dashboard(companyId: Long) = "dashboard/$companyId"
    fun newOrder(companyId: Long, editOrderId: Long = -1L, duplicateOrderId: Long = -1L) =
        "new_order/$companyId?editOrderId=$editOrderId&duplicateOrderId=$duplicateOrderId"
    fun itemMaster(companyId: Long) = "item_master/$companyId"
    fun orderHistory(companyId: Long) = "order_history/$companyId"
    fun orderPreview(orderId: Long) = "order_preview/$orderId"
    fun export(companyId: Long) = "export/$companyId"
    fun settings(companyId: Long) = "settings/$companyId"
}

@Composable
fun AppNavHost(
    repository: OrderRepository,
    prefs: PrefsManager
) {
    val navController = rememberNavController()

    NavHost(
        navController = navController,
        startDestination = Routes.COMPANY_SELECT
    ) {
        composable(Routes.COMPANY_SELECT) {
            CompanySelectScreen(
                repository = repository,
                prefs = prefs,
                onCompanySelected = { companyId ->
                    navController.navigate(Routes.dashboard(companyId))
                }
            )
        }

        composable(
            route = Routes.DASHBOARD,
            arguments = listOf(navArgument("companyId") { type = NavType.LongType })
        ) { backStack ->
            val companyId = backStack.arguments?.getLong("companyId") ?: 1L
            DashboardScreen(
                companyId = companyId,
                repository = repository,
                prefs = prefs,
                onSwitchCompany = {
                    navController.popBackStack(Routes.COMPANY_SELECT, inclusive = false)
                },
                onNewOrder = { navController.navigate(Routes.newOrder(companyId)) },
                onItemMaster = { navController.navigate(Routes.itemMaster(companyId)) },
                onOrderHistory = { navController.navigate(Routes.orderHistory(companyId)) },
                onExport = { navController.navigate(Routes.export(companyId)) },
                onSettings = { navController.navigate(Routes.settings(companyId)) },
                onOpenOrder = { orderId -> navController.navigate(Routes.orderPreview(orderId)) }
            )
        }

        composable(
            route = Routes.NEW_ORDER,
            arguments = listOf(
                navArgument("companyId") { type = NavType.LongType },
                navArgument("editOrderId") { type = NavType.LongType; defaultValue = -1L },
                navArgument("duplicateOrderId") { type = NavType.LongType; defaultValue = -1L }
            )
        ) { backStack ->
            val companyId = backStack.arguments?.getLong("companyId") ?: 1L
            val editOrderId = backStack.arguments?.getLong("editOrderId")?.takeIf { it > 0 }
            val duplicateOrderId = backStack.arguments?.getLong("duplicateOrderId")?.takeIf { it > 0 }
            NewOrderScreen(
                companyId = companyId,
                editOrderId = editOrderId,
                duplicateOrderId = duplicateOrderId,
                repository = repository,
                prefs = prefs,
                onBack = { navController.popBackStack() },
                onSaved = { orderId ->
                    navController.navigate(Routes.orderPreview(orderId)) {
                        popUpTo(Routes.dashboard(companyId))
                    }
                }
            )
        }

        composable(
            route = Routes.ITEM_MASTER,
            arguments = listOf(navArgument("companyId") { type = NavType.LongType })
        ) { backStack ->
            val companyId = backStack.arguments?.getLong("companyId") ?: 1L
            ItemMasterScreen(
                companyId = companyId,
                repository = repository,
                prefs = prefs,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.ORDER_HISTORY,
            arguments = listOf(navArgument("companyId") { type = NavType.LongType })
        ) { backStack ->
            val companyId = backStack.arguments?.getLong("companyId") ?: 1L
            OrderHistoryScreen(
                companyId = companyId,
                repository = repository,
                onBack = { navController.popBackStack() },
                onPreviewOrder = { orderId -> navController.navigate(Routes.orderPreview(orderId)) },
                onEditOrder = { orderId -> navController.navigate(Routes.newOrder(companyId, editOrderId = orderId)) },
                onDuplicateOrder = { orderId -> navController.navigate(Routes.newOrder(companyId, duplicateOrderId = orderId)) }
            )
        }

        composable(
            route = Routes.ORDER_PREVIEW,
            arguments = listOf(navArgument("orderId") { type = NavType.LongType })
        ) { backStack ->
            val orderId = backStack.arguments?.getLong("orderId") ?: -1L
            OrderPreviewScreen(
                orderId = orderId,
                repository = repository,
                onBack = { navController.popBackStack() },
                onEdit = { companyId ->
                    navController.navigate(Routes.newOrder(companyId, editOrderId = orderId))
                }
            )
        }

        composable(
            route = Routes.EXPORT,
            arguments = listOf(navArgument("companyId") { type = NavType.LongType })
        ) { backStack ->
            val companyId = backStack.arguments?.getLong("companyId") ?: 1L
            ExportScreen(
                companyId = companyId,
                repository = repository,
                onBack = { navController.popBackStack() }
            )
        }

        composable(
            route = Routes.SETTINGS,
            arguments = listOf(navArgument("companyId") { type = NavType.LongType })
        ) { backStack ->
            val companyId = backStack.arguments?.getLong("companyId") ?: 1L
            SettingsScreen(
                companyId = companyId,
                repository = repository,
                prefs = prefs,
                onBack = { navController.popBackStack() }
            )
        }
    }
}
