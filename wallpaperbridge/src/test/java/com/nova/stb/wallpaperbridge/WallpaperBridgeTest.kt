package com.nova.stb.wallpaperbridge

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperBridgeTest {
    @Test
    fun acceptsOnlySupportedStillImageFormats() {
        assertTrue(WallpaperFilePolicy.isSupportedImage("background.jpg"))
        assertTrue(WallpaperFilePolicy.isSupportedImage("background.jpeg"))
        assertTrue(WallpaperFilePolicy.isSupportedImage("background.png"))
        assertTrue(WallpaperFilePolicy.isSupportedImage("background.webp"))
        assertFalse(WallpaperFilePolicy.isSupportedImage("animation.gif"))
        assertFalse(WallpaperFilePolicy.isSupportedImage("background.svg"))
        assertFalse(WallpaperFilePolicy.isSupportedImage("movie.mp4"))
    }

    @Test
    fun restrictsImageToDedicatedStagingDirectory() {
        val root = File("build/test-wallpapers").canonicalFile
        val accepted = File(root, "background.png")
        val outside = File(root.parentFile, "outside.png")

        assertTrue(WallpaperFilePolicy.isInsideStagingDirectory(accepted, root))
        assertFalse(WallpaperFilePolicy.isInsideStagingDirectory(outside, root))
        assertFalse(
            WallpaperFilePolicy.isInsideStagingDirectory(
                File(root, "../outside.png"),
                root
            )
        )
    }

    @Test
    fun downsamplesLargeImagesByPowerOfTwo() {
        assertEquals(
            4,
            WallpaperFilePolicy.calculateSampleSize(8000, 6000, 1920, 1080)
        )
        assertEquals(
            1,
            WallpaperFilePolicy.calculateSampleSize(1280, 720, 1920, 1080)
        )
    }
}
