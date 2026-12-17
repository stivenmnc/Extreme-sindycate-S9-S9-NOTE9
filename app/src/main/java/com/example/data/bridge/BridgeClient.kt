package com.example.data.bridge

import com.example.domain.model.BridgeAdbDevice
import com.example.domain.model.BridgeConfig
import com.example.domain.model.BridgeOperationResult
import com.example.domain.model.BridgeStatus
import com.example.domain.model.RootStatus
import com.example.domain.model.RootVerificationResult
import com.squareup.moshi.JsonAdapter
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.net.Inet4Address
import java.net.InetAddress
import java.util.concurrent.TimeUnit

class BridgeClient {

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val mapAdapter: JsonAdapter<Map<String, Any?>> = moshi.adapter(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    fun isLocalOrPrivateHost(host: String): Boolean {
        val cleaned = host.trim().lowercase()
        if (cleaned == "127.0.0.1" || cleaned == "localhost" || cleaned == "10.0.2.2") return true
        if (cleaned.endsWith(".local")) return true
        val addr = runCatching { InetAddress.getByName(cleaned) }.getOrNull() ?: return false
        if (addr.isLoopbackAddress || addr.isSiteLocalAddress || addr.isLinkLocalAddress) return true
        if (addr is Inet4Address) {
            val bytes = addr.address
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            return b0 == 10 || (b0 == 172 && b1 in 16..31) || (b0 == 192 && b1 == 168)
        }
        return false
    }

    suspend fun fetchStatus(config: BridgeConfig): BridgeStatus = withContext(Dispatchers.IO) {
        val host = config.effectiveHost
        if (!isLocalOrPrivateHost(host)) {
            return@withContext BridgeStatus(
                isConnected = false,
                lastError = "Host '$host' rechazado: solo se permiten conexiones USB loopback o Wi-Fi LAN privado.",
                lastCheckedMillis = System.currentTimeMillis()
            )
        }
        if (config.authToken.isBlank()) {
            return@withContext BridgeStatus(
                isConnected = false,
                lastError = "Token de autenticación requerido. Copia el token mostrado en ExtremeRoot Bridge (PC).",
                lastCheckedMillis = System.currentTimeMillis()
            )
        }

        val request = Request.Builder()
            .url("${config.baseUrl}/api/v1/health")
            .header("X-Bridge-Token", config.authToken.trim())
            .get()
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                val bodyStr = response.body?.string().orEmpty()
                if (response.code == 401 || response.code == 403) {
                    return@withContext BridgeStatus(
                        isConnected = false,
                        lastError = "Autenticación rechazada por Bridge PC (HTTP ${response.code}). Verifica el token.",
                        lastCheckedMillis = System.currentTimeMillis()
                    )
                }
                if (!response.isSuccessful) {
                    return@withContext BridgeStatus(
                        isConnected = false,
                        lastError = "Error HTTP ${response.code} desde ExtremeRoot Bridge.",
                        lastCheckedMillis = System.currentTimeMillis()
                    )
                }

                val parsed = mapAdapter.fromJson(bodyStr) ?: emptyMap()
                val rawDevices = (parsed["adb_devices"] as? List<*>)
                    ?.mapNotNull { it as? Map<*, *> }
                    .orEmpty()

                val adbDevices = rawDevices.map { d ->
                    BridgeAdbDevice(
                        serial = d["serial"]?.toString().orEmpty(),
                        state = d["state"]?.toString().orEmpty(),
                        model = d["model"]?.toString().orEmpty(),
                        product = d["product"]?.toString().orEmpty(),
                        bootloader = d["bootloader"]?.toString().orEmpty(),
                        androidVersion = d["android_version"]?.toString().orEmpty(),
                        oneUiVersion = d["oneui_version"]?.toString().orEmpty(),
                        buildNumber = d["build_number"]?.toString().orEmpty(),
                        baseband = d["baseband"]?.toString().orEmpty(),
                        boardPlatform = d["board_platform"]?.toString().orEmpty(),
                        batteryLevel = (d["battery_level"] as? Number)?.toInt() ?: -1,
                        availableStorageBytes = (d["available_storage_bytes"] as? Number)?.toLong() ?: 0L
                    )
                }

                val dlDevices = (parsed["download_mode_devices"] as? List<*>)
                    ?.map { it.toString() }
                    .orEmpty()

                BridgeStatus(
                    isConnected = true,
                    bridgeVersion = parsed["bridge_version"]?.toString().orEmpty(),
                    windowsHostName = parsed["hostname"]?.toString().orEmpty(),
                    adbAvailable = parsed["adb_available"] as? Boolean ?: false,
                    samsungDriversInstalled = parsed["samsung_drivers_installed"] as? Boolean ?: false,
                    downloadModeDetected = parsed["download_mode_detected"] as? Boolean ?: false,
                    downloadModeDevices = dlDevices,
                    odinDetected = parsed["odin_detected"] as? Boolean ?: false,
                    odinPath = parsed["odin_path"]?.toString().orEmpty(),
                    workspacePath = parsed["workspace_path"]?.toString().orEmpty(),
                    connectedAdbDevices = adbDevices,
                    lastError = null,
                    lastCheckedMillis = System.currentTimeMillis()
                )
            }
        }.getOrElse { err ->
            BridgeStatus(
                isConnected = false,
                lastError = "No se pudo conectar a ${config.baseUrl}: ${err.message ?: "sin respuesta"}",
                lastCheckedMillis = System.currentTimeMillis()
            )
        }
    }

    suspend fun runRemoteBackup(
        config: BridgeConfig,
        serial: String
    ): BridgeOperationResult = postJson(
        config = config,
        path = "/api/v1/backup",
        payload = mapOf("serial" to serial)
    )

    suspend fun executeStageOnBridge(
        config: BridgeConfig,
        stageNumber: Int,
        serial: String,
        model: String,
        bootloader: String,
        relativeFilePaths: List<String>,
        confirmedByUser: Boolean
    ): BridgeOperationResult = postJson(
        config = config,
        path = "/api/v1/stage/execute",
        payload = mapOf(
            "stage" to stageNumber,
            "serial" to serial,
            "model" to model,
            "bootloader" to bootloader,
            "files" to relativeFilePaths,
            "confirmed_by_user" to confirmedByUser
        )
    )

    suspend fun uploadFileToBridge(
        config: BridgeConfig,
        localFile: File,
        targetFolder: String,
        expectedSha256: String
    ): BridgeOperationResult = withContext(Dispatchers.IO) {
        if (!isLocalOrPrivateHost(config.effectiveHost) || config.authToken.isBlank()) {
            return@withContext BridgeOperationResult(false, "Configuración de Bridge inválida o sin token.")
        }
        val request = Request.Builder()
            .url("${config.baseUrl}/api/v1/upload")
            .header("X-Bridge-Token", config.authToken.trim())
            .header("X-Target-Folder", targetFolder)
            .header("X-File-Name", localFile.name)
            .header("X-Expected-Sha256", expectedSha256)
            .post(localFile.asRequestBody("application/octet-stream".toMediaType()))
            .build()

        runCatching {
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val parsed = runCatching { mapAdapter.fromJson(body) }.getOrNull() ?: emptyMap()
                BridgeOperationResult(
                    success = resp.isSuccessful && (parsed["ok"] as? Boolean ?: false),
                    message = parsed["message"]?.toString() ?: "HTTP ${resp.code}",
                    output = parsed["output"]?.toString().orEmpty()
                )
            }
        }.getOrElse { err ->
            BridgeOperationResult(false, "Error subiendo ${localFile.name}: ${err.message}")
        }
    }

    suspend fun verifyRootViaBridge(
        config: BridgeConfig,
        serial: String
    ): RootVerificationResult? = withContext(Dispatchers.IO) {
        val result = postJson(
            config = config,
            path = "/api/v1/verify-root",
            payload = mapOf("serial" to serial)
        )
        if (!result.success && result.output.isBlank()) return@withContext null

        val parsed = runCatching { mapAdapter.fromJson(result.output) }.getOrNull() ?: return@withContext null
        val uidZero = parsed["uid_zero_confirmed"] as? Boolean ?: false
        val suPaths = (parsed["su_paths"] as? List<*>)?.map { it.toString() }.orEmpty()
        val superSu = parsed["supersu_installed"] as? Boolean ?: false
        val status = when {
            uidZero -> RootStatus.ROOT_VERIFIED
            suPaths.isNotEmpty() || superSu -> RootStatus.PARTIAL_OR_UNGRANTED
            else -> RootStatus.NOT_ROOTED
        }
        RootVerificationResult(
            status = status,
            suBinaryFound = suPaths.isNotEmpty(),
            suBinaryPaths = suPaths,
            superSuInstalled = superSu,
            superSuVersion = parsed["supersu_version"]?.toString(),
            privilegeCheckOutput = parsed["privilege_output"]?.toString() ?: result.message,
            uidZeroConfirmed = uidZero,
            systemMountState = parsed["system_mount"]?.toString() ?: "Desconocido",
            vendorMountState = parsed["vendor_mount"]?.toString() ?: "Desconocido",
            odmMountState = parsed["odm_mount"]?.toString() ?: "Desconocido",
            verifiedBootState = parsed["verified_boot"]?.toString() ?: "Desconocido",
            flashLockState = parsed["flash_locked"]?.toString() ?: "Desconocido",
            checkedViaBridgeAdb = true,
            timestampMillis = System.currentTimeMillis()
        )
    }

    private suspend fun postJson(
        config: BridgeConfig,
        path: String,
        payload: Map<String, Any?>
    ): BridgeOperationResult = withContext(Dispatchers.IO) {
        if (!isLocalOrPrivateHost(config.effectiveHost)) {
            return@withContext BridgeOperationResult(false, "Host no permitido fuera de LAN/USB local.")
        }
        if (config.authToken.isBlank()) {
            return@withContext BridgeOperationResult(false, "Token de autenticación Bridge faltante.")
        }

        val json = mapAdapter.toJson(payload)
        val request = Request.Builder()
            .url("${config.baseUrl}$path")
            .header("X-Bridge-Token", config.authToken.trim())
            .post(json.toRequestBody(jsonMediaType))
            .build()

        runCatching {
            client.newCall(request).execute().use { resp ->
                val body = resp.body?.string().orEmpty()
                val parsed = runCatching { mapAdapter.fromJson(body) }.getOrNull() ?: emptyMap()
                BridgeOperationResult(
                    success = resp.isSuccessful && (parsed["ok"] as? Boolean ?: false),
                    message = parsed["message"]?.toString() ?: "HTTP ${resp.code}",
                    output = parsed["output"]?.toString().orEmpty()
                )
            }
        }.getOrElse { err ->
            BridgeOperationResult(false, "Error de comunicación Bridge: ${err.message}")
        }
    }
}
