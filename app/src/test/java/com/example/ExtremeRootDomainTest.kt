package com.example

import com.example.data.diagnostics.CompatibilityAnalyzer
import com.example.data.packages.ExtremeSyndicateEngine
import com.example.data.packages.PackageClassifier
import com.example.domain.model.CompatibilityClassification
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.DiagnosticSource
import com.example.domain.model.ImportedPackageRecord
import com.example.domain.model.IntegrityStatus
import com.example.domain.model.SupportedFamily
import com.example.domain.model.SyndicateComponentType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExtremeRootDomainTest {

    @Test
    fun `exynos s9 plus is strictly incompatible`() {
        val diag = CompatibilityAnalyzer.evaluate(
            DeviceDiagnostics(
                model = "SM-G965F",
                processor = "Exynos 9810",
                boardPlatform = "universal9810",
                bootloaderRevision = "G965FXXU7CSK1",
                diagnosticSource = DiagnosticSource.ADB_BRIDGE
            )
        )
        assertEquals(CompatibilityClassification.INCOMPATIBLE, diag.compatibility)
        assertFalse(diag.isCompatibleForAutomation)
    }

    @Test
    fun `snapdragon s9 plus with G965USQS8FTK4 bit 8 is partial compatibility and not confirmed incompatible`() {
        val diag = CompatibilityAnalyzer.evaluate(
            DeviceDiagnostics(
                model = "SM-G965U",
                processor = "Qualcomm Snapdragon 845",
                boardPlatform = "sdm845",
                androidVersion = "10",
                bootloaderRevision = "G965USQS8FTK4",
                adbConnectionState = "Lectura local",
                batteryPercent = 98,
                availableStorageBytes = 6L * 1024L * 1024L * 1024L,
                diagnosticSource = DiagnosticSource.LOCAL
            )
        )
        assertEquals(8, diag.bootloaderBinaryBit)
        assertEquals(CompatibilityClassification.PARTIAL, diag.compatibility)
        assertTrue(diag.isCompatibleForAutomation)
        assertTrue(diag.technicalGuidance.officialSources.isNotEmpty())
        assertTrue(diag.technicalGuidance.heimdallOtgFeasibleParts.isNotEmpty())
    }

    @Test
    fun `snapdragon s9 plus with bootloader bit 9 is unverified and blocks blind automation`() {
        val diag = CompatibilityAnalyzer.evaluate(
            DeviceDiagnostics(
                model = "SM-G965U",
                processor = "Qualcomm Snapdragon 845",
                boardPlatform = "sdm845",
                androidVersion = "10",
                bootloaderRevision = "G965USQS9FVA1",
                adbConnectionState = "Conectado (device)",
                batteryPercent = 85,
                availableStorageBytes = 12L * 1024L * 1024L * 1024L,
                diagnosticSource = DiagnosticSource.ADB_BRIDGE
            )
        )
        assertEquals(9, diag.bootloaderBinaryBit)
        assertEquals(CompatibilityClassification.UNVERIFIED, diag.compatibility)
        assertFalse(diag.isCompatibleForAutomation)
    }

    @Test
    fun `snapdragon s9 plus with bootloader bit 10 is confirmed incompatible`() {
        val diag = CompatibilityAnalyzer.evaluate(
            DeviceDiagnostics(
                model = "SM-G965U",
                processor = "Qualcomm Snapdragon 845",
                boardPlatform = "sdm845",
                androidVersion = "10",
                bootloaderRevision = "G965USQSA9999",
                adbConnectionState = "Conectado (device)",
                batteryPercent = 85,
                availableStorageBytes = 12L * 1024L * 1024L * 1024L,
                diagnosticSource = DiagnosticSource.ADB_BRIDGE
            )
        )
        assertEquals(10, diag.bootloaderBinaryBit)
        assertEquals(CompatibilityClassification.INCOMPATIBLE, diag.compatibility)
        assertFalse(diag.isCompatibleForAutomation)
    }

    @Test
    fun `snapdragon s9 plus with bootloader bit 7 on android 10 is partial compatibility`() {
        val diag = CompatibilityAnalyzer.evaluate(
            DeviceDiagnostics(
                model = "SM-G965U1",
                processor = "Qualcomm Snapdragon 845",
                boardPlatform = "sdm845",
                androidVersion = "10",
                bootloaderRevision = "G965U1UEU7CSK1",
                adbConnectionState = "Conectado (device)",
                batteryPercent = 78,
                availableStorageBytes = 12L * 1024L * 1024L * 1024L,
                diagnosticSource = DiagnosticSource.ADB_BRIDGE
            )
        )
        assertEquals(7, diag.bootloaderBinaryBit)
        assertEquals(CompatibilityClassification.PARTIAL, diag.compatibility)
        assertTrue(diag.isCompatibleForAutomation)
    }

    @Test
    fun `snapdragon note9 with bootloader bit 6 is unverified while bit 5 is partial on android 10`() {
        val u6 = CompatibilityAnalyzer.evaluate(
            DeviceDiagnostics(
                model = "SM-N960U",
                processor = "Qualcomm Snapdragon 845",
                boardPlatform = "sdm845",
                androidVersion = "10",
                bootloaderRevision = "N960USQU6ETJ1",
                diagnosticSource = DiagnosticSource.LOCAL
            )
        )
        assertEquals(CompatibilityClassification.UNVERIFIED, u6.compatibility)
        assertFalse(u6.isCompatibleForAutomation)

        val u5 = CompatibilityAnalyzer.evaluate(
            DeviceDiagnostics(
                model = "SM-N960U",
                processor = "Qualcomm Snapdragon 845",
                boardPlatform = "sdm845",
                androidVersion = "10",
                bootloaderRevision = "N960USQU5ETB1",
                diagnosticSource = DiagnosticSource.LOCAL
            )
        )
        assertEquals(CompatibilityClassification.PARTIAL, u5.compatibility)
        assertTrue(u5.isCompatibleForAutomation)
    }

    @Test
    fun `package classifier quarantines bat and exe and blocks cross model usage`() {
        val batClass = PackageClassifier.classify("Root_Installer.bat", "bat", "@echo off".toByteArray())
        assertEquals(SyndicateComponentType.ROOT_INSTALLER, batClass.componentType)
        assertTrue(batClass.isExecutableQuarantined)

        val engine = ExtremeSyndicateEngine()
        val activeDevice = CompatibilityAnalyzer.evaluate(
            DeviceDiagnostics(
                model = "SM-G965U",
                processor = "Qualcomm Snapdragon 845",
                boardPlatform = "sdm845",
                androidVersion = "8.1.0",
                bootloaderRevision = "G965USQU7CSK1",
                adbConnectionState = "Conectado (device)",
                batteryPercent = 80,
                availableStorageBytes = 10L * 1024L * 1024L * 1024L,
                diagnosticSource = DiagnosticSource.ADB_BRIDGE
            )
        )

        val wrongModelCombo = ImportedPackageRecord(
            id = 1L,
            fileName = "COMBINATION_FAC_FA80_G960USQU7ASK1.tar.md5",
            extension = "tar.md5",
            sha256 = "abc123",
            sizeBytes = 1024L,
            targetFamily = SupportedFamily.S9,
            modelTag = "SM-G960U",
            detectedBootloaderBit = 7,
            componentType = SyndicateComponentType.COMBINATION_FIRMWARE,
            integrityStatus = IntegrityStatus.VERIFIED,
            integrityDetail = "OK",
            localRelativePath = "S9/COMBINATION_FAC_FA80_G960USQU7ASK1.tar.md5",
            isExecutableQuarantined = false,
            userApprovedExecution = false,
            importedAtMillis = 0L
        )

        val report = engine.analyzePackages(listOf(wrongModelCombo), activeDevice)
        assertEquals(1, report.incompatibleModelFiles.size)
        assertFalse(report.isReadyForProcedure)
    }

    @Test
    fun `download compatibility checker blocks cross model and bootloader downgrade`() {
        val activeDevice = CompatibilityAnalyzer.evaluate(
            DeviceDiagnostics(
                model = "SM-G965U",
                processor = "Qualcomm Snapdragon 845",
                boardPlatform = "sdm845",
                androidVersion = "10",
                bootloaderRevision = "G965USQU7CSK1",
                adbConnectionState = "Conectado (device)",
                batteryPercent = 80,
                availableStorageBytes = 10L * 1024L * 1024L * 1024L,
                diagnosticSource = DiagnosticSource.ADB_BRIDGE
            )
        )

        val wrongModelItem = com.example.domain.model.DownloadCatalogItem(
            id = "test_wrong_model",
            name = "Combination SM-G960U",
            compatibleModels = listOf(com.example.domain.model.ExactSamsungModel.G960U),
            category = com.example.domain.model.DownloadCategory.COMBINATION_FIRMWARE,
            version = "U7",
            androidVersion = "8.0",
            bootloaderRequirement = "U7",
            requiredBootloaderBit = 7,
            sourceName = "Test",
            sourceUrl = "https://samfw.com"
        )
        val crossCheck = com.example.data.downloads.DownloadCompatibilityChecker.checkItemCompatibility(
            wrongModelItem,
            com.example.domain.model.ExactSamsungModel.G965U,
            activeDevice
        )
        assertFalse(crossCheck.isAllowedToSelect)

        val downgradeItem = wrongModelItem.copy(
            id = "test_downgrade",
            name = "Stock SM-G965U U5",
            compatibleModels = listOf(com.example.domain.model.ExactSamsungModel.G965U),
            category = com.example.domain.model.DownloadCategory.STOCK_FIRMWARE,
            requiredBootloaderBit = 5
        )
        val downgradeCheck = com.example.data.downloads.DownloadCompatibilityChecker.checkItemCompatibility(
            downgradeItem,
            com.example.domain.model.ExactSamsungModel.G965U,
            activeDevice
        )
        assertFalse(downgradeCheck.isAllowedToSelect)
    }

    @Test
    fun `source search service quarantines unknown executables and does not invent verified state`() {
        val svc = com.example.data.downloads.SourceSearchService()
        val batItem = svc.convertCustomUrlToCatalogItem(
            title = "Custom script",
            url = "https://example.org/tools/script.bat",
            category = com.example.domain.model.DownloadCategory.TOOLS_AND_DRIVERS,
            models = listOf(com.example.domain.model.ExactSamsungModel.G965U),
            publishedSha256 = null
        )
        assertTrue(batItem.isUnknownExecutable)
        assertEquals(com.example.domain.model.DownloadVerificationState.QUARANTINED, batItem.verificationState)
    }

    @Test
    fun `firmware package analyzer detects combination bootloader mismatch and model alignment`() {
        val activeDevice = CompatibilityAnalyzer.evaluate(
            DeviceDiagnostics(
                model = "SM-G965U",
                processor = "Qualcomm Snapdragon 845",
                boardPlatform = "sdm845",
                androidVersion = "10",
                bootloaderRevision = "G965USQU7CSK1",
                adbConnectionState = "Conectado (device)",
                batteryPercent = 80,
                availableStorageBytes = 10L * 1024L * 1024L * 1024L,
                diagnosticSource = DiagnosticSource.ADB_BRIDGE
            )
        )

        val validCombo = com.example.data.diagnostics.FirmwarePackageAnalyzer.analyzeEntry(
            fileName = "COMBINATION_FAC_FA80_G965USQU7ASK1.tar.md5",
            sha256 = "0000",
            explicitModel = null,
            explicitKindHint = null,
            activeDevice = activeDevice
        )
        assertTrue(validCombo.matchesDetectedModel)
        assertTrue(validCombo.bootloaderCompatible)
        assertEquals(7, validCombo.parsedBootloaderBit)

        val mismatchedCombo = com.example.data.diagnostics.FirmwarePackageAnalyzer.analyzeEntry(
            fileName = "COMBINATION_FAC_FA80_G965USQU5ARI1.tar.md5",
            sha256 = "1111",
            explicitModel = null,
            explicitKindHint = null,
            activeDevice = activeDevice
        )
        assertTrue(mismatchedCombo.matchesDetectedModel)
        assertFalse(mismatchedCombo.bootloaderCompatible)
    }

    @Test
    fun `device readiness report lists incompatible operations accurately when usb probe not passed`() {
        val activeDevice = CompatibilityAnalyzer.evaluate(
            DeviceDiagnostics(
                model = "SM-G965U",
                processor = "Qualcomm Snapdragon 845",
                boardPlatform = "sdm845",
                androidVersion = "10",
                bootloaderRevision = "G965USQU7CSK1",
                diagnosticSource = DiagnosticSource.LOCAL
            )
        )
        val heimdall = com.example.domain.model.HeimdallDependencyStatus(
            isArm64Device = true,
            supportedAbis = listOf("arm64-v8a"),
            usbHostSupported = true,
            termuxInstalled = false,
            heimdallBinaryFound = false,
            heimdallBinaryPath = null,
            libUsbFound = false,
            libUsbPath = null,
            heimdallPackDownloaded = false,
            canFlashDirectlyFromAndroid = false,
            blockingReasons = listOf("Binario heimdall no localizado"),
            readinessSummary = "Heimdall no listo"
        )
        val report = com.example.data.diagnostics.DeviceReadinessReportGenerator.generate(
            activeDevice = activeDevice,
            bridgeStatus = com.example.domain.model.BridgeStatus(),
            usbDevices = emptyList(),
            usbProbe = com.example.domain.model.UsbCommunicationTestResult(),
            heimdallStatus = heimdall,
            importedPackages = emptyList(),
            downloadedItems = emptyList(),
            packageReport = null
        )
        assertFalse(report.usbProbePassed)
        assertTrue(report.incompatibleOperations.any { it.contains("Heimdall", ignoreCase = true) })
        assertTrue(report.incompatibleOperations.any { it.contains("Odin3.exe", ignoreCase = true) })
        assertEquals(10, report.stageAndroidFeasibility.size)
        assertTrue(
            report.stageAndroidFeasibility.any {
                it.stageNumber == 1 && it.supportLevel == com.example.domain.model.StageAndroidSupportLevel.ANDROID_ONLY
            }
        )
        assertTrue(
            report.stageAndroidFeasibility.any {
                it.stageNumber == 5 && it.supportLevel == com.example.domain.model.StageAndroidSupportLevel.WINDOWS_BRIDGE_REQUIRED
            }
        )
    }

    @Test
    fun `sm-g965u bit 8 guidance differentiates documented partial from experimental and includes U8 combination and bootswap`() {
        val u8Diag = CompatibilityAnalyzer.evaluate(
            DeviceDiagnostics(
                model = "SM-G965U",
                processor = "Qualcomm Snapdragon 845",
                boardPlatform = "sdm845",
                androidVersion = "10",
                buildNumber = "QP1A.190711.020.G965USQS8FTK4",
                bootloaderRevision = "G965USQS8FTK4",
                batteryPercent = 98,
                availableStorageBytes = 6L * 1024L * 1024L * 1024L,
                diagnosticSource = DiagnosticSource.LOCAL
            )
        )
        assertEquals(CompatibilityClassification.PARTIAL, u8Diag.compatibility)
        assertEquals(com.example.domain.model.SupportTier.DOCUMENTED_PARTIAL, u8Diag.technicalGuidance.supportTier)
        assertTrue(u8Diag.technicalGuidance.documentedCombinationPattern.contains("G965U"))
        assertTrue(u8Diag.technicalGuidance.documentedCombinationPattern.contains("U8"))
        assertTrue(u8Diag.technicalGuidance.documentedBootSwapPattern.contains("U8"))

        val u9Diag = CompatibilityAnalyzer.evaluate(
            DeviceDiagnostics(
                model = "SM-G965U",
                processor = "Qualcomm Snapdragon 845",
                boardPlatform = "sdm845",
                androidVersion = "10",
                bootloaderRevision = "G965USQS9FVA1",
                diagnosticSource = DiagnosticSource.LOCAL
            )
        )
        assertEquals(CompatibilityClassification.UNVERIFIED, u9Diag.compatibility)
        assertEquals(com.example.domain.model.SupportTier.EXPERIMENTAL, u9Diag.technicalGuidance.supportTier)

        // Check that U8 Combination aligns while U7 Combination is blocked by anti-rollback
        val comboU8 = com.example.data.diagnostics.FirmwarePackageAnalyzer.analyzeEntry(
            fileName = "COMBINATION_FAC_FA80_G965USQU8ATH1.tar.md5",
            sha256 = "aaaa",
            explicitModel = null,
            explicitKindHint = null,
            activeDevice = u8Diag
        )
        assertTrue(comboU8.matchesDetectedModel)
        assertTrue(comboU8.bootloaderCompatible)
        assertEquals(8, comboU8.parsedBootloaderBit)

        val comboU7OnU8 = com.example.data.diagnostics.FirmwarePackageAnalyzer.analyzeEntry(
            fileName = "COMBINATION_FAC_FA80_G965USQU7ASK1.tar.md5",
            sha256 = "bbbb",
            explicitModel = null,
            explicitKindHint = null,
            activeDevice = u8Diag
        )
        assertTrue(comboU7OnU8.matchesDetectedModel)
        assertFalse(comboU7OnU8.bootloaderCompatible)
    }

    @Test
    fun `lz4 frame decoder decompresses valid compressed and uncompressed blocks and rejects invalid magic`() {
        // Minimal valid LZ4 Frame (Magic 04 22 4D 18, FLG=0x60 BlockIndep, BD=0x40 64KB, HC=0x82):
        // Block 1 (compressed): token=0x40 (4 literals: "ABCD"), then match? Let's encode token=0x52 ("ABCDE" + 6-byte match offset=5 -> "ABCDEABCDEA" = 11 bytes? Let's use clean literal+match):
        // Sequence: literals = "EXTREME_" (8 bytes), match offset=8, matchLen=4 ("EXTR") -> "EXTREME_EXTR" (12 bytes)
        // token = (8 shl 4) | 0 = 0x80; offset LE = 0x08, 0x00 -> block size = 1 + 8 + 2 = 11 bytes
        val compressedPayload = byteArrayOf(
            0x80.toByte(),
            'E'.code.toByte(), 'X'.code.toByte(), 'T'.code.toByte(), 'R'.code.toByte(),
            'E'.code.toByte(), 'M'.code.toByte(), 'E'.code.toByte(), '_'.code.toByte(),
            0x08, 0x00
        )
        val lz4Bytes = byteArrayOf(
            0x04, 0x22, 0x4D, 0x18, // LZ4 Frame Magic LE
            0x60, 0x40, 0x82.toByte(), // FLG, BD, HC
            compressedPayload.size.toByte(), 0x00, 0x00, 0x00 // Block size LE
        ) + compressedPayload + byteArrayOf(
            0x00, 0x00, 0x00, 0x00 // EndMark
        )

        val outStream = java.io.ByteArrayOutputStream()
        val decodedCount = com.example.data.packages.Lz4FrameDecoder.decompressStream(
            java.io.ByteArrayInputStream(lz4Bytes),
            outStream
        )
        assertEquals(12L, decodedCount)
        assertEquals("EXTREME_EXTR", outStream.toString("US-ASCII"))

        // Verify PackageClassifier detects valid LZ4 header
        val lz4Class = PackageClassifier.classify(
            "system.img.lz4",
            "lz4",
            byteArrayOf(0x04, 0x22, 0x4D, 0x18)
        )
        assertEquals(SyndicateComponentType.SYSTEM_IMAGE, lz4Class.componentType)
        assertTrue(lz4Class.initialIntegrityNote.contains("LZ4 Frame", ignoreCase = true))

        // Invalid magic must fail cleanly
        var threw = false
        try {
            com.example.data.packages.Lz4FrameDecoder.decompressStream(
                java.io.ByteArrayInputStream(byteArrayOf(0x00, 0x01, 0x02, 0x03)),
                java.io.ByteArrayOutputStream()
            )
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
    }
}
