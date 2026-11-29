package com.nova.tvhome

enum class HomeTheme(
    val title: String,
    val backgroundStart: Long,
    val backgroundMiddle: Long,
    val backgroundEnd: Long,
    val accent: Long
) {
    AURORA("Aurora", 0xFF10152D, 0xFF243B5A, 0xFF452C63, 0xFF76E6D3),
    OCEAN("Ocean", 0xFF071D35, 0xFF0D4562, 0xFF147A86, 0xFF70DDF0),
    SUNSET("Sunset", 0xFF291B3A, 0xFF713C55, 0xFFBE704E, 0xFFFFC68A),
    FOREST("Forest", 0xFF0B241F, 0xFF1E5141, 0xFF46633B, 0xFFB7E58B),
    LAVENDER("Lavender", 0xFF211B3B, 0xFF554A83, 0xFF826A9B, 0xFFD7C2FF);

    companion object {
        fun from(saved: String?): HomeTheme =
            entries.firstOrNull { it.name == saved } ?: AURORA
    }
}
