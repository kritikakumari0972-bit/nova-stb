package com.nova.stb.data

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import io.github.rhythmcache.adb.AdbClient
import io.github.rhythmcache.adb.FileKeyProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

data class DeviceInfo(
    val manufacturer: String,
    val model: String,
    val androidRelease: String,
    val sdk: String
)

data class RemoteEntry(
    val name: String,
    val path: String,
    val isDirectory: Boolean
)

data class FolderTransferProgress(
    val currentFile: String,
    val completedFiles: Int,
    val totalFiles: Int,
    val bytesTransferred: Long,
    val totalBytes: Long?
)

private data class FolderItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val uri: Uri? = null
)

/** One authenticated ADB session. Its key is kept in app-private, no-backup storage. */
class StbRepository(context: Context) {
    private val appContext = context.applicationContext
    private val keyProvider = FileKeyProvider(
        File(File(appContext.noBackupFilesDir, "adb"), "adbkey"),
        identityComment = "NovaSTB"
    )
    private val connectionLock = Mutex()

    @Volatile
    private var adbClient: AdbClient? = null

    suspend fun connectTcp(host: String, port: Int): DeviceInfo = withContext(Dispatchers.IO) {
        require(host.isNotBlank()) { "Enter the STB's local IP address or host name." }
        require(port in 1..65535) { "Enter a valid TCP port." }
        replaceConnection { AdbClient.connectTcp(host.trim(), port, keyProvider) }
    }

    suspend fun pairWirelessDebugging(
        host: String,
        pairingPort: Int,
        pairingCode: String
    ): String = withContext(Dispatchers.IO) {
        require(host.isNotBlank()) { "Enter the STB's local IP address or host name." }
        require(pairingPort in 1..65535) { "Enter a valid pairing port." }
        require(pairingCode.length == 6 && pairingCode.all { it in '0'..'9' }) {
            "The pairing code must contain six digits."
        }
        val result = AdbClient.pairTls(host.trim(), pairingPort, pairingCode, keyProvider)
        if (result.isSuccess) {
            "Wireless debugging pairing completed. Enter its connection port and connect."
        } else {
            throw result.exceptionOrNull() ?: IOException("Wireless pairing failed.")
        }
    }

    suspend fun connectWirelessDebugging(host: String, port: Int): DeviceInfo =
        withContext(Dispatchers.IO) {
            require(host.isNotBlank()) { "Enter the STB's local IP address or host name." }
            require(port in 1..65535) { "Enter a valid connection port." }
            replaceConnection { AdbClient.connectTls(host.trim(), port, keyProvider) }
        }

    private suspend fun replaceConnection(create: suspend () -> AdbClient): DeviceInfo =
        connectionLock.withLock {
            adbClient?.close()
            adbClient = null
            val candidate = create()
            try {
                val info = readDeviceInfo(candidate)
                adbClient = candidate
                info
            } catch (error: Throwable) {
                candidate.close()
                throw error
            }
        }

    suspend fun readDeviceInfo(): DeviceInfo = withContext(Dispatchers.IO) {
        readDeviceInfo(requireClient())
    }

    private suspend fun readDeviceInfo(client: AdbClient): DeviceInfo {
        suspend fun property(name: String): String {
            val result = client.shell("getprop $name")
            if (!result.isSuccess) {
                throw IOException(result.stderrText.ifBlank { "ADB could not read device information." })
            }
            return result.stdoutText.trim().ifBlank { "Unknown" }
        }
        return DeviceInfo(
            manufacturer = property("ro.product.manufacturer"),
            model = property("ro.product.model"),
            androidRelease = property("ro.build.version.release"),
            sdk = property("ro.build.version.sdk")
        )
    }

