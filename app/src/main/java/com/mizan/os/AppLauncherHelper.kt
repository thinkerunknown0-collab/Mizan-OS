package com.mizan.os

import android.content.Context
import android.content.Intent
import android.provider.Settings

data class AppEntry(
    val label: String,
    val packageName: String,
    val shortLabel: String
)

object AppLauncherHelper {

    data class PinnedSpec(
        val displayLabel: String,
        val preferredPackages: List<String>,
        val keywords: List<String>
    )

    private val pinnedSpecs = listOf(
        PinnedSpec("YOUTUBE", listOf("com.google.android.youtube"), listOf("youtube")),
        PinnedSpec("WHATSAPP", listOf("com.whatsapp", "com.whatsapp.w4b"), listOf("whatsapp")),
        PinnedSpec("CHROME", listOf("com.android.chrome"), listOf("chrome", "browser")),
        PinnedSpec("SETTINGS", listOf("com.android.settings"), listOf("settings")),
        PinnedSpec("FILES", listOf("com.google.android.apps.nbu.files", "com.sec.android.app.myfiles", "com.android.documentsui"), listOf("files", "my files", "file manager")),
        PinnedSpec("CAMERA", listOf("com.android.camera", "com.sec.android.app.camera", "com.google.android.GoogleCamera", "org.codeaurora.snapcam"), listOf("camera")),
        PinnedSpec("GMAIL", listOf("com.google.android.gm"), listOf("gmail", "mail", "email")),
        PinnedSpec("PHOTOS", listOf("com.google.android.apps.photos", "com.sec.android.gallery3d", "com.android.gallery3d"), listOf("photos", "gallery"))
    )

    private var cachedApps: List<AppEntry> = emptyList()

    fun loadInstalledApps(context: Context): List<AppEntry> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolved = pm.queryIntentActivities(intent, 0)
        val list = resolved
            .filter { it.activityInfo.packageName != context.packageName }
            .map { info ->
                val label = info.loadLabel(pm).toString().trim()
                val short = label.uppercase().take(8)
                AppEntry(label, info.activityInfo.packageName, short)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }

        cachedApps = list
        return list
    }

    fun getPinnedDialApps(context: Context): List<AppEntry> {
        val all = if (cachedApps.isEmpty()) loadInstalledApps(context) else cachedApps
        val result = mutableListOf<AppEntry>()

        for (spec in pinnedSpecs) {
            val byPkg = all.firstOrNull { app -> spec.preferredPackages.any { it.equals(app.packageName, true) } }
            val byKeyword = byPkg ?: all.firstOrNull { app ->
                spec.keywords.any { kw -> app.label.lowercase().contains(kw) }
            }
            if (byKeyword != null) {
                result.add(AppEntry(byKeyword.label, byKeyword.packageName, spec.displayLabel))
            } else {
                result.add(AppEntry(spec.displayLabel, "", spec.displayLabel))
            }
        }
        return result
    }

    fun launchPackage(context: Context, packageName: String, fallbackLabel: String = ""): Boolean {
        if (packageName.isEmpty()) {
            if (fallbackLabel.equals("SETTINGS", true)) {
                val i = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(i)
                return true
            }
            return false
        }
        return try {
            val intent = context.packageManager.getLaunchIntentForPackage(packageName)
            if (intent != null) {
                intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                context.startActivity(intent)
                true
            } else {
                false
            }
        } catch (_: Exception) {
            false
        }
    }

    fun launchByVoiceQuery(context: Context, rawName: String): String? {
        val query = rawName.trim().lowercase()
        if (query.isEmpty()) return null
        if (query.contains("setting")) {
            val i = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(i)
            return "Settings"
        }

        val all = if (cachedApps.isEmpty()) loadInstalledApps(context) else cachedApps
        val match = all.firstOrNull { it.label.lowercase() == query }
            ?: all.firstOrNull { it.label.lowercase().startsWith(query) }
            ?: all.firstOrNull { it.label.lowercase().contains(query) }
            ?: all.firstOrNull { query.contains(it.label.lowercase()) && it.label.length >= 3 }

        return if (match != null && launchPackage(context, match.packageName, match.label)) {
            match.label
        } else {
            null
        }
    }
}
