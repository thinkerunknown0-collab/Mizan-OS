package com.mizan.os

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.text.InputType
import android.widget.EditText
import android.widget.Toast

class MainActivity : Activity(), MizanCanvasView.Callbacks {

    private lateinit var clickSound: ClickSoundEngine
    private lateinit var canvasView: MizanCanvasView
    private val prefs by lazy { getSharedPreferences("mizan_prefs", Context.MODE_PRIVATE) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        clickSound = ClickSoundEngine(this)
        canvasView = MizanCanvasView(this, clickSound, this)

        canvasView.currentMode = prefs.getInt("mode", 0)
        canvasView.cockpitIdx = prefs.getInt("cockpit_idx", 0)
        canvasView.bambooIdx = prefs.getInt("bamboo_idx", 0)
        canvasView.aiCoreIdx = prefs.getInt("ai_idx", 0)
        clickSound.soundEnabled = prefs.getBoolean("sfx", true)
        canvasView.aiListening = MizanVoiceService.isAwake

        setContentView(canvasView)

        MizanVoiceService.onStateChanged = { awake ->
            runOnUiThread {
                canvasView.aiListening = awake
                canvasView.showBanner(if (awake) "MIZAN AI: AWAKE" else "MIZAN AI: SLEEPING")
            }
        }
    }

    override fun onResume() {
        super.onResume()
        canvasView.pinnedApps = AppLauncherHelper.getPinnedDialApps(this)
        canvasView.aiListening = MizanVoiceService.isAwake
    }

    override fun onBackPressed() {
        if (canvasView.currentMode != 0) {
            canvasView.currentMode = 0
            canvasView.showBanner("MODE: COCKPIT")
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        MizanVoiceService.onStateChanged = null
        clickSound.release()
    }

    override fun onThemeStateChanged(mode: Int, cockpitIdx: Int, bambooIdx: Int, aiIdx: Int, sfxOn: Boolean) {
        prefs.edit()
            .putInt("mode", mode)
            .putInt("cockpit_idx", cockpitIdx)
            .putInt("bamboo_idx", bambooIdx)
            .putInt("ai_idx", aiIdx)
            .putBoolean("sfx", sfxOn)
            .apply()
    }

    override fun onLaunchApp(app: AppEntry) {
        val ok = AppLauncherHelper.launchPackage(this, app.packageName, app.shortLabel)
        if (ok) {
            canvasView.showBanner("LAUNCHING: ${app.shortLabel}")
        } else {
            canvasView.showBanner("${app.shortLabel} NOT INSTALLED")
        }
    }

    override fun onToggleVoiceAI() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 1001)
            canvasView.showBanner("ALLOW MIC FOR MIZAN AI")
            return
        }

        if (!Settings.canDrawOverlays(this)) {
            AlertDialog.Builder(this)
                .setTitle("Enable Floating Mizan Orb")
                .setMessage("Allow 'Display over other apps' so Mizan AI can float over YouTube, WhatsApp, and Chrome.")
                .setPositiveButton("Open Settings") { _, _ ->
                    val i = Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName"))
                    startActivity(i)
                }
                .setNegativeButton("Skip for Now") { _, _ -> startOrToggleVoiceService() }
                .show()
            return
        }

        if (MizanAccessibilityService.instance == null && !prefs.getBoolean("acc_prompted", false)) {
            prefs.edit().putBoolean("acc_prompted", true).apply()
            AlertDialog.Builder(this)
                .setTitle("Enable Hands-Free Gestures")
                .setMessage("To let Mizan AI swipe up/down/left/right and type text inside other apps, turn on 'Mizan OS' in Accessibility Settings.")
                .setPositiveButton("Open Accessibility") { _, _ ->
                    startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                }
                .setNegativeButton("Start Voice Only") { _, _ -> startOrToggleVoiceService() }
                .show()
            return
        }

        startOrToggleVoiceService()
    }

    private fun startOrToggleVoiceService() {
        val intent = Intent(this, MizanVoiceService::class.java).apply {
            if (MizanVoiceService.isRunning) {
                action = MizanVoiceService.ACTION_TOGGLE_ACTIVE
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(intent)
        } else {
            startService(intent)
        }
    }

    override fun onOpenAllApps() {
        val allApps = AppLauncherHelper.loadInstalledApps(this)
        val names = allApps.map { it.label }.toTypedArray()

        AlertDialog.Builder(this)
            .setTitle("ALL APPS (${allApps.size})")
            .setItems(names) { _, which ->
                val chosen = allApps[which]
                AppLauncherHelper.launchPackage(this, chosen.packageName, chosen.label)
            }
            .setNegativeButton("Close", null)
            .show()
    }

    override fun onOpenNotes() {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
            minLines = 5
            setText(prefs.getString("quick_notes", ""))
            hint = "Write a quick note..."
        }
        AlertDialog.Builder(this)
            .setTitle("MIZAN NOTES")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                prefs.edit().putString("quick_notes", input.text.toString()).apply()
                canvasView.showBanner("NOTE SAVED")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onOpenSysInfo() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am.getMemoryInfo(memInfo)
        val availMb = memInfo.availMem / (1024 * 1024)
        val totalMb = memInfo.totalMem / (1024 * 1024)

        val bm = getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val batPct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)

        val stat = StatFs(Environment.getDataDirectory().path)
        val freeGb = (stat.availableBytes / (1024.0 * 1024.0 * 1024.0))
        val totalGb = (stat.totalBytes / (1024.0 * 1024.0 * 1024.0))

        val accStatus = if (MizanAccessibilityService.instance != null) "ACTIVE" else "OFF (Tap button below)"
        val voiceStatus = when {
            !MizanVoiceService.isRunning -> "OFF"
            MizanVoiceService.isAwake -> "AWAKE (Listening)"
            else -> "STANDBY"
        }

        val info = "OS: Mizan OS v3.0\n" +
            "Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})\n" +
            "RAM Free: $availMb MB / $totalMb MB\n" +
            "Battery: $batPct%\n" +
            "Storage Free: ${String.format("%.2f", freeGb)} GB / ${String.format("%.2f", totalGb)} GB\n" +
            "Voice AI: $voiceStatus\n" +
            "Gestures (Accessibility): $accStatus"

        AlertDialog.Builder(this)
            .setTitle("MIZAN SYS INFO")
            .setMessage(info)
            .setPositiveButton("Accessibility Settings") { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNeutralButton("Stop AI Service") { _, _ ->
                if (MizanVoiceService.isRunning) {
                    startService(Intent(this, MizanVoiceService::class.java).apply {
                        action = MizanVoiceService.ACTION_STOP_SERVICE
                    })
                    canvasView.showBanner("AI SERVICE STOPPED")
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1001 && grantResults.isNotEmpty() && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            onToggleVoiceAI()
        } else {
            Toast.makeText(this, "Microphone permission is needed for Voice AI", Toast.LENGTH_SHORT).show()
        }
    }
}
