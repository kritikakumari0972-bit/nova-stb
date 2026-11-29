package com.nova.stb.data

import org.junit.Assert.assertEquals
import org.junit.Test

class FolderTransferLimitsTest {
    @Test
    fun acceptsAnEntryBelowTheConfiguredLimit() {
        FolderTransferLimits.requireEntryCapacity(FolderTransferLimits.MAX_ENTRIES - 1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsAnEntryBeyondTheConfiguredLimit() {
        FolderTransferLimits.requireEntryCapacity(FolderTransferLimits.MAX_ENTRIES)
    }

    @Test
    fun acceptsTheMaximumFolderDepth() {
        FolderTransferLimits.requireDepth(FolderTransferLimits.MAX_DEPTH)
        assertEquals(250, FolderTransferLimits.MAX_ENTRIES)
        assertEquals(1, FolderTransferLimits.MAX_CONCURRENT_TRANSFERS)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsFoldersDeeperThanTheConfiguredLimit() {
        FolderTransferLimits.requireDepth(FolderTransferLimits.MAX_DEPTH + 1)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsNegativeDepth() {
        FolderTransferLimits.requireDepth(-1)
    }
}
