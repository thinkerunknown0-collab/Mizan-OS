package com.mizan.os

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.view.MotionEvent
import android.view.View
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class MizanCanvasView(
    context: Context,
    private val clickSound: ClickSoundEngine,
    private val callbacks: Callbacks
) : View(context) {

    interface Callbacks {
        fun onLaunchApp(app: AppEntry)
        fun onToggleVoiceAI()
        fun onOpenAllApps()
        fun onOpenNotes()
        fun onOpenSysInfo()
        fun onThemeStateChanged(mode: Int, cockpitIdx: Int, bambooIdx: Int, aiIdx: Int, sfxOn: Boolean)
    }

    private data class Ripple(var radius: Float, val maxRadius: Float, var alpha: Float, val speed: Float)
    private data class Mote(var x: Float, var y: Float, var vx: Float, var vy: Float, val r: Float, val alpha: Float)
    private data class Particle(var x: Float, var y: Float, var vx: Float, var vy: Float, val r: Float)
    private data class GravitySpark(var angle: Float, var dist: Float, val speed: Float, val size: Float)

    var currentMode = 0
    var cockpitIdx = 0
    var bambooIdx = 0
    var aiCoreIdx = 0
    var aiListening = false

    var pinnedApps: List<AppEntry> = emptyList()

    private val slotCount = 24
    private val slotAngle = (2.0 * PI / slotCount).toFloat()
    private val damping = 0.042f
    private val snapStrength = 0.095f
    private val maxVelocity = 0.65f

    private var currentAngle = 0f
    private var angularVelocity = 0f
    private var isDragging = false
    private var lastTouchAngle = 0f
    private var lastSlotIndex = 0
    private var dragStartX = 0f
    private var dragStartY = 0f
    private var dragMoved = false
    private var lastFrameMs = System.currentTimeMillis()
    private var isAttached = false

    private var cx = 0f
    private var cy = 0f
    private var outerR = 0f
    private var innerR = 0f
    private var orbitR = 0f

    private val btnStyleRect = RectF()
    private val btnSfxRect = RectF()
    private val btnModeRect = RectF()
    private val dockRect = RectF()
    private val dockLabels = arrayOf("VOICE AI", "ALL APPS", "NOTES", "SYS INFO")

    private var toastText = ""
    private var toastUntilMs = 0L

    private val ripples = mutableListOf<Ripple>()
    private val motes = List(26) {
        Mote(Random.nextFloat(), Random.nextFloat(), (Random.nextFloat() - 0.5f) * 0.0005f, -0.00025f - Random.nextFloat() * 0.0004f, 1.5f + Random.nextFloat() * 2f, 0.18f + Random.nextFloat() * 0.25f)
    }
    private val particles = List(32) {
        Particle(Random.nextFloat(), Random.nextFloat(), (Random.nextFloat() - 0.5f) * 0.0011f, (Random.nextFloat() - 0.5f) * 0.0011f, 2f + Random.nextFloat() * 2.5f)
    }
    private val gravitySparks = List(24) {
        GravitySpark(Random.nextFloat() * (2f * PI.toFloat()), 0.35f + Random.nextFloat() * 0.65f, 0.008f + Random.nextFloat() * 0.014f, 1.8f + Random.nextFloat() * 2.2f)
    }

    private val paintFill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val paintStroke = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE }
    private val paintDash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        pathEffect = DashPathEffect(floatArrayOf(10f, 14f), 0f)
    }
    private val paintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        isFakeBoldText = true
    }
    private val arcRect = RectF()
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())

    private fun activeTheme(): MizanTheme = when (currentMode) {
        1 -> ThemeEngine.bambooThemes[bambooIdx]
        2 -> ThemeEngine.aiCoreThemes[aiCoreIdx]
        else -> ThemeEngine.cockpitThemes[cockpitIdx]
    }

    fun showBanner(msg: String) {
        toastText = msg
        toastUntilMs = System.currentTimeMillis() + 1500L
        postInvalidateOnAnimation()
    }

    private fun spawnRipple(strength: Float = 1f) {
        if (currentMode == 2) return
        if (ripples.size > 5) ripples.removeAt(0)
        ripples.add(Ripple(innerR, orbitR + 90f, min(0.45f, 0.20f + strength * 0.14f), 2.5f + min(strength * 2f, 3.5f)))
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isAttached = true
        lastFrameMs = System.currentTimeMillis()
        postInvalidateOnAnimation()
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        isAttached = false
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val dp = resources.displayMetrics.density
        cx = w / 2f
        cy = h * 0.50f
        val minDim = min(w.toFloat(), h * 0.72f)
        outerR = minDim * 0.30f
        innerR = minDim * 0.20f
        orbitR = minDim * 0.415f

        val btnH = 32f * dp
        val btnTop = 18f * dp
        val gap = 6f * dp
        val modeW = 78f * dp
        val sfxW = 66f * dp
        val styleW = 58f * dp

        btnModeRect.set(w - 12f * dp - modeW, btnTop, w - 12f * dp, btnTop + btnH)
        btnSfxRect.set(btnModeRect.left - gap - sfxW, btnTop, btnModeRect.left - gap, btnTop + btnH)
        btnStyleRect.set(btnSfxRect.left - gap - styleW, btnTop, btnSfxRect.left - gap, btnTop + btnH)

        val dockW = min(w - 32f * dp, 360f * dp)
        val dockH = 66f * dp
        dockRect.set(cx - dockW / 2f, h - dockH - 18f * dp, cx + dockW / 2f, h - 18f * dp)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val now = System.currentTimeMillis()
        val dt = ((now - lastFrameMs) / 16.667f).coerceIn(0.2f, 2.5f)
        lastFrameMs = now
        val tSec = (now % 1_000_000L) / 1000f

        if (!isDragging) {
            val nearestSlot = (currentAngle / slotAngle).roundToInt() * slotAngle
            val snapForce = (nearestSlot - currentAngle) * snapStrength
            angularVelocity = (angularVelocity + snapForce * dt) * (1f - damping).pow(dt)
            currentAngle += angularVelocity * dt

            if (abs(angularVelocity) > 0.005f) {
                checkDetent(abs(angularVelocity) * 10f)
            }
            if (abs(angularVelocity) < 0.0012f && abs(nearestSlot - currentAngle) < 0.002f) {
                currentAngle = nearestSlot
                angularVelocity = 0f
                lastSlotIndex = (currentAngle / slotAngle).roundToInt()
            }
        }

        val theme = activeTheme()
        canvas.drawColor(theme.bg)

        when (currentMode) {
            0 -> drawCockpitAmbient(canvas, theme, tSec, dt)
            1 -> drawBambooAmbient(canvas, theme, tSec, dt)
        }

        drawHUD(canvas, theme)

        if (currentMode == 2) {
            drawLivingAIMode(canvas, theme, tSec, dt)
        } else {
            drawRotaryDial(canvas, theme, tSec)
        }

        drawBottomDock(canvas, theme)

        if (now < toastUntilMs && toastText.isNotEmpty()) {
            drawToast(canvas, theme)
        }

        if (isAttached) {
            postInvalidateOnAnimation()
        }
    }

    private fun checkDetent(intensity: Float) {
        val slot = (currentAngle / slotAngle).roundToInt()
        if (slot != lastSlotIndex) {
            lastSlotIndex = slot
            clickSound.playTick()
            spawnRipple(intensity)
        }
    }

    private fun drawMotes(canvas: Canvas, color: Int, dt: Float) {
        for (m in motes) {
            m.x += m.vx * dt
            m.y += m.vy * dt
            if (m.y < 0f) { m.y = 1f; m.x = Random.nextFloat() }
            if (m.x < 0f) m.x = 1f
            if (m.x > 1f) m.x = 0f
            paintFill.color = ThemeEngine.withAlpha(color, m.alpha)
            canvas.drawCircle(m.x * width, m.y * height, m.r, paintFill)
        }
    }

    private fun drawRipples(canvas: Canvas, color: Int, dt: Float, strokeW: Float) {
        paintStroke.strokeWidth = strokeW
        var i = ripples.size - 1
        while (i >= 0) {
            val rp = ripples[i]
            rp.radius += rp.speed * dt
            rp.alpha *= 0.955f.pow(dt)
            if (rp.radius >= rp.maxRadius || rp.alpha < 0.015f) {
                ripples.removeAt(i)
            } else {
                paintStroke.color = ThemeEngine.withAlpha(color, rp.alpha)
                canvas.drawCircle(cx, cy, rp.radius, paintStroke)
            }
            i--
        }
    }

    private fun drawNeuralField(canvas: Canvas, theme: MizanTheme, maxAlpha: Float) {
        val maxDist = width * 0.28f
        paintStroke.strokeWidth = 2f
        for (i in particles.indices) {
            val p = particles[i]
            p.x += p.vx
            p.y += p.vy
            if (p.x < 0f || p.x > 1f) p.vx = -p.vx
            if (p.y < 0f || p.y > 1f) p.vy = -p.vy

            val px = p.x * width
            val py = p.y * height

            for (j in i + 1 until particles.size) {
                val q = particles[j]
                val qx = q.x * width
                val qy = q.y * height
                val d = hypot(px - qx, py - qy)
                if (d < maxDist) {
                    paintStroke.color = ThemeEngine.withAlpha(theme.primary, (1f - d / maxDist) * maxAlpha)
                    canvas.drawLine(px, py, qx, qy, paintStroke)
                }
            }
            paintFill.color = theme.primary
            canvas.drawCircle(px, py, p.r, paintFill)
        }
    }

    private fun drawCockpitAmbient(canvas: Canvas, theme: MizanTheme, t: Float, dt: Float) {
        when (theme.animStyle) {
            "arc-turbine" -> {
                drawMotes(canvas, theme.primary, dt)
                drawRipples(canvas, theme.primary, dt, 3.5f)

                val r1 = orbitR + 55f
                arcRect.set(cx - r1, cy - r1, cx + r1, cy + r1)
                paintStroke.color = ThemeEngine.withAlpha(theme.primary, 0.45f)
                paintStroke.strokeWidth = 5f
                for (i in 0 until 6) {
                    val deg = (t * 20f + i * 60f) % 360f
                    canvas.drawArc(arcRect, deg, 32f, false, paintStroke)
                }

                val r2 = outerR + 18f
                arcRect.set(cx - r2, cy - r2, cx + r2, cy + r2)
                paintStroke.color = ThemeEngine.withAlpha(theme.accent, 0.55f)
                paintStroke.strokeWidth = 4f
                for (i in 0 until 3) {
                    val deg = (-t * 38f + i * 120f) % 360f
                    canvas.drawArc(arcRect, deg, 36f, false, paintStroke)
                }
            }
            "matrix-radar" -> {
                drawMotes(canvas, theme.primary, dt)
                val vernierR = orbitR + 62f
                val slowRot = t * 0.25f
                paintStroke.color = ThemeEngine.withAlpha(theme.primary, 0.34f)
                for (i in 0 until 72) {
                    val a = slowRot + i * (2f * PI.toFloat() / 72f)
                    val len = if (i % 6 == 0) 14f else 6f
                    paintStroke.strokeWidth = if (i % 6 == 0) 3f else 1.5f
                    canvas.drawLine(cx + (vernierR - len) * cos(a), cy + (vernierR - len) * sin(a), cx + vernierR * cos(a), cy + vernierR * sin(a), paintStroke)
                }
                val sweepDeg = (t * 65f) % 360f
                val r = orbitR + 44f
                arcRect.set(cx - r, cy - r, cx + r, cy + r)
                paintStroke.strokeWidth = 5f
                for (s in 0 until 8) {
                    paintStroke.color = ThemeEngine.withAlpha(theme.primary, (1f - s / 8f) * 0.42f)
                    canvas.drawArc(arcRect, sweepDeg - s * 6f, 6f, false, paintStroke)
                }
            }
            "solar-trails" -> {
                drawMotes(canvas, theme.accent, dt)
                paintStroke.strokeCap = Paint.Cap.ROUND
                for (k in 0..1) {
                    val dir = if (k == 0) 1f else -1f
                    val r = orbitR + if (k == 0) 50f else 66f
                    val col = if (k == 0) theme.primary else theme.accent
                    arcRect.set(cx - r, cy - r, cx + r, cy + r)
                    val baseDeg = t * (38f + k * 18f) * dir
                    for (s in 0 until 14) {
                        val frac = s / 14f
                        paintStroke.color = ThemeEngine.withAlpha(col, (1f - frac) * 0.58f)
                        paintStroke.strokeWidth = (1f - frac) * 9f + 1.2f
                        canvas.drawArc(arcRect, baseDeg + frac * 68f * dir, 6f * dir, false, paintStroke)
                    }
                }
                paintStroke.strokeCap = Paint.Cap.BUTT
            }
            "crimson-target" -> {
                drawMotes(canvas, theme.primary, dt)
                drawRipples(canvas, theme.primary, dt, 4f)
                val lockR = orbitR + 56f + sin(t * 3.2f) * 6f
                arcRect.set(cx - lockR, cy - lockR, cx + lockR, cy + lockR)
                paintStroke.color = ThemeEngine.withAlpha(theme.accent, 0.58f)
                paintStroke.strokeWidth = 4.5f
                val rotDeg = (t * 26f) % 360f
                for (i in 0 until 4) {
                    val deg = rotDeg + i * 90f
                    canvas.drawArc(arcRect, deg - 10f, 20f, false, paintStroke)
                    val rad = Math.toRadians(deg.toDouble()).toFloat()
                    canvas.drawLine(cx + (lockR - 14f) * cos(rad), cy + (lockR - 14f) * sin(rad), cx + (lockR + 4f) * cos(rad), cy + (lockR + 4f) * sin(rad), paintStroke)
                }
            }
            "cobalt-orbit" -> {
                drawMotes(canvas, theme.primary, dt)
                val radii = floatArrayOf(orbitR + 48f, orbitR + 66f)
                val speeds = floatArrayOf(42f, -26f)
                val counts = intArrayOf(3, 2)
                val cols = intArrayOf(theme.primary, theme.accent)
                for (tr in 0..1) {
                    val r = radii[tr]
                    paintStroke.color = ThemeEngine.withAlpha(cols[tr], 0.24f)
                    paintStroke.strokeWidth = 2f
                    canvas.drawCircle(cx, cy, r, paintStroke)
                    arcRect.set(cx - r, cy - r, cx + r, cy + r)
                    for (i in 0 until counts[tr]) {
                        val deg = (t * speeds[tr] + i * (360f / counts[tr])) % 360f
                        paintStroke.color = ThemeEngine.withAlpha(cols[tr], 0.58f)
                        paintStroke.strokeWidth = 4.5f
                        val trail = if (speeds[tr] > 0) -25f else 25f
                        canvas.drawArc(arcRect, deg, trail, false, paintStroke)
                        val rad = Math.toRadians(deg.toDouble()).toFloat()
                        paintFill.color = cols[tr]
                        canvas.drawCircle(cx + r * cos(rad), cy + r * sin(rad), 6f, paintFill)
                    }
                }
            }
            "violet-neural" -> {
                drawNeuralField(canvas, theme, 0.24f)
                val haloR = orbitR + 52f + sin(t * 2f) * 9f
                paintStroke.color = ThemeEngine.withAlpha(theme.accent, 0.30f)
                paintStroke.strokeWidth = 3f
                canvas.drawCircle(cx, cy, haloR, paintStroke)
            }
        }
    }

    private fun drawBambooAmbient(canvas: Canvas, theme: MizanTheme, t: Float, dt: Float) {
        drawMotes(canvas, theme.primary, dt)
        when (theme.animStyle) {
            "ink-ripples" -> {
                val breathR = orbitR + 36f + sin(t * 1.8f) * 10f
                paintStroke.color = ThemeEngine.withAlpha(theme.primary, 0.16f)
                paintStroke.strokeWidth = 2.5f
                canvas.drawCircle(cx, cy, breathR, paintStroke)
                drawRipples(canvas, theme.primary, dt, 3f)
            }
            "vernier-compass" -> {
                val vernierR = orbitR + 62f
                val slowRot = t * 0.25f
                paintStroke.color = ThemeEngine.withAlpha(theme.primary, 0.26f)
                for (i in 0 until 72) {
                    val a = slowRot + i * (2f * PI.toFloat() / 72f)
                    val len = if (i % 6 == 0) 14f else 6f
                    paintStroke.strokeWidth = if (i % 6 == 0) 2.8f else 1.5f
                    canvas.drawLine(cx + (vernierR - len) * cos(a), cy + (vernierR - len) * sin(a), cx + vernierR * cos(a), cy + vernierR * sin(a), paintStroke)
                }
                val r = outerR + 16f
                arcRect.set(cx - r, cy - r, cx + r, cy + r)
                paintStroke.color = ThemeEngine.withAlpha(theme.primary, 0.38f)
                paintStroke.strokeWidth = 4f
                canvas.drawArc(arcRect, (t * 68f) % 360f, 38f, false, paintStroke)
            }
            "brush-orbit" -> {
                paintStroke.strokeCap = Paint.Cap.ROUND
                for (k in 0..1) {
                    val dir = if (k == 0) 1f else -1f
                    val r = orbitR + if (k == 0) 50f else 66f
                    arcRect.set(cx - r, cy - r, cx + r, cy + r)
                    val baseDeg = t * (32f + k * 18f) * dir
                    for (s in 0 until 14) {
                        val frac = s / 14f
                        paintStroke.color = ThemeEngine.withAlpha(theme.primary, (1f - frac) * 0.42f)
                        paintStroke.strokeWidth = (1f - frac) * 9f + 1.2f
                        canvas.drawArc(arcRect, baseDeg + frac * 62f * dir, 6f * dir, false, paintStroke)
                    }
                }
                paintStroke.strokeCap = Paint.Cap.BUTT
            }
        }
    }

    private fun drawLivingAIMode(canvas: Canvas, theme: MizanTheme, t: Float, dt: Float) {
        val energy = if (aiListening) 2.1f else 1.0f

        when (theme.animStyle) {
            "solar-singularity" -> {
                for (i in gravitySparks.indices) {
                    val sp = gravitySparks[i]
                    sp.angle += sp.speed * energy * dt
                    sp.dist -= 0.004f * energy * dt
                    if (sp.dist < 0.22f) {
                        sp.dist = 0.95f + Random.nextFloat() * 0.2f
                        sp.angle = Random.nextFloat() * (2f * PI.toFloat())
                    }
                    val r = sp.dist * (orbitR + 55f)
                    val col = if (i % 2 == 0) theme.primary else theme.accent
                    paintFill.color = ThemeEngine.withAlpha(col, min(0.9f, 1.1f - sp.dist))
                    canvas.drawCircle(cx + r * cos(sp.angle), cy + r * sin(sp.angle), sp.size * 1.4f, paintFill)
                }
                paintStroke.strokeCap = Paint.Cap.ROUND
                for (k in 0..1) {
                    val dir = if (k == 0) 1f else -1f
                    val r = outerR * if (k == 0) 0.96f else 1.14f
                    val col = if (k == 0) theme.primary else theme.accent
                    arcRect.set(cx - r, cy - r, cx + r, cy + r)
                    val baseDeg = t * (52f + k * 24f) * energy * dir
                    for (s in 0 until 14) {
                        val frac = s / 14f
                        paintStroke.color = ThemeEngine.withAlpha(col, (1f - frac) * 0.68f)
                        paintStroke.strokeWidth = (1f - frac) * 10f + 1.5f
                        canvas.drawArc(arcRect, baseDeg + frac * 78f * dir, 7f * dir, false, paintStroke)
                    }
                }
                paintStroke.strokeCap = Paint.Cap.BUTT
            }
            "quantum-gyro" -> {
                drawMotes(canvas, theme.primary, dt)
                val rx = outerR * 1.16f
                val ry = outerR * 0.42f
                val rots = floatArrayOf(t * 40f * energy, -t * 32f * energy + 60f, t * 24f * energy + 120f)
                val cols = intArrayOf(theme.primary, theme.accent, theme.primary)
                for (i in 0..2) {
                    canvas.save()
                    canvas.translate(cx, cy)
                    canvas.rotate(rots[i])
                    arcRect.set(-rx, -ry, rx, ry)
                    paintStroke.color = ThemeEngine.withAlpha(cols[i], 0.68f)
                    paintStroke.strokeWidth = 4f
                    canvas.drawOval(arcRect, paintStroke)
                    val ea = t * (2.2f + i * 0.7f) * energy
                    paintFill.color = Color.WHITE
                    canvas.drawCircle(rx * cos(ea), ry * sin(ea), 6f, paintFill)
                    canvas.restore()
                }
            }
            "jarvis-waveform" -> {
                drawMotes(canvas, theme.primary, dt)
                val baseR = innerR * 1.04f
                paintStroke.strokeWidth = 4.5f
                for (i in 0 until 48) {
                    val a = i * (2f * PI.toFloat() / 48f) + t * 0.25f
                    val wave = sin(i * 0.6f + t * 5.5f * energy) * 0.5f + cos(i * 1.3f - t * 3.8f * energy) * 0.5f
                    val barLen = (if (aiListening) 24f else 10f) + abs(wave) * (if (aiListening) 60f else 28f)
                    paintStroke.color = if (i % 4 == 0) ThemeEngine.withAlpha(theme.accent, 0.85f) else ThemeEngine.withAlpha(theme.primary, 0.72f)
                    canvas.drawLine(cx + baseR * cos(a), cy + baseR * sin(a), cx + (baseR + barLen) * cos(a), cy + (baseR + barLen) * sin(a), paintStroke)
                }
            }
            "neural-nexus" -> {
                drawNeuralField(canvas, theme, if (aiListening) 0.42f else 0.28f)
                val haloR = innerR * 1.22f + sin(t * 3f * energy) * 12f
                paintDash.color = ThemeEngine.withAlpha(theme.accent, 0.42f)
                paintDash.strokeWidth = 3f
                canvas.drawCircle(cx, cy, haloR, paintDash)
            }
            "sonar-matrix" -> {
                drawMotes(canvas, theme.primary, dt)
                paintStroke.strokeWidth = 3.5f
                for (i in 0 until 4) {
                    val phase = (t * 0.45f * energy + i * 0.25f) % 1f
                    val r = innerR * 0.8f + phase * (orbitR + 70f - innerR * 0.8f)
                    paintStroke.color = ThemeEngine.withAlpha(theme.primary, (1f - phase) * 0.58f)
                    canvas.drawCircle(cx, cy, r, paintStroke)
                }
            }
            "plasma-ribbon" -> {
                drawMotes(canvas, theme.accent, dt)
                paintStroke.strokeWidth = 4f
                for (w in 0..1) {
                    val baseR = outerR * if (w == 0) 0.98f else 1.08f
                    val amp = (if (aiListening) 30f else 18f) + w * 8f
                    val freq = if (w == 0) 5f else 7f
                    val speed = (if (w == 0) 2.6f else -2.1f) * energy
                    paintStroke.color = ThemeEngine.withAlpha(if (w == 0) theme.primary else theme.accent, 0.72f)
                    var prevX = 0f
                    var prevY = 0f
                    for (i in 0..72) {
                        val a = (i / 72f) * 2f * PI.toFloat()
                        val r = baseR + sin(a * freq + t * speed) * amp
                        val x = cx + r * cos(a)
                        val y = cy + r * sin(a)
                        if (i > 0) canvas.drawLine(prevX, prevY, x, y, paintStroke)
                        prevX = x
                        prevY = y
                    }
                }
            }
        }

        val pulse = sin(t * (if (aiListening) 8.5f else 3.2f)) * (if (aiListening) 18f else 8f)
        val orbR = innerR * 0.84f + pulse
        paintFill.shader = RadialGradient(
            cx, cy, orbR * 1.45f,
            intArrayOf(theme.orbInner, theme.orbMid, Color.TRANSPARENT),
            floatArrayOf(0f, 0.45f, 1f),
            Shader.TileMode.CLAMP
        )
        canvas.drawCircle(cx, cy, orbR * 1.45f, paintFill)
        paintFill.shader = null

        paintStroke.color = theme.primary
        paintStroke.strokeWidth = 3.5f
        canvas.drawCircle(cx, cy, orbR, paintStroke)

        paintText.color = Color.WHITE
        paintText.textAlign = Paint.Align.CENTER
        paintText.textSize = innerR * 0.17f
        canvas.drawText(if (aiListening) "LISTENING..." else "MIZAN AI", cx, cy + paintText.textSize * 0.35f, paintText)
    }

    private fun drawHUD(canvas: Canvas, theme: MizanTheme) {
        val dp = resources.displayMetrics.density
        val slotNum = ((((currentAngle / slotAngle).roundToInt() % slotCount) + slotCount) % slotCount) + 1

        paintText.textAlign = Paint.Align.LEFT
        paintText.color = theme.hudText
        paintText.textSize = 12f * dp
        canvas.drawText("MODE: ${ThemeEngine.modeNames[currentMode]}", 14f * dp, 28f * dp, paintText)

        paintText.color = theme.secondary
        paintText.textSize = 11f * dp
        canvas.drawText("SLOT: $slotNum/$slotCount", 14f * dp, 46f * dp, paintText)

        paintStroke.color = ThemeEngine.withAlpha(theme.primary, 0.35f)
        paintStroke.strokeWidth = 1.5f * dp
        canvas.drawLine(14f * dp, 60f * dp, width - 14f * dp, 60f * dp, paintStroke)

        val styleLabel = when (currentMode) {
            1 -> "INK"
            2 -> "CORE"
            else -> "COLOR"
        }
        drawHudBtn(canvas, btnStyleRect, styleLabel, theme)
        drawHudBtn(canvas, btnSfxRect, if (clickSound.soundEnabled) "SFX:ON" else "SFX:OFF", theme)
        drawHudBtn(canvas, btnModeRect, "MODE ${currentMode + 1}/3", theme)
    }

    private fun drawHudBtn(canvas: Canvas, rect: RectF, label: String, theme: MizanTheme) {
        val dp = resources.displayMetrics.density
        paintFill.color = if (theme.isLight) ThemeEngine.withAlpha(theme.bg, 0.92f) else Color.argb(210, 12, 12, 18)
        canvas.drawRoundRect(rect, 6f * dp, 6f * dp, paintFill)
        paintStroke.color = theme.primary
        paintStroke.strokeWidth = 1.4f * dp
        canvas.drawRoundRect(rect, 6f * dp, 6f * dp, paintStroke)

        paintText.color = theme.primary
        paintText.textAlign = Paint.Align.CENTER
        paintText.textSize = 10.5f * dp
        canvas.drawText(label, rect.centerX(), rect.centerY() + 3.5f * dp, paintText)
    }

    private fun drawRotaryDial(canvas: Canvas, theme: MizanTheme, t: Float) {
        val dp = resources.displayMetrics.density

        paintDash.color = ThemeEngine.withAlpha(theme.secondary, 0.32f)
        paintDash.strokeWidth = 1.2f * dp
        canvas.drawCircle(cx, cy, orbitR, paintDash)

        paintStroke.color = theme.primary
        paintStroke.strokeWidth = 2.5f * dp
        canvas.drawCircle(cx, cy, outerR, paintStroke)
        val innerPulse = sin(t * 2.5f) * 2.5f
        canvas.drawCircle(cx, cy, innerR + innerPulse, paintStroke)

        for (i in 0 until slotCount) {
            val a = (-PI / 2.0).toFloat() + currentAngle + i * slotAngle
            val isMajor = i % 3 == 0
            val r1 = if (isMajor) innerR else innerR + (outerR - innerR) * 0.26f
            paintStroke.color = if (isMajor) theme.primary else theme.tick
            paintStroke.strokeWidth = if (isMajor) 2.2f * dp else 1.2f * dp
            canvas.drawLine(cx + r1 * cos(a), cy + r1 * sin(a), cx + outerR * cos(a), cy + outerR * sin(a), paintStroke)
        }

        paintStroke.color = theme.accent
        paintStroke.strokeWidth = 3.5f * dp
        canvas.drawLine(cx, cy - outerR - 14f * dp, cx, cy - innerR + 10f * dp, paintStroke)

        paintText.textAlign = Paint.Align.CENTER
        paintText.color = theme.primary
        paintText.textSize = innerR * 0.36f
        canvas.drawText(timeFormat.format(Date()), cx, cy - 4f * dp, paintText)

        paintText.color = theme.accent
        paintText.textSize = innerR * 0.17f
        canvas.drawText("MIZAN", cx, cy + innerR * 0.36f, paintText)

        val apps = pinnedApps
        for (i in apps.indices) {
            val a = (-PI / 2.0).toFloat() + currentAngle + i * (slotAngle * 3f)
            val ax = cx + orbitR * cos(a)
            val ay = cy + orbitR * sin(a)

            val diff = abs(atan2(sin(a + PI / 2.0), cos(a + PI / 2.0))).toFloat()
            val isActive = diff < slotAngle * 0.6f
            val nodeR = (if (isActive) 26f else 22f) * dp

            paintFill.color = if (currentMode == 1 && isActive) theme.accent else theme.bg
            canvas.drawCircle(ax, ay, nodeR, paintFill)

            paintStroke.color = if (isActive) theme.accent else theme.primary
            paintStroke.strokeWidth = (if (isActive) 2.4f else 1.4f) * dp
            canvas.drawCircle(ax, ay, nodeR, paintStroke)

            paintText.color = if (currentMode == 1 && isActive) theme.bg else if (isActive) theme.accent else theme.primary
            paintText.textSize = 8.5f * dp
            canvas.drawText(apps[i].shortLabel, ax, ay + 3f * dp, paintText)
        }
    }

    private fun drawBottomDock(canvas: Canvas, theme: MizanTheme) {
        val dp = resources.displayMetrics.density
        paintFill.color = theme.dockBg
        canvas.drawRoundRect(dockRect, 22f * dp, 22f * dp, paintFill)
        paintStroke.color = theme.primary
        paintStroke.strokeWidth = 1.6f * dp
        canvas.drawRoundRect(dockRect, 22f * dp, 22f * dp, paintStroke)

        val cellW = dockRect.width() / dockLabels.size
        paintText.textAlign = Paint.Align.CENTER
        paintText.textSize = 9f * dp

        for (i in dockLabels.indices) {
            val ix = dockRect.left + cellW * i + cellW / 2f
            val iy = dockRect.centerY()

            paintStroke.color = if (i == 0 && aiListening) theme.accent else theme.secondary
            paintStroke.strokeWidth = 1.4f * dp
            canvas.drawRect(ix - 10f * dp, iy - 16f * dp, ix + 10f * dp, iy - 2f * dp, paintStroke)

            paintText.color = theme.primary
            canvas.drawText(dockLabels[i], ix, iy + 16f * dp, paintText)
        }
    }

    private fun drawToast(canvas: Canvas, theme: MizanTheme) {
        val dp = resources.displayMetrics.density
        paintText.textSize = 11f * dp
        paintText.textAlign = Paint.Align.CENTER
        val textW = paintText.measureText(toastText)
        val padX = 16f * dp
        val padY = 10f * dp
        val cyToast = dockRect.top - 24f * dp
        val rect = RectF(cx - textW / 2f - padX, cyToast - padY, cx + textW / 2f + padX, cyToast + padY)

        paintFill.color = if (theme.isLight) theme.primary else Color.argb(230, 12, 12, 18)
        canvas.drawRoundRect(rect, 18f * dp, 18f * dp, paintFill)
        paintStroke.color = theme.accent
        paintStroke.strokeWidth = 1.4f * dp
        canvas.drawRoundRect(rect, 18f * dp, 18f * dp, paintStroke)

        paintText.color = if (theme.isLight) theme.bg else theme.accent
        canvas.drawText(toastText, cx, cyToast + 4f * dp, paintText)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        val dp = resources.displayMetrics.density

        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                dragStartX = x
                dragStartY = y
                dragMoved = false

                if (btnStyleRect.contains(x, y)) {
                    clickSound.playTick()
                    when (currentMode) {
                        0 -> {
                            cockpitIdx = (cockpitIdx + 1) % ThemeEngine.cockpitThemes.size
                            spawnRipple(1.2f)
                            showBanner("THEME: ${ThemeEngine.cockpitThemes[cockpitIdx].name}")
                        }
                        1 -> {
                            bambooIdx = (bambooIdx + 1) % ThemeEngine.bambooThemes.size
                            spawnRipple(1.2f)
                            showBanner("INK: ${ThemeEngine.bambooThemes[bambooIdx].name}")
                        }
                        2 -> {
                            aiCoreIdx = (aiCoreIdx + 1) % ThemeEngine.aiCoreThemes.size
                            showBanner("CORE: ${ThemeEngine.aiCoreThemes[aiCoreIdx].name}")
                        }
                    }
                    callbacks.onThemeStateChanged(currentMode, cockpitIdx, bambooIdx, aiCoreIdx, clickSound.soundEnabled)
                    return true
                }

                if (btnSfxRect.contains(x, y)) {
                    clickSound.soundEnabled = !clickSound.soundEnabled
                    if (clickSound.soundEnabled) clickSound.playTick()
                    showBanner(if (clickSound.soundEnabled) "SFX: ON" else "SFX: OFF")
                    callbacks.onThemeStateChanged(currentMode, cockpitIdx, bambooIdx, aiCoreIdx, clickSound.soundEnabled)
                    return true
                }

                if (btnModeRect.contains(x, y)) {
                    currentMode = (currentMode + 1) % 3
                    clickSound.playTick()
                    if (currentMode != 2) spawnRipple(1.2f)
                    showBanner("MODE: ${ThemeEngine.modeNames[currentMode]}")
                    callbacks.onThemeStateChanged(currentMode, cockpitIdx, bambooIdx, aiCoreIdx, clickSound.soundEnabled)
                    return true
                }

                if (dockRect.contains(x, y)) {
                    clickSound.playTick()
                    val idx = ((x - dockRect.left) / (dockRect.width() / dockLabels.size)).toInt().coerceIn(0, 3)
                    when (idx) {
                        0 -> callbacks.onToggleVoiceAI()
                        1 -> callbacks.onOpenAllApps()
                        2 -> callbacks.onOpenNotes()
                        3 -> callbacks.onOpenSysInfo()
                    }
                    return true
                }

                val dist = hypot(x - cx, y - cy)
                if (currentMode == 2 && dist < outerR * 1.15f) {
                    clickSound.playTick()
                    callbacks.onToggleVoiceAI()
                    return true
                }

                if (currentMode != 2 && dist > innerR * 0.4f && dist < orbitR + 42f * dp) {
                    isDragging = true
                    lastTouchAngle = atan2(y - cy, x - cx)
                    angularVelocity = 0f
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isDragging) return true
                if (hypot(x - dragStartX, y - dragStartY) > 10f * dp) {
                    dragMoved = true
                }
                val touchAngle = atan2(y - cy, x - cx)
                var delta = touchAngle - lastTouchAngle
                if (delta > PI) delta -= (2.0 * PI).toFloat()
                if (delta < -PI) delta += (2.0 * PI).toFloat()

                currentAngle += delta
                angularVelocity = delta.coerceIn(-maxVelocity, maxVelocity)
                lastTouchAngle = touchAngle
                checkDetent(abs(delta) * 10f)
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (isDragging && !dragMoved) {
                    val tapRadius = 30f * dp
                    for (i in pinnedApps.indices) {
                        val a = (-PI / 2.0).toFloat() + currentAngle + i * (slotAngle * 3f)
                        val ax = cx + orbitR * cos(a)
                        val ay = cy + orbitR * sin(a)
                        if (hypot(dragStartX - ax, dragStartY - ay) < tapRadius) {
                            clickSound.playTick()
                            callbacks.onLaunchApp(pinnedApps[i])
                            break
                        }
                    }
                }
                isDragging = false
            }
        }
        return true
    }
}
