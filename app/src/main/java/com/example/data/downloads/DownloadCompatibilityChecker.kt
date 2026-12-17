package com.example.data.downloads

import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.DownloadCatalogItem
import com.example.domain.model.DownloadCategory
import com.example.domain.model.DownloadCompatibilityCheck
import com.example.domain.model.ExactSamsungModel

object DownloadCompatibilityChecker {

    fun checkItemCompatibility(
        item: DownloadCatalogItem,
        selectedModel: ExactSamsungModel?,
        activeDevice: DeviceDiagnostics
    ): DownloadCompatibilityCheck {
        val reasons = mutableListOf<String>()

        // Tools like Heimdall ARM64, ADB, Samsung USB Drivers, SuperSU, FlashFire apply across Snapdragon models
        val isCrossDeviceTool = item.category in setOf(
            DownloadCategory.HEIMDALL_ARM64,
            DownloadCategory.TOOLS_AND_DRIVERS,
            DownloadCategory.SUPERSU,
            DownloadCategory.FLASHFIRE
        )

        val deviceExactModel = ExactSamsungModel.fromModelCode(activeDevice.model)
        val targetModel = selectedModel ?: deviceExactModel

        // 1. Exact model check
        if (!isCrossDeviceTool && item.compatibleModels.isNotEmpty() && targetModel != null) {
            if (targetModel !in item.compatibleModels) {
                val allowed = item.compatibleModels.joinToString(", ") { it.modelCode }
                return DownloadCompatibilityCheck(
                    isAllowedToSelect = false,
                    isCompatible = false,
                    reasons = listOf("Modelo incompatible: este recurso es exclusivo para $allowed, no para ${targetModel.modelCode}."),
                    blockReason = "Bloqueado: no se permite usar firmware o paquetes de otro modelo (${targetModel.modelCode} != $allowed)."
                )
            }
            reasons.add("Modelo verificado: ${targetModel.modelCode} (${targetModel.regionLabel}).")
        }

        // 2. If active device is connected/detected, also guard against active device mismatch
        if (!isCrossDeviceTool && deviceExactModel != null && item.compatibleModels.isNotEmpty()) {
            if (deviceExactModel !in item.compatibleModels) {
                val allowed = item.compatibleModels.joinToString(", ") { it.modelCode }
                return DownloadCompatibilityCheck(
                    isAllowedToSelect = false,
                    isCompatible = false,
                    reasons = listOf("El dispositivo conectado (${deviceExactModel.modelCode}) no coincide con el paquete ($allowed)."),
                    blockReason = "Bloqueado: el paquete no corresponde al dispositivo conectado (${deviceExactModel.modelCode})."
                )
            }
        }

        // 3. Region & CSC check
        if (targetModel != null && !isCrossDeviceTool) {
            reasons.add("Región / CSC compatible: ${targetModel.regionLabel} (${item.cscInfo}).")
        }

        // 4. Bootloader binary revision check (never allow incompatible downgrade!)
        val deviceBlBit = activeDevice.bootloaderBinaryBit
        val itemBlBit = item.requiredBootloaderBit
        if (deviceBlBit != null && itemBlBit != null) {
            if (itemBlBit < deviceBlBit) {
                return DownloadCompatibilityCheck(
                    isAllowedToSelect = false,
                    isCompatible = false,
                    reasons = listOf(
                        "Degradación de bootloader bloqueada: el dispositivo tiene revisión binaria U$deviceBlBit y este archivo es U$itemBlBit."
                    ),
                    blockReason = "Bloqueado: Samsung impide degradar del bootloader U$deviceBlBit a U$itemBlBit (anti-rollback e-fuse)."
                )
            }
            if (item.category == DownloadCategory.COMBINATION_FIRMWARE && itemBlBit != deviceBlBit) {
                return DownloadCompatibilityCheck(
                    isAllowedToSelect = false,
                    isCompatible = false,
                    reasons = listOf("El firmware Combination (U$itemBlBit) debe coincidir exactamente con el bit U$deviceBlBit del dispositivo."),
                    blockReason = "Bloqueado: bit Combination U$itemBlBit distinto al bootloader U$deviceBlBit."
                )
            }
            reasons.add("Revisión binaria de bootloader alineada (U$itemBlBit / dispositivo U$deviceBlBit).")
        } else if (itemBlBit != null) {
            reasons.add("Requiere bootloader U$itemBlBit (verifica la revisión real del dispositivo antes de flashear).")
        }

        // 5. Android & Partition compatibility notes
        if (item.category == DownloadCategory.SYSTEM_VENDOR_ODM || item.category == DownloadCategory.OREO_FIRMWARE) {
            reasons.add("Particiones objetivo: /system, /vendor y /odm sobre base Android ${item.androidVersion}.")
        }
        if (item.isUnknownExecutable) {
            reasons.add("Ejecutable/script sujeto a cuarentena preventiva: no se ejecutará automáticamente.")
        }

        return DownloadCompatibilityCheck(
            isAllowedToSelect = true,
            isCompatible = true,
            reasons = reasons
        )
    }
}
