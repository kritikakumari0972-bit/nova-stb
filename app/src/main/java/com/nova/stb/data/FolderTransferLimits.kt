package com.nova.stb.data

/**
 * Hard bounds for folder traversal. NovaSTB uses one active ADB transfer at a time
 * because the repository owns one sync stream per device connection.
 */
internal object FolderTransferLimits {
    const val MAX_ENTRIES = 250
    const val MAX_DEPTH = 8
    const val MAX_CONCURRENT_TRANSFERS = 1

    fun requireEntryCapacity(currentEntries: Int) {
        require(currentEntries < MAX_ENTRIES) {
            "Folder contains more than $MAX_ENTRIES items. Select a smaller folder."
        }
    }

    fun requireDepth(depth: Int) {
        require(depth in 0..MAX_DEPTH) {
            "Folder nesting is limited to $MAX_DEPTH levels."
        }
    }
}
