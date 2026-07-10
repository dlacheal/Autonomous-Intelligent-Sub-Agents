package com.aisa.android.audio

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.aisa.android.audio.stt.LocalSpeechToText
import com.aisa.android.ui.view.MainActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.launch

class AudioCaptureService : Service() {

    private val binder = LocalBinder()
    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)

    private lateinit var localSpeechToText: LocalSpeechToText
    
    private val _onSpeechResult = MutableSharedFlow<String>(extraBufferCapacity = 5)
    val onSpeechResult: SharedFlow<String> = _onSpeechResult

    private val _onSpeechPartialResult = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val onSpeechPartialResult: SharedFlow<String> = _onSpeechPartialResult

    private val _serviceStatus = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val serviceStatus: SharedFlow<String> = _serviceStatus

    var isCapturing: Boolean = false
        private set

    inner class LocalBinder : Binder() {
        fun getService(): AudioCaptureService = this@AudioCaptureService
    }

    override fun onCreate() {
        super.onCreate()
        Log.d("AudioCaptureService", "Foreground Service onCreate")
        localSpeechToText = LocalSpeechToText(applicationContext)

        // Propagate events from Vosk wrapper to our clients
        serviceScope.launch {
            localSpeechToText.finalResults.collect { text ->
                _onSpeechResult.emit(text)
            }
        }
        serviceScope.launch {
            localSpeechToText.partialResults.collect { text ->
                _onSpeechPartialResult.emit(text)
            }
        }
        serviceScope.launch {
            localSpeechToText.status.collect { status ->
                _serviceStatus.emit(status)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d("AudioCaptureService", "Foreground Service onStartCommand")
        
        val action = intent?.action
        val modelPath = intent?.getStringExtra("model_path")

        if (action == "START") {
            startForegroundService()
            if (modelPath != null) {
                serviceScope.launch {
                    val loaded = localSpeechToText.loadModel(modelPath)
                    if (loaded) {
                        startCapture()
                    }
                }
            } else {
                _serviceStatus.tryEmit("Error: Ruta de modelo nula")
            }
        } else if (action == "STOP") {
            stopCapture()
            stopSelf()
        }

        return START_NOT_STICKY
    }

    private fun startForegroundService() {
        val channelId = "aisa_audio_capture_channel"
        val channelName = "AISA Audio Capture"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                channelName,
                NotificationManager.IMPORTANCE_LOW
            )
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }

        val notificationIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, notificationIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val notification = NotificationCompat.Builder(this, channelId)
            .setContentTitle("AISA: Captura de Audio")
            .setContentText("Escuchando el micrófono local para transcribir...")
            .setSmallIcon(android.R.drawable.presence_micro_away)
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(
                1001,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
            )
        } else {
            startForeground(1001, notification)
        }
    }

    private fun startCapture() {
        if (isCapturing) return
        isCapturing = true
        localSpeechToText.startListening { text ->
            // Triggered on final phrase completion
        }
    }

    private fun stopCapture() {
        if (!isCapturing) return
        isCapturing = false
        localSpeechToText.stopListening()
    }

    override fun onBind(intent: Intent?): IBinder {
        return binder
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d("AudioCaptureService", "Foreground Service onDestroy")
        stopCapture()
        localSpeechToText.shutdown()
        serviceJob.cancel()
    }
}
