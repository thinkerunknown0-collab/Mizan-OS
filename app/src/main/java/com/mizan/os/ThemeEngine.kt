package com.mizan.os

import android.graphics.Color

data class MizanTheme(
    val name: String,
    val bg: Int,
    val primary: Int,
    val secondary: Int,
    val accent: Int,
    val tick: Int,
    val hudText: Int,
    val dockBg: Int,
    val orbInner: Int,
    val orbMid: Int,
    val animStyle: String,
    val isLight: Boolean = false
)

object ThemeEngine {
    val modeNames = arrayOf("COCKPIT", "BAMBOO INK", "LIVING AI")

    val cockpitThemes = listOf(
        MizanTheme(
            name = "ARC REACTOR",
            bg = Color.BLACK,
            primary = Color.parseColor("#00E5FF"),
            secondary = Color.parseColor("#40C4FF"),
            accent = Color.parseColor("#FFB300"),
            tick = Color.parseColor("#005662"),
            hudText = Color.parseColor("#00E5FF"),
            dockBg = Color.argb(18, 0, 229, 255),
            orbInner = Color.argb(242, 180, 248, 255),
            orbMid = Color.argb(115, 0, 184, 212),
            animStyle = "arc-turbine"
        ),
        MizanTheme(
            name = "EMERALD MATRIX",
            bg = Color.BLACK,
            primary = Color.parseColor("#00E676"),
            secondary = Color.parseColor("#69F0AE"),
            accent = Color.parseColor("#FFFFFF"),
            tick = Color.parseColor("#145A32"),
            hudText = Color.parseColor("#00E676"),
            dockBg = Color.argb(18, 0, 230, 118),
            orbInner = Color.argb(242, 200, 255, 220),
            orbMid = Color.argb(115, 0, 200, 83),
            animStyle = "matrix-radar"
        ),
        MizanTheme(
            name = "SOLAR AMBER",
            bg = Color.BLACK,
            primary = Color.parseColor("#FFAB00"),
            secondary = Color.parseColor("#FFD740"),
            accent = Color.parseColor("#FF3D00"),
            tick = Color.parseColor("#6D4C00"),
            hudText = Color.parseColor("#FFAB00"),
            dockBg = Color.argb(18, 255, 171, 0),
            orbInner = Color.argb(242, 255, 236, 179),
            orbMid = Color.argb(115, 255, 145, 0),
            animStyle = "solar-trails"
        ),
        MizanTheme(
            name = "CRIMSON PULSE",
            bg = Color.BLACK,
            primary = Color.parseColor("#FF1744"),
            secondary = Color.parseColor("#FF5252"),
            accent = Color.parseColor("#FFD600"),
            tick = Color.parseColor("#6B0018"),
            hudText = Color.parseColor("#FF5252"),
            dockBg = Color.argb(18, 255, 23, 68),
            orbInner = Color.argb(242, 255, 205, 210),
            orbMid = Color.argb(115, 213, 0, 0),
            animStyle = "crimson-target"
        ),
        MizanTheme(
            name = "COBALT PLASMA",
            bg = Color.BLACK,
            primary = Color.parseColor("#2979FF"),
            secondary = Color.parseColor("#82B1FF"),
            accent = Color.parseColor("#00E5FF"),
            tick = Color.parseColor("#0D2B6B"),
            hudText = Color.parseColor("#82B1FF"),
            dockBg = Color.argb(20, 41, 121, 255),
            orbInner = Color.argb(242, 187, 222, 251),
            orbMid = Color.argb(115, 41, 98, 255),
            animStyle = "cobalt-orbit"
        ),
        MizanTheme(
            name = "VIOLET CYBER",
            bg = Color.BLACK,
            primary = Color.parseColor("#BB86FC"),
            secondary = Color.parseColor("#03DAC5"),
            accent = Color.parseColor("#03DAC5"),
            tick = Color.parseColor("#5E35B1"),
            hudText = Color.parseColor("#03DAC5"),
            dockBg = Color.argb(18, 187, 134, 252),
            orbInner = Color.argb(242, 224, 176, 255),
            orbMid = Color.argb(115, 124, 77, 255),
            animStyle = "violet-neural"
        )
    )

