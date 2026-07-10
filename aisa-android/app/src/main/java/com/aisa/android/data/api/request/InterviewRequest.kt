package com.aisa.android.data.api.request

data class InterviewRequest(
    val pregunta: String,
    val sessionId: String,
    val origen: String = "android-client"
)
