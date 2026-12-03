package com.mizan.os

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.view.Gravity
import android.view.MotionEvent
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import kotlin.math.abs

class MizanVoiceService : Service() {

    companion object {
        const val ACTION_TOGGLE_ACTIVE = "com.mizan.os.TOGGLE_ACTIVE"
        const val ACTION_STOP_SERVICE = "com.mizan.os.STOP_SERVICE"
        const val CHANNEL_ID = "mizan_voice_channel"
        const val NOTIF_ID = 101

        @Volatile
        var isRunning = false
        @Volatile
        var isAwake = false
        @Volatile
        var handsFreeStandby = false

        var onStateChanged: ((Boolean) -> Unit)? = null
    }

    private val mainHandler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var windowManager: WindowManager? = null
    private var floatingOrb: TextView? = null
    private var orbParams: WindowManager.LayoutParams? = null
    private var isListeningNow = false
    private var clickSound: ClickSoundEngine? = null

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        clickSound = ClickSoundEngine(this)
        startAsForeground()
        if (Settings.canDrawOverlays(this)) {
            setupFloatingOrb()
        }
        initSpeechRecognizer()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP_SERVICE -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_ACTIVE -> {
                toggleAwakeState()
            }
            else -> {
                if (!isAwake) {
                    setAwakeState(true)
                }
            }
        }
        return START_STICKY
    }

    private fun startAsForeground() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Mizan AI Voice Service",
                NotificationManager.IMPORTANCE_LOW
            )
            nm.createNotificationChannel(channel)
        }

        val notif = Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("Mizan OS AI")
            .setContentText("Tap floating orb or say 'wake up' / 'go to sleep'")
            .setSmallIcon(R.drawable.ic_launcher)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } else {
            startForeground(NOTIF_ID, notif)
        }
    }

    private fun setupFloatingOrb() {
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        val sizePx = (52 * resources.displayMetrics.density).toInt()

        val orb = TextView(this).apply {
            text = "M"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = makeOrbDrawable(false)
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = resources.displayMetrics.widthPixels - sizePx - 20
            y = resources.displayMetrics.heightPixels / 2
        }

        var startX = 0
        var startY = 0
        var touchX = 0f
        var touchY = 0f
        var downTime = 0L

        orb.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchX = event.rawX
                    touchY = event.rawY
                    downTime = System.currentTimeMillis()
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    params.x = startX + (event.rawX - touchX).toInt()
                    params.y = startY + (event.rawY - touchY).toInt()
                    try { windowManager?.updateViewLayout(orb, params) } catch (_: Exception) {}
                    true
                }
                MotionEvent.ACTION_UP -> {
                    val dx = abs(event.rawX - touchX)
                    val dy = abs(event.rawY - touchY)
                    val elapsed = System.currentTimeMillis() - downTime
                    if (dx < 15 && dy < 15) {
                        if (elapsed > 650) {
                            handsFreeStandby = !handsFreeStandby
                            clickSound?.playTick()
                            val msg = if (handsFreeStandby) "Hands-Free 'wake up': ON" else "Hands-Free Standby: OFF (Tap orb to wake)"
                            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
                            if (handsFreeStandby && !isListeningNow) scheduleListen(200)
                        } else {
                            toggleAwakeState()
                        }
                    }
                    true
                }
                else -> false
            }
        }

        floatingOrb = orb
        orbParams = params
        try {
            windowManager?.addView(orb, params)
        } catch (_: Exception) {}
    }

    private fun makeOrbDrawable(active: Boolean): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            if (active) {
                setColor(Color.argb(215, 0, 229, 255))
                setStroke(4, Color.parseColor("#FFB300"))
            } else {
                setColor(Color.argb(115, 25, 25, 35))
                setStroke(3, Color.argb(170, 187, 134, 252))
            }
        }
    }

    private fun toggleAwakeState() {
        setAwakeState(!isAwake)
    }

    private fun setAwakeState(awake: Boolean) {
        isAwake = awake
        clickSound?.playTick()
        mainHandler.post {
            floatingOrb?.background = makeOrbDrawable(awake)
            floatingOrb?.text = if (awake) "ON" else "M"
            onStateChanged?.invoke(awake)
            if (awake) {
                Toast.makeText(this, "Mizan AI: Awake & Listening", Toast.LENGTH_SHORT).show()
                scheduleListen(150)
            } else {
                Toast.makeText(this, "Mizan AI: Sleeping", Toast.LENGTH_SHORT).show()
                if (!handsFreeStandby) {
                    stopListeningNow()
                } else {
                    scheduleListen(350)
                }
            }
        }
    }

    private fun initSpeechRecognizer() {
        mainHandler.post {
            if (!SpeechRecognizer.isRecognitionAvailable(this)) return@post
            speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) { isListeningNow = true }
                    override fun onBeginningOfSpeech() {}
                    override fun onRmsChanged(rmsdB: Float) {}
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { isListeningNow = false }

                    override fun onError(error: Int) {
                        isListeningNow = false
                        if (isAwake || handsFreeStandby) {
                            scheduleListen(450)
                        }
                    }

                    override fun onResults(results: Bundle?) {
                        isListeningNow = false
                        val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        val spoken = matches?.firstOrNull()?.trim() ?: ""
                        if (spoken.isNotEmpty()) {
                            handleVoicePhrase(spoken)
                        }
                        if (isAwake || handsFreeStandby) {
                            scheduleListen(280)
                        }
                    }

                    override fun onPartialResults(partialResults: Bundle?) {}
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
            }
        }
    }

    private fun scheduleListen(delayMs: Long) {
        mainHandler.removeCallbacksAndMessages(null)
        mainHandler.postDelayed({
            if (!isRunning || (!isAwake && !handsFreeStandby)) return@postDelayed
            try {
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                speechRecognizer?.startListening(intent)
            } catch (_: Exception) {}
        }, delayMs)
    }

    private fun stopListeningNow() {
        mainHandler.removeCallbacksAndMessages(null)
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
            isListeningNow = false
        } catch (_: Exception) {}
    }

    private fun handleVoicePhrase(raw: String) {
        val cmd = raw.lowercase().trim()

        if (cmd.contains("go to sleep") || cmd == "sleep") {
            setAwakeState(false)
            return
        }

        if (!isAwake) {
            if (cmd.contains("wake up")) {
                setAwakeState(true)
                val afterWake = cmd.substringAfter("wake up").trim()
                if (afterWake.isNotEmpty()) {
                    executeCommand(afterWake)
                }
            }
            return
        }

        executeCommand(cmd)
    }

    private fun executeCommand(cmd: String) {
        val acc = MizanAccessibilityService.instance

        when {
            cmd.startsWith("open ") -> {
                val appQuery = cmd.removePrefix("open ").trim()
                val launched = AppLauncherHelper.launchByVoiceQuery(this, appQuery)
                if (launched != null) {
                    Toast.makeText(this, "Opening $launched", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "App not found: $appQuery", Toast.LENGTH_SHORT).show()
                }
            }
            cmd.startsWith("type ") -> {
                val textToType = cmd.removePrefix("type ").trim()
                if (acc != null) {
                    val ok = acc.typeText(textToType)
                    if (!ok) Toast.makeText(this, "Tap a text box first to type", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(this, "Enable Mizan Accessibility in Settings", Toast.LENGTH_SHORT).show()
                }
            }
            cmd.contains("swipe up") || cmd.contains("scroll down") -> {
                acc?.swipe("up") ?: Toast.makeText(this, "Enable Mizan Accessibility", Toast.LENGTH_SHORT).show()
            }
            cmd.contains("swipe down") || cmd.contains("scroll up") -> {
                acc?.swipe("down") ?: Toast.makeText(this, "Enable Mizan Accessibility", Toast.LENGTH_SHORT).show()
            }
            cmd.contains("swipe left") -> {
                acc?.swipe("left") ?: Toast.makeText(this, "Enable Mizan Accessibility", Toast.LENGTH_SHORT).show()
            }
            cmd.contains("swipe right") -> {
                acc?.swipe("right") ?: Toast.makeText(this, "Enable Mizan Accessibility", Toast.LENGTH_SHORT).show()
            }
            cmd.contains("go back") || cmd == "back" -> {
                acc?.goBack()
            }
            cmd.contains("go home") || cmd == "home" -> {
                acc?.goHome()
            }
            cmd.contains("recent") -> {
                acc?.openRecents()
            }
            else -> {
                Toast.makeText(this, "Heard: $cmd", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        isRunning = false
        isAwake = false
        stopListeningNow()
        try { speechRecognizer?.destroy() } catch (_: Exception) {}
        try { floatingOrb?.let { windowManager?.removeView(it) } } catch (_: Exception) {}
        clickSound?.release()
        onStateChanged?.invoke(false)
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
