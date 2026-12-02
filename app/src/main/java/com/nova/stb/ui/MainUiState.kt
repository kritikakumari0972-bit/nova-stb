package com.nova.stb.ui

import com.nova.stb.data.DeviceInfo
import com.nova.stb.data.RemoteEntry
import com.nova.stb.data.PrivateDnsConfig
import com.nova.stb.data.SystemUiDiagnostics

enum class AppTab(val label: String, val marker: String) {
    CONNECT("Connect", "01"),
    INSTALL("Install", "02"),
    FILES("Files", "03"),
    APPS("Apps", "04"),
    DEVICE("Device", "05")
}

data class TransferProgressState(
    val label: String,
    val bytesTransferred: Long,
    val totalBytes: Long?,
    val completedItems: Int? = null,
    val totalItems: Int? = null
) {
    val fraction: Float?
        get() = totalBytes
            ?.takeIf { it > 0L }
            ?.let { (bytesTransferred.toDouble() / it.toDouble()).coerceIn(0.0, 1.0).toFloat() }
}

data class MainUiState(
    val host: String = "",
    val port: String = "5555",
    val pairingPort: String = "",
    val pairingCode: String = "",
    val allowPlainTcp: Boolean = false,
    val connected: Boolean = false,
    val busy: Boolean = false,
    val transferProgress: TransferProgressState? = null,
    val statusMessage: String = "Connect an Android TV or set-top box on the same trusted Wi-Fi network.",
    val deviceInfo: DeviceInfo? = null,
    val tab: AppTab = AppTab.CONNECT,
    val currentPath: String = "/sdcard",
    val remoteFiles: List<RemoteEntry> = emptyList(),
    val userApps: List<String> = emptyList(),
    val installProgress: Float = 0f,
    val installStatus: String = "",
    val pendingDownloadPath: String? = null,
    val pendingDownloadFolderPath: String? = null,
    val pendingUninstallPackage: String? = null,
    val systemUiDiagnostics: SystemUiDiagnostics? = null,
    val privateDnsConfig: PrivateDnsConfig? = null,
    val privateDnsBackupAvailable: Boolean = false,
    val nightMode: String? = null,
    val nightModeBackupAvailable: Boolean = false,
    val disabledAdPackages: Set<String> = emptySet(),
    val pendingAdPackageDisable: String? = null,
    val showRebootConfirmation: Boolean = false,
    val showWallpaperResetConfirmation: Boolean = false
)
