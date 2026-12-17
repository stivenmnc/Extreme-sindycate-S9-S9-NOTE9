package com.example.data.downloads

import com.example.domain.model.ArtifactOriginKind
import com.example.domain.model.DownloadCatalogItem
import com.example.domain.model.DownloadCategory
import com.example.domain.model.DownloadVerificationState
import com.example.domain.model.ExactSamsungModel
import com.example.domain.model.SourceEntry
import com.example.domain.model.SourceType

object CanonicalCatalogSeed {

    fun defaultSources(): List<SourceEntry> = listOf(
        SourceEntry(
            id = "src_android_platform_tools",
            title = "Android Developers — Platform Tools (ADB & Fastboot)",
            url = "https://developer.android.com/tools/releases/platform-tools",
            sourceType = SourceType.OFFICIAL_PORTAL,
            priorityRank = 1,
            provenanceNote = "Repositorio oficial de Google para ADB y Fastboot."
        ),
        SourceEntry(
            id = "src_heimdall_github",
            title = "GitHub — Benjamin-Dobell/Heimdall (Repositorio oficial)",
            url = "https://github.com/Benjamin-Dobell/Heimdall",
            sourceType = SourceType.GITHUB_REPO,
            priorityRank = 2,
            provenanceNote = "Código fuente y releases oficiales de Heimdall."
        ),
        SourceEntry(
            id = "src_heimdall_termux_noroot",
            title = "GitHub — Heimdall-Termux-NoRoot (OTG Android vía termux-usb)",
            url = "https://github.com/sameenataj427-collab/Heimdall-Termux-NoRoot",
            sourceType = SourceType.GITHUB_REPO,
            priorityRank = 2,
            provenanceNote = "Wrapper comunitario ARM64 para ejecutar Heimdall en Android mediante termux-usb sin root."
        ),
        SourceEntry(
            id = "src_samsung_usb_drivers",
            title = "Samsung Developers — Android USB Driver Oficial",
            url = "https://developer.samsung.com/android-usb-driver",
            sourceType = SourceType.OFFICIAL_PORTAL,
            priorityRank = 3,
            provenanceNote = "Portal oficial de Samsung para controladores USB ADB / Download Mode."
        ),
        SourceEntry(
            id = "src_xda_s9",
            title = "XDA Developers — Samsung Galaxy S9 (Snapdragon) Desarrollo",
            url = "https://xdaforums.com/c/samsung-galaxy-s9.7634/",
            sourceType = SourceType.DOCUMENTATION,
            priorityRank = 4,
            provenanceNote = "Documentación técnica e hilos originales [2022][ROOT] Extreme Syndicate S9."
        ),
        SourceEntry(
            id = "src_xda_s9_plus",
            title = "XDA Developers — Samsung Galaxy S9+ (Snapdragon) Desarrollo",
            url = "https://xdaforums.com/c/samsung-galaxy-s9-plus.7635/",
            sourceType = SourceType.DOCUMENTATION,
            priorityRank = 4,
            provenanceNote = "Documentación técnica e hilos originales [2022][ROOT] Extreme Syndicate S9+ (U7/U8)."
        ),
        SourceEntry(
            id = "src_xda_note9",
            title = "XDA Developers — Samsung Galaxy Note9 (Snapdragon) Desarrollo",
            url = "https://xdaforums.com/c/samsung-galaxy-note-9.8012/",
            sourceType = SourceType.DOCUMENTATION,
            priorityRank = 4,
            provenanceNote = "Documentación técnica e hilos originales Extreme Syndicate Note9."
        ),
        SourceEntry(
            id = "src_samfw_portal",
            title = "SamFW — Portal de referencia Stock & Combination Samsung",
            url = "https://samfw.com/",
            sourceType = SourceType.OFFICIAL_PORTAL,
            priorityRank = 5,
            provenanceNote = "Fuente reconocida para consultar revisiones de firmware Samsung."
        )
    ).map { it.copy(isBuiltIn = true) }

