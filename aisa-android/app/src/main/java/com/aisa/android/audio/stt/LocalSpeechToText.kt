package com.aisa.android.audio.stt

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import org.json.JSONObject
import org.vosk.Model
import org.vosk.Recognizer
import org.vosk.android.RecognitionListener
import org.vosk.android.SpeechService
import java.io.File

class LocalSpeechToText(private val context: Context) {

    private var model: Model? = null
    private var speechService: SpeechService? = null

    private val _partialResults = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val partialResults: SharedFlow<String> = _partialResults

    private val _finalResults = MutableSharedFlow<String>(extraBufferCapacity = 5)
    val finalResults: SharedFlow<String> = _finalResults

    private val _status = MutableSharedFlow<String>(extraBufferCapacity = 1)
    val status: SharedFlow<String> = _status

    fun isModelLoaded(): Boolean {
        return model != null
    }

    suspend fun loadModel(modelPath: String): Boolean {
        if (model != null) return true
        _status.tryEmit("Cargando modelo...")
        return try {
            val modelDir = File(modelPath)
            if (!modelDir.exists()) {
                _status.tryEmit("Modelo no encontrado")
                return false
            }
            // Vosk Model loading
            model = Model(modelDir.absolutePath)
            _status.tryEmit("Modelo listo")
            true
        } catch (e: Exception) {
            Log.e("LocalSpeechToText", "Error loading Vosk model", e)
            _status.tryEmit("Error: ${e.message}")
            false
        }
    }

    fun startListening(onResult: (String) -> Unit) {
        val currentModel = model
        if (currentModel == null) {
            _status.tryEmit("Error: Modelo no cargado")
            return
        }

        try {
            if (speechService != null) {
                speechService?.stop()
                speechService = null
            }

            // Vosk requires 16000Hz PCM
            val recognizer = Recognizer(currentModel, 16000.0f)
            speechService = SpeechService(recognizer, 16000.0f)

            speechService?.startListening(object : RecognitionListener {
                override fun onPartialResult(hypothesis: String) {
                    val text = parseHypothesis(hypothesis, "partial")
                    if (text.isNotEmpty()) {
                        _partialResults.tryEmit(text)
                    }
                }

                override fun onResult(hypothesis: String) {
                    val text = parseHypothesis(hypothesis, "text")
                    if (text.isNotEmpty()) {
                        _finalResults.tryEmit(text)
                        onResult(text)
                    }
                }

                override fun onFinalResult(hypothesis: String) {
                    val text = parseHypothesis(hypothesis, "text")
                    if (text.isNotEmpty()) {
                        _finalResults.tryEmit(text)
                        onResult(text)
                    }
                }

                override fun onError(exception: Exception) {
                    Log.e("LocalSpeechToText", "Vosk recognizer error", exception)
                    _status.tryEmit("Error STT: ${exception.message}")
                }

                override fun onTimeout() {
                    _status.tryEmit("Tiempo de espera agotado")
                }
            })
            _status.tryEmit("Escuchando...")
        } catch (e: Exception) {
            Log.e("LocalSpeechToText", "Failed to start Vosk listening", e)
            _status.tryEmit("Error: ${e.message}")
        }
    }

    fun stopListening() {
        speechService?.stop()
        speechService = null
        _status.tryEmit("Listo (Detenido)")
    }

    fun shutdown() {
        stopListening()
        model = null
    }

    private fun parseHypothesis(hypothesis: String, key: String): String {
        return try {
            val json = JSONObject(hypothesis)
            json.optString(key, "")
        } catch (e: Exception) {
            ""
        }
    }
}
