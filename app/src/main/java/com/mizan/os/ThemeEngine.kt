package com.mizan.os

import android.content.Context
import android.graphics.Color
import kotlin.random.Random

data class MizanTheme(
    val modeIndex: Int,      // 0 = Cockpit, 1 = Bamboo Ink, 2 = Living AI
    val styleIndex: Int,     // 0..5
    val modeName: String,
    val styleName: String,
    val bgColor: Int,
    val primaryColor: Int,
    val secondaryColor: Int,
    val accentColor: Int,
    val textColor: Int,
    val subtleTextColor: Int,
    val isLight: Boolean = false
)

object ThemeEngine {
    private const val PREFS = "mizan_prefs"
    private const val KEY_MODE = "theme_mode"
    private const val KEY_STYLE = "theme_style"

    val cockpitThemes = listOf(
        MizanTheme(0, 0, "COCKPIT", "Arc Reactor", Color.parseColor("#04070D"), Color.parseColor("#00E5FF"), Color.parseColor("#0B2A3D"), Color.parseColor("#FFAB00"), Color.parseColor("#E6F7FF"), Color.parseColor("#7CA9C2")),
        MizanTheme(0, 1, "COCKPIT", "Emerald Matrix", Color.parseColor("#030B06"), Color.parseColor("#00E676"), Color.parseColor("#0A331C"), Color.parseColor("#69F0AE"), Color.parseColor("#E8FFF0"), Color.parseColor("#6EA885")),
        MizanTheme(0, 2, "COCKPIT", "Violet Cyber", Color.parseColor("#000000"), Color.parseColor("#A855F7"), Color.parseColor("#2E1065"), Color.parseColor("#E879F9"), Color.parseColor("#F5E8FF"), Color.parseColor("#A78BFA")),
        MizanTheme(0, 3, "COCKPIT", "Solar Amber", Color.parseColor("#0D0703"), Color.parseColor("#FFAB00"), Color.parseColor("#3D2408"), Color.parseColor("#FF6D00"), Color.parseColor("#FFF5E6"), Color.parseColor("#C29B6B")),
        MizanTheme(0, 4, "COCKPIT", "Crimson Pulse", Color.parseColor("#0C0306"), Color.parseColor("#FF1744"), Color.parseColor("#3D0B17"), Color.parseColor("#FF80AB"), Color.parseColor("#FFE8EE"), Color.parseColor("#BA7A88")),
        MizanTheme(0, 5, "COCKPIT", "Cobalt Plasma", Color.parseColor("#030712"), Color.parseColor("#2979FF"), Color.parseColor("#0B1E47"), Color.parseColor("#00B0FF"), Color.parseColor("#E8F1FF"), Color.parseColor("#7C98C9"))
    )

    val bambooThemes = listOf(
        MizanTheme(1, 0, "BAMBOO INK", "Zen Parchment", Color.parseColor("#F2EFE9"), Color.parseColor("#1C1C1C"), Color.parseColor("#C8C2B8"), Color.parseColor("#8C2D19"), Color.parseColor("#141414"), Color.parseColor("#5A5650"), isLight = true),
        MizanTheme(1, 1, "BAMBOO INK", "E-Ink Paper", Color.parseColor("#FAFAFA"), Color.parseColor("#111111"), Color.parseColor("#CCCCCC"), Color.parseColor("#333333"), Color.parseColor("#000000"), Color.parseColor("#555555"), isLight = true),
        MizanTheme(1, 2, "BAMBOO INK", "Sumi Obsidian", Color.parseColor("#0B0B0B"), Color.parseColor("#E5E5E5"), Color.parseColor("#333333"), Color.parseColor("#FFFFFF"), Color.parseColor("#F5F5F5"), Color.parseColor("#999999")),
        MizanTheme(1, 3, "BAMBOO INK", "Noir Contrast", Color.parseColor("#000000"), Color.parseColor("#FFFFFF"), Color.parseColor("#262626"), Color.parseColor("#D4D4D4"), Color.parseColor("#FFFFFF"), Color.parseColor("#888888")),
        MizanTheme(1, 4, "BAMBOO INK", "Mist Graphite", Color.parseColor("#1E2022"), Color.parseColor("#CFD4D9"), Color.parseColor("#3A3F44"), Color.parseColor("#90A4AE"), Color.parseColor("#ECEFF1"), Color.parseColor("#90979E")),
        MizanTheme(1, 5, "BAMBOO INK", "Sepia Scroll", Color.parseColor("#EDE0CE"), Color.parseColor("#3B2C1E"), Color.parseColor("#C4B097"), Color.parseColor("#7D4427"), Color.parseColor("#2B1F14"), Color.parseColor("#6E5945"), isLight = true)
    )

