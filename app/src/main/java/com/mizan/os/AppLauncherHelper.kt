package com.mizan.os

import android.content.Context
import android.content.Intent
import android.graphics.drawable.Drawable
import android.provider.Settings

data class AppEntry(
    val label: String,
    val packageName: String,
    val icon: Drawable?
)

data class DialSlot(
    val label: String,
    val packageName: String?
)

object AppLauncherHelper {
    private const val PREFS = "mizan_prefs"
    private const val KEY_SLOT_PREFIX = "dial_slot_"
    private const val KEY_SLOT_LABEL_PREFIX = "dial_label_"

    val defaultSlotLabels = listOf(
        "YOUTUBE", "WHATSAPP", "CHROME", "SETTINGS",
        "FILES", "CAMERA", "GMAIL", "PHOTOS"
    )

    private var cachedApps: List<AppEntry>? = null

    fun getInstalledApps(context: Context, forceRefresh: Boolean = false): List<AppEntry> {
        if (!forceRefresh && cachedApps != null) return cachedApps!!
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val list = pm.queryIntentActivities(intent, 0)
            .map { info ->
                AppEntry(
                    label = info.loadLabel(pm).toString(),
                    packageName = info.activityInfo.packageName,
                    icon = try { info.loadIcon(pm) } catch (_: Exception) { null }
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
        cachedApps = list
        return list
    }

    fun getDialSlots(context: Context): List<DialSlot> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return (0 until 8).map { i ->
            val pkg = prefs.getString("$KEY_SLOT_PREFIX$i", null)
            val lbl = prefs.getString("$KEY_SLOT_LABEL_PREFIX$i", defaultSlotLabels[i]) ?: defaultSlotLabels[i]
            DialSlot(lbl.uppercase().take(10), pkg)
        }
    }

    fun setDialSlot(context: Context, index: Int, label: String, packageName: String) {
        if (index !in 0..7) return
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString("$KEY_SLOT_PREFIX$index", packageName)
            .putString("$KEY_SLOT_LABEL_PREFIX$index", label.uppercase().take(10))
            .apply()
    }

    fun resetDialSlots(context: Context) {
        val ed = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        for (i in 0 until 8) {
            ed.remove("$KEY_SLOT_PREFIX$i")
            ed.remove("$KEY_SLOT_LABEL_PREFIX$i")
        }
        ed.apply()
    }

    fun launchDialSlot(context: Context, index: Int): Boolean {
        val slots = getDialSlots(context)
        if (index !in slots.indices) return false
        val slot = slots[index]
        if (!slot.packageName.isNullOrBlank()) {
            if (launchPackage(context, slot.packageName)) return true
        }
        return launchAppByName(context, slot.label) != null
    }

    fun launchPackage(context: Context, packageName: String): Boolean {
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName) ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun launchAppByName(context: Context, rawQuery: String): String? {
        val query = rawQuery.trim().lowercase()
        if (query.isEmpty()) return null

        if (query == "settings" || query == "setting") {
            return try {
                val intent = Intent(Settings.ACTION_SETTINGS).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                "Settings"
            } catch (_: Exception) { null }
        }

        val apps = getInstalledApps(context)

        val exact = apps.firstOrNull { it.label.lowercase() == query }
        if (exact != null && launchPackage(context, exact.packageName)) return exact.label

        val starts = apps.firstOrNull { it.label.lowercase().startsWith(query) }
        if (starts != null && launchPackage(context, starts.packageName)) return starts.label

        val contains = apps.firstOrNull {
            it.label.lowercase().contains(query) || it.packageName.lowercase().contains(query)
        }
        if (contains != null && launchPackage(context, contains.packageName)) return contains.label

        val aliasMap = mapOf(
            "youtube" to listOf("youtube"),
            "whatsapp" to listOf("whatsapp"),
            "chrome" to listOf("chrome", "browser"),
            "files" to listOf("files", "file manager", "my files"),
            "camera" to listOf("camera"),
            "gmail" to listOf("gmail", "mail"),
            "photos" to listOf("photos", "gallery"),
            "play store" to listOf("play store", "vending"),
            "calculator" to listOf("calc"),
            "clock" to listOf("clock", "deskclock")
        )
        for ((key, terms) in aliasMap) {
            if (query.contains(key) || terms.any { query.contains(it) }) {
                val found = apps.firstOrNull { app ->
                    terms.any { t ->
                        app.label.lowercase().contains(t) || app.packageName.lowercase().contains(t)
                    }
                }
                if (found != null && launchPackage(context, found.packageName)) return found.label
            }
        }
        return null
    }
}