    fun defaultCatalogItems(): List<DownloadCatalogItem> {
        val items = mutableListOf<DownloadCatalogItem>()

        // 1. Real direct canonical tools (Google Platform Tools + Heimdall official GitHub)
        items.add(
            DownloadCatalogItem(
                id = "tool_adb_platform_tools_win",
                name = "Android Platform Tools (ADB/Fastboot Windows)",
                compatibleModels = ExactSamsungModel.entries,
                category = DownloadCategory.TOOLS_AND_DRIVERS,
                version = "latest",
                androidVersion = "Todas",
                bootloaderRequirement = "No aplica (herramienta PC)",
                cscInfo = "Universal",
                sourceName = "Google Android Developers",
                sourceUrl = "https://developer.android.com/tools/releases/platform-tools",
                directDownloadUrl = "https://dl.google.com/android/repository/platform-tools-latest-windows.zip",
                originKind = ArtifactOriginKind.ORIGINAL,
                verificationState = DownloadVerificationState.LINK_CHECKED,
                stageNumberHint = 4
            )
        )
        items.add(
            DownloadCatalogItem(
                id = "tool_adb_platform_tools_linux",
                name = "Android Platform Tools (ADB/Fastboot Linux/ARM)",
                compatibleModels = ExactSamsungModel.entries,
                category = DownloadCategory.TOOLS_AND_DRIVERS,
                version = "latest",
                androidVersion = "Todas",
                bootloaderRequirement = "No aplica",
                cscInfo = "Universal",
                sourceName = "Google Android Developers",
                sourceUrl = "https://developer.android.com/tools/releases/platform-tools",
                directDownloadUrl = "https://dl.google.com/android/repository/platform-tools-latest-linux.zip",
                originKind = ArtifactOriginKind.ORIGINAL,
                verificationState = DownloadVerificationState.LINK_CHECKED,
                stageNumberHint = 4
            )
        )
        items.add(
            DownloadCatalogItem(
                id = "tool_samsung_usb_driver_portal",
                name = "Samsung Android USB Driver (Portal oficial)",
                compatibleModels = ExactSamsungModel.entries,
                category = DownloadCategory.TOOLS_AND_DRIVERS,
                version = "Oficial Samsung",
                androidVersion = "Windows 10/11",
                bootloaderRequirement = "No aplica",
                cscInfo = "Universal",
                sourceName = "Samsung Developers",
                sourceUrl = "https://developer.samsung.com/android-usb-driver",
                directDownloadUrl = null,
                originKind = ArtifactOriginKind.ORIGINAL,
                verificationState = DownloadVerificationState.REFERENCE_ONLY,
                stageNumberHint = 4
            )
        )
        items.add(
            DownloadCatalogItem(
                id = "heimdall_official_source_zip",
                name = "Heimdall — Código fuente oficial (para compilar ARM64/Termux)",
                compatibleModels = ExactSamsungModel.entries,
                category = DownloadCategory.HEIMDALL_ARM64,
                version = "master (upstream)",
                androidVersion = "Android / Termux ARM64",
                bootloaderRequirement = "Protocolo Loke / Download Mode 04E8:685D",
                cscInfo = "Universal",
                sourceName = "GitHub Benjamin-Dobell/Heimdall",
                sourceUrl = "https://github.com/Benjamin-Dobell/Heimdall",
                directDownloadUrl = "https://github.com/Benjamin-Dobell/Heimdall/archive/refs/heads/master.zip",
                originKind = ArtifactOriginKind.ORIGINAL,
                verificationState = DownloadVerificationState.LINK_CHECKED,
                stageNumberHint = 4
            )
        )

        // 2. Per-model structured catalogs (9 models) without invented direct firmware links
        ExactSamsungModel.entries.forEach { model ->
            val maxBit = when (model.family) {
                com.example.domain.model.SupportedFamily.S9,
                com.example.domain.model.SupportedFamily.S9_PLUS -> 8
                com.example.domain.model.SupportedFamily.NOTE9 -> 5
            }
            val xdaForumUrl = when (model.family) {
                com.example.domain.model.SupportedFamily.S9 -> "https://xdaforums.com/c/samsung-galaxy-s9.7634/"
                com.example.domain.model.SupportedFamily.S9_PLUS -> "https://xdaforums.com/c/samsung-galaxy-s9-plus.7635/"
                com.example.domain.model.SupportedFamily.NOTE9 -> "https://xdaforums.com/c/samsung-galaxy-note-9.8012/"
            }
            val modelSlug = model.modelCode

            items.add(
                DownloadCatalogItem(
                    id = "combo_${model.shortFolder.lowercase()}",
                    name = "Firmware Combination $modelSlug (requiere mismo bit U1..U$maxBit)",
                    compatibleModels = listOf(model),
                    category = DownloadCategory.COMBINATION_FIRMWARE,
                    version = if (maxBit == 8) "COMBINATION_FAC_FA80_${modelSlug.removePrefix("SM-")}U<bit> (ej. U8 ATH1)" else "COMBINATION_FAC_FA80 ($modelSlug)",
                    androidVersion = "8.0 / 8.1 Factory",
                    bootloaderRequirement = "Bit exacto igual al dispositivo (<= U$maxBit)",
                    requiredBootloaderBit = null,
                    cscInfo = model.defaultCsc,
                    sourceName = "SamFW / Referencia oficial por modelo",
                    sourceUrl = "https://samfw.com/firmware/$modelSlug",
                    directDownloadUrl = null,
                    originKind = ArtifactOriginKind.ORIGINAL,
                    verificationState = DownloadVerificationState.REFERENCE_ONLY,
                    stageNumberHint = 5
                )
            )

            items.add(
                DownloadCatalogItem(
                    id = "stock_${model.shortFolder.lowercase()}",
                    name = "Firmware Stock Samsung $modelSlug",
                    compatibleModels = listOf(model),
                    category = DownloadCategory.STOCK_FIRMWARE,
                    version = "Stock BL/AP/CP/CSC ($modelSlug)",
                    androidVersion = "8.1 / 9 / 10",
                    bootloaderRequirement = "Bit >= bit actual (sin degradación)",
                    cscInfo = model.defaultCsc,
                    sourceName = "SamFW ($modelSlug)",
                    sourceUrl = "https://samfw.com/firmware/$modelSlug",
                    directDownloadUrl = null,
                    originKind = ArtifactOriginKind.ORIGINAL,
                    verificationState = DownloadVerificationState.REFERENCE_ONLY,
                    stageNumberHint = 3
                )
            )

            items.add(
                DownloadCatalogItem(
                    id = "oreo_${model.shortFolder.lowercase()}",
                    name = "Firmware Base Android 8.1 Oreo ($modelSlug)",
                    compatibleModels = listOf(model),
                    category = DownloadCategory.OREO_FIRMWARE,
                    version = "Oreo 8.1 Extreme Syndicate Base",
                    androidVersion = "8.1.0 Oreo",
                    bootloaderRequirement = "Compatible hasta U$maxBit vía BootSwap",
                    cscInfo = model.defaultCsc,
                    sourceName = "XDA Extreme Syndicate ($modelSlug)",
                    sourceUrl = xdaForumUrl,
                    directDownloadUrl = null,
                    originKind = ArtifactOriginKind.MODIFIED,
                    verificationState = DownloadVerificationState.REFERENCE_ONLY,
                    stageNumberHint = 8
                )
            )

            items.add(
                DownloadCatalogItem(
                    id = "syndicate_pkg_${model.shortFolder.lowercase()}",
                    name = "Paquete Extreme Syndicate $modelSlug (Root Installer + BootSwap + ODM_Root)",
                    compatibleModels = listOf(model),
                    category = DownloadCategory.EXTREME_SYNDICATE,
                    version = "Extreme Syndicate [2022] hasta U$maxBit",
                    androidVersion = "8.1.0 Oreo",
                    bootloaderRequirement = "Bit <= U$maxBit",
                    cscInfo = model.defaultCsc,
                    sourceName = "XDA Developers (${model.family.displayName})",
                    sourceUrl = xdaForumUrl,
                    directDownloadUrl = null,
                    originKind = ArtifactOriginKind.MODIFIED,
                    verificationState = DownloadVerificationState.REFERENCE_ONLY,
                    stageNumberHint = 6
                )
            )

            items.add(
                DownloadCatalogItem(
                    id = "bootswap_${model.shortFolder.lowercase()}",
                    name = "BootSwap $modelSlug (boot.img + recovery.img del Combination U$maxBit)",
                    compatibleModels = listOf(model),
                    category = DownloadCategory.BOOTSWAP,
                    version = if (maxBit == 8) "BootSwap U8 / Extreme Syndicate" else "BootSwap Extreme Syndicate",
                    androidVersion = "8.1.0 Oreo",
                    bootloaderRequirement = "Debe coincidir con el bit exacto U (<= U$maxBit)",
                    cscInfo = model.defaultCsc,
                    sourceName = "XDA Extreme Syndicate",
                    sourceUrl = xdaForumUrl,
                    directDownloadUrl = null,
                    originKind = ArtifactOriginKind.MODIFIED,
                    verificationState = DownloadVerificationState.REFERENCE_ONLY,
                    stageNumberHint = 7
                )
            )

            items.add(
                DownloadCatalogItem(
                    id = "sys_vendor_odm_${model.shortFolder.lowercase()}",
                    name = "System.img + Vendor.img + ODM_Root.zip ($modelSlug)",
                    compatibleModels = listOf(model),
                    category = DownloadCategory.SYSTEM_VENDOR_ODM,
                    version = "Oreo 8.1 /system /vendor /odm",
                    androidVersion = "8.1.0 Oreo",
                    bootloaderRequirement = "Bit <= U$maxBit",
                    cscInfo = model.defaultCsc,
                    sourceName = "XDA Extreme Syndicate",
                    sourceUrl = xdaForumUrl,
                    directDownloadUrl = null,
                    originKind = ArtifactOriginKind.MODIFIED,
                    verificationState = DownloadVerificationState.REFERENCE_ONLY,
                    stageNumberHint = 9
                )
            )
        }

        // Shared Extreme Syndicate utilities (SuperSU & FlashFire references)
        items.add(
            DownloadCatalogItem(
                id = "util_root_installer_ref",
                name = "Root Installer (Extreme Syndicate)",
                compatibleModels = ExactSamsungModel.entries,
                category = DownloadCategory.ROOT_INSTALLER,
                version = "Extreme Syndicate",
                androidVersion = "Combination / 8.1",
                bootloaderRequirement = "Según modelo S9/S9+/Note9",
                sourceName = "XDA Extreme Syndicate",
                sourceUrl = "https://xdaforums.com/c/samsung-galaxy-s9-plus.7635/",
                directDownloadUrl = null,
                originKind = ArtifactOriginKind.MODIFIED,
                verificationState = DownloadVerificationState.REFERENCE_ONLY,
                stageNumberHint = 6
            )
        )
        items.add(
            DownloadCatalogItem(
                id = "util_supersu_ref",
                name = "SuperSU (APK / Binario original del procedimiento)",
                compatibleModels = ExactSamsungModel.entries,
                category = DownloadCategory.SUPERSU,
                version = "2.82 SR5 (procedimiento original)",
                androidVersion = "8.1.0 Oreo",
                bootloaderRequirement = "Entorno Extreme Syndicate",
                sourceName = "Documentación Extreme Syndicate",
                sourceUrl = "https://xdaforums.com/c/samsung-galaxy-s9-plus.7635/",
                directDownloadUrl = null,
                originKind = ArtifactOriginKind.ORIGINAL,
                verificationState = DownloadVerificationState.REFERENCE_ONLY,
                stageNumberHint = 8
            )
        )
        items.add(
            DownloadCatalogItem(
                id = "util_flashfire_ref",
                name = "FlashFire (APK original para aplicación controlada)",
                compatibleModels = ExactSamsungModel.entries,
                category = DownloadCategory.FLASHFIRE,
                version = "0.73 (procedimiento original)",
                androidVersion = "8.1.0 Oreo",
                bootloaderRequirement = "Entorno Extreme Syndicate",
                sourceName = "Documentación Extreme Syndicate",
                sourceUrl = "https://xdaforums.com/c/samsung-galaxy-s9-plus.7635/",
                directDownloadUrl = null,
                originKind = ArtifactOriginKind.ORIGINAL,
                verificationState = DownloadVerificationState.REFERENCE_ONLY,
                stageNumberHint = 8
            )
        )

        return items
    }
}
