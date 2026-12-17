package com.example.data.packages

import com.example.domain.model.ComponentChecklistItem
import com.example.domain.model.DeviceDiagnostics
import com.example.domain.model.ImportedPackageRecord
import com.example.domain.model.IntegrityStatus
import com.example.domain.model.PackageVerificationReport
import com.example.domain.model.SupportedFamily
import com.example.domain.model.SyndicateComponentType

class ExtremeSyndicateEngine {

    private val requiredFlowComponents = listOf(
        SyndicateComponentType.COMBINATION_FIRMWARE,
        SyndicateComponentType.ROOT_INSTALLER,
        SyndicateComponentType.BOOTSWAP,
        SyndicateComponentType.SYSTEM_IMAGE,
        SyndicateComponentType.VENDOR_IMAGE,
        SyndicateComponentType.ODM_ROOT,
        SyndicateComponentType.SUPERSU,
        SyndicateComponentType.FLASHFIRE,
        SyndicateComponentType.ODIN_TOOLS
    )

    fun analyzePackages(
        records: List<ImportedPackageRecord>,
        diagnostics: DeviceDiagnostics,
        selectedFamilyOverride: SupportedFamily? = null
    ): PackageVerificationReport {
        val activeFamily = diagnostics.detectedFamily ?: selectedFamilyOverride
        val activeBlBit = diagnostics.bootloaderBinaryBit

        // Flag files belonging to a DIFFERENT Samsung family (strict cross-model block)
        val incompatibleModelFiles = records.filter { rec ->
            activeFamily != null &&
                rec.targetFamily != null &&
                rec.targetFamily != activeFamily &&
                rec.componentType != SyndicateComponentType.ODIN_TOOLS &&
                rec.componentType != SyndicateComponentType.DRIVER_PACKAGE
        }

        // Flag files whose bootloader binary bit does not match the active device's bootloader bit
        val revisionMismatches = records.filter { rec ->
            activeBlBit != null &&
                rec.detectedBootloaderBit != null &&
                rec.detectedBootloaderBit != activeBlBit
        }

        val quarantinedExecutables = records.filter { it.isExecutableQuarantined && !it.userApprovedExecution }

        val checklist = requiredFlowComponents.map { component ->
            val matching = records.filter { rec ->
                rec.componentType == component &&
                    rec.integrityStatus != IntegrityStatus.CORRUPTED &&
                    (component == SyndicateComponentType.ODIN_TOOLS ||
                        activeFamily == null ||
                        rec.targetFamily == null ||
                        rec.targetFamily == activeFamily)
            }

            val revCompatible = if (matching.isEmpty()) {
                false
            } else {
                matching.any { rec ->
                    activeBlBit == null ||
                        rec.detectedBootloaderBit == null ||
                        rec.detectedBootloaderBit == activeBlBit
                }
            }

            val detail = when {
                matching.isEmpty() -> "Faltante · Importa un paquete válido para ${component.displayName}."
                !revCompatible -> "Revisión incompatible · Requiere bit U${activeBlBit ?: "?"}."
                matching.any { it.isExecutableQuarantined && !it.userApprovedExecution } ->
                    "Presente (${matching.size}) · Contiene ejecutable en espera de aprobación."
                else -> "Verificado (${matching.size} archivo(s)) · SHA-256 OK."
            }

            ComponentChecklistItem(
                componentType = component,
                matchedFiles = matching,
                isPresent = matching.isNotEmpty(),
                isRevisionCompatible = revCompatible,
                statusDetail = detail
            )
        }

        val missing = checklist.filter { !it.isPresent }.map { it.componentType }
        val isReady = activeFamily != null &&
            missing.isEmpty() &&
            revisionMismatches.isEmpty() &&
            checklist.all { it.isRevisionCompatible }

        return PackageVerificationReport(
            activeFamily = activeFamily,
            activeBootloaderBit = activeBlBit,
            checklist = checklist,
            missingRequiredComponents = missing,
            incompatibleModelFiles = incompatibleModelFiles,
            revisionMismatches = revisionMismatches,
            quarantinedExecutables = quarantinedExecutables,
            isReadyForProcedure = isReady
        )
    }
}
