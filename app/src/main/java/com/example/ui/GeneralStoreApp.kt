package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.preferences.AppLanguage
import com.example.ui.components.PinLockScreen
import com.example.ui.components.SaleReceiptDialog
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.i18n.stringsFor
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.KhataScreen
import com.example.ui.screens.MoreScreen
import com.example.ui.screens.SalesScreen
import com.example.ui.screens.StockAndPurchasesScreen

object StoreRoutes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_SALES = "sales"
    const val ROUTE_STOCK = "stock"
    const val ROUTE_KHATA = "khata"
    const val ROUTE_MORE = "more"
}

private data class NavDestinationItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GeneralStoreApp(viewModel: StoreViewModel = viewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val isLocked by viewModel.isLocked.collectAsStateWithLifecycle()
    val pinError by viewModel.pinError.collectAsStateWithLifecycle()
    val activeReceipt by viewModel.activeReceipt.collectAsStateWithLifecycle()

    val strings = stringsFor(state.settings.language)
    val layoutDirection = if (state.settings.language == AppLanguage.URDU) {
        LayoutDirection.Rtl
    } else {
        LayoutDirection.Ltr
    }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides layoutDirection
    ) {
        if (isLocked) {
            PinLockScreen(
                storeName = state.settings.storeName,
                hasError = pinError,
                onPinSubmitted = viewModel::unlockWithPin,
                onClearError = viewModel::clearPinError
            )
        } else {
            val navController = rememberNavController()
            val navBackStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = navBackStackEntry?.destination?.route ?: StoreRoutes.ROUTE_DASHBOARD

            var salesInitialTab by remember { mutableIntStateOf(0) }
            var stockInitialTab by remember { mutableIntStateOf(0) }
            var moreInitialTab by remember { mutableIntStateOf(0) }

            fun navigateToTab(route: String) {
                navController.navigate(route) {
                    popUpTo(navController.graph.findStartDestination().id) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            val navItems = listOf(
                NavDestinationItem(
                    route = StoreRoutes.ROUTE_DASHBOARD,
                    label = strings.navHome,
                    selectedIcon = Icons.Filled.Home,
                    unselectedIcon = Icons.Outlined.Home,
                    testTag = "nav_home"
                ),
                NavDestinationItem(
                    route = StoreRoutes.ROUTE_SALES,
                    label = strings.navSales,
                    selectedIcon = Icons.Filled.PointOfSale,
                    unselectedIcon = Icons.Outlined.PointOfSale,
                    testTag = "nav_sales"
                ),
                NavDestinationItem(
                    route = StoreRoutes.ROUTE_STOCK,
                    label = strings.navStock,
                    selectedIcon = Icons.Filled.Inventory2,
                    unselectedIcon = Icons.Outlined.Inventory2,
                    testTag = "nav_stock"
                ),
                NavDestinationItem(
                    route = StoreRoutes.ROUTE_KHATA,
                    label = strings.navKhata,
                    selectedIcon = Icons.Filled.AccountBalanceWallet,
                    unselectedIcon = Icons.Outlined.AccountBalanceWallet,
                    testTag = "nav_khata"
                ),
                NavDestinationItem(
                    route = StoreRoutes.ROUTE_MORE,
                    label = strings.navMore,
                    selectedIcon = Icons.Filled.Assessment,
                    unselectedIcon = Icons.Outlined.Assessment,
                    testTag = "nav_more"
                )
            )

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = strings.appTitle,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                titleContentColor = MaterialTheme.colorScheme.primary
                            ),
                            actions = {
                                TextButton(
                                    onClick = {
                                        val nextLang = if (state.settings.language == AppLanguage.ENGLISH) {
                                            AppLanguage.URDU
                                        } else {
                                            AppLanguage.ENGLISH
                                        }
                                        viewModel.setLanguage(nextLang)
                                    },
                                    modifier = Modifier.testTag("topbar_language_toggle")
                                ) {
                                    Icon(Icons.Default.Language, contentDescription = strings.languageTitle)
                                    Spacer(Modifier.width(4.dp))
                                    Text(
                                        if (state.settings.language == AppLanguage.ENGLISH) "اردو" else "EN"
                                    )
                                }
                                if (state.settings.isPinEnabled) {
                                    IconButton(
                                        onClick = { viewModel.lockApp() },
                                        modifier = Modifier.testTag("topbar_lock_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Lock,
                                            contentDescription = strings.lockNowBtn
                                        )
                                    }
                                }
                            }
                        )
                    },
                    bottomBar = {
                        if (!useNavigationRail) {
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                navItems.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateToTab(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        if (useNavigationRail) {
                            NavigationRail(
                                modifier = Modifier.fillMaxHeight(),
                                containerColor = MaterialTheme.colorScheme.surface
                            ) {
                                navItems.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateToTab(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = item.label
                                            )
                                        },
                                        label = { Text(item.label) },
                                        modifier = Modifier.testTag(item.testTag)
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = StoreRoutes.ROUTE_DASHBOARD,
                            modifier = Modifier.weight(1f)
                        ) {
                            composable(StoreRoutes.ROUTE_DASHBOARD) {
                                DashboardScreen(
                                    state = state,
                                    onNavigateToSales = {
                                        salesInitialTab = 1
                                        navigateToTab(StoreRoutes.ROUTE_SALES)
                                    },
                                    onNavigateToNewSale = {
                                        salesInitialTab = 0
                                        navigateToTab(StoreRoutes.ROUTE_SALES)
                                    },
                                    onNavigateToStock = {
                                        stockInitialTab = 0
                                        navigateToTab(StoreRoutes.ROUTE_STOCK)
                                    },
                                    onNavigateToPurchases = {
                                        stockInitialTab = 1
                                        navigateToTab(StoreRoutes.ROUTE_STOCK)
                                    },
                                    onNavigateToKhata = {
                                        navigateToTab(StoreRoutes.ROUTE_KHATA)
                                    },
                                    onNavigateToExpenses = {
                                        moreInitialTab = 0
                                        navigateToTab(StoreRoutes.ROUTE_MORE)
                                    },
                                    onNavigateToReports = {
                                        moreInitialTab = 1
                                        navigateToTab(StoreRoutes.ROUTE_MORE)
                                    }
                                )
                            }

                            composable(StoreRoutes.ROUTE_SALES) {
                                SalesScreen(
                                    state = state,
                                    initialTab = salesInitialTab,
                                    onRecordSale = viewModel::recordSale,
                                    onViewReceipt = viewModel::openReceipt
                                )
                            }

                            composable(StoreRoutes.ROUTE_STOCK) {
                                StockAndPurchasesScreen(
                                    state = state,
                                    initialTab = stockInitialTab,
                                    onSaveProduct = viewModel::saveProduct,
                                    onDeleteProduct = viewModel::deleteProduct,
                                    onRecordPurchase = viewModel::recordPurchase
                                )
                            }

                            composable(StoreRoutes.ROUTE_KHATA) {
                                KhataScreen(
                                    state = state,
                                    onSaveCustomer = viewModel::saveCustomer,
                                    onDeleteCustomer = viewModel::deleteCustomer,
                                    onAddKhataTransaction = viewModel::addKhataTransaction,
                                    onDeleteKhataTransaction = viewModel::deleteKhataTransaction
                                )
                            }

                            composable(StoreRoutes.ROUTE_MORE) {
                                MoreScreen(
                                    state = state,
                                    initialTab = moreInitialTab,
                                    onAddExpense = viewModel::addExpense,
                                    onDeleteExpense = viewModel::deleteExpense,
                                    buildReportTable = viewModel::buildReportTable,
                                    onLanguageSelected = viewModel::setLanguage,
                                    onUpdateStoreProfile = viewModel::updateStoreProfile,
                                    onSetPin = viewModel::setOwnerPin,
                                    onRemovePin = viewModel::removeOwnerPin,
                                    onLockNow = viewModel::lockApp,
                                    onExportBackupJson = viewModel::exportBackupJson,
                                    onRestoreBackupJson = viewModel::restoreBackupJson,
                                    onNotify = viewModel::notifyMessage
                                )
                            }
                        }
                    }
                }
            }

            activeReceipt?.let { receipt ->
                SaleReceiptDialog(
                    saleWithItems = receipt,
                    settings = state.settings,
                    onDismiss = viewModel::dismissReceipt,
                    onNotify = viewModel::notifyMessage
                )
            }
        }
    }
}
