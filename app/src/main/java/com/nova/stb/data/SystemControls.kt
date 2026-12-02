package com.nova.stb.data

data class PrivateDnsConfig(
    val mode: String,
    val hostname: String
) {
    val usesHostname: Boolean
        get() = mode.equals("hostname", ignoreCase = true) && hostname.isNotBlank()
}

data class SystemUiDiagnostics(
    val homeComponent: String,
    val foregroundPackage: String,
    val wallpaperServiceAvailable: Boolean,
    val adPackageCandidates: List<String>,
    val disabledPackages: List<String>,
    val securityPatch: String,
    val buildDisplay: String
)

/**
 * Package names are only candidates, never proof that an app serves ads.
 * Core TV components are excluded from the one-at-a-time disable flow.
 */
internal object SystemPackagePolicy {
    private val knownJioPromoCandidates = setOf(
        "com.jio.stbadservice"
    )

    private val candidateSegments = setOf(
        "ads",
        "advertising",
        "adservice",
        "bootad",
        "bootads",
        "promo",
        "promotion",
        "sponsor",
        "sponsored",
        "campaign",
        "recommendation",
        "recommendations"
    )

    private val protectedFragments = listOf(
        "launcher",
        "systemui",
        "settings",
        "inputmethod",
        "keyboard",
        "packageinstaller",
        "installer",
        "provision",
        "account",
        "framework",
        "services"
    )

    fun isSafeCandidate(packageName: String): Boolean {
        if (!PACKAGE_PATTERN.matches(packageName)) return false
        val normalized = packageName.lowercase()
        if (protectedFragments.any(normalized::contains)) return false
        if (normalized in knownJioPromoCandidates) return true
        val segments = normalized.split('.')
        return segments.any { segment ->
            segment in candidateSegments ||
                segment.startsWith("adservice") ||
                segment.startsWith("advert")
        }
    }

    private val PACKAGE_PATTERN = Regex("[A-Za-z_][A-Za-z0-9_]*(\\.[A-Za-z_][A-Za-z0-9_]*)+")
}
