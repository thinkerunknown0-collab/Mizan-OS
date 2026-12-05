package com.mizan.os

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.MotionEvent
import android.view.View
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

class MizanCanvasView(
    context: Context,
    private val clickEngine: ClickSoundEngine,
    private val callbacks: Callbacks
) : View(context) {

    interface Callbacks {
        fun onDialSlotTapped(slotIndex: Int)
        fun onDialSlotLongPressed(slotIndex: Int)
        fun onVoiceAiTapped()
        fun onAllAppsTapped()
        fun onNotesTapped()
        fun onSysInfoTapped()
        fun onColorTapped()
        fun onSfxTapped()
        fun onModeTapped()
    }

    var theme: MizanTheme = ThemeEngine.getCurrentTheme(context)
        set(value) {
            field = value
            invalidate()
        }

    var dialSlots: List<DialSlot> = AppLauncherHelper.getDialSlots(context)
        set(value) {
            field = value
            invalidate()
        }

    var showDock: Boolean = true
        set(value) {
            field = value
            invalidate()
        }

    private var dialAngleDeg = 0f
    private var currentDetent = 0
    private var animPhase = 0f

    private var isDraggingDial = false
    private var lastTouchAngle = 0f
    private var downX = 0f
    private var downY = 0f
    private var longPressTriggered = false
    private val handler = Handler(Looper.getMainLooper())
    private var pendingLongPress: Runnable? = null

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        typeface = Typeface.MONOSPACE
        textAlign = Paint.Align.CENTER
    }
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.US)

    private val colorBtnRect = RectF()
    private val sfxBtnRect = RectF()
    private val modeBtnRect = RectF()
    private val dockRects = Array(4) { RectF() }
    private val nodeCenters = Array(8) { FloatArray(2) }
    private var nodeRadius = 42f
    private var dialCx = 0f
    private var dialCy = 0f
    private var dialR = 0f

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val d = resources.displayMetrics.density
        animPhase = (animPhase + 0.04f) % 628f

        canvas.drawColor(theme.bgColor)

        textPaint.textAlign = Paint.Align.LEFT
        textPaint.textSize = 11.5f * d
        textPaint.color = theme.subtleTextColor
        canvas.drawText("MODE: ${theme.modeName}", 16 * d, 30 * d, textPaint)
        canvas.drawText("SLOT: ${currentDetent + 1}/24  •  ${theme.styleName.uppercase()}", 16 * d, 46 * d, textPaint)

        val btnH = 28 * d
        val btnY = 14 * d
        val gap = 6 * d
        val modeW = 72 * d
        val sfxW = 58 * d
        val colW = 58 * d

        modeBtnRect.set(w - 14 * d - modeW, btnY, w - 14 * d, btnY + btnH)
        sfxBtnRect.set(modeBtnRect.left - gap - sfxW, btnY, modeBtnRect.left - gap, btnY + btnH)
        colorBtnRect.set(sfxBtnRect.left - gap - colW, btnY, sfxBtnRect.left - gap, btnY + btnH)

        drawPillButton(canvas, colorBtnRect, "COLOR", d)
        drawPillButton(canvas, sfxBtnRect, if (clickEngine.enabled) "SFX:ON" else "SFX:OFF", d)
        drawPillButton(canvas, modeBtnRect, "MODE ${theme.modeIndex + 1}/3", d)

        dialCx = w / 2f
        dialCy = h * (if (showDock) 0.48f else 0.52f)
        dialR = minOf(w, h) * 0.255f
        val orbitR = dialR * 1.48f
        nodeRadius = (minOf(w, h) * 0.058f).coerceIn(28 * d, 42 * d)

        if (theme.modeIndex == 2) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.5f * d
            for (k in 1..3) {
                val r = dialR * (1.05f + k * 0.14f) + sin(animPhase + k) * (4 * d)
                paint.color = Color.argb(55, Color.red(theme.primaryColor), Color.green(theme.primaryColor), Color.blue(theme.primaryColor))
                canvas.drawCircle(dialCx, dialCy, r, paint)
            }
        }

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.4f * d
        paint.color = theme.primaryColor
        canvas.drawCircle(dialCx, dialCy, dialR, paint)
        canvas.drawCircle(dialCx, dialCy, dialR * 0.66f, paint)

        for (i in 0 until 24) {
            val deg = dialAngleDeg + i * 15f - 90f
            val rad = Math.toRadians(deg.toDouble())
            val isMajor = (i % 3 == 0)
            val r1 = if (isMajor) dialR * 0.66f else dialR * 0.86f
            val r2 = dialR
            paint.strokeWidth = if (isMajor) 2f * d else 1.2f * d
            paint.color = if (isMajor) theme.primaryColor else theme.secondaryColor
            canvas.drawLine(
                dialCx + (r1 * cos(rad)).toFloat(),
                dialCy + (r1 * sin(rad)).toFloat(),
                dialCx + (r2 * cos(rad)).toFloat(),
                dialCy + (r2 * sin(rad)).toFloat(),
                paint
            )
        }

        paint.color = theme.accentColor
        paint.strokeWidth = 3f * d
        canvas.drawLine(dialCx, dialCy - dialR * 1.12f, dialCx, dialCy - dialR * 0.60f, paint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 30 * d
        textPaint.color = theme.textColor
        canvas.drawText(timeFormat.format(Date()), dialCx, dialCy + 4 * d, textPaint)

        textPaint.textSize = 12 * d
        textPaint.color = theme.subtleTextColor
        canvas.drawText("MIZAN", dialCx, dialCy + 26 * d, textPaint)

        val activeNodeIdx = ((24 - currentDetent) % 24) / 3
        for (i in 0 until 8) {
            val angleRad = Math.toRadians((i * 45.0) - 90.0)
            val nx = dialCx + (orbitR * cos(angleRad)).toFloat()
            val ny = dialCy + (orbitR * sin(angleRad)).toFloat()
            nodeCenters[i][0] = nx
            nodeCenters[i][1] = ny

            val isHighlighted = (i == activeNodeIdx)
            paint.style = Paint.Style.FILL
            paint.color = if (isHighlighted) {
                Color.argb(45, Color.red(theme.accentColor), Color.green(theme.accentColor), Color.blue(theme.accentColor))
            } else {
                Color.argb(35, Color.red(theme.secondaryColor), Color.green(theme.secondaryColor), Color.blue(theme.secondaryColor))
            }
            canvas.drawCircle(nx, ny, nodeRadius, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = if (isHighlighted) 2.4f * d else 1.5f * d
            paint.color = if (isHighlighted) theme.accentColor else theme.primaryColor
            canvas.drawCircle(nx, ny, nodeRadius, paint)

            val label = dialSlots.getOrNull(i)?.label ?: "APP"
            textPaint.textAlign = Paint.Align.CENTER
            textPaint.textSize = 9.5f * d
            textPaint.color = theme.textColor
            canvas.drawText(label.take(8), nx, ny + 3.5f * d, textPaint)
        }

        if (showDock) {
            val dockW = w - 44 * d
            val dockH = 62 * d
            val dockLeft = 22 * d
            val dockTop = h - dockH - 22 * d
            val dockRect = RectF(dockLeft, dockTop, dockLeft + dockW, dockTop + dockH)

            paint.style = Paint.Style.FILL
            paint.color = Color.argb(30, Color.red(theme.secondaryColor), Color.green(theme.secondaryColor), Color.blue(theme.secondaryColor))
            canvas.drawRoundRect(dockRect, 18 * d, 18 * d, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 1.6f * d
            paint.color = theme.primaryColor
            canvas.drawRoundRect(dockRect, 18 * d, 18 * d, paint)

            val dockLabels = listOf("VOICE AI", "ALL APPS", "NOTES", "SYS INFO")
            val cellW = dockW / 4f
            for (i in 0 until 4) {
                val cx = dockLeft + cellW * i + cellW / 2f
                dockRects[i].set(dockLeft + cellW * i, dockTop, dockLeft + cellW * (i + 1), dockTop + dockH)

                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 1.5f * d
                paint.color = theme.primaryColor
                canvas.drawRect(cx - 10 * d, dockTop + 13 * d, cx + 10 * d, dockTop + 29 * d, paint)

                textPaint.textAlign = Paint.Align.CENTER
                textPaint.textSize = 9.5f * d
                textPaint.color = theme.textColor
                canvas.drawText(dockLabels[i], cx, dockTop + 48 * d, textPaint)
            }
        }

        if (theme.modeIndex == 2) {
            postInvalidateDelayed(45L)
        } else {
            postInvalidateDelayed(1000L)
        }
    }

    private fun drawPillButton(canvas: Canvas, rect: RectF, label: String, d: Float) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(28, Color.red(theme.primaryColor), Color.green(theme.primaryColor), Color.blue(theme.primaryColor))
        canvas.drawRoundRect(rect, 7 * d, 7 * d, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 1.2f * d
        paint.color = theme.primaryColor
        canvas.drawRoundRect(rect, 7 * d, 7 * d, paint)

        textPaint.textAlign = Paint.Align.CENTER
        textPaint.textSize = 10f * d
        textPaint.color = theme.textColor
        canvas.drawText(label, rect.centerX(), rect.centerY() + 3.5f * d, textPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val x = event.x
        val y = event.y
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                downX = x
                downY = y
                longPressTriggered = false
                cancelLongPressTimer()

                val hitNode = findHitNode(x, y)
                if (hitNode >= 0) {
                    val r = Runnable {
                        longPressTriggered = true
                        clickEngine.playDetentClick()
                        callbacks.onDialSlotLongPressed(hitNode)
                    }
                    pendingLongPress = r
                    handler.postDelayed(r, 520L)
                    return true
                }

                val dist = hypot(x - dialCx, y - dialCy)
                if (dist in (dialR * 0.45f)..(dialR * 1.18f)) {
                    isDraggingDial = true
                    lastTouchAngle = Math.toDegrees(atan2((y - dialCy).toDouble(), (x - dialCx).toDouble())).toFloat()
                    return true
                }
                return true
            }
            MotionEvent.ACTION_MOVE -> {
                if (hypot(x - downX, y - downY) > 18f) {
                    cancelLongPressTimer()
                }
                if (isDraggingDial) {
                    val curAngle = Math.toDegrees(atan2((y - dialCy).toDouble(), (x - dialCx).toDouble())).toFloat()
                    var delta = curAngle - lastTouchAngle
                    if (delta > 180f) delta -= 360f
                    if (delta < -180f) delta += 360f
                    dialAngleDeg = (dialAngleDeg + delta + 360f) % 360f
                    lastTouchAngle = curAngle

                    val newDetent = ((dialAngleDeg / 15f).roundToInt() % 24 + 24) % 24
                    if (newDetent != currentDetent) {
                        currentDetent = newDetent
                        clickEngine.playDetentClick()
                    }
                    invalidate()
                }
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                cancelLongPressTimer()
                val wasDragging = isDraggingDial
                isDraggingDial = false
                if (longPressTriggered) return true

                if (wasDragging) {
                    dialAngleDeg = (currentDetent * 15f)
                    invalidate()
                    return true
                }

                if (hypot(x - downX, y - downY) < 28f) {
                    handleTap(x, y)
                }
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun handleTap(x: Float, y: Float) {
        if (colorBtnRect.contains(x, y)) { clickEngine.playDetentClick(); callbacks.onColorTapped(); return }
        if (sfxBtnRect.contains(x, y)) { callbacks.onSfxTapped(); return }
        if (modeBtnRect.contains(x, y)) { clickEngine.playDetentClick(); callbacks.onModeTapped(); return }

        if (showDock) {
            if (dockRects[0].contains(x, y)) { clickEngine.playDetentClick(); callbacks.onVoiceAiTapped(); return }
            if (dockRects[1].contains(x, y)) { clickEngine.playDetentClick(); callbacks.onAllAppsTapped(); return }
            if (dockRects[2].contains(x, y)) { clickEngine.playDetentClick(); callbacks.onNotesTapped(); return }
            if (dockRects[3].contains(x, y)) { clickEngine.playDetentClick(); callbacks.onSysInfoTapped(); return }
        }

        val node = findHitNode(x, y)
        if (node >= 0) {
            clickEngine.playDetentClick()
            callbacks.onDialSlotTapped(node)
        }
    }

    private fun findHitNode(x: Float, y: Float): Int {
        for (i in 0 until 8) {
            if (hypot(x - nodeCenters[i][0], y - nodeCenters[i][1]) <= nodeRadius * 1.15f) {
                return i
            }
        }
        return -1
    }

    private fun cancelLongPressTimer() {
        pendingLongPress?.let { handler.removeCallbacks(it) }
        pendingLongPress = null
    }
}
