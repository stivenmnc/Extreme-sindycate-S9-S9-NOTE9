package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.domain.model.DownloadCatalogItem
import com.example.ui.components.FlashConfirmationDialog
import com.example.ui.screens.AdvancedDiagnosticsScreen
import com.example.ui.screens.BridgeScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DownloadCenterScreen
import com.example.ui.screens.LogsScreen
import com.example.ui.screens.PackagesScreen
import com.example.ui.screens.ProcedureScreen
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.ElectricBlue
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.TextSecondary

sealed class ExtremeDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    data object Dashboard : ExtremeDestination("dashboard", "Panel", Icons.Filled.Dashboard)
    data object Downloads : ExtremeDestination("downloads", "Descargas", Icons.Filled.CloudDownload)
    data object Packages : ExtremeDestination("packages", "Paquetes", Icons.Filled.FolderZip)
    data object Procedure : ExtremeDestination("procedure", "Asistente", Icons.Filled.Build)
    data object AdvancedDiagnostics : ExtremeDestination("diagnostics3", "Diag 3.0", Icons.Filled.Radar)
    data object Bridge : ExtremeDestination("bridge", "Bridge PC", Icons.Filled.Computer)
    data object Logs : ExtremeDestination("logs", "Registros", Icons.Filled.Description)
}

