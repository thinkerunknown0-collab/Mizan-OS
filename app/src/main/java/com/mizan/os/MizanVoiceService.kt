package com.mizan.os

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import java.util.Locale
import kotlin.math.abs

class MizanVoiceService : Service(), TextToSpeech.OnInitListener {

    companion object {
        const val ACTION_START_LISTEN = "com.mizan.os.START_LISTEN"
        const val ACTION_STOP_LISTEN = "com.mizan.os.STOP_LISTEN"
        const val ACTION_TOGGLE_LISTEN = "com.mizan.os.TOGGLE_LISTEN"
        const val ACTION_SHOW_ORB = "com.mizan.os.SHOW_ORB"
        const val ACTION_HIDE_ORB = "com.mizan.os.HIDE_ORB"
        const val ACTION_SPEAK_TEXT = "com.mizan.os.SPEAK_TEXT"

        const val BROADCAST_VOICE_STATE = "com.mizan.os.VOICE_STATE"
        const val EXTRA_LISTENING = "listening"
        const val EXTRA_RMS = "rms"
        const val EXTRA_HEARD = "heard"
        const val EXTRA_REPLY = "reply"

        var isRunning: Boolean = false
            private set
        var isListening: Boolean = false
            private set
        var isOrbVisible: Boolean = false
            private set
    }

    private val handler = Handler(Looper.getMainLooper())
    private var speechRecognizer: SpeechRecognizer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var isSpeaking = false
    private var continuousMode = false

    private var windowManager: WindowManager? = null
    private var orbView: TextView? = null
    private var orbParams: WindowManager.LayoutParams? = null

