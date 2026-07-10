package com.aisa.android.domain.model

data class InterviewSession(
    val sessionId: String,
    val hostUrl: String,
    val isRecording: Boolean = false,
    val currentQuestion: String = "",
    val translation: String = "",
    val responseText: String = "",
    val logs: List<String> = emptyList()
)
