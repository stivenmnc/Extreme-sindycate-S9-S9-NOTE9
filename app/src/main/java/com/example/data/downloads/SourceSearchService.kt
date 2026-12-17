package com.example.data.downloads

import com.example.domain.model.ArtifactOriginKind
import com.example.domain.model.DownloadCatalogItem
import com.example.domain.model.DownloadCategory
import com.example.domain.model.DownloadVerificationState
import com.example.domain.model.ExactSamsungModel
import com.example.domain.model.LinkHealthStatus
import com.example.domain.model.SourceEntry
import com.example.domain.model.SourceType
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class GitHubSearchFinding(
    val id: String,
    val fullName: String,
    val description: String,
    val htmlUrl: String,
    val stars: Int,
    val updatedAt: String,
    val releaseAssets: List<GitHubReleaseAssetInfo> = emptyList()
)

data class GitHubReleaseAssetInfo(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val publishedAt: String,
    val tagName: String,
    val sha256Hint: String? = null
)

data class SourceLinkCheckReport(
    val updatedSources: List<SourceEntry>,
    val duplicateUrls: List<String>,
    val brokenCount: Int
)

class SourceSearchService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val mapAdapter: JsonAdapter<Map<String, Any?>> = moshi.adapter(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    private val listAdapter: JsonAdapter<List<Map<String, Any?>>> = moshi.adapter(
        Types.newParameterizedType(
            List::class.java,
            Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        )
    )

    suspend fun searchGitHubRepositories(query: String): Result<List<GitHubSearchFinding>> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isBlank()) {
                return@withContext Result.success(emptyList())
            }
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            val url = "https://api.github.com/search/repositories?q=$encoded&sort=stars&order=desc&per_page=10"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ExtremeRootManager-DownloadCenter/2.0")
                .get()
                .build()

            runCatching {
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("GitHub API devolvió HTTP ${resp.code}")
                    }
                    val body = resp.body?.string().orEmpty()
                    val parsed = mapAdapter.fromJson(body) ?: emptyMap()
                    val items = (parsed["items"] as? List<*>)
                        ?.mapNotNull { it as? Map<*, *> }
                        .orEmpty()

                    items.map { item ->
                        val fullName = item["full_name"]?.toString().orEmpty()
                        GitHubSearchFinding(
                            id = item["id"]?.toString() ?: fullName,
                            fullName = fullName,
                            description = item["description"]?.toString().orEmpty().ifBlank { "Sin descripción" },
                            htmlUrl = item["html_url"]?.toString().orEmpty(),
                            stars = (item["stargazers_count"] as? Number)?.toInt() ?: 0,
                            updatedAt = item["updated_at"]?.toString()?.take(10).orEmpty()
                        )
                    }
                }
            }
        }

    suspend fun fetchGitHubRepoReleases(ownerRepo: String): Result<List<GitHubReleaseAssetInfo>> =
        withContext(Dispatchers.IO) {
            val cleanRepo = ownerRepo.trim()
                .removePrefix("https://github.com/")
                .removePrefix("http://github.com/")
                .trim('/')
            val url = "https://api.github.com/repos/$cleanRepo/releases?per_page=6"
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "ExtremeRootManager-DownloadCenter/2.0")
                .get()
                .build()

            runCatching {
                client.newCall(request).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("No se pudieron consultar releases de $cleanRepo (HTTP ${resp.code})")
                    }
                    val body = resp.body?.string().orEmpty()
                    val releases = listAdapter.fromJson(body) ?: emptyList()
                    val assetsOut = mutableListOf<GitHubReleaseAssetInfo>()

                    releases.forEach { rel ->
                        val tag = rel["tag_name"]?.toString().orEmpty()
                        val published = rel["published_at"]?.toString()?.take(10) ?: "No publicada"
                        val releaseBody = rel["body"]?.toString().orEmpty()
                        val rawAssets = (rel["assets"] as? List<*>)
                            ?.mapNotNull { it as? Map<*, *> }
                            .orEmpty()

                        rawAssets.forEach { asset ->
                            val assetName = asset["name"]?.toString().orEmpty()
                            val downloadUrl = asset["browser_download_url"]?.toString().orEmpty()
                            val size = (asset["size"] as? Number)?.toLong() ?: 0L
                            val digestField = asset["digest"]?.toString()
                            val sha256Hint = extractSha256FromDigestOrBody(digestField, releaseBody, assetName)
                            if (assetName.isNotBlank() && downloadUrl.isNotBlank()) {
                                assetsOut.add(
                                    GitHubReleaseAssetInfo(
                                        name = assetName,
                                        downloadUrl = downloadUrl,
                                        sizeBytes = size,
                                        publishedAt = published,
                                        tagName = tag,
                                        sha256Hint = sha256Hint
                                    )
                                )
                            }
                        }

                        // Include source tarball when no binary assets are published (common in Heimdall)
                        val zipballUrl = rel["zipball_url"]?.toString()
                        if (rawAssets.isEmpty() && !zipballUrl.isNullOrBlank()) {
                            assetsOut.add(
                                GitHubReleaseAssetInfo(
                                    name = "${cleanRepo.substringAfter('/')}-$tag-source.zip",
                                    downloadUrl = zipballUrl,
                                    sizeBytes = 0L,
                                    publishedAt = published,
                                    tagName = tag,
                                    sha256Hint = null
                                )
                            )
                        }
                    }
                    assetsOut
                }
            }
        }

    suspend fun verifyAllSources(sources: List<SourceEntry>): SourceLinkCheckReport =
        withContext(Dispatchers.IO) {
            val seenUrls = mutableSetOf<String>()
            val duplicates = mutableListOf<String>()
            var brokenCount = 0

            val updated = sources.map { entry ->
                val normUrl = entry.url.trim().lowercase().trimEnd('/')
                if (!seenUrls.add(normUrl)) {
                    duplicates.add(entry.url)
                }

                val (health, code) = probeUrlHealth(entry.url)
                if (health == LinkHealthStatus.BROKEN) {
                    brokenCount++
                }
                entry.copy(
                    linkHealth = health,
                    httpStatusCode = code,
                    lastCheckedMillis = System.currentTimeMillis()
                )
            }

            SourceLinkCheckReport(
                updatedSources = updated,
                duplicateUrls = duplicates.distinct(),
                brokenCount = brokenCount
            )
        }

    suspend fun probeUrlHealth(url: String): Pair<LinkHealthStatus, Int?> =
        withContext(Dispatchers.IO) {
            val headReq = Request.Builder()
                .url(url)
                .header("User-Agent", "ExtremeRootManager-LinkChecker/2.0")
                .head()
                .build()

            runCatching {
                client.newCall(headReq).execute().use { resp ->
                    val code = resp.code
                    when {
                        code in 200..299 -> LinkHealthStatus.ONLINE to code
                        code in 300..399 -> LinkHealthStatus.REDIRECT to code
                        code == 405 -> {
                            // Some servers disallow HEAD; retry lightweight GET with Range 0-0
                            val getReq = Request.Builder()
                                .url(url)
                                .header("Range", "bytes=0-0")
                                .header("User-Agent", "ExtremeRootManager-LinkChecker/2.0")
                                .get()
                                .build()
                            client.newCall(getReq).execute().use { getResp ->
                                val gc = getResp.code
                                when {
                                    gc in 200..299 -> LinkHealthStatus.ONLINE to gc
                                    gc in 300..399 -> LinkHealthStatus.REDIRECT to gc
                                    else -> LinkHealthStatus.BROKEN to gc
                                }
                            }
                        }
                        else -> LinkHealthStatus.BROKEN to code
                    }
                }
            }.getOrElse {
                LinkHealthStatus.BROKEN to null
            }
        }

    fun convertCustomUrlToCatalogItem(
        title: String,
        url: String,
        category: DownloadCategory,
        models: List<ExactSamsungModel>,
        publishedSha256: String?
    ): DownloadCatalogItem {
        val cleanUrl = url.trim()
        val fileName = cleanUrl.substringAfterLast('/').substringBefore('?')
            .ifBlank { title.trim() }
        val lower = fileName.lowercase()
        val isUnknownExec = lower.endsWith(".exe") || lower.endsWith(".bat") || lower.endsWith(".msi")
        val hasDirectBinary = listOf(".zip", ".tar", ".tar.md5", ".img", ".apk", ".rar", ".gz", ".xz")
            .any { lower.endsWith(it) } || isUnknownExec

        return DownloadCatalogItem(
            id = "custom_${cleanUrl.hashCode().toUInt()}",
            name = title.trim().ifBlank { fileName },
            compatibleModels = models,
            category = category,
            version = "Fuente personalizada",
            androidVersion = if (category == DownloadCategory.OREO_FIRMWARE) "8.1 Oreo" else "Según paquete",
            bootloaderRequirement = "Verificar antes de aplicar",
            sourceName = "Source Manager (Usuario)",
            sourceUrl = cleanUrl,
            directDownloadUrl = if (hasDirectBinary) cleanUrl else null,
            publishedSha256 = publishedSha256?.trim()?.lowercase()?.takeIf { it.length == 64 },
            originKind = if (category in setOf(
                    DownloadCategory.EXTREME_SYNDICATE,
                    DownloadCategory.BOOTSWAP,
                    DownloadCategory.ROOT_INSTALLER,
                    DownloadCategory.SYSTEM_VENDOR_ODM
                )
            ) ArtifactOriginKind.MODIFIED else ArtifactOriginKind.ORIGINAL,
            verificationState = when {
                isUnknownExec -> DownloadVerificationState.QUARANTINED
                hasDirectBinary -> DownloadVerificationState.UNVERIFIED
                else -> DownloadVerificationState.REFERENCE_ONLY
            },
            isUnknownExecutable = isUnknownExec
        )
    }

    private fun extractSha256FromDigestOrBody(
        digestField: String?,
        body: String,
        assetName: String
    ): String? {
        if (!digestField.isNullOrBlank() && digestField.startsWith("sha256:")) {
            val candidate = digestField.removePrefix("sha256:").trim().lowercase()
            if (candidate.matches(Regex("[0-9a-f]{64}"))) return candidate
        }
        val escaped = Regex.escape(assetName)
        val regex = Regex("""([0-9a-fA-F]{64})\s+\*?.*?$escaped""")
        return regex.find(body)?.groupValues?.get(1)?.lowercase()
    }
}
