package com.mizan.os

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.BatteryManager
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class CommandResult(
    val spokenReply: String,
    val handled: Boolean = true
)

object VoiceCommandProcessor {
    const val ACTION_LAUNCHER_CMD = "com.mizan.os.LAUNCHER_CMD"
    const val EXTRA_CMD_TYPE = "cmd_type"

    private val numFmt = DecimalFormat("#.##")

    fun process(context: Context, rawText: String): CommandResult {
        val text = rawText.trim().lowercase(Locale.US)
        if (text.isEmpty()) return CommandResult("", false)

        if (text.contains("go to sleep") || text == "sleep" || text == "stop listening") {
            return CommandResult("Going to sleep.", true)
        }

        if (text == "hello" || text == "hi" || text == "hey mizan" || text == "hello mizan") {
            return CommandResult("Hello! Mizan OS is online and ready.")
        }
        if (text.contains("who are you") || text.contains("what is your name")) {
            return CommandResult("I am Mizan AI, your lightweight system assistant.")
        }

        // Voice Calculator
        tryCalculate(text)?.let { answer ->
            return CommandResult(answer)
        }

        // Quick Search: Play Store, YouTube, Google
        if (text.startsWith("search play store ") || text.startsWith("play store ")) {
            val q = text.removePrefix("search play store ").removePrefix("play store ").trim()
            if (q.isNotEmpty()) {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("market://search?q=${Uri.encode(q)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                return try {
                    context.startActivity(intent)
                    CommandResult("Searching Play Store for $q.")
                } catch (_: Exception) {
                    val web = Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/search?q=${Uri.encode(q)}")).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(web)
                    CommandResult("Searching Play Store for $q.")
                }
            }
        }
        if (text.startsWith("search youtube ")) {
            val q = text.removePrefix("search youtube ").trim()
            if (q.isNotEmpty()) {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/results?search_query=${Uri.encode(q)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return CommandResult("Searching YouTube for $q.")
            }
        }
        if (text.startsWith("search google ") || text.startsWith("google ")) {
            val q = text.removePrefix("search google ").removePrefix("google ").trim()
            if (q.isNotEmpty()) {
                val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=${Uri.encode(q)}")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                return CommandResult("Searching Google for $q.")
            }
        }

        // Launcher Controls
        if (text.contains("change theme") || text.contains("random theme") || text.contains("next theme")) {
            val newTheme = ThemeEngine.randomTheme(context)
            sendLauncherCmd(context, "REFRESH_THEME")
            return CommandResult("Theme changed to ${newTheme.styleName}.")
        }
        if (text.contains("change mode") || text.contains("next mode") || text.contains("switch mode")) {
            val newTheme = ThemeEngine.nextMode(context)
            sendLauncherCmd(context, "REFRESH_THEME")
            return CommandResult("Switched to ${newTheme.modeName} mode.")
        }
        if (text.contains("hide dock")) {
            sendLauncherCmd(context, "HIDE_DOCK")
            return CommandResult("Dock hidden.")
        }
        if (text.contains("show dock")) {
            sendLauncherCmd(context, "SHOW_DOCK")
            return CommandResult("Dock visible.")
        }
        if (text.contains("reset dial") || text.contains("reset mizan") || text.contains("reset home")) {
            AppLauncherHelper.resetDialSlots(context)
            sendLauncherCmd(context, "REFRESH_THEME")
            return CommandResult("Default dial apps restored.")
        }

        // System Utilities
        if (text.contains("boost memory") || text.contains("clean ram") || text.contains("boost ram") || text.contains("free memory")) {
            val freeMb = boostMemory(context)
            return CommandResult("Memory boosted. $freeMb megabytes of RAM free.")
        }
        if (text.contains("battery")) {
            val pct = getBatteryPercent(context)
            return CommandResult("Battery is at $pct percent.")
        }
        if (text.contains("what time") || text == "time" || text.contains("tell me the time")) {
            val timeStr = SimpleDateFormat("h:mm a", Locale.US).format(Date())
            return CommandResult("It is $timeStr.")
        }
        if (text.contains("what date") || text.contains("what is the date") || text.contains("today's date")) {
            val dateStr = SimpleDateFormat("EEEE, MMMM d", Locale.US).format(Date())
            return CommandResult("Today is $dateStr.")
        }

        // Accessibility Gestures
        val acc = MizanAccessibilityService.instance
        when {
            text.contains("swipe up") || text.contains("scroll up") -> {
                return if (acc?.performSwipe("up") == true) CommandResult("Swiping up.")
                else CommandResult("Please enable Mizan OS in Accessibility settings.")
            }
            text.contains("swipe down") || text.contains("scroll down") -> {
                return if (acc?.performSwipe("down") == true) CommandResult("Swiping down.")
                else CommandResult("Please enable Mizan OS in Accessibility settings.")
            }
            text.contains("swipe left") -> {
                return if (acc?.performSwipe("left") == true) CommandResult("Swiping left.")
                else CommandResult("Please enable Mizan OS in Accessibility settings.")
            }
            text.contains("swipe right") -> {
                return if (acc?.performSwipe("right") == true) CommandResult("Swiping right.")
                else CommandResult("Please enable Mizan OS in Accessibility settings.")
            }
            text == "go back" || text == "back" -> {
                return if (acc?.goBack() == true) CommandResult("Going back.")
                else CommandResult("Please enable Mizan OS in Accessibility settings.")
            }
            text == "go home" || text == "home" -> {
                return if (acc?.goHome() == true) CommandResult("Going home.")
                else CommandResult("Please enable Mizan OS in Accessibility settings.")
            }
            text.contains("recents") || text.contains("recent apps") -> {
                return if (acc?.openRecents() == true) CommandResult("Opening recent apps.")
                else CommandResult("Please enable Mizan OS in Accessibility settings.")
            }
            text.contains("notifications") -> {
                return if (acc?.openNotifications() == true) CommandResult("Opening notifications.")
                else CommandResult("Please enable Mizan OS in Accessibility settings.")
            }
            text.startsWith("type ") -> {
                val payload = rawText.trim().substring(5).trim()
                return if (acc?.typeText(payload) == true) CommandResult("Typed $payload.")
                else CommandResult("Tap a text box first, and make sure Accessibility is enabled.")
            }
        }

        // Open / Launch App
        if (text.startsWith("open ") || text.startsWith("launch ")) {
            val target = text.removePrefix("open ").removePrefix("launch ").trim()
            val launched = AppLauncherHelper.launchAppByName(context, target)
            return if (launched != null) {
                CommandResult("Opening $launched.")
            } else {
                CommandResult("I could not find an app named $target.")
            }
        }

        return CommandResult("I heard $rawText. Tap the info icon for supported commands.", false)
    }

    private fun tryCalculate(text: String): String? {
        val cleaned = text
            .replace("what is ", "")
            .replace("calculate ", "")
            .replace("percent of", "% of")
            .replace("multiplied by", "*")
            .replace("multiply by", "*")
            .replace("times", "*")
            .replace(" x ", " * ")
            .replace("divided by", "/")
            .replace("divide by", "/")
            .replace("plus", "+")
            .replace("minus", "-")
            .trim()

        val pctRegex = Regex("""(\d+(?:\.\d+)?)\s*%\s*of\s*(\d+(?:\.\d+)?)""")
        pctRegex.find(cleaned)?.let { m ->
            val p = m.groupValues[1].toDoubleOrNull() ?: return null
            val total = m.groupValues[2].toDoubleOrNull() ?: return null
            val res = (p / 100.0) * total
            return "${numFmt.format(p)} percent of ${numFmt.format(total)} is ${numFmt.format(res)}."
        }

        val mathRegex = Regex("""(\d+(?:\.\d+)?)\s*([+\-*/])\s*(\d+(?:\.\d+)?)""")
        mathRegex.find(cleaned)?.let { m ->
            val a = m.groupValues[1].toDoubleOrNull() ?: return null
            val op = m.groupValues[2]
            val b = m.groupValues[3].toDoubleOrNull() ?: return null
            val res = when (op) {
                "+" -> a + b
                "-" -> a - b
                "*" -> a * b
                "/" -> if (b == 0.0) return "Cannot divide by zero." else a / b
                else -> return null
            }
            return "The answer is ${numFmt.format(res)}."
        }
        return null
    }

    private fun boostMemory(context: Context): Long {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        try {
            val running = am.runningAppProcesses ?: emptyList()
            for (proc in running) {
                for (pkg in proc.pkgList) {
                    if (pkg != context.packageName) {
                        am.killBackgroundProcesses(pkg)
                    }
                }
            }
        } catch (_: Exception) {
        }
        val mi = ActivityManager.MemoryInfo()
        am.getMemoryInfo(mi)
        return mi.availMem / (1024L * 1024L)
    }

    private fun getBatteryPercent(context: Context): Int {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
        return if (level >= 0 && scale > 0) (level * 100) / scale else 0
    }

    private fun sendLauncherCmd(context: Context, cmd: String) {
        val i = Intent(ACTION_LAUNCHER_CMD).apply {
            setPackage(context.packageName)
            putExtra(EXTRA_CMD_TYPE, cmd)
        }
        context.sendBroadcast(i)
    }
}
