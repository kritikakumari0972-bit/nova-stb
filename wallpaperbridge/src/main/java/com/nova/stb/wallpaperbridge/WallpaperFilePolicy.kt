package com.nova.stb.wallpaperbridge

import java.io.File

internal object WallpaperFilePolicy {
    const val MAX_IMAGE_BYTES = 24L * 1024L * 1024L
    const val MAX_DECODE_PIXELS = 16L * 1024L * 1024L

    private val supportedExtensions = setOf("jpg", "jpeg", "png", "webp")

    fun isSupportedImage(fileName: String): Boolean =
        fileName.substringAfterLast('.', "").lowercase() in supportedExtensions

    fun isInsideStagingDirectory(imageFile: File, stagingDirectory: File): Boolean =
        imageFile.canonicalFile.parentFile == stagingDirectory.canonicalFile

    fun calculateSampleSize(
        width: Int,
        height: Int,
        desiredWidth: Int,
        desiredHeight: Int
    ): Int {
        require(width > 0 && height > 0) { "Image dimensions must be positive." }
        require(desiredWidth > 0 && desiredHeight > 0) { "Target dimensions must be positive." }

        var sampleSize = 1
        while (
            width / sampleSize > desiredWidth * 2 ||
            height / sampleSize > desiredHeight * 2 ||
            (width.toLong() / sampleSize) * (height.toLong() / sampleSize) > MAX_DECODE_PIXELS
        ) {
            sampleSize *= 2
        }
        return sampleSize
    }
}
