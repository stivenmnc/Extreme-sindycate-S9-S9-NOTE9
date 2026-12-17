package com.example.data.diagnostics

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbDevice
import android.hardware.usb.UsbManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.domain.model.UsbCommunicationTestResult
import com.example.domain.model.UsbEndpointSummary
import com.example.domain.model.UsbOtgDeviceInfo
import com.example.domain.model.UsbSamsungMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class UsbOtgDiagnosticsManager(private val context: Context) {

    companion object {
        const val SAMSUNG_VENDOR_ID = 0x04E8 // 1256
        const val ACTION_USB_PERMISSION = "com.example.EXTREME_ROOT_USB_PERMISSION"

        private val DOWNLOAD_MODE_PIDS = setOf(0x685D, 0x68C3)
        private val ADB_MTP_PIDS = setOf(0x6860)
        private val ADB_MODEM_PIDS = setOf(0x6865, 0x6866, 0x6877)
    }

    private val usbManager: UsbManager? =
        context.getSystemService(Context.USB_SERVICE) as? UsbManager

    fun isUsbHostSupported(): Boolean {
        return context.packageManager.hasSystemFeature(PackageManager.FEATURE_USB_HOST)
    }

    fun scanAttachedUsbDevices(): List<UsbOtgDeviceInfo> {
        val manager = usbManager ?: return emptyList()
        val devices = runCatching { manager.deviceList.values.toList() }.getOrDefault(emptyList())
        return devices.map { device -> mapUsbDevice(manager, device) }
    }

    fun requestUsbPermission(deviceName: String): Boolean {
        val manager = usbManager ?: return false
        val rawDevice = manager.deviceList.values.firstOrNull { it.deviceName == deviceName } ?: return false
        if (manager.hasPermission(rawDevice)) return true

        val explicitIntent = Intent(ACTION_USB_PERMISSION).apply {
            setPackage(context.packageName)
        }
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
        val pendingIntent = PendingIntent.getBroadcast(context, 1001, explicitIntent, flags)
        manager.requestPermission(rawDevice, pendingIntent)
        return true
    }

    fun registerUsbEventsReceiver(onEvent: () -> Unit): BroadcastReceiver {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                onEvent()
            }
        }
        val filter = IntentFilter().apply {
            addAction(UsbManager.ACTION_USB_DEVICE_ATTACHED)
            addAction(UsbManager.ACTION_USB_DEVICE_DETACHED)
            addAction(ACTION_USB_PERMISSION)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        return receiver
    }

    /**
     * Executes a strictly non-destructive USB OTG communication probe:
     * - Verifies USB Host and device handle access
     * - Reads raw USB descriptors and serial (when permitted)
     * - Checks claimable interfaces and Bulk IN/OUT endpoints
     * - NEVER writes partitions or sends destructive flash commands
     */
    suspend fun runNonDestructiveUsbProbe(targetDeviceName: String? = null): UsbCommunicationTestResult =
        withContext(Dispatchers.IO) {
            if (!isUsbHostSupported()) {
                return@withContext UsbCommunicationTestResult(
                    executed = true,
                    passed = false,
                    summaryMessage = "Este dispositivo Android no expone soporte USB Host (OTG).",
                    technicalNotes = listOf("Usa ExtremeRoot Bridge en PC Windows para operaciones USB/Odin."),
                    timestampMillis = System.currentTimeMillis()
                )
            }

            val manager = usbManager ?: return@withContext UsbCommunicationTestResult(
                executed = true,
                passed = false,
                summaryMessage = "Servicio UsbManager no disponible en el sistema.",
                timestampMillis = System.currentTimeMillis()
            )

            val attached = runCatching { manager.deviceList.values.toList() }.getOrDefault(emptyList())
            if (attached.isEmpty()) {
                return@withContext UsbCommunicationTestResult(
                    executed = true,
                    passed = false,
                    summaryMessage = "No hay ningún dispositivo conectado por cable USB OTG.",
                    technicalNotes = listOf("Conecta el Samsung mediante adaptador OTG y vuelve a ejecutar la prueba."),
                    timestampMillis = System.currentTimeMillis()
                )
            }

            val target = attached.firstOrNull { it.deviceName == targetDeviceName }
                ?: attached.firstOrNull { it.vendorId == SAMSUNG_VENDOR_ID }
                ?: attached.first()

            val mapped = mapUsbDevice(manager, target)
            if (!mapped.hasPermission) {
                return@withContext UsbCommunicationTestResult(
                    executed = true,
                    passed = false,
                    downloadModeDetected = mapped.samsungMode == UsbSamsungMode.DOWNLOAD_MODE,
                    summaryMessage = "Dispositivo ${mapped.vidPidHex} detectado, pero falta permiso USB OTG.",
                    technicalNotes = listOf(
                        "Pulsa 'Solicitar permiso USB' para autorizar la lectura de descriptores sin escritura.",
                        "Modo detectado: ${mapped.samsungMode.labelEs}"
                    ),
                    timestampMillis = System.currentTimeMillis()
                )
            }

            val notes = mutableListOf<String>()
            var descriptorBytes = 0
            var claimableCount = 0
            var bulkReady = false
            var usbFd: Int? = null
            var lokeAttempted = false
            var lokeVerified = false
            var lokeResp = ""

            val connection = runCatching { manager.openDevice(target) }.getOrNull()
            if (connection == null) {
                return@withContext UsbCommunicationTestResult(
                    executed = true,
                    passed = false,
                    downloadModeDetected = mapped.samsungMode == UsbSamsungMode.DOWNLOAD_MODE,
                    summaryMessage = "No se pudo abrir conexión USB (openDevice devolvió null para ${mapped.vidPidHex}).",
                    technicalNotes = listOf("El kernel o controlador actual impide abrir el dispositivo directamente desde Android."),
                    timestampMillis = System.currentTimeMillis()
                )
            }

            try {
                usbFd = runCatching { connection.fileDescriptor }.getOrNull()
                if (usbFd != null && usbFd >= 0) {
                    notes.add("Descriptor de archivo USB UsbManager obtenido (fd=$usbFd; compatible para libusb/termux-usb).")
                }

                val rawDesc = runCatching { connection.rawDescriptors }.getOrNull()
                descriptorBytes = rawDesc?.size ?: 0
                notes.add("Descriptores USB leídos sin escritura: $descriptorBytes bytes.")
                val serial = runCatching { connection.serial }.getOrNull()
                if (!serial.isNullOrBlank()) {
                    notes.add("Serie USB reportada por descriptor: $serial")
                }

                var lokeInterface: android.hardware.usb.UsbInterface? = null
                var lokeInEp: android.hardware.usb.UsbEndpoint? = null
                var lokeOutEp: android.hardware.usb.UsbEndpoint? = null

                for (i in 0 until target.interfaceCount) {
                    val iface = target.getInterface(i)
                    val claimed = runCatching { connection.claimInterface(iface, false) }.getOrDefault(false)
                    if (claimed) {
                        claimableCount++
                        var inEp: android.hardware.usb.UsbEndpoint? = null
                        var outEp: android.hardware.usb.UsbEndpoint? = null
                        for (epIdx in 0 until iface.endpointCount) {
                            val ep = iface.getEndpoint(epIdx)
                            if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                                if (ep.direction == UsbConstants.USB_DIR_IN) inEp = ep
                                if (ep.direction == UsbConstants.USB_DIR_OUT) outEp = ep
                            }
                        }
                        if (inEp != null && outEp != null) {
                            bulkReady = true
                            // Prefer CDC Data interface (class 10) or first Bulk IN+OUT interface for Loke probe
                            if (lokeInterface == null || iface.interfaceClass == UsbConstants.USB_CLASS_CDC_DATA) {
                                lokeInterface = iface
                                lokeInEp = inEp
                                lokeOutEp = outEp
                            }
                        }
                        connection.releaseInterface(iface)
                    }
                }

                notes.add("Interfaces accesibles en prueba no destructiva: $claimableCount/${target.interfaceCount}.")

                // Non-destructive Samsung Download Mode Loke handshake ("ODIN" -> "LOKE"):
                // Strictly sends ONLY the 4-byte identification ping; NEVER begins flash session or writes partitions.
                if (mapped.samsungMode == UsbSamsungMode.DOWNLOAD_MODE &&
                    lokeInterface != null && lokeInEp != null && lokeOutEp != null
                ) {
                    lokeAttempted = true
                    val claimedForLoke = runCatching { connection.claimInterface(lokeInterface, false) }.getOrDefault(false)
                    if (claimedForLoke) {
                        try {
                            val ping = "ODIN".toByteArray(Charsets.US_ASCII)
                            val sent = connection.bulkTransfer(lokeOutEp, ping, ping.size, 1200)
                            if (sent == ping.size) {
                                val rxBuf = ByteArray(16)
                                val received = connection.bulkTransfer(lokeInEp, rxBuf, rxBuf.size, 1500)
                                if (received > 0) {
                                    val ascii = String(rxBuf, 0, received, Charsets.US_ASCII)
                                    lokeResp = ascii
                                    if (ascii.startsWith("LOKE")) {
                                        lokeVerified = true
                                        notes.add("Handshake Samsung Download Mode confirmado ('ODIN' -> 'LOKE', 0 particiones escritas).")
                                    } else {
                                        notes.add("Respuesta USB recibida tras 'ODIN': '$ascii' ($received bytes).")
                                    }
                                } else {
                                    notes.add("Sin respuesta de lectura 'LOKE' en timeout USB ($received).")
                                }
                            } else {
                                notes.add("No se pudo enviar ping 'ODIN' por endpoint Bulk OUT (resultado=$sent).")
                            }
                        } finally {
                            runCatching { connection.releaseInterface(lokeInterface) }
                        }
                    } else {
                        notes.add("No se pudo reclamar la interfaz CDC/Bulk para el ping 'ODIN' -> 'LOKE'.")
                    }
                } else if (mapped.samsungMode == UsbSamsungMode.DOWNLOAD_MODE) {
                    notes.add("ADVERTENCIA: Download Mode (04E8:685D) detectado, pero sin interfaz Bulk IN/OUT reclamable para ping Loke.")
                }

                if (mapped.samsungMode == UsbSamsungMode.DOWNLOAD_MODE) {
                    notes.add("Comando OTG alternativo en Termux: ${mapped.termuxUsbCommand}")
                    notes.add("IMPORTANTE: Incluso con 'ODIN' -> 'LOKE' verificado, Heimdall no flashea .tar.md5/.lz4 sin extraer ni garantiza compatibilidad total en sdm845.")
                }
            } finally {
                runCatching { connection.close() }
            }

            val passed = descriptorBytes > 0 && claimableCount > 0 && bulkReady
            UsbCommunicationTestResult(
                executed = true,
                passed = passed,
                nonDestructiveConfirmed = true,
                descriptorBytesRead = descriptorBytes,
                claimableInterfaceCount = claimableCount,
                bulkEndpointsReady = bulkReady,
                downloadModeDetected = mapped.samsungMode == UsbSamsungMode.DOWNLOAD_MODE,
                lokeHandshakeAttempted = lokeAttempted,
                lokeHandshakeVerified = lokeVerified,
                lokeResponseText = lokeResp,
                usbFileDescriptor = usbFd,
                heimdallDirectFlashGuaranteed = false,
                summaryMessage = when {
                    passed && lokeVerified ->
                        "Download Mode Samsung verificado por USB OTG ('ODIN' -> 'LOKE', ${mapped.vidPidHex}) sin escribir particiones."
                    passed ->
                        "Comunicación USB no destructiva verificada (${mapped.vidPidHex} · ${mapped.samsungMode.labelEs})."
                    else ->
                        "Dispositivo ${mapped.vidPidHex} detectado, pero las interfaces bulk no quedaron disponibles ($claimableCount reclamables)."
                },
                technicalNotes = notes,
                timestampMillis = System.currentTimeMillis()
            )
        }

    private fun mapUsbDevice(manager: UsbManager, device: UsbDevice): UsbOtgDeviceInfo {
        val hasPerm = runCatching { manager.hasPermission(device) }.getOrDefault(false)
        val isSamsung = device.vendorId == SAMSUNG_VENDOR_ID
        val mode = when {
            !isSamsung -> UsbSamsungMode.NON_SAMSUNG
            device.productId in DOWNLOAD_MODE_PIDS -> UsbSamsungMode.DOWNLOAD_MODE
            device.productId in ADB_MTP_PIDS -> UsbSamsungMode.ADB_MTP_COMPOSITE
            device.productId in ADB_MODEM_PIDS -> UsbSamsungMode.ADB_MODEM
            device.productId == 0x68C3 -> UsbSamsungMode.SERIAL_BOOTLOADER
            else -> UsbSamsungMode.OTHER_SAMSUNG
        }

        val interfaces = (0 until device.interfaceCount).map { idx ->
            val iface = device.getInterface(idx)
            var hasIn = false
            var hasOut = false
            for (epIdx in 0 until iface.endpointCount) {
                val ep = iface.getEndpoint(epIdx)
                if (ep.type == UsbConstants.USB_ENDPOINT_XFER_BULK) {
                    if (ep.direction == UsbConstants.USB_DIR_IN) hasIn = true
                    if (ep.direction == UsbConstants.USB_DIR_OUT) hasOut = true
                }
            }
            UsbEndpointSummary(
                interfaceId = iface.id,
                interfaceClass = iface.interfaceClass,
                interfaceSubclass = iface.interfaceSubclass,
                interfaceProtocol = iface.interfaceProtocol,
                hasBulkIn = hasIn,
                hasBulkOut = hasOut
            )
        }

        val serial = if (hasPerm) {
            runCatching { device.serialNumber.orEmpty() }.getOrDefault("No legible")
        } else {
            "Requiere permiso USB"
        }

        val termuxCmd = "termux-usb -r -e \"./heimdall detect\" ${device.deviceName}"

        return UsbOtgDeviceInfo(
            deviceName = device.deviceName,
            vendorId = device.vendorId,
            productId = device.productId,
            manufacturerName = runCatching { device.manufacturerName.orEmpty() }.getOrDefault("")
                .ifBlank { if (isSamsung) "Samsung Electronics" else "Desconocido" },
            productName = runCatching { device.productName.orEmpty() }.getOrDefault("")
                .ifBlank { mode.labelEs },
            serialNumber = serial.ifBlank { "No disponible" },
            isSamsungVendor = isSamsung,
            samsungMode = mode,
            hasPermission = hasPerm,
            interfaceCount = device.interfaceCount,
            interfaces = interfaces,
            termuxUsbCommand = termuxCmd
        )
    }
}
