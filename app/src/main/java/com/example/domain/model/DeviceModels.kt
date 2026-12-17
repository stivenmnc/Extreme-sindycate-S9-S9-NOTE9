package com.example.domain.model

enum class SupportedFamily(
    val displayName: String,
    val folderName: String,
    val models: List<String>
) {
    S9(
        displayName = "Samsung Galaxy S9",
        folderName = "S9",
        models = listOf("SM-G960U", "SM-G960U1", "SM-G960W")
    ),
    S9_PLUS(
        displayName = "Samsung Galaxy S9+",
        folderName = "S9_PLUS",
        models = listOf("SM-G965U", "SM-G965U1", "SM-G965W")
    ),
    NOTE9(
        displayName = "Samsung Galaxy Note9",
        folderName = "NOTE9",
        models = listOf("SM-N960U", "SM-N960U1", "SM-N960W")
    );

    companion object {
        fun fromModel(rawModel: String?): SupportedFamily? {
            if (rawModel.isNullOrBlank()) return null
            val normalized = rawModel.trim().uppercase()
            return entries.firstOrNull { family ->
                family.models.any { normalized == it || normalized.startsWith(it) }
            }
        }

        fun exactSupportedModel(rawModel: String?): String? {
            if (rawModel.isNullOrBlank()) return null
            val normalized = rawModel.trim().uppercase()
            return entries.flatMap { it.models }.firstOrNull { normalized == it }
        }
    }
}

data class BootloaderInfo(
    val rawRevision: String,
    val binaryVersion: Int?,
    val firmwareTypeCode: String?,
    val parseNote: String
)