    val bambooThemes = listOf(
        MizanTheme(
            name = "ZEN PARCHMENT",
            bg = Color.parseColor("#F4EFE6"),
            primary = Color.parseColor("#1C1B18"),
            secondary = Color.parseColor("#6B655B"),
            accent = Color.parseColor("#8B3A2B"),
            tick = Color.parseColor("#9E9688"),
            hudText = Color.parseColor("#1C1B18"),
            dockBg = Color.argb(16, 28, 27, 24),
            orbInner = Color.parseColor("#1C1B18"),
            orbMid = Color.argb(70, 28, 27, 24),
            animStyle = "ink-ripples",
            isLight = true
        ),
        MizanTheme(
            name = "E-INK PAPER",
            bg = Color.parseColor("#FAFAFA"),
            primary = Color.parseColor("#09090B"),
            secondary = Color.parseColor("#52525B"),
            accent = Color.parseColor("#09090B"),
            tick = Color.parseColor("#A1A1AA"),
            hudText = Color.parseColor("#09090B"),
            dockBg = Color.argb(14, 9, 9, 11),
            orbInner = Color.parseColor("#09090B"),
            orbMid = Color.argb(70, 9, 9, 11),
            animStyle = "vernier-compass",
            isLight = true
        ),
        MizanTheme(
            name = "SUMI OBSIDIAN",
            bg = Color.parseColor("#0C0C0E"),
            primary = Color.parseColor("#F4F3EF"),
            secondary = Color.parseColor("#9E9B93"),
            accent = Color.parseColor("#FFFFFF"),
            tick = Color.parseColor("#45433E"),
            hudText = Color.parseColor("#F4F3EF"),
            dockBg = Color.argb(18, 244, 243, 239),
            orbInner = Color.parseColor("#F4F3EF"),
            orbMid = Color.argb(70, 244, 243, 239),
            animStyle = "ink-ripples",
            isLight = false
        ),
        MizanTheme(
            name = "NOIR CONTRAST",
            bg = Color.BLACK,
            primary = Color.WHITE,
            secondary = Color.parseColor("#8E8E93"),
            accent = Color.WHITE,
            tick = Color.parseColor("#3A3A3C"),
            hudText = Color.WHITE,
            dockBg = Color.argb(18, 255, 255, 255),
            orbInner = Color.WHITE,
            orbMid = Color.argb(70, 255, 255, 255),
            animStyle = "vernier-compass",
            isLight = false
        ),
        MizanTheme(
            name = "MIST GRAPHITE",
            bg = Color.parseColor("#E6E4DF"),
            primary = Color.parseColor("#222326"),
            secondary = Color.parseColor("#63666E"),
            accent = Color.parseColor("#111113"),
            tick = Color.parseColor("#96989E"),
            hudText = Color.parseColor("#222326"),
            dockBg = Color.argb(16, 34, 35, 38),
            orbInner = Color.parseColor("#222326"),
            orbMid = Color.argb(70, 34, 35, 38),
            animStyle = "brush-orbit",
            isLight = true
        ),
        MizanTheme(
            name = "SEPIA SCROLL",
            bg = Color.parseColor("#EFE4D2"),
            primary = Color.parseColor("#2A1D15"),
            secondary = Color.parseColor("#735C4C"),
            accent = Color.parseColor("#5C2C16"),
            tick = Color.parseColor("#A6907C"),
            hudText = Color.parseColor("#2A1D15"),
            dockBg = Color.argb(16, 42, 29, 21),
            orbInner = Color.parseColor("#2A1D15"),
            orbMid = Color.argb(70, 42, 29, 21),
            animStyle = "brush-orbit",
            isLight = true
        )
    )

