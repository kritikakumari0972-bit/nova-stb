package com.nova.stb.data

data class DeviceCompatibilityReport(
    val vendorLabel: String,
    val platformLabel: String,
    val wirelessDebugging: String,
    val privateDns: String,
    val wallpaper: String
)

/**
 * A best-effort classifier for connected Android TV and operator boxes.
 * It describes detectable prerequisites, not OEM certification or guaranteed controls.
 */
object DeviceCompatibility {
    fun evaluate(info: DeviceInfo): DeviceCompatibilityReport {
        val identity = buildList {
            add(info.manufacturer)
            add(info.brand)
            add(info.model)
            add(info.device)
            add(info.product)
            add(info.buildFingerprint)
            add(info.buildCharacteristics)
            addAll(info.features)
            addAll(info.vendorPackageHints)
        }.joinToString(" ").lowercase()

        val vendor = when {
            identity.contains("jio") -> "Jio match"
            identity.contains("airtel") || identity.contains("xstream") -> "Airtel match"
            else -> "Other / not identified"
        }

        val characteristics = info.buildCharacteristics.lowercase()
            .split(',', ' ', ';')
            .filter { it.isNotBlank() }
        val isTv = info.features.any {
            val feature = it.lowercase()
            feature == "android.software.leanback" ||
                feature == "android.hardware.type.television" ||
                feature == "android.software.live_tv"
        } || characteristics.any { it == "tv" || it == "television" }

        val platform = if (isTv) {
            "Android TV / TV-optimized Android"
        } else {
            "Android device; TV platform not confirmed"
        }

        val sdk = info.sdk.toIntOrNull() ?: 0
        val wireless = when {
            sdk >= 33 && isTv ->
                "Android TV 13+; pairing must be enabled and exposed"
            sdk >= 30 ->
                "Android 11+; pairing endpoint must be enabled and exposed"
            else ->
                "Use authorized legacy ADB TCP if this firmware exposes it"
        }
        val dns = if (sdk >= 28) {
            "Android 9+ prerequisite met; firmware permission still required"
        } else {
            "Requires Android 9 / API 28 or newer"
        }
        val wallpaper = if (sdk >= 26) {
            "Android 8+ helper can be attempted; home screen may ignore it"
        } else {
            "Requires Android 8 / API 26 or newer"
        }

        return DeviceCompatibilityReport(
            vendorLabel = vendor,
            platformLabel = platform,
            wirelessDebugging = wireless,
            privateDns = dns,
            wallpaper = wallpaper
        )
    }
}
