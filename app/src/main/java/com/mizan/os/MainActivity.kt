package com.mizan.os

import android.Manifest
import android.app.Activity
import android.app.ActivityManager
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.widget.EditText
import android.widget.Toast

class MainActivity : Activity(), MizanCanvasView.Callbacks {

    private lateinit var clickEngine: ClickSoundEngine
    private lateinit var canvasView: MizanCanvasView

    private val launcherCmdReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            when (intent?.getStringExtra(VoiceCommandProcessor.EXTRA_CMD_TYPE)) {
                "REFRESH_THEME" -> {
                    canvasView.theme = ThemeEngine.getCurrentTheme(this@MainActivity)
                    canvasView.dialSlots = AppLauncherHelper.getDialSlots(this@MainActivity)
                }
                "HIDE_DOCK" -> canvasView.showDock = false
                "SHOW_DOCK" -> canvasView.showDock = true
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        clickEngine = ClickSoundEngine(this)
        canvasView = MizanCanvasView(this, clickEngine, this)
        setContentView(canvasView)
    }

    override fun onResume() {
        super.onResume()
        canvasView.theme = ThemeEngine.getCurrentTheme(this)
        canvasView.dialSlots = AppLauncherHelper.getDialSlots(this)
        val filter = IntentFilter(VoiceCommandProcessor.ACTION_LAUNCHER_CMD)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(launcherCmdReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(launcherCmdReceiver, filter)
        }
    }

    override fun onPause() {
        super.onPause()
        try { unregisterReceiver(launcherCmdReceiver) } catch (_: Exception) {}
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        // Launchers stay on home screen when Back is pressed
    }

    override fun onDialSlotTapped(slotIndex: Int) {
        if (!AppLauncherHelper.launchDialSlot(this, slotIndex)) {
            Toast.makeText(this, "App not installed. Long-press slot to customize.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onDialSlotLongPressed(slotIndex: Int) {
        val apps = AppLauncherHelper.getInstalledApps(this, forceRefresh = true)
        val labels = apps.map { it.label }.toTypedArray()
        AlertDialog.Builder(this)
            .setTitle("Customize Dial Slot ${slotIndex + 1}")
            .setItems(labels) { _, which ->
                val chosen = apps[which]
                AppLauncherHelper.setDialSlot(this, slotIndex, chosen.label, chosen.packageName)
                canvasView.dialSlots = AppLauncherHelper.getDialSlots(this)
                Toast.makeText(this, "Slot ${slotIndex + 1} set to ${chosen.label}", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("Reset Defaults") { _, _ ->
                AppLauncherHelper.resetDialSlots(this)
                canvasView.dialSlots = AppLauncherHelper.getDialSlots(this)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onVoiceAiTapped() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 101)
            return
        }
        startActivity(Intent(this, VoiceHudActivity::class.java))
    }

    override fun onAllAppsTapped() {
        val drawer = AppDrawerDialog(this, canvasView.theme) {
            canvasView.dialSlots = AppLauncherHelper.getDialSlots(this)
        }
        drawer.show()
    }

    override fun onNotesTapped() {
        val prefs = getSharedPreferences("mizan_prefs", Context.MODE_PRIVATE)
        val saved = prefs.getString("quick_notes", "") ?: ""
        val input = EditText(this).apply {
            setText(saved)
            hint = "Write quick notes..."
            minLines = 5
            setPadding(36, 24, 36, 24)
        }
        AlertDialog.Builder(this)
            .setTitle("Mizan Quick Notes")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                prefs.edit().putString("quick_notes", input.text.toString()).apply()
                Toast.makeText(this, "Notes saved", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onSysInfoTapped() {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        val freeRam = mi.availMem / (1024L * 1024L)
        val totalRam = mi.totalMem / (1024L * 1024L)

        val stat = StatFs(Environment.getDataDirectory().path)
        val freeGb = (stat.availableBytes.toDouble() / (1024.0 * 1024.0 * 1024.0))
        val totalGb = (stat.totalBytes.toDouble() / (1024.0 * 1024.0 * 1024.0))

        val batIntent = registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: 0
        val scale = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batPct = (level * 100) / scale.coerceAtLeast(1)

        val voiceStatus = when {
            MizanVoiceService.isListening -> "AWAKE (Listening)"
            MizanVoiceService.isRunning -> "READY (Standby)"
            else -> "OFF"
        }
        val accStatus = if (MizanAccessibilityService.instance != null) "ACTIVE" else "OFF"

        val msg = """
            OS: Mizan OS v4.0
            Android: ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})
            RAM Free: $freeRam MB / $totalRam MB
            Battery: $batPct%
            Storage Free: ${"%.2f".format(freeGb)} GB / ${"%.2f".format(totalGb)} GB
            Voice AI: $voiceStatus
            Gestures (Accessibility): $accStatus
        """.trimIndent()

        val orbBtnLabel = if (MizanVoiceService.isRunning) "STOP AI SERVICE" else "START FLOATING ORB"

        AlertDialog.Builder(this)
            .setTitle("MIZAN SYS INFO")
            .setMessage(msg)
            .setPositiveButton("CLOSE", null)
            .setNeutralButton("ACCESSIBILITY") { _, _ ->
                startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
            }
            .setNegativeButton(orbBtnLabel) { _, _ ->
                if (MizanVoiceService.isRunning) {
                    stopService(Intent(this, MizanVoiceService::class.java))
                    Toast.makeText(this, "Mizan AI Service stopped", Toast.LENGTH_SHORT).show()
                } else {
                    if (!Settings.canDrawOverlays(this)) {
                        startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    } else {
                        val svc = Intent(this, MizanVoiceService::class.java).apply {
                            action = MizanVoiceService.ACTION_SHOW_ORB
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc) else startService(svc)
                    }
                }
            }
            .show()
    }

    override fun onColorTapped() {
        canvasView.theme = ThemeEngine.nextStyle(this)
        Toast.makeText(this, canvasView.theme.styleName, Toast.LENGTH_SHORT).show()
    }

    override fun onSfxTapped() {
        clickEngine.enabled = !clickEngine.enabled
        if (clickEngine.enabled) clickEngine.playDetentClick()
        canvasView.invalidate()
    }

    override fun onModeTapped() {
        canvasView.theme = ThemeEngine.nextMode(this)
        Toast.makeText(this, "${canvasView.theme.modeName} — ${canvasView.theme.styleName}", Toast.LENGTH_SHORT).show()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 101 && grantResults.firstOrNull() == PackageManager.PERMISSION_GRANTED) {
            startActivity(Intent(this, VoiceHudActivity::class.java))
        }
    }
}