    val aiCoreThemes = listOf(
        MizanTheme(
            name = "SOLAR SINGULARITY",
            bg = Color.BLACK,
            primary = Color.parseColor("#FFAB00"),
            secondary = Color.parseColor("#FFD740"),
            accent = Color.parseColor("#FF3D00"),
            tick = Color.parseColor("#FFAB00"),
            hudText = Color.parseColor("#FFAB00"),
            dockBg = Color.argb(18, 255, 171, 0),
            orbInner = Color.argb(242, 255, 240, 195),
            orbMid = Color.argb(122, 255, 111, 0),
            animStyle = "solar-singularity"
        ),
        MizanTheme(
            name = "QUANTUM GYRO",
            bg = Color.BLACK,
            primary = Color.parseColor("#2979FF"),
            secondary = Color.parseColor("#82B1FF"),
            accent = Color.parseColor("#00E5FF"),
            tick = Color.parseColor("#2979FF"),
            hudText = Color.parseColor("#82B1FF"),
            dockBg = Color.argb(18, 41, 121, 255),
            orbInner = Color.argb(242, 200, 232, 255),
            orbMid = Color.argb(115, 41, 98, 255),
            animStyle = "quantum-gyro"
        ),
        MizanTheme(
            name = "JARVIS WAVEFORM",
            bg = Color.BLACK,
            primary = Color.parseColor("#00E5FF"),
            secondary = Color.parseColor("#40C4FF"),
            accent = Color.parseColor("#FFB300"),
            tick = Color.parseColor("#00E5FF"),
            hudText = Color.parseColor("#00E5FF"),
            dockBg = Color.argb(18, 0, 229, 255),
            orbInner = Color.argb(242, 195, 250, 255),
            orbMid = Color.argb(115, 0, 184, 212),
            animStyle = "jarvis-waveform"
        ),
        MizanTheme(
            name = "NEURAL NEXUS",
            bg = Color.BLACK,
            primary = Color.parseColor("#BB86FC"),
            secondary = Color.parseColor("#03DAC5"),
            accent = Color.parseColor("#E0B0FF"),
            tick = Color.parseColor("#BB86FC"),
            hudText = Color.parseColor("#D0A2FF"),
            dockBg = Color.argb(18, 187, 134, 252),
            orbInner = Color.argb(242, 230, 190, 255),
            orbMid = Color.argb(122, 124, 77, 255),
            animStyle = "neural-nexus"
        ),
        MizanTheme(
            name = "SONAR MATRIX",
            bg = Color.BLACK,
            primary = Color.parseColor("#00E676"),
            secondary = Color.parseColor("#69F0AE"),
            accent = Color.WHITE,
            tick = Color.parseColor("#00E676"),
            hudText = Color.parseColor("#00E676"),
            dockBg = Color.argb(18, 0, 230, 118),
            orbInner = Color.argb(242, 210, 255, 228),
            orbMid = Color.argb(115, 0, 200, 83),
            animStyle = "sonar-matrix"
        ),
        MizanTheme(
            name = "PLASMA RIBBON",
            bg = Color.BLACK,
            primary = Color.parseColor("#FF1744"),
            secondary = Color.parseColor("#FF80AB"),
            accent = Color.parseColor("#FFD600"),
            tick = Color.parseColor("#FF1744"),
            hudText = Color.parseColor("#FF5252"),
            dockBg = Color.argb(18, 255, 23, 68),
            orbInner = Color.argb(242, 255, 210, 220),
            orbMid = Color.argb(122, 213, 0, 50),
            animStyle = "plasma-ribbon"
        )
    )

    fun withAlpha(color: Int, alphaFraction: Float): Int {
        val a = (alphaFraction.coerceIn(0f, 1f) * 255f).toInt()
        return Color.argb(a, Color.red(color), Color.green(color), Color.blue(color))
    }
}
