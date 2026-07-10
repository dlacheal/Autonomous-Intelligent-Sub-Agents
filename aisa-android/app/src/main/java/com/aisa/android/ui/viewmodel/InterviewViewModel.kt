package com.aisa.android.ui.viewmodel

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.aisa.android.audio.AudioCaptureService
import com.aisa.android.audio.stt.ModelDownloader
import com.aisa.android.data.api.SseEvent
import com.aisa.android.domain.usecase.SendVoiceQueryUseCase
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InterviewUiState(
    val sessionId: String = "entrevista-trujillo-2026",
    val hostUrl: String = "http://10.0.2.2:8082", // Default to Emulator host loopback address
    val isRecording: Boolean = false,
    val sttStatus: String = "Desconocido",
    val partialQuestion: String = "",
    val finalQuestion: String = "",
    val translation: String = "",
    val suggestedAnswer: String = "",
    val isStreaming: Boolean = false,
    val downloadProgress: Float = -1f, // -1 means no active download
    val isDownloading: Boolean = false,
    val error: String? = null,
    val logs: List<String> = emptyList()
)

class InterviewViewModel(
    private val sendVoiceQueryUseCase: SendVoiceQueryUseCase,
    private val context: Context
) : ViewModel() {

    private val _uiState = MutableStateFlow(InterviewUiState())
    val uiState: StateFlow<InterviewUiState> = _uiState.asStateFlow()

    private val modelDownloader = ModelDownloader(context)
    private var audioService: AudioCaptureService? = null
    private var isBound = false
    private var sseJob: Job? = null
    private var serviceCollectorJob: Job? = null

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as AudioCaptureService.LocalBinder
            audioService = binder.getService()
            isBound = true
            addLog("Servicio de audio conectado.")
            observeAudioService()
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            audioService = null
            isBound = false
            addLog("Servicio de audio desconectado.")
        }
    }

    init {
        checkModelStatus()
        bindAudioService()
    }

    private fun checkModelStatus() {
        if (modelDownloader.isModelDownloaded()) {
            _uiState.update { it.copy(sttStatus = "Modelo listo", downloadProgress = 1.0f) }
        } else {
            _uiState.update { it.copy(sttStatus = "Modelo no descargado", downloadProgress = -1f) }
        }
    }

    private fun bindAudioService() {
        try {
            val intent = Intent(context, AudioCaptureService::class.java)
            context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        } catch (e: Exception) {
            Log.e("InterviewViewModel", "Failed to bind to service", e)
            addLog("Error de servicio: ${e.message}")
        }
    }

    fun updateSessionId(id: String) {
        _uiState.update { it.copy(sessionId = id) }
    }

    fun updateHostUrl(url: String) {
        _uiState.update { it.copy(hostUrl = url) }
    }

    fun downloadModel() {
        if (modelDownloader.isModelDownloaded() || _uiState.value.isDownloading) return
        
        viewModelScope.launch {
            _uiState.update { it.copy(isDownloading = true, sttStatus = "Iniciando descarga...") }
            
            launch {
                modelDownloader.downloadState.collect { state ->
                    when (state) {
                        is ModelDownloader.DownloadState.Downloading -> {
                            _uiState.update { it.copy(
                                downloadProgress = state.progress,
                                sttStatus = "Descargando: ${(state.progress * 100).toInt()}%"
                            ) }
                        }
                        ModelDownloader.DownloadState.Unzipping -> {
                            _uiState.update { it.copy(
                                downloadProgress = 0.95f,
                                sttStatus = "Descomprimiendo..."
                            ) }
                        }
                        is ModelDownloader.DownloadState.Success -> {
                            _uiState.update { it.copy(
                                isDownloading = false,
                                downloadProgress = 1.0f,
                                sttStatus = "Modelo listo"
                            ) }
                            addLog("Modelo STT descargado con éxito.")
                        }
                        is ModelDownloader.DownloadState.Error -> {
                            _uiState.update { it.copy(
                                isDownloading = false,
                                downloadProgress = -1f,
                                sttStatus = "Error de descarga"
                            ) }
                            addLog("Error al descargar: ${state.error}")
                        }
                        else -> {}
                    }
                }
            }
            
            modelDownloader.downloadAndUnzip()
        }
    }

    fun toggleRecording() {
        val state = _uiState.value
        if (state.isRecording) {
            stopRecording()
        } else {
            startRecording()
        }
    }

    private fun startRecording() {
        if (!modelDownloader.isModelDownloaded()) {
            _uiState.update { it.copy(error = "Debe descargar el modelo STT primero.") }
            return
        }

        addLog("Iniciando captura de audio...")
        val modelPath = modelDownloader.getModelDir().absolutePath
        val intent = Intent(context, AudioCaptureService::class.java).apply {
            action = "START"
            putExtra("model_path", modelPath)
        }
        
        try {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
            _uiState.update { it.copy(isRecording = true, error = null) }
        } catch (e: Exception) {
            Log.e("InterviewViewModel", "Failed to start service", e)
            addLog("Error al iniciar captura: ${e.message}")
            _uiState.update { it.copy(error = "Fallo de servicio: ${e.message}") }
        }
    }

    private fun stopRecording() {
        addLog("Deteniendo captura de audio...")
        val intent = Intent(context, AudioCaptureService::class.java).apply {
            action = "STOP"
        }
        try {
            context.startService(intent)
            _uiState.update { it.copy(isRecording = false) }
        } catch (e: Exception) {
            Log.e("InterviewViewModel", "Failed to stop service", e)
            addLog("Error al detener captura: ${e.message}")
        }
    }

    private fun observeAudioService() {
        serviceCollectorJob?.cancel()
        serviceCollectorJob = viewModelScope.launch {
            val service = audioService ?: return@launch
            
            // Check if service is already running capturing audio when bound
            _uiState.update { it.copy(isRecording = service.isCapturing) }

            // Status updates
            launch {
                service.serviceStatus.collect { status ->
                    _uiState.update { it.copy(sttStatus = status) }
                }
            }

            // Hypotheses updates
            launch {
                service.onSpeechPartialResult.collect { partial ->
                    _uiState.update { it.copy(partialQuestion = partial) }
                }
            }

            // Completed phrases
            launch {
                service.onSpeechResult.collect { finalSpeech ->
                    if (finalSpeech.trim().isNotEmpty()) {
                        _uiState.update { it.copy(
                            finalQuestion = finalSpeech,
                            partialQuestion = "",
                            translation = "",
                            suggestedAnswer = ""
                        ) }
                        addLog("Pregunta detectada: $finalSpeech")
                        sendQueryToOrchestrator(finalSpeech)
                    }
                }
            }
        }
    }

    fun sendQueryToOrchestrator(question: String) {
        sseJob?.cancel()
        sseJob = viewModelScope.launch {
            _uiState.update { it.copy(isStreaming = true, translation = "Traduciendo...", suggestedAnswer = "") }
            addLog("Enviando al orquestador...")
            
            val state = _uiState.value
            sendVoiceQueryUseCase(
                hostUrl = state.hostUrl,
                sessionId = state.sessionId,
                question = question
            ).collect { event ->
                when (event) {
                    is SseEvent.Translation -> {
                        _uiState.update { it.copy(translation = event.text) }
                        addLog("Traducción: ${event.text}")
                    }
                    is SseEvent.Chunk -> {
                        _uiState.update { it.copy(suggestedAnswer = it.suggestedAnswer + event.text) }
                    }
                    is SseEvent.Done -> {
                        _uiState.update { it.copy(isStreaming = false) }
                        addLog("Respuesta completada en ${event.elapsedMs}ms.")
                    }
                    is SseEvent.Error -> {
                        _uiState.update { it.copy(
                            isStreaming = false,
                            error = "Error: ${event.message}"
                        ) }
                        addLog("Error en streaming: ${event.message}")
                    }
                }
            }
        }
    }

    fun addLog(msg: String) {
        Log.d("InterviewViewModel", msg)
        _uiState.update { it.copy(logs = (it.logs + msg).takeLast(20)) }
    }

    override fun onCleared() {
        super.onCleared()
        serviceCollectorJob?.cancel()
        sseJob?.cancel()
        if (isBound) {
            try {
                context.unbindService(serviceConnection)
            } catch (e: Exception) {
                Log.e("InterviewViewModel", "Unbind failed", e)
            }
            isBound = false
        }
    }
}

class InterviewViewModelFactory(
    private val sendVoiceQueryUseCase: SendVoiceQueryUseCase,
    private val context: Context
) : ViewModelProvider.Factory {
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(InterviewViewModel::class.java)) {
            @Suppress("UNCHECKED_CAST")
            return InterviewViewModel(sendVoiceQueryUseCase, context) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
