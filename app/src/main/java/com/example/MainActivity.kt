package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.ui.Modifier
import com.example.domain.model.DownloadCatalogItem
import com.example.ui.AdvancedDiagnosticsViewModel
import com.example.ui.DownloadCenterViewModel
import com.example.ui.ExtremeRootApp
import com.example.ui.ExtremeRootViewModel
import com.example.ui.theme.ExtremeRootTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {

    private val viewModel: ExtremeRootViewModel by viewModels()
    private val downloadViewModel: DownloadCenterViewModel by viewModels()
    private val diagnosticsViewModel: AdvancedDiagnosticsViewModel by viewModels()
    private var pendingUsbOtgTarget: DownloadCatalogItem? = null

    private val openPackagesLauncher = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.importPackages(uris)
        }
    }

    private val openUsbOtgFileLauncher = registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        val target = pendingUsbOtgTarget
        pendingUsbOtgTarget = null
        if (uri != null && target != null) {
            downloadViewModel.importFromUsbOtg(uri, target, viewModel.uiState.value.diagnostics)
        }
    }

    private val exportLogsLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            viewModel.exportLogsToUri(uri)
        }
    }

    private val exportReadinessLauncher = registerForActivityResult(
        ActivityResultContracts.CreateDocument("text/plain")
    ) { uri ->
        if (uri != null) {
            diagnosticsViewModel.exportTechnicalReportToUri(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ExtremeRootTheme {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .windowInsetsPadding(WindowInsets.safeDrawing)
                ) {
                    ExtremeRootApp(
                        viewModel = viewModel,
                        downloadViewModel = downloadViewModel,
                        diagnosticsViewModel = diagnosticsViewModel,
                        onRequestPackageImport = {
                            openPackagesLauncher.launch(arrayOf("*/*"))
                        },
                        onRequestUsbOtgImport = { item ->
                            pendingUsbOtgTarget = item
                            openUsbOtgFileLauncher.launch(arrayOf("*/*"))
                        },
                        onRequestLogExport = {
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            exportLogsLauncher.launch("extremeroot_logs_$stamp.txt")
                        },
                        onRequestReadinessExport = {
                            val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
                            exportReadinessLauncher.launch("readiness_report_$stamp.txt")
                        }
                    )
                }
            }
        }
    }
}
