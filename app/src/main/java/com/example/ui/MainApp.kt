package com.example.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.localization.*
import com.example.ui.components.StoreLogoAvatar
import com.example.ui.screens.*
import com.example.ui.theme.*
import kotlinx.coroutines.launch

data class NavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainApp(viewModel: StoreViewModel) {
    val isInitialized by viewModel.isInitialized.collectAsStateWithLifecycle()
    val isUnlocked by viewModel.isUnlocked.collectAsStateWithLifecycle()
    val profile by viewModel.profile.collectAsStateWithLifecycle()

    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val products by viewModel.products.collectAsStateWithLifecycle()
    val customers by viewModel.customers.collectAsStateWithLifecycle()
    val suppliers by viewModel.suppliers.collectAsStateWithLifecycle()
    val sales by viewModel.sales.collectAsStateWithLifecycle()
    val purchases by viewModel.purchases.collectAsStateWithLifecycle()
    val ledgerEntries by viewModel.ledgerEntries.collectAsStateWithLifecycle()
    val expenses by viewModel.expenses.collectAsStateWithLifecycle()
    val returns by viewModel.returns.collectAsStateWithLifecycle()
    val stockMovements by viewModel.stockMovements.collectAsStateWithLifecycle()
    val accounts by viewModel.accounts.collectAsStateWithLifecycle()
    val cashTransactions by viewModel.cashTransactions.collectAsStateWithLifecycle()
    val dailyClosings by viewModel.dailyClosings.collectAsStateWithLifecycle()
    val backups by viewModel.backups.collectAsStateWithLifecycle()
    val auditLogs by viewModel.auditLogs.collectAsStateWithLifecycle()
    val dashboardState by viewModel.dashboardState.collectAsStateWithLifecycle()
    val posCart by viewModel.posCart.collectAsStateWithLifecycle()
    val lastCompletedSale by viewModel.lastCompletedSale.collectAsStateWithLifecycle()
    val purchaseCart by viewModel.purchaseCart.collectAsStateWithLifecycle()
    val connectedPrinter by viewModel.printerManager.connectedDevice.collectAsStateWithLifecycle()

    var showSplash by remember { mutableStateOf(true) }

    val strings = if (profile.language == "UR") UrduStrings else EnglishStrings
    val layoutDir = if (profile.language == "UR") LayoutDirection.Rtl else LayoutDirection.Ltr

