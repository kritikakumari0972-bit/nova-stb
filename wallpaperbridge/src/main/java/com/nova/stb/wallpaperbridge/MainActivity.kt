package com.nova.stb.wallpaperbridge

import android.app.Activity
import android.app.WallpaperManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Bundle
import android.os.Environment
import android.widget.TextView
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply {
            text = "NovaSTB is applying the Android system wallpaper…"
            textSize = 18f
            setPadding(32, 32, 32, 32)
        })

        val result = runCatching {
            when (intent?.action) {
                ACTION_APPLY -> applyWallpaper(
                    intent?.getStringExtra(EXTRA_IMAGE_PATH)
                        ?: throw IOException("No wallpaper image was provided.")
                )
                ACTION_CLEAR -> {
                    WallpaperManager.getInstance(applicationContext)
                        .clear(WallpaperManager.FLAG_SYSTEM)
                    "CLEARED: Android system wallpaper reset to the device default."
                }
                else -> throw IOException("Unsupported wallpaper action.")
            }
        }.fold(
            onSuccess = { it },
            onFailure = { error ->
                "ERROR: " + (error.message ?: "Android could not set the wallpaper.")
            }
        )

        runCatching { writeStatus(result) }
        setResult(if (result.startsWith("ERROR:")) RESULT_CANCELED else RESULT_OK)
        finish()
    }

    private fun applyWallpaper(rawPath: String): String {
        val allowedDirectory = File(
            Environment.getExternalStorageDirectory(),
            "Pictures/NovaSTB"
        ).canonicalFile
        if (!allowedDirectory.exists() && !allowedDirectory.mkdirs()) {
            throw IOException("Could not create the NovaSTB picture folder.")
        }

        val imageFile = File(rawPath).canonicalFile
        require(WallpaperFilePolicy.isInsideStagingDirectory(imageFile, allowedDirectory)) {
            "The selected image must be inside Pictures/NovaSTB."
        }
        require(imageFile.isFile && imageFile.length() in 1..WallpaperFilePolicy.MAX_IMAGE_BYTES) {
            "The wallpaper file is missing, empty or larger than 24 MB."
        }
        require(WallpaperFilePolicy.isSupportedImage(imageFile.name)) {
            "Choose a JPG, PNG or WebP image."
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(imageFile.absolutePath, bounds)
        require(bounds.outWidth > 0 && bounds.outHeight > 0) {
            "Android could not read this image."
        }

        val desiredWidth = resources.displayMetrics.widthPixels.coerceAtLeast(1280)
        val desiredHeight = resources.displayMetrics.heightPixels.coerceAtLeast(720)
        val sampleSize = WallpaperFilePolicy.calculateSampleSize(
            bounds.outWidth,
            bounds.outHeight,
            desiredWidth,
            desiredHeight
        )

        val bitmap = BitmapFactory.decodeFile(
            imageFile.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sampleSize }
        ) ?: throw IOException("Android could not decode the selected wallpaper.")

        try {
            WallpaperManager.getInstance(applicationContext).setBitmap(
                bitmap,
                null,
                true,
                WallpaperManager.FLAG_SYSTEM
            )
        } finally {
            bitmap.recycle()
        }

        return "APPLIED: Android accepted the system wallpaper. The Jio home screen may not display it if its launcher draws a separate background."
    }

    private fun writeStatus(value: String) {
        val directory = File(
            Environment.getExternalStorageDirectory(),
            "Pictures/NovaSTB"
        )
        if (!directory.exists() && !directory.mkdirs()) {
            throw IOException("Could not create the wallpaper status folder.")
        }
        FileOutputStream(File(directory, STATUS_FILE)).use {
            it.write(value.toByteArray(Charsets.UTF_8))
            it.flush()
        }
    }

    companion object {
        const val ACTION_APPLY = "com.nova.stb.wallpaper.APPLY"
        const val ACTION_CLEAR = "com.nova.stb.wallpaper.CLEAR"
        const val EXTRA_IMAGE_PATH = "image_path"
        const val STATUS_FILE = "wallpaper-status.txt"
    }
}
