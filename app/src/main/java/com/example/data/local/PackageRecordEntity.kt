package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.ImportedPackageRecord
import com.example.domain.model.IntegrityStatus
import com.example.domain.model.SupportedFamily
import com.example.domain.model.SyndicateComponentType

@Entity(tableName = "imported_packages")
data class PackageRecordEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val fileName: String,
    val extension: String,
    val sha256: String,
    val sizeBytes: Long,
    val targetFamilyName: String?,
    val modelTag: String?,
    val detectedBootloaderBit: Int?,
    val componentTypeName: String,
    val integrityStatusName: String,
    val integrityDetail: String,
    val localRelativePath: String,
    val isExecutableQuarantined: Boolean,
    val userApprovedExecution: Boolean,
    val importedAtMillis: Long
) {
    fun toDomain(): ImportedPackageRecord {
        return ImportedPackageRecord(
            id = id,
            fileName = fileName,
            extension = extension,
            sha256 = sha256,
            sizeBytes = sizeBytes,
            targetFamily = targetFamilyName?.let { runCatching { SupportedFamily.valueOf(it) }.getOrNull() },
            modelTag = modelTag,
            detectedBootloaderBit = detectedBootloaderBit,
            componentType = runCatching { SyndicateComponentType.valueOf(componentTypeName) }
                .getOrDefault(SyndicateComponentType.AUXILIARY_FILE),
            integrityStatus = runCatching { IntegrityStatus.valueOf(integrityStatusName) }
                .getOrDefault(IntegrityStatus.WARNING),
            integrityDetail = integrityDetail,
            localRelativePath = localRelativePath,
            isExecutableQuarantined = isExecutableQuarantined,
            userApprovedExecution = userApprovedExecution,
            importedAtMillis = importedAtMillis
        )
    }

    companion object {
        fun fromDomain(record: ImportedPackageRecord): PackageRecordEntity {
            return PackageRecordEntity(
                id = record.id,
                fileName = record.fileName,
                extension = record.extension,
                sha256 = record.sha256,
                sizeBytes = record.sizeBytes,
                targetFamilyName = record.targetFamily?.name,
                modelTag = record.modelTag,
                detectedBootloaderBit = record.detectedBootloaderBit,
                componentTypeName = record.componentType.name,
                integrityStatusName = record.integrityStatus.name,
                integrityDetail = record.integrityDetail,
                localRelativePath = record.localRelativePath,
                isExecutableQuarantined = record.isExecutableQuarantined,
                userApprovedExecution = record.userApprovedExecution,
                importedAtMillis = record.importedAtMillis
            )
        }
    }
}
