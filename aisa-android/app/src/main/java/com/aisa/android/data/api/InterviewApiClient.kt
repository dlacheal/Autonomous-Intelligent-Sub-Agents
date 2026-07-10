package com.aisa.android.data.api

import android.util.Log
import com.aisa.android.data.api.request.InterviewRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okhttp3.Response
import okhttp3.sse.EventSource
import okhttp3.sse.EventSourceListener
import okhttp3.sse.EventSources
import org.json.JSONObject
import java.util.concurrent.TimeUnit

sealed class SseEvent {
    data class Translation(val text: String) : SseEvent()
    data class Chunk(val text: String) : SseEvent()
    data class Done(val elapsedMs: Long) : SseEvent()
    data class Error(val message: String) : SseEvent()
}

class InterviewApiClient(private val baseUrl: String) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.MINUTES) // Long timeout for SSE stream
        .build()

    fun streamPregunta(requestData: InterviewRequest): Flow<SseEvent> = callbackFlow {
        val url = "$baseUrl/api/interview/pregunta/stream"
        Log.d("InterviewApiClient", "Connecting to SSE endpoint: $url")
        
        val jsonBody = JSONObject().apply {
            put("pregunta", requestData.pregunta)
            put("sessionId", requestData.sessionId)
            put("origen", requestData.origen)
        }.toString()

        val request = Request.Builder()
            .url(url)
            .post(jsonBody.toRequestBody("application/json; charset=utf-8".toMediaType()))
            .header("Accept", "text/event-stream")
            .build()

        val eventSourceListener = object : EventSourceListener() {
            override fun onOpen(eventSource: EventSource, response: Response) {
                Log.d("InterviewApiClient", "SSE connection opened successfully.")
            }

            override fun onEvent(eventSource: EventSource, id: String?, type: String?, data: String) {
                Log.d("InterviewApiClient", "SSE Event: type=$type, data=$data")
                try {
                    val json = JSONObject(data)
                    // The backend might emit events without explicitly setting the SSE type header,
                    // so we also inspect the JSON keys to be fully compatible.
                    when (type) {
                        "translation" -> {
                            val translation = json.optString("translation", json.optString("traduccion", ""))
                            trySend(SseEvent.Translation(translation))
                        }
                        "chunk" -> {
                            val chunk = json.optString("chunk", "")
                            trySend(SseEvent.Chunk(chunk))
                        }
                        "done" -> {
                            val elapsed = json.optLong("elapsedMs", 0L)
                            trySend(SseEvent.Done(elapsed))
                            close()
                        }
                        else -> {
                            // Fallback parses
                            if (json.has("translation") || json.has("traduccion")) {
                                val translation = json.optString("translation", json.optString("traduccion", ""))
                                trySend(SseEvent.Translation(translation))
                            } else if (json.has("chunk")) {
                                trySend(SseEvent.Chunk(json.getString("chunk")))
                            } else if (json.has("elapsedMs")) {
                                trySend(SseEvent.Done(json.getLong("elapsedMs")))
                                close()
                            }
                        }
                    }
                } catch (e: Exception) {
                    Log.e("InterviewApiClient", "Error parsing SSE payload", e)
                    // If raw string is not JSON, we can fallback to printing it as error or logging
                }
            }

            override fun onClosed(eventSource: EventSource) {
                Log.d("InterviewApiClient", "SSE connection closed.")
                close()
            }

            override fun onFailure(eventSource: EventSource, t: Throwable?, response: Response?) {
                val errorMsg = t?.message ?: response?.body?.string() ?: "Conexión fallida"
                Log.e("InterviewApiClient", "SSE Connection error: $errorMsg", t)
                trySend(SseEvent.Error(errorMsg))
                close(t)
            }
        }

        val eventSource = EventSources.createFactory(client)
            .newEventSource(request, eventSourceListener)

        awaitClose {
            Log.d("InterviewApiClient", "Cancelling SSE stream connection...")
            eventSource.cancel()
        }
    }
}
