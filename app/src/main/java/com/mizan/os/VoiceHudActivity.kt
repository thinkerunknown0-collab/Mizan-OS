package com.mizan.os

import android.Manifest
import android.app.Activity
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import kotlin.math.cos
import kotlin.math.sin

class VoiceHudActivity : Activity() {

    private lateinit var reactorView: VoiceReactorView
    private lateinit var statusText: TextView
    private lateinit var heardText: TextView
    private lateinit var replyText: TextView
    private lateinit var orbToggleBtn: TextView
    private lateinit var guideOverlay: FrameLayout

    private var theme: MizanTheme = ThemeEngine.cockpitThemes[0]

    private val voiceReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != MizanVoiceService.BROADCAST_VOICE_STATE) return
            val listening = intent.getBooleanExtra(MizanVoiceService.EXTRA_LISTENING, false)
            val rms = intent.getFloatExtra(MizanVoiceService.EXTRA_RMS, 0f)
            val heard = intent.getStringExtra(MizanVoiceService.EXTRA_HEARD) ?: ""
            val reply = intent.getStringExtra(MizanVoiceService.EXTRA_REPLY) ?: ""

            reactorView.setListening(listening, rms)
            statusText.text = if (listening) "LISTENING ON" else "LISTENING OFF"
            statusText.setTextColor(if (listening) theme.primaryColor else theme.subtleTextColor)
            if (heard.isNotEmpty()) heardText.text = "YOU: $heard"
            if (reply.isNotEmpty()) replyText.text = "MIZAN: $reply"
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        theme = ThemeEngine.getCurrentTheme(this)

        val d = resources.displayMetrics.density
        val root = FrameLayout(this).apply {
            setBackgroundColor(if (theme.isLight) Color.parseColor("#0B0F14") else theme.bgColor)
        }

        val mainCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((18 * d).toInt(), (18 * d).toInt(), (18 * d).toInt(), (18 * d).toInt())
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        val title = TextView(this).apply {
            text = "VOICE ASSISTANT"
            textSize = 18f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            letterSpacing = 0.14f
        }
        mainCol.addView(title)

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, (14 * d).toInt(), 0, (8 * d).toInt())
        }

        statusText = TextView(this).apply {
            text = if (MizanVoiceService.isListening) "LISTENING ON" else "LISTENING OFF"
            textSize = 15f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(theme.primaryColor)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        val infoBtn = TextView(this).apply {
            text = "i"
            textSize = 20f
            typeface = Typeface.SERIF
            setTypeface(typeface, Typeface.BOLD_ITALIC)
            setTextColor(theme.primaryColor)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.argb(40, Color.red(theme.primaryColor), Color.green(theme.primaryColor), Color.blue(theme.primaryColor)))
                setStroke((1.5f * d).toInt(), theme.primaryColor)
            }
            layoutParams = LinearLayout.LayoutParams((42 * d).toInt(), (42 * d).toInt())
            setOnClickListener {
                guideOverlay.visibility = if (guideOverlay.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            }
        }
        topRow.addView(statusText)
        topRow.addView(infoBtn)
        mainCol.addView(topRow)

        reactorView = VoiceReactorView(this, theme.primaryColor, theme.accentColor).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
            )
            setOnClickListener {
                if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
                    requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO), 201)
                    return@setOnClickListener
                }
                val svc = Intent(this@VoiceHudActivity, MizanVoiceService::class.java).apply {
                    action = MizanVoiceService.ACTION_TOGGLE_LISTEN
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc) else startService(svc)
            }
        }
        mainCol.addView(reactorView)

        heardText = TextView(this).apply {
            text = "Tap the reactor ring to speak"
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTextColor(Color.parseColor("#B0BEC5"))
            gravity = Gravity.CENTER
            setPadding(0, (6 * d).toInt(), 0, (4 * d).toInt())
        }
        replyText = TextView(this).apply {
            text = ""
            textSize = 14f
            typeface = Typeface.MONOSPACE
            setTextColor(theme.primaryColor)
            gravity = Gravity.CENTER
            setPadding(0, 0, 0, (14 * d).toInt())
        }
        mainCol.addView(heardText)
        mainCol.addView(replyText)

        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }

        orbToggleBtn = makeHudButton(if (MizanVoiceService.isOrbVisible) "HIDE ORB" else "SHOW ORB", d).apply {
            setOnClickListener {
                if (!Settings.canDrawOverlays(this@VoiceHudActivity)) {
                    Toast.makeText(this@VoiceHudActivity, "Allow Display over other apps first", Toast.LENGTH_SHORT).show()
                    startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:$packageName")))
                    return@setOnClickListener
                }
                val action = if (MizanVoiceService.isOrbVisible) MizanVoiceService.ACTION_HIDE_ORB else MizanVoiceService.ACTION_SHOW_ORB
                val svc = Intent(this@VoiceHudActivity, MizanVoiceService::class.java).apply { this.action = action }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(svc) else startService(svc)
                text = if (MizanVoiceService.isOrbVisible) "SHOW ORB" else "HIDE ORB"
            }
        }

        val backBtn = makeHudButton("CLOSE HUD", d).apply {
            setOnClickListener { finish() }
        }

        bottomRow.addView(orbToggleBtn, LinearLayout.LayoutParams(0, (44 * d).toInt(), 1f).apply { marginEnd = (10 * d).toInt() })
        bottomRow.addView(backBtn, LinearLayout.LayoutParams(0, (44 * d).toInt(), 1f))
        mainCol.addView(bottomRow)

        root.addView(mainCol)

        guideOverlay = buildCommandGuideOverlay(d)
        guideOverlay.visibility = View.GONE
        root.addView(guideOverlay)

        setContentView(root)
    }

    private fun makeHudButton(label: String, d: Float): TextView {
        return TextView(this).apply {
            text = label
            textSize = 12f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(theme.primaryColor)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = 10 * d
                setColor(Color.argb(35, Color.red(theme.primaryColor), Color.green(theme.primaryColor), Color.blue(theme.primaryColor)))
                setStroke((1.2f * d).toInt(), theme.primaryColor)
            }
        }
    }

    private fun buildCommandGuideOverlay(d: Float): FrameLayout {
        val overlay = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(215, 0, 0, 0))
            setPadding((16 * d).toInt(), (72 * d).toInt(), (16 * d).toInt(), (24 * d).toInt())
            setOnClickListener { visibility = View.GONE }
        }

        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding((14 * d).toInt(), (14 * d).toInt(), (14 * d).toInt(), (14 * d).toInt())
            background = GradientDrawable().apply {
                cornerRadius = 12 * d
                setColor(Color.argb(235, 8, 14, 18))
                setStroke((2 * d).toInt(), theme.primaryColor)
            }
            setOnClickListener { }
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, (10 * d).toInt())
        }
        val header = TextView(this).apply {
            text = "VOICE COMMANDS EXAMPLES :"
            textSize = 13f
            typeface = Typeface.MONOSPACE
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }
        val closeX = TextView(this).apply {
            text = "✕"
            textSize = 16f
            setTextColor(theme.primaryColor)
            setPadding((10 * d).toInt(), (4 * d).toInt(), (6 * d).toInt(), (4 * d).toInt())
            setOnClickListener { overlay.visibility = View.GONE }
        }
        headerRow.addView(header)
        headerRow.addView(closeX)
        panel.addView(headerRow)

        val scroll = ScrollView(this)
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val examples = listOf(
            "SAY: OPEN YOUTUBE (OR ANY APP)",
            "SAY: SEARCH GOOGLE FASTEST CAR",
            "SAY: SEARCH PLAY STORE WHATSAPP",
            "SAY: SEARCH YOUTUBE LOFI MUSIC",
            "SAY: 6 PLUS 4",
            "SAY: 10 MINUS 5",
            "SAY: 2 MULTIPLY BY 5",
            "SAY: 10 DIVIDE BY 2",
            "SAY: 5% OF 100",
            "SAY: BOOST MEMORY (CLEAN UP RAM)",
            "SAY: CHANGE THEME (RANDOM THEME)",
            "SAY: CHANGE MODE (COCKPIT / INK / AI)",
            "SAY: SHOW DOCK / HIDE DOCK",
            "SAY: RESET DIAL (DEFAULT APPS)",
            "SAY: WHAT TIME IS IT / BATTERY",
            "SAY: SWIPE UP / DOWN / LEFT / RIGHT",
            "SAY: GO BACK / GO HOME / RECENTS",
            "SAY: TYPE HELLO WORLD"
        )

        for (cmd in examples) {
            val pill = TextView(this).apply {
                text = cmd
                textSize = 12f
                typeface = Typeface.MONOSPACE
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
                setPadding((14 * d).toInt(), (10 * d).toInt(), (14 * d).toInt(), (10 * d).toInt())
                background = GradientDrawable().apply {
                    cornerRadius = 22 * d
                    setColor(Color.argb(140, 70, 78, 86))
                    setStroke((1 * d).toInt(), Color.argb(200, 220, 230, 240))
                }
                layoutParams = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = (8 * d).toInt() }
            }
            list.addView(pill)
        }

        scroll.addView(list)
        panel.addView(scroll, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT,
            LinearLayout.LayoutParams.MATCH_PARENT
        ))
        overlay.addView(panel)
        return overlay
    }

    override fun onResume() {
        super.onResume()
        val filter = IntentFilter(MizanVoiceService.BROADCAST_VOICE_STATE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            registerReceiver(voiceReceiver, filter, Context.RECEIVER_NOT_EXPORTED)
        } else {
            @Suppress("DEPRECATION")
            registerReceiver(voiceReceiver, filter)
        }
    }

    override fun onPause() {
        super.onPause()
        try { unregisterReceiver(voiceReceiver) } catch (_: Exception) {}
    }

    private class VoiceReactorView(
        context: Context,
        private val primaryColor: Int,
        private val accentColor: Int
    ) : View(context) {

        private var listening = false
        private var rmsLevel = 0f
        private var smoothRms = 0f
        private var angleOuter = 0f
        private var angleInner = 0f

        private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        private val oval = RectF()

        fun setListening(on: Boolean, rms: Float) {
            listening = on
            rmsLevel = rms
            invalidate()
        }

        override fun onDraw(canvas: Canvas) {
            super.onDraw(canvas)
            val cx = width / 2f
            val cy = height / 2f
            val baseR = (minOf(width, height) * 0.34f).coerceAtLeast(60f)

            smoothRms += (rmsLevel - smoothRms) * 0.22f
            angleOuter = (angleOuter + if (listening) 1.4f else 0.35f) % 360f
            angleInner = (angleInner - if (listening) 2.1f else 0.5f) % 360f

            if (listening) {
                val auraR = baseR * (1.10f + (smoothRms / 12f) * 0.14f)
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = baseR * 0.13f
                paint.color = Color.argb(185, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor))
                canvas.drawCircle(cx, cy, auraR, paint)

                paint.strokeWidth = baseR * 0.04f
                paint.color = Color.argb(230, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
                canvas.drawCircle(cx, cy, auraR + baseR * 0.05f, paint)
            }

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = baseR * 0.14f
            oval.set(cx - baseR, cy - baseR, cx + baseR, cy + baseR)
            for (i in 0 until 36) {
                if (i == 3 || i == 15 || i == 27) continue
                val startDeg = angleOuter + i * 10f
                paint.color = if (listening) primaryColor else Color.argb(190, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor))
                canvas.drawArc(oval, startDeg, 6.5f, false, paint)
            }

            val midR = baseR * 0.64f
            paint.strokeWidth = baseR * 0.09f
            oval.set(cx - midR, cy - midR, cx + midR, cy + midR)
            for (i in 0 until 24) {
                if (i % 8 == 0) continue
                val startDeg = angleInner + i * 15f
                paint.color = Color.argb(165, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor))
                canvas.drawArc(oval, startDeg, 9f, false, paint)
            }

            val coreR = baseR * 0.44f
            paint.strokeWidth = 2f
            paint.color = Color.argb(130, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor))
            canvas.drawCircle(cx, cy, coreR, paint)

            val pts = 6
            val path = Path()
            for (i in 0 until pts) {
                val a1 = Math.toRadians(angleOuter * 0.5 + i * 60.0)
                val x1 = cx + (coreR * cos(a1)).toFloat()
                val y1 = cy + (coreR * sin(a1)).toFloat()
                for (j in i + 1 until pts) {
                    val a2 = Math.toRadians(angleOuter * 0.5 + j * 60.0)
                    val x2 = cx + (coreR * cos(a2)).toFloat()
                    val y2 = cy + (coreR * sin(a2)).toFloat()
                    path.moveTo(x1, y1)
                    path.lineTo(x2, y2)
                }
            }
            paint.color = Color.argb(95, Color.red(primaryColor), Color.green(primaryColor), Color.blue(primaryColor))
            canvas.drawPath(path, paint)

            postInvalidateDelayed(if (listening) 24L else 45L)
        }
    }
}
