package com.nova.stb.ui

import android.app.Application
import android.net.Uri
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.nova.stb.data.FolderTransferProgress
import com.nova.stb.data.PrivateDnsConfig
import com.nova.stb.data.RemotePath
import com.nova.stb.data.StbRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = StbRepository(application)
    private val systemPreferences = application.getSharedPreferences("nova_stb_system_controls", 0)
    private val mutableState = MutableStateFlow(MainUiState())
    val state = mutableState.asStateFlow()
    private var activeTask: Job? = null

    fun updateHost(value: String) = mutableState.update { it.copy(host = value) }
    fun updatePort(value: String) = mutableState.update { it.copy(port = value.filter(Char::isDigit).take(5)) }
    fun updatePairingPort(value: String) = mutableState.update { it.copy(pairingPort = value.filter(Char::isDigit).take(5)) }
    fun updatePairingCode(value: String) = mutableState.update { it.copy(pairingCode = value.filter(Char::isDigit).take(6)) }
    fun setPlainTcpAcknowledged(value: Boolean) = mutableState.update { it.copy(allowPlainTcp = value) }
    fun selectTab(tab: AppTab) = mutableState.update { it.copy(tab = tab) }

    fun connectTcp() {
        val snapshot = mutableState.value
        runTask("Connecting over local ADB TCP…") {
            require(snapshot.allowPlainTcp) {
                "Confirm that this is a trusted home network before using plain TCP ADB."
            }
            val info = repository.connectTcp(
                snapshot.host.trim(),
                snapshot.port.toIntOrNull() ?: error("Enter a valid ADB port.")
            )
            mutableState.update {
                it.copy(
                    connected = true,
                    deviceInfo = info,
                    statusMessage = "Connected to ${info.manufacturer} ${info.model}."
                )
            }
            loadFilesAfterConnect()
        }
    }

    fun pairWirelessDebugging() {
        val snapshot = mutableState.value
        runTask("Pairing secure wireless debugging…") {
            val message = repository.pairWirelessDebugging(
                snapshot.host.trim(),
                snapshot.pairingPort.toIntOrNull() ?: error("Enter the pairing port shown by the STB."),
                snapshot.pairingCode
            )
            mutableState.update { it.copy(statusMessage = message) }
        }
    }

    fun connectWirelessDebugging() {
        val snapshot = mutableState.value
        runTask("Connecting over encrypted wireless debugging…") {
            val info = repository.connectWirelessDebugging(
                snapshot.host.trim(),
                snapshot.port.toIntOrNull() ?: error("Enter the connection port shown by the STB.")
            )
            mutableState.update {
                it.copy(
                    connected = true,
                    deviceInfo = info,
                    statusMessage = "Secure connection established with ${info.model}."
                )
            }
            loadFilesAfterConnect()
        }
    }

    private suspend fun loadFilesAfterConnect() {
        runCatching { repository.listFiles(RemotePath.ROOT) }
            .onSuccess { entries ->
                mutableState.update { it.copy(currentPath = RemotePath.ROOT, remoteFiles = entries) }
            }
            .onFailure { error ->
                mutableState.update {
                    it.copy(statusMessage = "Connected. Shared storage listing unavailable: ${error.message}")
                }
            }
    }

    fun disconnect() {
        repository.disconnect()
        mutableState.update {
            it.copy(
                connected = false,
                deviceInfo = null,
                remoteFiles = emptyList(),
                userApps = emptyList(),
                pendingDownloadPath = null,
                pendingDownloadFolderPath = null,
                statusMessage = "Disconnected."
            )
        }
    }

    fun refreshDeviceInfo() {
        runTask("Reading STB information…") {
            val info = repository.readDeviceInfo()
            mutableState.update {
                it.copy(deviceInfo = info, connected = true, statusMessage = "Device information updated.")
            }
        }
    }

    fun refreshFiles() {
        val path = mutableState.value.currentPath
        runTask("Reading $path…") {
            val files = repository.listFiles(path)
            mutableState.update { it.copy(remoteFiles = files, statusMessage = "Loaded ${files.size} items from $path.") }
        }
    }

    fun openDirectory(path: String) {
        runTask("Opening folder…") {
            val safePath = RemotePath.normalize(path)
            val files = repository.listFiles(safePath)
            mutableState.update { it.copy(currentPath = safePath, remoteFiles = files, statusMessage = "Opened ${safePath}.") }
        }
    }

    fun navigateUp() {
        val parent = RemotePath.parent(mutableState.value.currentPath)
        if (parent != mutableState.value.currentPath) openDirectory(parent)
    }

    fun uploadFile(uri: Uri) {
        val directory = mutableState.value.currentPath
        val fileName = repository.displayName(uri)
        runTask("Uploading $fileName…") {
            mutableState.update {
                it.copy(transferProgress = TransferProgressState("Uploading $fileName", 0L, null))
            }
            var lastUpdate = 0L
            val destination = repository.upload(uri, directory) { done, total ->
                val now = SystemClock.elapsedRealtime()
                if (now - lastUpdate >= 100L || (total != null && done >= total)) {
                    lastUpdate = now
                    mutableState.update {
                        it.copy(transferProgress = TransferProgressState("Uploading $fileName", done, total))
                    }
                }
            }
            mutableState.update {
                it.copy(transferProgress = null, statusMessage = "Uploaded to $destination.")
            }
            val refreshed = repository.listFiles(directory)
            mutableState.update { it.copy(remoteFiles = refreshed) }
        }
    }

    fun uploadFolder(treeUri: Uri) {
        val directory = mutableState.value.currentPath
        runTask("Preparing folder upload…") {
            mutableState.update {
                it.copy(transferProgress = TransferProgressState("Scanning selected folder", 0L, null))
            }
            var lastUpdate = 0L
            val count = repository.uploadFolder(treeUri, directory) { progress ->
                val now = SystemClock.elapsedRealtime()
                if (now - lastUpdate >= 100L || progress.completedFiles >= progress.totalFiles) {
                    lastUpdate = now
                    mutableState.update {
                        it.copy(transferProgress = progress.toUiState("Uploading"))
                    }
                }
            }
            val refreshed = repository.listFiles(directory)
            mutableState.update {
                it.copy(
                    remoteFiles = refreshed,
                    statusMessage = "Uploaded $count files from the selected folder to $directory."
                )
            }
        }
    }

    fun requestDownload(path: String) {
        runCatching { RemotePath.normalize(path) }
            .onSuccess { safe -> mutableState.update { it.copy(pendingDownloadPath = safe) } }
            .onFailure { error ->
                mutableState.update { it.copy(statusMessage = error.message ?: "Invalid remote path.") }
            }
    }

    fun requestFolderDownload(path: String) {
        runCatching { RemotePath.normalize(path) }
            .onSuccess { safe -> mutableState.update { it.copy(pendingDownloadFolderPath = safe) } }
            .onFailure { error ->
                mutableState.update { it.copy(statusMessage = error.message ?: "Invalid remote folder path.") }
            }
    }

    fun cancelPendingDownload() {
        mutableState.update { it.copy(pendingDownloadPath = null) }
    }

    fun cancelPendingFolderDownload() {
        mutableState.update { it.copy(pendingDownloadFolderPath = null) }
    }

    fun downloadPendingTo(uri: Uri) {
        val path = mutableState.value.pendingDownloadPath ?: return
        mutableState.update { it.copy(pendingDownloadPath = null) }
        val fileName = path.substringAfterLast('/').ifBlank { "file" }
        runTask("Downloading $fileName…") {
            mutableState.update {
                it.copy(transferProgress = TransferProgressState("Downloading $fileName", 0L, null))
            }
            var lastUpdate = 0L
            repository.download(path, uri) { done, total ->
                val now = SystemClock.elapsedRealtime()
                if (now - lastUpdate >= 100L || (total != null && done >= total)) {
                    lastUpdate = now
                    mutableState.update {
                        it.copy(transferProgress = TransferProgressState("Downloading $fileName", done, total))
                    }
                }
            }
            mutableState.update {
                it.copy(
                    pendingDownloadPath = null,
                    transferProgress = null,
                    statusMessage = "Saved $fileName to your phone."
                )
            }
        }
    }

    fun downloadFolderPendingTo(treeUri: Uri) {
        val path = mutableState.value.pendingDownloadFolderPath ?: return
        mutableState.update { it.copy(pendingDownloadFolderPath = null) }
        runTask("Preparing folder download…") {
            mutableState.update {
                it.copy(transferProgress = TransferProgressState("Scanning STB folder", 0L, null))
            }
            var lastUpdate = 0L
            val count = repository.downloadFolder(path, treeUri) { progress ->
                val now = SystemClock.elapsedRealtime()
                if (now - lastUpdate >= 100L || progress.completedFiles >= progress.totalFiles) {
                    lastUpdate = now
                    mutableState.update {
                        it.copy(transferProgress = progress.toUiState("Downloading"))
                    }
                }
            }
            mutableState.update {
                it.copy(
                    pendingDownloadFolderPath = null,
                    statusMessage = "Saved $count files from $path to your phone."
                )
            }
        }
    }

    fun applySystemWallpaper(uri: Uri) {
        val fileName = repository.displayName(uri)
        runTask("Sending $fileName to the STB and applying Android wallpaper…") {
            mutableState.update {
                it.copy(transferProgress = TransferProgressState("Uploading $fileName", 0L, null))
            }
            var lastUpdate = 0L
            val result = repository.applySystemWallpaper(uri) { done, total ->
                val now = SystemClock.elapsedRealtime()
                if (now - lastUpdate >= 100L || (total != null && done >= total)) {
                    lastUpdate = now
                    mutableState.update {
                        it.copy(transferProgress = TransferProgressState("Uploading $fileName", done, total))
                    }
                }
            }
            mutableState.update {
                it.copy(
                    transferProgress = null,
                    statusMessage = result
                )
            }
        }
    }

    fun requestWallpaperReset() {
        mutableState.update { it.copy(showWallpaperResetConfirmation = true) }
    }

    fun cancelWallpaperReset() {
        mutableState.update { it.copy(showWallpaperResetConfirmation = false) }
    }

    fun confirmWallpaperReset() {
        mutableState.update { it.copy(showWallpaperResetConfirmation = false) }
        runTask("Resetting the STB's Android system wallpaper…") {
            val result = repository.clearSystemWallpaper()
            mutableState.update { it.copy(statusMessage = result) }
        }
    }

    fun inspectSystemControls() {
        runTask("Inspecting the STB's system interface…") {
            val diagnostics = repository.inspectSystemUi()
            val dns = repository.readPrivateDnsConfig()
            val nightMode = runCatching { repository.readNightMode() }.getOrNull()
            val disabled = systemPreferences
                .getStringSet(KEY_DISABLED_AD_PACKAGES, emptySet())
                .orEmpty()
            mutableState.update {
                it.copy(
                    systemUiDiagnostics = diagnostics,
                    privateDnsConfig = dns,
                    privateDnsBackupAvailable = systemPreferences.getBoolean(KEY_DNS_BACKUP_SAVED, false),
                    nightMode = nightMode,
                    nightModeBackupAvailable = systemPreferences.getBoolean(KEY_NIGHT_MODE_BACKUP_SAVED, false),
                    disabledAdPackages = disabled,
                    statusMessage = "System inspection complete. Review detected components before changing anything."
                )
            }
        }
    }

    fun applyAdBlockingDns() {
        runTask("Applying ad-filtering Private DNS…") {
            val sdk = mutableState.value.deviceInfo?.sdk?.toIntOrNull()
                ?: error("Refresh device information before enabling DNS filtering.")
            require(sdk >= 28) {
                "Android Private DNS requires Android 9 (API 28) or newer. This STB reports API $sdk."
            }
            val original = repository.readPrivateDnsConfig()
            if (!systemPreferences.getBoolean(KEY_DNS_BACKUP_SAVED, false)) {
                systemPreferences.edit()
                    .putString(KEY_DNS_BACKUP_MODE, original.mode)
                    .putString(KEY_DNS_BACKUP_HOST, original.hostname)
                    .putBoolean(KEY_DNS_BACKUP_SAVED, true)
                    .apply()
            }

            val filtered = PrivateDnsConfig(
                mode = "hostname",
                hostname = AD_FILTER_DNS_HOSTNAME
            )
            repository.setPrivateDnsConfig(filtered)
            val actual = repository.readPrivateDnsConfig()
            mutableState.update {
                it.copy(
                    privateDnsConfig = actual,
                    privateDnsBackupAvailable = true,
                    statusMessage = "Ad-filtering DNS is enabled. Some ads may remain in server-delivered video or apps with built-in ads."
                )
            }
        }
    }

    fun restorePrivateDns() {
        runTask("Restoring previous Private DNS settings…") {
            require(systemPreferences.getBoolean(KEY_DNS_BACKUP_SAVED, false)) {
                "NovaSTB has no saved Private DNS settings to restore."
            }
            val original = PrivateDnsConfig(
                mode = systemPreferences.getString(KEY_DNS_BACKUP_MODE, "off").orEmpty(),
                hostname = systemPreferences.getString(KEY_DNS_BACKUP_HOST, "").orEmpty()
            )
            repository.setPrivateDnsConfig(original)
            systemPreferences.edit()
                .remove(KEY_DNS_BACKUP_MODE)
                .remove(KEY_DNS_BACKUP_HOST)
                .remove(KEY_DNS_BACKUP_SAVED)
                .apply()
            val actual = repository.readPrivateDnsConfig()
            mutableState.update {
                it.copy(
                    privateDnsConfig = actual,
                    privateDnsBackupAvailable = false,
                    statusMessage = "Previous Private DNS settings restored."
                )
            }
        }
    }

    fun setSystemNightMode(mode: String) {
        runTask("Changing the STB's system appearance…") {
            val sdk = mutableState.value.deviceInfo?.sdk?.toIntOrNull()
                ?: error("Refresh device information before changing system appearance.")
            require(sdk >= 28) {
                "This system appearance control requires Android 9 (API 28) or newer."
            }
            val original = repository.readNightMode()
            if (!systemPreferences.getBoolean(KEY_NIGHT_MODE_BACKUP_SAVED, false)) {
                systemPreferences.edit()
                    .putString(KEY_NIGHT_MODE_BACKUP, original)
                    .putBoolean(KEY_NIGHT_MODE_BACKUP_SAVED, true)
                    .apply()
            }
            repository.setNightMode(mode)
            val actual = repository.readNightMode()
            mutableState.update {
                it.copy(
                    nightMode = actual,
                    nightModeBackupAvailable = true,
                    statusMessage = "Android system appearance set to " + nightModeLabel(actual) + ". The proprietary Jio home screen may not follow this setting."
                )
            }
        }
    }

    fun restoreSystemNightMode() {
        runTask("Restoring the previous system appearance…") {
            require(systemPreferences.getBoolean(KEY_NIGHT_MODE_BACKUP_SAVED, false)) {
                "NovaSTB has no saved system appearance setting to restore."
            }
            val original = systemPreferences.getString(KEY_NIGHT_MODE_BACKUP, "auto").orEmpty()
            repository.setNightMode(original)
            systemPreferences.edit()
                .remove(KEY_NIGHT_MODE_BACKUP)
                .remove(KEY_NIGHT_MODE_BACKUP_SAVED)
                .apply()
            val actual = repository.readNightMode()
            mutableState.update {
                it.copy(
                    nightMode = actual,
                    nightModeBackupAvailable = false,
                    statusMessage = "Previous system appearance restored."
                )
            }
        }
    }

    fun requestDisableAdPackage(packageName: String) {
        val knownCandidates = mutableState.value.systemUiDiagnostics?.adPackageCandidates.orEmpty()
        if (packageName !in knownCandidates) {
            mutableState.update { it.copy(statusMessage = "Inspect the STB again before choosing a package.") }
            return
        }
        mutableState.update { it.copy(pendingAdPackageDisable = packageName) }
    }

    fun cancelDisableAdPackage() {
        mutableState.update { it.copy(pendingAdPackageDisable = null) }
    }

    fun confirmDisableAdPackage() {
        val packageName = mutableState.value.pendingAdPackageDisable ?: return
        runTask("Disabling selected promo candidate…") {
            repository.disableAdPackageCandidate(packageName)
            val updated = systemPreferences
                .getStringSet(KEY_DISABLED_AD_PACKAGES, emptySet())
                .orEmpty()
                .toMutableSet()
                .apply { add(packageName) }
            systemPreferences.edit().putStringSet(KEY_DISABLED_AD_PACKAGES, updated).apply()

            val diagnostics = repository.inspectSystemUi()
            mutableState.update {
                it.copy(
                    systemUiDiagnostics = diagnostics,
                    disabledAdPackages = updated,
                    pendingAdPackageDisable = null,
                    statusMessage = "Disabled $packageName for the current Android user. Re-enable it here if anything stops working."
                )
            }
        }
    }

    fun reEnableAdPackage(packageName: String) {
        val tracked = systemPreferences
            .getStringSet(KEY_DISABLED_AD_PACKAGES, emptySet())
            .orEmpty()
        if (packageName !in tracked) {
            mutableState.update { it.copy(statusMessage = "NovaSTB can only restore packages it disabled itself.") }
            return
        }
        runTask("Re-enabling $packageName…") {
            repository.enableAdPackage(packageName)
            val updated = tracked.toMutableSet().apply { remove(packageName) }
            systemPreferences.edit().putStringSet(KEY_DISABLED_AD_PACKAGES, updated).apply()
            val diagnostics = repository.inspectSystemUi()
            mutableState.update {
                it.copy(
                    systemUiDiagnostics = diagnostics,
                    disabledAdPackages = updated,
                    statusMessage = "Re-enabled $packageName."
                )
            }
        }
    }

    fun showRebootConfirmation() {
        mutableState.update { it.copy(showRebootConfirmation = true) }
    }

    fun cancelReboot() {
        mutableState.update { it.copy(showRebootConfirmation = false) }
    }

    fun confirmReboot() {
        mutableState.update { it.copy(showRebootConfirmation = false) }
        runTask("Sending reboot request to the STB…") {
            repository.rebootDevice()
            mutableState.update {
                it.copy(
                    connected = false,
                    deviceInfo = null,
                    remoteFiles = emptyList(),
                    userApps = emptyList(),
                    statusMessage = "The STB accepted the reboot request. Reconnect after it starts again."
                )
            }
        }
    }

    fun installApk(uri: Uri) {
        runTask("Installing APK…") {
            mutableState.update { it.copy(installProgress = 0f, installStatus = "Preparing APK…") }
            repository.installApk(uri) { progress, message ->
                mutableState.update {
                    it.copy(
                        installProgress = progress,
                        installStatus = message.ifBlank { "Installing…" }
                    )
                }
            }
            mutableState.update {
                it.copy(
                    installProgress = 100f,
                    installStatus = "Installation completed.",
                    statusMessage = "APK installed successfully."
                )
            }
            refreshAppsAfterInstall()
        }
    }

    private suspend fun refreshAppsAfterInstall() {
        runCatching { repository.listUserApps() }
            .onSuccess { apps -> mutableState.update { it.copy(userApps = apps) } }
    }

    fun refreshApps() {
        runTask("Reading installed user apps…") {
            val apps = repository.listUserApps()
            mutableState.update { it.copy(userApps = apps, statusMessage = "Found ${apps.size} user-installed apps.") }
        }
    }

    fun launchApp(packageName: String) {
        runTask("Launching $packageName…") {
            repository.launchApp(packageName)
            mutableState.update { it.copy(statusMessage = "Launch request sent to $packageName.") }
        }
    }

    fun requestUninstall(packageName: String) {
        mutableState.update { it.copy(pendingUninstallPackage = packageName) }
    }

    fun cancelUninstall() {
        mutableState.update { it.copy(pendingUninstallPackage = null) }
    }

    fun confirmUninstall() {
        val packageName = mutableState.value.pendingUninstallPackage ?: return
        runTask("Uninstalling $packageName…") {
            repository.uninstallUserApp(packageName)
            val apps = repository.listUserApps()
            mutableState.update {
                it.copy(
                    userApps = apps,
                    pendingUninstallPackage = null,
                    statusMessage = "Uninstalled $packageName for the current user."
                )
            }
        }
    }

    fun cancelCurrentTask() {
        activeTask?.cancel()
    }

    private fun runTask(label: String, task: suspend () -> Unit) {
        if (mutableState.value.busy) return

        lateinit var taskJob: Job
        taskJob = viewModelScope.launch(start = CoroutineStart.LAZY) {
            mutableState.update { it.copy(busy = true, statusMessage = label) }
            try {
                task()
            } catch (cancelled: CancellationException) {
                mutableState.update {
                    it.copy(
                        statusMessage = "Operation cancelled.",
                        transferProgress = null,
                        pendingDownloadPath = null,
                        pendingDownloadFolderPath = null
                    )
                }
                throw cancelled
            } catch (error: Exception) {
                mutableState.update {
                    it.copy(statusMessage = error.message ?: "The operation failed.", transferProgress = null)
                }
            } finally {
                mutableState.update { it.copy(busy = false, transferProgress = null) }
                if (activeTask === taskJob) activeTask = null
            }
        }
        activeTask = taskJob
        taskJob.start()
    }

    override fun onCleared() {
        repository.disconnect()
        super.onCleared()
    }

    class Factory(private val application: Application) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
                return MainViewModel(application) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class: ${modelClass.name}")
        }
    }
}

private const val KEY_DISABLED_AD_PACKAGES = "disabled_ad_packages"
private const val KEY_DNS_BACKUP_MODE = "private_dns_backup_mode"
private const val KEY_DNS_BACKUP_HOST = "private_dns_backup_host"
private const val KEY_DNS_BACKUP_SAVED = "private_dns_backup_saved"
private const val AD_FILTER_DNS_HOSTNAME = "dns.adguard-dns.com"
private const val KEY_NIGHT_MODE_BACKUP = "system_night_mode_backup"
private const val KEY_NIGHT_MODE_BACKUP_SAVED = "system_night_mode_backup_saved"

private fun nightModeLabel(mode: String): String = when (mode) {
    "yes" -> "dark"
    "no" -> "light"
    else -> "automatic"
}

private fun FolderTransferProgress.toUiState(action: String) = TransferProgressState(
    label = "$action $currentFile",
    bytesTransferred = bytesTransferred,
    totalBytes = totalBytes,
    completedItems = completedFiles,
    totalItems = totalFiles
)