@Composable
fun ExtremeRootApp(
    viewModel: ExtremeRootViewModel,
    downloadViewModel: DownloadCenterViewModel,
    diagnosticsViewModel: AdvancedDiagnosticsViewModel,
    onRequestPackageImport: () -> Unit,
    onRequestUsbOtgImport: (DownloadCatalogItem) -> Unit,
    onRequestLogExport: () -> Unit,
    onRequestReadinessExport: () -> Unit
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val downloadState by downloadViewModel.uiState.collectAsStateWithLifecycle()
    val advState by diagnosticsViewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val compactDestinations = remember {
        listOf(
            ExtremeDestination.Dashboard,
            ExtremeDestination.Downloads,
            ExtremeDestination.Packages,
            ExtremeDestination.Procedure,
            ExtremeDestination.Logs
        )
    }
    val expandedDestinations = remember {
        listOf(
            ExtremeDestination.Dashboard,
            ExtremeDestination.Downloads,
            ExtremeDestination.Packages,
            ExtremeDestination.Procedure,
            ExtremeDestination.AdvancedDiagnostics,
            ExtremeDestination.Bridge,
            ExtremeDestination.Logs
        )
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: ExtremeDestination.Dashboard.route

    LaunchedEffect(state.diagnostics.model) {
        downloadViewModel.syncSelectedModelWithDevice(state.diagnostics)
    }

    LaunchedEffect(state.snackbarMessage) {
        val msg = state.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    LaunchedEffect(downloadState.snackbarMessage) {
        val msg = downloadState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            downloadViewModel.clearSnackbar()
        }
    }

    LaunchedEffect(advState.snackbarMessage) {
        val msg = advState.snackbarMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            diagnosticsViewModel.clearSnackbar()
        }
    }

    fun navigateTo(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    state.activeConfirmation?.let { pendingRequest ->
        FlashConfirmationDialog(
            request = pendingRequest,
            onConfirm = { viewModel.confirmAndExecutePendingFlash() },
            onDismiss = { viewModel.dismissPendingFlash() }
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = ObsidianBlack,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavigationRail) {
                    NavigationBar(
                        containerColor = DeepCarbon,
                        tonalElevation = 0.dp
                    ) {
                        compactDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = dest.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = ElectricBlue,
                                    selectedTextColor = ElectricBlue,
                                    indicatorColor = ElectricBlue.copy(alpha = 0.16f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("nav_${dest.route}")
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
                        containerColor = DeepCarbon
                    ) {
                        expandedDestinations.forEach { dest ->
                            val selected = currentRoute == dest.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest.route) },
                                icon = {
                                    Icon(
                                        imageVector = dest.icon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricBlue,
                                    selectedTextColor = ElectricBlue,
                                    indicatorColor = ElectricBlue.copy(alpha = 0.16f),
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ExtremeDestination.Dashboard.route,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ExtremeDestination.Dashboard.route) {
                        DashboardScreen(
                            state = state,
                            onConnectSamsung = {
                                if (state.bridgeStatus.isConnected) {
                                    viewModel.detectDevice(preferBridge = true)
                                } else {
                                    navigateTo(ExtremeDestination.Bridge.route)
                                }
                            },
                            onOpenBridgePc = { navigateTo(ExtremeDestination.Bridge.route) },
                            onOpenDownloadCenter = { navigateTo(ExtremeDestination.Downloads.route) },
                            onOpenAdvancedDiagnostics = {
                                diagnosticsViewModel.generateReadinessReport(
                                    activeDevice = state.diagnostics,
                                    bridgeStatus = state.bridgeStatus,
                                    importedPackages = state.importedPackages,
                                    downloadedItems = downloadState.catalogItems,
                                    packageReport = state.verificationReport,
                                    saveToWorkspaceLogs = false
                                )
                                navigateTo(ExtremeDestination.AdvancedDiagnostics.route)
                            },
                            onDetectDevice = { viewModel.detectDevice(preferBridge = true) },
                            onImportSyndicate = { onRequestPackageImport() },
                            onVerifyFiles = {
                                viewModel.verifyAllImportedPackages()
                                navigateTo(ExtremeDestination.Packages.route)
                            },
                            onPrepareRoot = {
                                viewModel.prepareRootEnvironment()
                                navigateTo(ExtremeDestination.Procedure.route)
                            },
                            onStartProcedure = {
                                navigateTo(ExtremeDestination.Procedure.route)
                            },
                            onViewLogs = { navigateTo(ExtremeDestination.Logs.route) },
                            onVerifyRoot = {
                                viewModel.verifyRootStatus()
                                navigateTo(ExtremeDestination.Logs.route)
                            }
                        )
                    }

                    composable(ExtremeDestination.Downloads.route) {
                        val stageMatrix = remember(downloadState.catalogItems, state.diagnostics, downloadState.selectedExactModel) {
                            downloadViewModel.buildOriginalSyndicateStageMatrix(
                                downloadState.catalogItems,
                                state.diagnostics
                            )
                        }
                        DownloadCenterScreen(
                            state = downloadState,
                            activeDevice = state.diagnostics,
                            stageMatrix = stageMatrix,
                            onSelectFilter = { downloadViewModel.selectFilter(it) },
                            onSelectModel = { downloadViewModel.selectExactModel(it) },
                            onSearchQueryChange = { downloadViewModel.updateSearchQuery(it) },
                            onSearchGitHub = { downloadViewModel.searchGitHub(it) },
                            onInspectRepo = { downloadViewModel.inspectRepoReleases(it) },
                            onAddGitHubAsset = { asset, repo, cat, model ->
                                downloadViewModel.addGitHubAssetToCatalog(asset, repo, cat, model)
                            },
                            onAddCustomSource = { title, url, cat, model, sha ->
                                downloadViewModel.addCustomSource(title, url, cat, model, sha)
                            },
                            onRemoveSource = { downloadViewModel.removeSource(it) },
                            onVerifyAllSources = { downloadViewModel.verifyAllSources() },
                            onRefreshHeimdall = { downloadViewModel.refreshHeimdallReleases() },
                            onStartOrResumeDownload = { item ->
                                downloadViewModel.startOrResumeDownload(item, state.diagnostics)
                            },
                            onPauseDownload = { downloadViewModel.pauseDownload(it) },
                            onCancelDownload = { downloadViewModel.cancelDownload(it) },
                            onVerifyItem = { downloadViewModel.verifyDownloadedItem(it) },
                            onVerifyAllFiles = { downloadViewModel.verifyAllDownloadedFiles() },
                            onImportUsbOtgForItem = onRequestUsbOtgImport
                        )
                    }

                    composable(ExtremeDestination.AdvancedDiagnostics.route) {
                        AdvancedDiagnosticsScreen(
                            state = advState,
                            onRefreshScan = { diagnosticsViewModel.refreshUsbAndHeimdall() },
                            onRequestUsbPermission = { diagnosticsViewModel.requestUsbPermission(it) },
                            onRunNonDestructiveProbe = {
                                diagnosticsViewModel.runNonDestructiveUsbTest(
                                    activeDevice = state.diagnostics,
                                    bridgeStatus = state.bridgeStatus,
                                    importedPackages = state.importedPackages,
                                    downloadedItems = downloadState.catalogItems,
                                    packageReport = state.verificationReport
                                )
                            },
                            onGenerateReport = {
                                diagnosticsViewModel.generateReadinessReport(
                                    activeDevice = state.diagnostics,
                                    bridgeStatus = state.bridgeStatus,
                                    importedPackages = state.importedPackages,
                                    downloadedItems = downloadState.catalogItems,
                                    packageReport = state.verificationReport,
                                    saveToWorkspaceLogs = true
                                )
                            },
                            onExportReport = onRequestReadinessExport
                        )
                    }

                    composable(ExtremeDestination.Packages.route) {
                        PackagesScreen(
                            state = state,
                            onSelectFamily = { viewModel.selectTargetFamily(it) },
                            onImportClick = onRequestPackageImport,
                            onVerifyClick = { viewModel.verifyAllImportedPackages() },
                            onApproveExecutable = { viewModel.approveQuarantinedExecutable(it) },
                            onDeleteRecord = { viewModel.deletePackage(it) }
                        )
                    }

                    composable(ExtremeDestination.Procedure.route) {
                        ProcedureScreen(
                            state = state,
                            onExecuteStage = { stage ->
                                // Require non-destructive USB probe or active Bridge USB/ADB before flashing stages
                                val usbOrBridgeVerified = advState.usbProbeResult.passed ||
                                    (state.bridgeStatus.isConnected && state.bridgeStatus.adbAvailable)
                                if (stage.requiresFlashConfirmation && !usbOrBridgeVerified) {
                                    diagnosticsViewModel.runNonDestructiveUsbTest(
                                        activeDevice = state.diagnostics,
                                        bridgeStatus = state.bridgeStatus,
                                        importedPackages = state.importedPackages,
                                        downloadedItems = downloadState.catalogItems,
                                        packageReport = state.verificationReport
                                    )
                                }
                                viewModel.requestStageExecution(stage)
                            }
                        )
                    }

                    composable(ExtremeDestination.Bridge.route) {
                        BridgeScreen(
                            state = state,
                            onSaveAndConnect = { viewModel.saveAndTestBridge(it) }
                        )
                    }

                    composable(ExtremeDestination.Logs.route) {
                        LogsScreen(
                            state = state,
                            onVerifyRoot = { viewModel.verifyRootStatus() },
                            onExportLogs = onRequestLogExport,
                            onClearLogs = { viewModel.clearLogs() }
                        )
                    }
                }
            }
        }
    }
}
