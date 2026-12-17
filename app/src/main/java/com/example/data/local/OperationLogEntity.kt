package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.domain.model.LogSeverity
import com.example.domain.model.OperationLogItem

@Entity(tableName = "operation_logs")
data class OperationLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val timestampMillis: Long,
    val severityName: String,
    val category: String,
    val message: String,
    val details: String
) {
    fun toDomain(): OperationLogItem {
        return OperationLogItem(
            id = id,
            timestampMillis = timestampMillis,
            severity = runCatching { LogSeverity.valueOf(severityName) }.getOrDefault(LogSeverity.INFO),
            category = category,
            message = message,
            details = details
        )
    }

    companion object {
        fun fromDomain(item: OperationLogItem): OperationLogEntity {
            return OperationLogEntity(
                id = item.id,
                timestampMillis = item.timestampMillis,
                severityName = item.severity.name,
                category = item.category,
                message = item.message,
                details = item.details
            )
        }
    }
}
