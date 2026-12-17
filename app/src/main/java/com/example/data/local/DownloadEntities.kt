package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.ArtifactOriginKind
import com.example.domain.model.DownloadCatalogItem
import com.example.domain.model.DownloadCategory
import com.example.domain.model.DownloadTransferStatus
import com.example.domain.model.DownloadVerificationState
import com.example.domain.model.ExactSamsungModel
import com.example.domain.model.LinkHealthStatus
import com.example.domain.model.SourceEntry
import com.example.domain.model.SourceType

@Entity(tableName = "download_items")
data class DownloadItemEntity(
    @PrimaryKey val id: String,
    val name: String,
    val compatibleModelsCsv: String,
    val categoryName: String,
    val version: String,
    val androidVersion: String,
    val bootloaderRequirement: String,
    val requiredBootloaderBit: Int?,
    val cscInfo: String,
    val sizeBytes: Long,
    val sourceName: String,
    val sourceUrl: String,
    val directDownloadUrl: String?,
    val releaseDate: String,
    val publishedSha256: String?,
    val computedSha256: String?,
    val originKindName: String,
    val verificationStateName: String,
    val transferStatusName: String,
    val downloadedBytes: Long,
    val totalBytes: Long,
    val localFilePath: String?,
    val linkHealthName: String,
    val stageNumberHint: Int?,
    val isUnknownExecutable: Boolean
) {
    fun toDomain(): DownloadCatalogItem {
        val models = compatibleModelsCsv.split(",")
            .mapNotNull { ExactSamsungModel.fromModelCode(it) }
        return DownloadCatalogItem(
            id = id,
            name = name,
            compatibleModels = models,
            category = runCatching { DownloadCategory.valueOf(categoryName) }
                .getOrDefault(DownloadCategory.TOOLS_AND_DRIVERS),
            version = version,
            androidVersion = androidVersion,
            bootloaderRequirement = bootloaderRequirement,
            requiredBootloaderBit = requiredBootloaderBit,
            cscInfo = cscInfo,
            sizeBytes = sizeBytes,
            sourceName = sourceName,
            sourceUrl = sourceUrl,
            directDownloadUrl = directDownloadUrl,
            releaseDate = releaseDate,
            publishedSha256 = publishedSha256,
            computedSha256 = computedSha256,
            originKind = runCatching { ArtifactOriginKind.valueOf(originKindName) }
                .getOrDefault(ArtifactOriginKind.ORIGINAL),
            verificationState = runCatching { DownloadVerificationState.valueOf(verificationStateName) }
                .getOrDefault(DownloadVerificationState.UNVERIFIED),
            transferStatus = runCatching { DownloadTransferStatus.valueOf(transferStatusName) }
                .getOrDefault(DownloadTransferStatus.NOT_DOWNLOADED),
            downloadedBytes = downloadedBytes,
            totalBytes = totalBytes,
            localFilePath = localFilePath,
            linkHealth = runCatching { LinkHealthStatus.valueOf(linkHealthName) }
                .getOrDefault(LinkHealthStatus.UNCHECKED),
            stageNumberHint = stageNumberHint,
            isUnknownExecutable = isUnknownExecutable
        )
    }

    companion object {
        fun fromDomain(item: DownloadCatalogItem): DownloadItemEntity {
            return DownloadItemEntity(
                id = item.id,
                name = item.name,
                compatibleModelsCsv = item.compatibleModels.joinToString(",") { it.modelCode },
                categoryName = item.category.name,
                version = item.version,
                androidVersion = item.androidVersion,
                bootloaderRequirement = item.bootloaderRequirement,
                requiredBootloaderBit = item.requiredBootloaderBit,
                cscInfo = item.cscInfo,
                sizeBytes = item.sizeBytes,
                sourceName = item.sourceName,
                sourceUrl = item.sourceUrl,
                directDownloadUrl = item.directDownloadUrl,
                releaseDate = item.releaseDate,
                publishedSha256 = item.publishedSha256,
                computedSha256 = item.computedSha256,
                originKindName = item.originKind.name,
                verificationStateName = item.verificationState.name,
                transferStatusName = item.transferStatus.name,
                downloadedBytes = item.downloadedBytes,
                totalBytes = item.totalBytes,
                localFilePath = item.localFilePath,
                linkHealthName = item.linkHealth.name,
                stageNumberHint = item.stageNumberHint,
                isUnknownExecutable = item.isUnknownExecutable
            )
        }
    }
}

@Entity(tableName = "source_entries")
data class SourceEntryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val url: String,
    val sourceTypeName: String,
    val priorityRank: Int,
    val linkHealthName: String,
    val httpStatusCode: Int?,
    val lastCheckedMillis: Long,
    val provenanceNote: String,
    val isBuiltIn: Boolean
) {
    fun toDomain(): SourceEntry {
        return SourceEntry(
            id = id,
            title = title,
            url = url,
            sourceType = runCatching { SourceType.valueOf(sourceTypeName) }
                .getOrDefault(SourceType.USER_MIRROR),
            priorityRank = priorityRank,
            linkHealth = runCatching { LinkHealthStatus.valueOf(linkHealthName) }
                .getOrDefault(LinkHealthStatus.UNCHECKED),
            httpStatusCode = httpStatusCode,
            lastCheckedMillis = lastCheckedMillis,
            provenanceNote = provenanceNote,
            isBuiltIn = isBuiltIn
        )
    }

    companion object {
        fun fromDomain(entry: SourceEntry): SourceEntryEntity {
            return SourceEntryEntity(
                id = entry.id,
                title = entry.title,
                url = entry.url,
                sourceTypeName = entry.sourceType.name,
                priorityRank = entry.priorityRank,
                linkHealthName = entry.linkHealth.name,
                httpStatusCode = entry.httpStatusCode,
                lastCheckedMillis = entry.lastCheckedMillis,
                provenanceNote = entry.provenanceNote,
                isBuiltIn = entry.isBuiltIn
            )
        }
    }
}