    val livingAiThemes = listOf(
        MizanTheme(2, 0, "LIVING AI", "Jarvis Waveform", Color.parseColor("#020810"), Color.parseColor("#00E5FF"), Color.parseColor("#0A2C42"), Color.parseColor("#00FFCC"), Color.parseColor("#E6FCFF"), Color.parseColor("#70B0C4")),
        MizanTheme(2, 1, "LIVING AI", "Neural Nexus", Color.parseColor("#000000"), Color.parseColor("#C084FC"), Color.parseColor("#3B0764"), Color.parseColor("#38BDF8"), Color.parseColor("#F8F0FF"), Color.parseColor("#A78BFA")),
        MizanTheme(2, 2, "LIVING AI", "Solar Singularity", Color.parseColor("#0A0402"), Color.parseColor("#FF9100"), Color.parseColor("#421C05"), Color.parseColor("#FFD600"), Color.parseColor("#FFF6E8"), Color.parseColor("#C79663")),
        MizanTheme(2, 3, "LIVING AI", "Quantum Gyro", Color.parseColor("#020B08"), Color.parseColor("#1DE9B6"), Color.parseColor("#09362B"), Color.parseColor("#00E676"), Color.parseColor("#E8FFF8"), Color.parseColor("#6EB8A5")),
        MizanTheme(2, 4, "LIVING AI", "Sonar Matrix", Color.parseColor("#010A04"), Color.parseColor("#39FF14"), Color.parseColor("#0E3608"), Color.parseColor("#AEEA00"), Color.parseColor("#ECFFE8"), Color.parseColor("#79B86E")),
        MizanTheme(2, 5, "LIVING AI", "Plasma Ribbon", Color.parseColor("#090210"), Color.parseColor("#F43F5E"), Color.parseColor("#3F0B24"), Color.parseColor("#A855F7"), Color.parseColor("#FFF0F5"), Color.parseColor("#C47D95"))
    )

    private val allModes = listOf(cockpitThemes, bambooThemes, livingAiThemes)

    fun getCurrentTheme(context: Context): MizanTheme {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val mode = prefs.getInt(KEY_MODE, 0).coerceIn(0, 2)
        val style = prefs.getInt(KEY_STYLE, 0).coerceIn(0, 5)
        return allModes[mode][style]
    }

    fun setTheme(context: Context, mode: Int, style: Int): MizanTheme {
        val m = mode.coerceIn(0, 2)
        val s = style.coerceIn(0, 5)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putInt(KEY_MODE, m).putInt(KEY_STYLE, s).apply()
        return allModes[m][s]
    }

    fun nextStyle(context: Context): MizanTheme {
        val cur = getCurrentTheme(context)
        return setTheme(context, cur.modeIndex, (cur.styleIndex + 1) % 6)
    }

    fun nextMode(context: Context): MizanTheme {
        val cur = getCurrentTheme(context)
        return setTheme(context, (cur.modeIndex + 1) % 3, cur.styleIndex)
    }

    fun randomTheme(context: Context): MizanTheme {
        val cur = getCurrentTheme(context)
        val m = Random.nextInt(3)
        var s = Random.nextInt(6)
        if (m == cur.modeIndex && s == cur.styleIndex) {
            s = (s + 1) % 6
        }
        return setTheme(context, m, s)
    }
}
