package com.example.ui.navigation

import android.net.Uri
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Print
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.domain.model.AppLanguage
import com.example.ui.i18n.LocalAppLanguage
import com.example.ui.i18n.LocalAppResources
import com.example.ui.i18n.appStr
import com.example.ui.i18n.resourcesForLanguage
import com.example.ui.screens.AboutScreen
import com.example.ui.screens.AddEditPrinterScreen
import com.example.ui.screens.DiagnosticsScreen
import com.example.ui.screens.DiscoverPrintersScreen
import com.example.ui.screens.DocumentPreviewScreen
import com.example.ui.screens.FilesAndPrintScreen
import com.example.ui.screens.GeneralSettingsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.PrintHistoryScreen
import com.example.ui.screens.PrintJobTrackingScreen
import com.example.ui.screens.PrintSettingsScreen
import com.example.ui.screens.PrinterDetailsScreen
import com.example.ui.screens.SavedPrintersScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.StorageBackupScreen
import com.example.ui.theme.YaseenPrintTheme
import com.example.ui.viewmodel.MainViewModel

private data class TopLevelNavItem(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val tag: String
)

private val TopLevelItems = listOf(
    TopLevelNavItem(Routes.HOME, R.string.nav_home, Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    TopLevelNavItem(Routes.FILES, R.string.nav_files, Icons.Filled.Description, Icons.Outlined.Description, "nav_files"),
    TopLevelNavItem(Routes.PRINTERS, R.string.nav_printers, Icons.Filled.Print, Icons.Outlined.Print, "nav_printers"),
    TopLevelNavItem(Routes.HISTORY, R.string.nav_history, Icons.Filled.History, Icons.Outlined.History, "nav_history"),
    TopLevelNavItem(Routes.SETTINGS, R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
)

@Composable
fun YaseenAppShell(viewModel: MainViewModel) {
    val language by viewModel.language.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val localizedResources = remember(language, context) {
        context.resourcesForLanguage(language)
    }
    val layoutDirection = if (language == AppLanguage.ARABIC) LayoutDirection.Rtl else LayoutDirection.Ltr

    CompositionLocalProvider(
        LocalAppResources provides localizedResources,
        LocalAppLanguage provides language,
        LocalLayoutDirection provides layoutDirection
    ) {
        YaseenPrintTheme(themeMode = themeMode) {
            val navController = rememberNavController()
            val backStackEntry by navController.currentBackStackEntryAsState()
            val currentRoute = backStackEntry?.destination?.route

            val topLevelRoutes = remember { TopLevelItems.map { it.route }.toSet() }
            val showPrimaryNav = currentRoute in topLevelRoutes

            fun navigateTab(route: String) {
                navController.navigate(route) {
                    popUpTo(Routes.HOME) { saveState = true }
                    launchSingleTop = true
                    restoreState = true
                }
            }

            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val useNavigationRail = maxWidth >= 600.dp

                Scaffold(
                    contentWindowInsets = WindowInsets.safeDrawing,
                    bottomBar = {
                        if (showPrimaryNav && !useNavigationRail) {
                            NavigationBar {
                                TopLevelItems.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTab(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = appStr(item.labelRes)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = appStr(item.labelRes),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        modifier = Modifier.testTag(item.tag)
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
                        if (showPrimaryNav && useNavigationRail) {
                            NavigationRail {
                                TopLevelItems.forEach { item ->
                                    val selected = currentRoute == item.route
                                    NavigationRailItem(
                                        selected = selected,
                                        onClick = { navigateTab(item.route) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                                contentDescription = appStr(item.labelRes)
                                            )
                                        },
                                        label = { Text(appStr(item.labelRes)) },
                                        modifier = Modifier.testTag(item.tag)
                                    )
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            NavHost(
                                navController = navController,
                                startDestination = Routes.SPLASH
                            ) {
                                // 1. Splash
                                composable(Routes.SPLASH) {
                                    SplashScreen(
                                        onFinished = {
                                            navController.navigate(Routes.HOME) {
                                                popUpTo(Routes.SPLASH) { inclusive = true }
                                            }
                                        }
                                    )
                                }

                                // 2. Home
                                composable(Routes.HOME) {
                                    HomeScreen(
                                        viewModel = viewModel,
                                        onNavigateDiscover = { navController.navigate(Routes.DISCOVER) },
                                        onNavigateFiles = { navigateTab(Routes.FILES) },
                                        onNavigateSavedPrinters = { navigateTab(Routes.PRINTERS) },
                                        onNavigateAddPrinter = { navController.navigate(Routes.addPrinter()) },
                                        onNavigateHistory = { navigateTab(Routes.HISTORY) },
                                        onNavigateSettings = { navigateTab(Routes.SETTINGS) },
                                        onNavigateDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) },
                                        onNavigatePrinterDetails = { id ->
                                            navController.navigate(Routes.printerDetails(Uri.encode(id)))
                                        },
                                        onNavigateJobTracking = { id ->
                                            navController.navigate(Routes.jobTracking(Uri.encode(id)))
                                        }
                                    )
                                }

                                // 3. Files & Print
                                composable(Routes.FILES) {
                                    FilesAndPrintScreen(
                                        viewModel = viewModel,
                                        onNavigatePreview = { docId ->
                                            navController.navigate(Routes.preview(Uri.encode(docId)))
                                        },
                                        onNavigatePrintSettings = { printerId ->
                                            navController.navigate(Routes.printSettings(printerId?.let { Uri.encode(it) }))
                                        },
                                        onNavigateDiscover = { navController.navigate(Routes.DISCOVER) },
                                        onNavigateAddPrinter = { navController.navigate(Routes.addPrinter()) },
                                        onNavigateJobTracking = { jobId ->
                                            navController.navigate(Routes.jobTracking(Uri.encode(jobId)))
                                        }
                                    )
                                }

                                // 4. Document Preview
                                composable(
                                    route = Routes.PREVIEW,
                                    arguments = listOf(navArgument("docId") { type = NavType.StringType })
                                ) { entry ->
                                    val docId = Uri.decode(entry.arguments?.getString("docId").orEmpty())
                                    DocumentPreviewScreen(
                                        docId = docId,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                // 5. Discover Printers
                                composable(Routes.DISCOVER) {
                                    DiscoverPrintersScreen(
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                        onNavigateAddManual = { navController.navigate(Routes.addPrinter()) },
                                        onSavedToPrinters = { id ->
                                            navController.navigate(Routes.printerDetails(Uri.encode(id))) {
                                                popUpTo(Routes.DISCOVER) { inclusive = true }
                                            }
                                        }
                                    )
                                }

                                // 6. Saved Printers
                                composable(Routes.PRINTERS) {
                                    SavedPrintersScreen(
                                        viewModel = viewModel,
                                        onNavigateDiscover = { navController.navigate(Routes.DISCOVER) },
                                        onNavigateAddManual = { navController.navigate(Routes.addPrinter()) },
                                        onNavigateEditPrinter = { id ->
                                            navController.navigate(Routes.addPrinter(Uri.encode(id)))
                                        },
                                        onNavigatePrinterDetails = { id ->
                                            navController.navigate(Routes.printerDetails(Uri.encode(id)))
                                        }
                                    )
                                }

                                // 7. Add / Edit Printer Manually
                                composable(
                                    route = Routes.ADD_PRINTER,
                                    arguments = listOf(
                                        navArgument("printerId") {
                                            type = NavType.StringType
                                            nullable = true
                                            defaultValue = null
                                        }
                                    )
                                ) { entry ->
                                    val printerId = entry.arguments?.getString("printerId")?.let { Uri.decode(it) }
                                    AddEditPrinterScreen(
                                        existingPrinterId = printerId,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                        onSaved = { savedId ->
                                            navController.navigate(Routes.printerDetails(Uri.encode(savedId))) {
                                                popUpTo(Routes.ADD_PRINTER) { inclusive = true }
                                            }
                                        }
                                    )
                                }

                                // 8. Printer Details
                                composable(
                                    route = Routes.PRINTER_DETAILS,
                                    arguments = listOf(navArgument("printerId") { type = NavType.StringType })
                                ) { entry ->
                                    val printerId = Uri.decode(entry.arguments?.getString("printerId").orEmpty())
                                    PrinterDetailsScreen(
                                        printerId = printerId,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() },
                                        onEdit = { navController.navigate(Routes.addPrinter(Uri.encode(printerId))) },
                                        onOpenPrintSettings = {
                                            navController.navigate(Routes.printSettings(Uri.encode(printerId)))
                                        },
                                        onPrintWithPrinter = { navigateTab(Routes.FILES) }
                                    )
                                }

                                // 9. Print Settings
                                composable(
                                    route = Routes.PRINT_SETTINGS,
                                    arguments = listOf(
                                        navArgument("printerId") {
                                            type = NavType.StringType
                                            nullable = true
                                            defaultValue = null
                                        }
                                    )
                                ) { entry ->
                                    val printerId = entry.arguments?.getString("printerId")?.let { Uri.decode(it) }
                                    PrintSettingsScreen(
                                        printerId = printerId,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                // 10. Print Job Tracking
                                composable(
                                    route = Routes.JOB_TRACKING,
                                    arguments = listOf(navArgument("jobId") { type = NavType.StringType })
                                ) { entry ->
                                    val jobId = Uri.decode(entry.arguments?.getString("jobId").orEmpty())
                                    PrintJobTrackingScreen(
                                        jobId = jobId,
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                // 11. Print History
                                composable(Routes.HISTORY) {
                                    PrintHistoryScreen(
                                        viewModel = viewModel,
                                        onOpenJobDetails = { jobId ->
                                            navController.navigate(Routes.jobTracking(Uri.encode(jobId)))
                                        }
                                    )
                                }

                                // 12. General Settings
                                composable(Routes.SETTINGS) {
                                    GeneralSettingsScreen(
                                        viewModel = viewModel,
                                        onNavigatePrintDefaults = { navController.navigate(Routes.printSettings()) },
                                        onNavigateStorageBackup = { navController.navigate(Routes.STORAGE) },
                                        onNavigateHelpDiagnostics = { navController.navigate(Routes.DIAGNOSTICS) },
                                        onNavigateAbout = { navController.navigate(Routes.ABOUT) }
                                    )
                                }

                                // 13. Storage & Local Backup
                                composable(Routes.STORAGE) {
                                    StorageBackupScreen(
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
                                    )
                                }

                                // 14. About App
                                composable(Routes.ABOUT) {
                                    AboutScreen(onBack = { navController.popBackStack() })
                                }

                                // 15. Help & Diagnostics
                                composable(Routes.DIAGNOSTICS) {
                                    DiagnosticsScreen(
                                        viewModel = viewModel,
                                        onBack = { navController.popBackStack() }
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