    TasawarElectricTheme(darkTheme = profile.darkTheme) {
        CompositionLocalProvider(
            LocalAppStrings provides strings,
            LocalLayoutDirection provides layoutDir
        ) {
            if (showSplash || !isInitialized) {
                SplashScreen(
                    storeName = profile.storeName,
                    logoPath = profile.logoPath,
                    onFinished = { showSplash = false }
                )
            } else if (!profile.isSetupCompleted) {
                FirstTimeSetupScreen(
                    initialProfile = profile,
                    onCompleteSetup = { updated, openCash ->
                        viewModel.completeFirstTimeSetup(updated, openCash)
                    }
                )
            } else if (!isUnlocked) {
                LoginLockScreen(
                    profile = profile,
                    onVerifyPin = { viewModel.unlockWithPin(it) },
                    onBiometricSuccess = { viewModel.unlockViaBiometric() }
                )
            } else {
                val navController = rememberNavController()
                val backStack by navController.currentBackStackEntryAsState()
                val currentRoute = backStack?.destination?.route ?: "dashboard"
                val drawerState = rememberDrawerState(DrawerValue.Closed)
                val scope = rememberCoroutineScope()
                val snackbarHostState = remember { SnackbarHostState() }

                LaunchedEffect(Unit) {
                    viewModel.snackbarMessage.collect { msg ->
                        snackbarHostState.showSnackbar(msg)
                    }
                }

                val allDestinations = listOf(
                    NavDestination("dashboard", strings.navDashboard, Icons.Default.Dashboard),
                    NavDestination("pos", strings.navNewSale, Icons.Default.PointOfSale),
                    NavDestination("products", strings.navProducts, Icons.Default.ElectricBolt),
                    NavDestination("purchases", strings.navPurchases, Icons.Default.LocalShipping),
                    NavDestination("inventory", strings.navInventory, Icons.Default.Inventory2),
                    NavDestination("customers", strings.navCustomers, Icons.Default.People),
                    NavDestination("suppliers", strings.navSuppliers, Icons.Default.Storefront),
                    NavDestination("expenses", strings.navExpenses, Icons.Default.MoneyOff),
                    NavDestination("accounts", strings.navAccounts, Icons.Default.AccountBalanceWallet),
                    NavDestination("reports", strings.navReports, Icons.AutoMirrored.Filled.ReceiptLong),
                    NavDestination("printer", strings.navPrinter, Icons.Default.Print),
                    NavDestination("settings", strings.navSettings, Icons.Default.Settings)
                )

                val quickTabs = listOf(
                    allDestinations[0],
                    allDestinations[1],
                    allDestinations[2],
                    allDestinations[4],
                    allDestinations[9]
                )

                fun navigateTo(route: String) {
                    navController.navigate(route) {
                        popUpTo("dashboard") { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                    }
                }

                ModalNavigationDrawer(
                    drawerState = drawerState,
                    drawerContent = {
                        ModalDrawerSheet(
                            modifier = Modifier.widthIn(max = 300.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .statusBarsPadding()
                                    .navigationBarsPadding()
                                    .verticalScroll(rememberScrollState())
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Surface(
                                    shape = MaterialTheme.shapes.medium,
                                    color = NavyCard,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        StoreLogoAvatar(logoPath = profile.logoPath, size = 48.dp)
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(profile.storeName, style = MaterialTheme.typography.titleMedium, color = CrispWhite, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(profile.ownerName.ifBlank { "Tasawar Developer" }, style = MaterialTheme.typography.bodySmall, color = ElectricYellow)
                                            Text(
                                                text = connectedPrinter?.let { "Printer: ${it.name}" }
                                                    ?: if (profile.printerConnectionType == "SYSTEM_PDF") "Mode: System PDF Print" else "Printer: Tap to connect",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (connectedPrinter != null) ProfitEmerald else MutedBlueGrey,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                allDestinations.forEach { dest ->
                                    NavigationDrawerItem(
                                        label = { Text(dest.label) },
                                        icon = { Icon(dest.icon, contentDescription = null) },
                                        selected = currentRoute == dest.route,
                                        onClick = {
                                            scope.launch { drawerState.close() }
                                            navigateTo(dest.route)
                                        },
                                        modifier = Modifier.testTag("drawer_${dest.route}")
                                    )
                                }
                                HorizontalDivider(Modifier.padding(vertical = 8.dp))
                                NavigationDrawerItem(
                                    label = { Text("Lock Store") },
                                    icon = { Icon(Icons.Default.Lock, contentDescription = null, tint = WarningAmber) },
                                    selected = false,
                                    onClick = {
                                        scope.launch { drawerState.close() }
                                        viewModel.lockSession()
                                    }
                                )
                            }
                        }
                    }
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isExpandedWidth = maxWidth >= 700.dp

                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            topBar = {
                                TopAppBar(
                                    title = {
                                        val titleText = allDestinations.firstOrNull { it.route == currentRoute }?.label
                                            ?: profile.storeName
                                        Column {
                                            Text(titleText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                            Text(
                                                profile.storeName,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    },
                                    navigationIcon = {
                                        IconButton(
                                            onClick = { scope.launch { drawerState.open() } },
                                            modifier = Modifier.testTag("open_drawer_btn")
                                        ) {
                                            Icon(Icons.Default.Menu, contentDescription = "Open Menu")
                                        }
                                    },
                                    actions = {
                                        IconButton(
                                            onClick = { navigateTo("printer") },
                                            modifier = Modifier.testTag("topbar_printer_btn")
                                        ) {
                                            BadgedBox(
                                                badge = {
                                                    if (connectedPrinter != null) {
                                                        Badge(containerColor = ProfitEmerald)
                                                    }
                                                }
                                            ) {
                                                Icon(
                                                    Icons.Default.Print,
                                                    contentDescription = "Printer Setup",
                                                    tint = if (connectedPrinter != null) ProfitEmerald else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                        IconButton(onClick = { navigateTo("pos") }) {
                                            BadgedBox(
                                                badge = {
                                                    if (posCart.isNotEmpty()) {
                                                        Badge { Text("${posCart.size}") }
                                                    }
                                                }
                                            ) {
                                                Icon(Icons.Default.ShoppingCart, contentDescription = "POS Cart")
                                            }
                                        }
                                        IconButton(onClick = { viewModel.lockSession() }) {
                                            Icon(Icons.Default.Lock, contentDescription = "Lock App")
                                        }
                                    }
                                )
                            },
                            bottomBar = {
                                if (!isExpandedWidth) {
                                    NavigationBar {
                                        quickTabs.forEach { dest ->
                                            NavigationBarItem(
                                                selected = currentRoute == dest.route,
                                                onClick = { navigateTo(dest.route) },
                                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                                label = { Text(dest.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                                modifier = Modifier.testTag("bottom_nav_${dest.route}")
                                            )
                                        }
                                    }
                                }
                            }
                        ) { innerPadding ->
                            Row(modifier = Modifier.fillMaxSize().padding(innerPadding)) {
                                if (isExpandedWidth) {
                                    NavigationRail {
                                        quickTabs.forEach { dest ->
                                            NavigationRailItem(
                                                selected = currentRoute == dest.route,
                                                onClick = { navigateTo(dest.route) },
                                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                                label = { Text(dest.label, maxLines = 1) }
                                            )
                                        }
                                    }
                                }

                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    NavHost(navController = navController, startDestination = "dashboard") {
                                        composable("dashboard") {
                                            DashboardScreen(
                                                profile = profile,
                                                state = dashboardState,
                                                onNavigateTo = { navigateTo(it) }
                                            )
                                        }
                                        composable("pos") {
                                            PosSaleScreen(
                                                viewModel = viewModel,
                                                profile = profile,
                                                categories = categories,
                                                products = products,
                                                customers = customers,
                                                sales = sales,
                                                cart = posCart,
                                                lastCompletedSale = lastCompletedSale
                                            )
                                        }
                                        composable("products") {
                                            ProductsScreen(
                                                viewModel = viewModel,
                                                profile = profile,
                                                categories = categories,
                                                products = products,
                                                suppliers = suppliers
                                            )
                                        }
                                        composable("purchases") {
                                            PurchasesScreen(
                                                viewModel = viewModel,
                                                profile = profile,
                                                products = products,
                                                suppliers = suppliers,
                                                purchases = purchases,
                                                purchaseCart = purchaseCart
                                            )
                                        }
                                        composable("inventory") {
                                            InventoryScreen(
                                                viewModel = viewModel,
                                                profile = profile,
                                                products = products,
                                                stockMovements = stockMovements
                                            )
                                        }
                                        composable("customers") {
                                            CustomersScreen(
                                                viewModel = viewModel,
                                                profile = profile,
                                                customers = customers,
                                                ledgerEntries = ledgerEntries
                                            )
                                        }
                                        composable("suppliers") {
                                            SuppliersScreen(
                                                viewModel = viewModel,
                                                profile = profile,
                                                suppliers = suppliers,
                                                ledgerEntries = ledgerEntries
                                            )
                                        }
                                        composable("expenses") {
                                            ExpensesScreen(
                                                viewModel = viewModel,
                                                profile = profile,
                                                expenses = expenses
                                            )
                                        }
                                        composable("accounts") {
                                            AccountsScreen(
                                                viewModel = viewModel,
                                                profile = profile,
                                                accounts = accounts,
                                                transactions = cashTransactions,
                                                closings = dailyClosings
                                            )
                                        }
                                        composable("reports") {
                                            ReportsAndReturnsScreen(
                                                viewModel = viewModel,
                                                profile = profile,
                                                products = products,
                                                sales = sales,
                                                suppliers = suppliers,
                                                returns = returns
                                            )
                                        }
                                        composable("printer") {
                                            PrinterScreen(
                                                viewModel = viewModel,
                                                profile = profile,
                                                sales = sales
                                            )
                                        }
                                        composable("settings") {
                                            SettingsScreen(
                                                viewModel = viewModel,
                                                profile = profile,
                                                backups = backups,
                                                auditLogs = auditLogs
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