    private var lastHeard = ""
    private var lastReply = ""

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        startForegroundNotification()
        tts = TextToSpeech(this, this)
        initRecognizer()
    }

    override fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            tts?.language = Locale.US
            tts?.setSpeechRate(1.05f)
            tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    isSpeaking = true
                }
                override fun onDone(utteranceId: String?) {
                    isSpeaking = false
                    if (continuousMode) {
                        handler.postDelayed({ startListeningInternal(suppressChime = true) }, 650L)
                    }
                }
                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    isSpeaking = false
                }
            })
            ttsReady = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START_LISTEN -> {
                continuousMode = false
                startListeningInternal(suppressChime = false)
            }
            ACTION_STOP_LISTEN -> {
                continuousMode = false
                stopListeningInternal()
            }
            ACTION_TOGGLE_LISTEN -> {
                if (isListening) {
                    continuousMode = false
                    stopListeningInternal()
                } else {
                    continuousMode = false
                    startListeningInternal(suppressChime = false)
                }
            }
            ACTION_SHOW_ORB -> showFloatingOrb()
            ACTION_HIDE_ORB -> removeFloatingOrb()
            ACTION_SPEAK_TEXT -> {
                val msg = intent.getStringExtra(EXTRA_REPLY) ?: ""
                if (msg.isNotEmpty()) speakReply(msg)
            }
            else -> showFloatingOrb()
        }
        return START_STICKY
    }

    private fun initRecognizer() {
        handler.post {
            try {
                speechRecognizer?.destroy()
                if (!SpeechRecognizer.isRecognitionAvailable(this)) {
                    Toast.makeText(this, "Speech engine unavailable", Toast.LENGTH_SHORT).show()
                    return@post
                }
                speechRecognizer = SpeechRecognizer.createSpeechRecognizer(this).apply {
                    setRecognitionListener(object : RecognitionListener {
                        override fun onReadyForSpeech(params: Bundle?) {
                            isListening = true
                            updateOrbAppearance()
                            broadcastState(rms = 1f)
                        }
                        override fun onBeginningOfSpeech() {}
                        override fun onRmsChanged(rmsdB: Float) {
                            if (isListening) broadcastState(rms = rmsdB.coerceIn(0f, 12f))
                        }
                        override fun onBufferReceived(buffer: ByteArray?) {}
                        override fun onEndOfSpeech() {
                            isListening = false
                            updateOrbAppearance()
                            broadcastState(rms = 0f)
                        }
                        override fun onError(error: Int) {
                            isListening = false
                            updateOrbAppearance()
                            broadcastState(rms = 0f)
                            if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY) {
                                speechRecognizer?.cancel()
                            }
                            if (continuousMode && !isSpeaking) {
                                handler.postDelayed({ startListeningInternal(suppressChime = true) }, 800L)
                            }
                        }
                        override fun onResults(results: Bundle?) {
                            isListening = false
                            updateOrbAppearance()
                            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                            val spoken = matches?.firstOrNull()?.trim() ?: ""
                            if (spoken.isNotEmpty()) {
                                lastHeard = spoken
                                val result = VoiceCommandProcessor.process(this@MizanVoiceService, spoken)
                                lastReply = result.spokenReply
                                if (spoken.lowercase().contains("go to sleep") || spoken.lowercase() == "sleep") {
                                    continuousMode = false
                                }
                                broadcastState(rms = 0f)
                                if (result.spokenReply.isNotEmpty()) {
                                    speakReply(result.spokenReply)
                                } else if (continuousMode) {
                                    handler.postDelayed({ startListeningInternal(suppressChime = true) }, 700L)
                                }
                            } else if (continuousMode) {
                                handler.postDelayed({ startListeningInternal(suppressChime = true) }, 700L)
                            }
                        }
                        override fun onPartialResults(partialResults: Bundle?) {
                            val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()
                            if (!partial.isNullOrBlank()) {
                                lastHeard = partial
                                broadcastState(rms = 3f)
                            }
                        }
                        override fun onEvent(eventType: Int, params: Bundle?) {}
                    })
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun startListeningInternal(suppressChime: Boolean) {
        handler.post {
            if (isSpeaking) return@post
            if (speechRecognizer == null) initRecognizer()
            try {
                speechRecognizer?.cancel()
                val audioManager = getSystemService(Context.AUDIO_SERVICE) as? AudioManager
                var prevNotifVol = -1
                if (suppressChime && audioManager != null) {
                    try {
                        prevNotifVol = audioManager.getStreamVolume(AudioManager.STREAM_NOTIFICATION)
                        audioManager.setStreamVolume(AudioManager.STREAM_NOTIFICATION, 0, 0)
                    } catch (_: Exception) {}
                }

                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.US.toString())
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                }
                isListening = true
                updateOrbAppearance()
                broadcastState(rms = 1f)
                speechRecognizer?.startListening(intent)

                if (suppressChime && prevNotifVol >= 0 && audioManager != null) {
                    handler.postDelayed({
                        try {
                            audioManager.setStreamVolume(AudioManager.STREAM_NOTIFICATION, prevNotifVol, 0)
                        } catch (_: Exception) {}
                    }, 350L)
                }
            } catch (_: Exception) {
                isListening = false
                updateOrbAppearance()
                broadcastState(rms = 0f)
            }
        }
    }

    private fun stopListeningInternal() {
        handler.post {
            isListening = false
            try {
                speechRecognizer?.stopListening()
                speechRecognizer?.cancel()
            } catch (_: Exception) {}
            updateOrbAppearance()
            broadcastState(rms = 0f)
        }
    }

    private fun speakReply(text: String) {
        lastReply = text
        broadcastState(rms = 0f)
        if (ttsReady) {
            isSpeaking = true
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "mizan_reply_${System.currentTimeMillis()}")
        } else {
            Toast.makeText(this, text, Toast.LENGTH_SHORT).show()
        }
    }

    private fun broadcastState(rms: Float) {
        val i = Intent(BROADCAST_VOICE_STATE).apply {
            setPackage(packageName)
            putExtra(EXTRA_LISTENING, isListening)
            putExtra(EXTRA_RMS, rms)
            putExtra(EXTRA_HEARD, lastHeard)
            putExtra(EXTRA_REPLY, lastReply)
        }
        sendBroadcast(i)
    }

    private fun showFloatingOrb() {
        handler.post {
            if (orbView != null) {
                updateOrbAppearance()
                return@post
            }
            try {
                windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
                val density = resources.displayMetrics.density
                val sizePx = (54 * density).toInt()

                val tv = TextView(this).apply {
                    text = "M"
                    textSize = 15f
                    gravity = Gravity.CENTER
                    setTextColor(Color.WHITE)
                    elevation = 8 * density
                }

                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else
                    @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

                val params = WindowManager.LayoutParams(
                    sizePx, sizePx, type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                    PixelFormat.TRANSLUCENT
                ).apply {
                    gravity = Gravity.TOP or Gravity.START
                    x = resources.displayMetrics.widthPixels - sizePx - (12 * density).toInt()
                    y = (resources.displayMetrics.heightPixels * 0.60f).toInt()
                }

                var initX = 0
                var initY = 0
                var touchX = 0f
                var touchY = 0f
                var downTime = 0L
                var moved = false

                tv.setOnTouchListener { _: View, event: MotionEvent ->
                    when (event.action) {
                        MotionEvent.ACTION_DOWN -> {
                            initX = params.x
                            initY = params.y
                            touchX = event.rawX
                            touchY = event.rawY
                            downTime = System.currentTimeMillis()
                            moved = false
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = (event.rawX - touchX).toInt()
                            val dy = (event.rawY - touchY).toInt()
                            if (abs(dx) > 12 || abs(dy) > 12) moved = true
                            params.x = initX + dx
                            params.y = initY + dy
                            windowManager?.updateViewLayout(tv, params)
                            true
                        }
                        MotionEvent.ACTION_UP -> {
                            if (!moved) {
                                val held = System.currentTimeMillis() - downTime
                                if (held > 550L) {
                                    continuousMode = !continuousMode
                                    if (continuousMode) {
                                        Toast.makeText(this, "Continuous Mode ON", Toast.LENGTH_SHORT).show()
                                        startListeningInternal(suppressChime = true)
                                    } else {
                                        Toast.makeText(this, "Continuous Mode OFF", Toast.LENGTH_SHORT).show()
                                        stopListeningInternal()
                                    }
                                } else {
                                    continuousMode = false
                                    if (isListening) stopListeningInternal()
                                    else startListeningInternal(suppressChime = false)
                                }
                            }
                            true
                        }
                        else -> false
                    }
                }

                orbView = tv
                orbParams = params
                windowManager?.addView(tv, params)
                isOrbVisible = true
                updateOrbAppearance()
            } catch (_: Exception) {
            }
        }
    }

    private fun removeFloatingOrb() {
        handler.post {
            try {
                orbView?.let { windowManager?.removeView(it) }
            } catch (_: Exception) {}
            orbView = null
            isOrbVisible = false
        }
    }

    private fun updateOrbAppearance() {
        handler.post {
            val tv = orbView ?: return@post
            val theme = ThemeEngine.getCurrentTheme(this)
            val density = resources.displayMetrics.density
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                if (isListening) {
                    setColor(Color.argb(230, Color.red(theme.primaryColor), Color.green(theme.primaryColor), Color.blue(theme.primaryColor)))
                    setStroke((3 * density).toInt(), theme.accentColor)
                } else {
                    setColor(Color.argb(190, 12, 16, 24))
                    setStroke((2 * density).toInt(), theme.primaryColor)
                }
            }
            tv.background = bg
            tv.text = if (isListening) "ON" else if (continuousMode) "AI" else "M"
            tv.setTextColor(if (isListening) Color.BLACK else Color.WHITE)
        }
    }

    private fun startForegroundNotification() {
        val channelId = "mizan_voice_channel"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ch = NotificationChannel(channelId, "Mizan AI Voice", NotificationManager.IMPORTANCE_LOW)
            val nm = getSystemService(NotificationManager::class.java)
            nm.createNotificationChannel(ch)
        }
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, channelId)
        } else {
            @Suppress("DEPRECATION") Notification.Builder(this)
        }
        val notif = builder
            .setContentTitle("Mizan AI Ready")
            .setContentText("Tap floating orb or Voice HUD to speak")
            .setSmallIcon(R.drawable.ic_launcher)
            .build()
        startForeground(101, notif)
    }

    override fun onDestroy() {
        isRunning = false
        isListening = false
        continuousMode = false
        removeFloatingOrb()
        try { speechRecognizer?.destroy() } catch (_: Exception) {}
        try { tts?.stop(); tts?.shutdown() } catch (_: Exception) {}
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null
}