    suspend fun listFiles(path: String): List<RemoteEntry> = withContext(Dispatchers.IO) {
        val safePath = RemotePath.normalize(path)
        val result = requireClient().shell("ls -1p " + shellQuote(safePath))
        if (!result.isSuccess) {
            throw IOException(result.stderrText.ifBlank { result.stdoutText.ifBlank { "Unable to list this folder." } })
        }
        result.stdoutText
            .lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() && it != "." && it != ".." }
            .mapNotNull { rawName ->
                val directory = rawName.endsWith("/")
                val name = if (directory) rawName.dropLast(1) else rawName
                if (name.isBlank() || name == "." || name == "..") null
                else RemoteEntry(name, RemotePath.child(safePath, name), directory)
            }
            .sortedWith(compareBy<RemoteEntry> { !it.isDirectory }.thenBy { it.name.lowercase() })
            .toList()
    }

    suspend fun upload(
        uri: Uri,
        remoteDirectory: String,
        onProgress: (bytesDone: Long, totalBytes: Long?) -> Unit
    ): String = withContext(Dispatchers.IO) {
        uploadIntoDirectory(uri, remoteDirectory, onProgress = onProgress)
    }

    private suspend fun uploadIntoDirectory(
        uri: Uri,
        remoteDirectory: String,
        fileNameOverride: String? = null,
        onProgress: (bytesDone: Long, totalBytes: Long?) -> Unit
    ): String {
        val safeDirectory = RemotePath.normalize(remoteDirectory)
        val name = fileNameOverride ?: displayName(uri)
        val destination = RemotePath.child(safeDirectory, name)
        val temporaryPath = RemotePath.child(
            safeDirectory,
            ".novastb-upload-" + UUID.randomUUID() + ".part"
        )
        val totalBytes = contentSize(uri)
        val input = appContext.contentResolver.openInputStream(uri)
            ?: throw IOException("Android could not open the selected file.")

        onProgress(0L, totalBytes)
        return try {
            input.use {
                requireClient().sync.push(it, temporaryPath) { bytesDone ->
                    onProgress(bytesDone, totalBytes)
                }
            }
            val moveResult = requireClient().shell(
                "mv -f " + shellQuote(temporaryPath) + " " + shellQuote(destination)
            )
            if (!moveResult.isSuccess) {
                throw IOException(
                    moveResult.stderrText.ifBlank {
                        moveResult.stdoutText.ifBlank { "The upload completed but could not be moved into place." }
                    }
                )
            }
            destination
        } catch (error: Throwable) {
            withContext(NonCancellable) {
                runCatching {
                    requireClient().shell("rm -f " + shellQuote(temporaryPath))
                }
            }
            throw error
        }
    }

    /**
     * Uploads a SAF-selected folder. The traversal plan is capped and every file is
     * transferred sequentially so the single ADB sync stream is never used concurrently.
     */
    suspend fun uploadFolder(
        treeUri: Uri,
        remoteDirectory: String,
        onProgress: (FolderTransferProgress) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val safeParent = RemotePath.normalize(remoteDirectory)
        val rootDocumentId = DocumentsContract.getTreeDocumentId(treeUri)
        val rootName = readDocumentDisplayName(treeUri, rootDocumentId)
        val remoteRoot = RemotePath.child(safeParent, rootName)
        val items = mutableListOf<FolderItem>()
        collectLocalFolderItems(treeUri, rootDocumentId, remoteRoot, depth = 0, output = items)

        val directories = buildList {
            add(remoteRoot)
            items.filter { it.isDirectory }.forEach { add(it.path) }
        }
        directories.distinct().forEach { directory ->
            currentCoroutineContext().ensureActive()
            val result = requireClient().shell("mkdir -p " + shellQuote(directory))
            if (!result.isSuccess) {
                throw IOException(
                    result.stderrText.ifBlank { "Could not create remote folder " + directory + "." }
                )
            }
        }

        val files = items.filterNot { it.isDirectory }
        onProgress(FolderTransferProgress("Preparing folder", 0, files.size, 0L, null))
        files.forEachIndexed { index, item ->
            currentCoroutineContext().ensureActive()
            val source = item.uri ?: throw IOException("A selected folder item could not be opened.")
            val parent = RemotePath.parent(item.path)
            uploadIntoDirectory(source, parent, fileNameOverride = item.name) { bytesDone, totalBytes ->
                onProgress(
                    FolderTransferProgress(
                        currentFile = item.name,
                        completedFiles = index,
                        totalFiles = files.size,
                        bytesTransferred = bytesDone,
                        totalBytes = totalBytes
                    )
                )
            }
            onProgress(
                FolderTransferProgress(
                    currentFile = item.name,
                    completedFiles = index + 1,
                    totalFiles = files.size,
                    bytesTransferred = 0L,
                    totalBytes = null
                )
            )
        }
        files.size
    }

    /**
     * Downloads a remote folder into a new folder inside a SAF-selected destination.
     * Each file is staged in app cache and copied only after its remote read succeeds.
     */
    suspend fun downloadFolder(
        remoteDirectory: String,
        destinationTreeUri: Uri,
        onProgress: (FolderTransferProgress) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        val safeRoot = RemotePath.normalize(remoteDirectory)
        val rootStat = requireClient().sync.stat(safeRoot)
        require(rootStat.isDirectory) { "Choose a folder to download." }

        val items = mutableListOf<FolderItem>()
        collectRemoteFolderItems(safeRoot, depth = 0, output = items)
        val files = items.filterNot { it.isDirectory }
        val treeRootId = DocumentsContract.getTreeDocumentId(destinationTreeUri)
        val rootName = safeRoot.substringAfterLast('/').ifBlank { "STB-folder" }
        val rootDocument = DocumentsContract.createDocument(
            appContext.contentResolver,
            DocumentsContract.buildDocumentUriUsingTree(destinationTreeUri, treeRootId),
            DocumentsContract.Document.MIME_TYPE_DIR,
            rootName
        ) ?: throw IOException("The selected phone location cannot create folders.")

        val documentIds = mutableMapOf(
            safeRoot to DocumentsContract.getDocumentId(rootDocument)
        )
        items.filter { it.isDirectory }.forEach { item ->
            currentCoroutineContext().ensureActive()
            val parentPath = RemotePath.parent(item.path)
            val parentId = documentIds[parentPath]
                ?: throw IOException("The folder structure is incomplete at " + parentPath + ".")
            val childDocument = DocumentsContract.createDocument(
                appContext.contentResolver,
                DocumentsContract.buildDocumentUriUsingTree(destinationTreeUri, parentId),
                DocumentsContract.Document.MIME_TYPE_DIR,
                item.name
            ) ?: throw IOException("Could not create folder " + item.name + " on the phone.")
            documentIds[item.path] = DocumentsContract.getDocumentId(childDocument)
        }

        onProgress(FolderTransferProgress("Preparing folder", 0, files.size, 0L, null))
        files.forEachIndexed { index, item ->
            currentCoroutineContext().ensureActive()
            val parentId = documentIds[RemotePath.parent(item.path)]
                ?: throw IOException("The destination folder for " + item.name + " is missing.")
            val destination = DocumentsContract.createDocument(
                appContext.contentResolver,
                DocumentsContract.buildDocumentUriUsingTree(destinationTreeUri, parentId),
                mimeTypeFor(item.name),
                item.name
            ) ?: throw IOException("Could not create " + item.name + " on the phone.")
            try {
                download(item.path, destination) { bytesDone, totalBytes ->
                    onProgress(
                        FolderTransferProgress(
                            currentFile = item.name,
                            completedFiles = index,
                            totalFiles = files.size,
                            bytesTransferred = bytesDone,
                            totalBytes = totalBytes
                        )
                    )
                }
            } catch (error: Throwable) {
                withContext(NonCancellable) {
                    runCatching {
                        DocumentsContract.deleteDocument(appContext.contentResolver, destination)
                    }
                }
                throw error
            }
            onProgress(
                FolderTransferProgress(
                    currentFile = item.name,
                    completedFiles = index + 1,
                    totalFiles = files.size,
                    bytesTransferred = 0L,
                    totalBytes = null
                )
            )
        }
        files.size
    }

    private suspend fun collectLocalFolderItems(
        treeUri: Uri,
        directoryDocumentId: String,
        remoteDirectory: String,
        depth: Int,
        output: MutableList<FolderItem>
    ) {
        FolderTransferLimits.requireDepth(depth)
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, directoryDocumentId)
        val children = appContext.contentResolver.query(
            childrenUri,
            arrayOf(
                DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                DocumentsContract.Document.COLUMN_DISPLAY_NAME,
                DocumentsContract.Document.COLUMN_MIME_TYPE
            ),
            null,
            null,
            null
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
            val nameColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            val mimeColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
            if (idColumn < 0 || nameColumn < 0 || mimeColumn < 0) {
                throw IOException("The selected document provider returned incomplete folder information.")
            }
            buildList<Triple<String, String, Boolean>> {
                while (cursor.moveToNext()) {
                    val id = cursor.getString(idColumn)
                    val name = cursor.getString(nameColumn)
                    val mime = cursor.getString(mimeColumn)
                    if (!id.isNullOrBlank() && !name.isNullOrBlank() && name != "." && name != "..") {
                        add(Triple(id, name, mime == DocumentsContract.Document.MIME_TYPE_DIR))
                    }
                }
            }
        } ?: throw IOException("Android could not read the selected folder.")

        children.forEach { (documentId, name, isDirectory) ->
            currentCoroutineContext().ensureActive()
            FolderTransferLimits.requireEntryCapacity(output.size)
            val remotePath = RemotePath.child(remoteDirectory, name)
            val childUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
            output += FolderItem(name, remotePath, isDirectory, if (isDirectory) null else childUri)
            if (isDirectory) {
                collectLocalFolderItems(
                    treeUri,
                    documentId,
                    remotePath,
                    depth + 1,
                    output
                )
            }
        }
    }

    private suspend fun collectRemoteFolderItems(
        remoteDirectory: String,
        depth: Int,
        output: MutableList<FolderItem>
    ) {
        FolderTransferLimits.requireDepth(depth)
        listFiles(remoteDirectory).forEach { entry ->
            currentCoroutineContext().ensureActive()
            FolderTransferLimits.requireEntryCapacity(output.size)
            output += FolderItem(entry.name, entry.path, entry.isDirectory)
            if (entry.isDirectory) {
                collectRemoteFolderItems(entry.path, depth + 1, output)
            }
        }
    }

    private fun readDocumentDisplayName(treeUri: Uri, documentId: String): String {
        val documentUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId)
        return appContext.contentResolver.query(
            documentUri,
            arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            val nameColumn = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
            if (nameColumn >= 0 && cursor.moveToFirst()) {
                cursor.getString(nameColumn)?.takeIf { it.isNotBlank() }
            } else null
        } ?: throw IOException("Android could not read the selected folder name.")
    }

    private fun mimeTypeFor(fileName: String): String {
        val extension = fileName.substringAfterLast('.', "").lowercase()
        return when (extension) {
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "mp4" -> "video/mp4"
            "mp3" -> "audio/mpeg"
            "pdf" -> "application/pdf"
            "txt" -> "text/plain"
            else -> "application/octet-stream"
        }
    }

    suspend fun download(
        remotePath: String,
        destination: Uri,
        onProgress: (bytesDone: Long, totalBytes: Long?) -> Unit
    ) = withContext(Dispatchers.IO) {
        val safePath = RemotePath.normalize(remotePath)
        val stat = requireClient().sync.stat(safePath)
        require(stat.isFile) { "Choose a file, not a folder, to download." }
        val totalBytes = stat.size.takeIf { it >= 0L }
        val temporaryFile = File.createTempFile("novastb-download-", ".part", appContext.cacheDir)

        onProgress(0L, totalBytes)
        try {
            temporaryFile.outputStream().use { output ->
                requireClient().sync.pull(safePath, output) { bytesDone ->
                    onProgress(bytesDone, totalBytes)
                }
            }

            // Only create/write the user-selected destination after the remote read completed.
            withContext(NonCancellable) {
                val output = appContext.contentResolver.openOutputStream(destination, "w")
                    ?: throw IOException("Android could not create the destination file.")
                output.use { target ->
                    temporaryFile.inputStream().use { source -> source.copyTo(target) }
                }
            }
        } finally {
            temporaryFile.delete()
        }
    }

    private fun contentSize(uri: Uri): Long? {
        return appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val index = cursor.getColumnIndex(OpenableColumns.SIZE)
            if (index < 0 || cursor.isNull(index)) null
            else cursor.getLong(index).takeIf { it >= 0L }
        }
    }

    /**
     * Installs the bundled Nova Home companion on an already-authorized Android TV/STB.
     * The TV still decides whether the user may select it as the default HOME app.
     */
    suspend fun installNovaHome(onProgress: (Float, String) -> Unit): Boolean =
        withContext(Dispatchers.IO) {
            val bundledApk = File.createTempFile("nova-home-", ".apk", appContext.cacheDir)
            try {
                appContext.assets.open("novahome.apk").use { input ->
                    bundledApk.outputStream().use { output -> input.copyTo(output) }
                }
                require(bundledApk.length() > 0L) {
                    "Nova Home is missing from this NovaSTB build. Rebuild the combined APK."
                }
                requireClient().install.install(bundledApk, flags = listOf("-r")).collect { progress ->
                    onProgress(progress.percentage, progress.statusText)
                }
                val settings = requireClient().shell("am start -a android.settings.HOME_SETTINGS")
                settings.isSuccess
            } finally {
                bundledApk.delete()
            }
        }

    suspend fun installApk(uri: Uri, onProgress: (Float, String) -> Unit) =
        withContext(Dispatchers.IO) {
            val name = displayName(uri)
            require(name.endsWith(".apk", ignoreCase = true)) {
                "Choose a single .apk file. Split bundles are not supported in this alpha."
            }
            val tempApk = File.createTempFile("novastb-install-", ".apk", appContext.cacheDir)
            try {
                val input = appContext.contentResolver.openInputStream(uri)
                    ?: throw IOException("Android could not open this APK.")
                input.use { source -> tempApk.outputStream().use { target -> source.copyTo(target) } }
                require(tempApk.length() > 0L) { "The selected APK is empty." }
                requireClient().install.install(tempApk, flags = listOf("-r")).collect { progress ->
                    onProgress(progress.percentage, progress.statusText)
                }
            } finally {
                tempApk.delete()
            }
        }

    suspend fun listUserApps(): List<String> = withContext(Dispatchers.IO) {
        val result = requireClient().shell("pm list packages -3")
        if (!result.isSuccess) {
            throw IOException(result.stderrText.ifBlank { "Unable to list installed applications." })
        }
        result.stdoutText
            .lineSequence()
            .map { it.trim().removePrefix("package:") }
            .filter { it.isNotBlank() && isValidPackageName(it) }
            .distinct()
            .sorted()
            .toList()
    }

    suspend fun launchApp(packageName: String) = withContext(Dispatchers.IO) {
        require(isValidPackageName(packageName)) { "Invalid package name." }
        val result = requireClient().shell("monkey -p $packageName 1")
        if (!result.isSuccess || result.stdoutText.contains("No activities found", true)) {
            throw IOException(result.stderrText.ifBlank { result.stdoutText.ifBlank { "The app could not be launched." } })
        }
    }

    suspend fun uninstallUserApp(packageName: String) = withContext(Dispatchers.IO) {
        require(isValidPackageName(packageName)) { "Invalid package name." }
        require(packageName in listUserApps()) {
            "NovaSTB only uninstalls third-party user apps listed by Package Manager."
        }
        val result = requireClient().shell("pm uninstall --user 0 $packageName")
        if (!result.isSuccess || !result.stdoutText.contains("Success", ignoreCase = true)) {
            throw IOException(result.stderrText.ifBlank { result.stdoutText.ifBlank { "Uninstall failed." } })
        }
    }

    fun displayName(uri: Uri): String {
        val projection = arrayOf(OpenableColumns.DISPLAY_NAME)
        appContext.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) {
                    cursor.getString(index)?.takeIf { it.isNotBlank() }?.let { return it }
                }
            }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "selected-file"
    }

    private fun requireClient(): AdbClient {
        val client = adbClient
        if (client == null || client.isClosed) throw IOException("Not connected. Connect to the STB first.")
        return client
    }

    private fun shellQuote(value: String): String =
        "'" + value.replace("'".toRegex(), """'"'""") + "'"

    private fun isValidPackageName(value: String): Boolean {
        val segments = value.split('.')
        return segments.size >= 2 && segments.all { segment ->
            segment.isNotEmpty() &&
                (segment.first().isLetter() || segment.first() == '_') &&
                segment.drop(1).all { it.isLetterOrDigit() || it == '_' }
        }
    }

    fun disconnect() {
        adbClient?.close()
        adbClient = null
    }
}
