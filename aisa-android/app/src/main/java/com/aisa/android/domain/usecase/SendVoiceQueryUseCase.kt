package com.aisa.android.domain.usecase

import com.aisa.android.data.api.SseEvent
import com.aisa.android.data.api.request.InterviewRequest
import com.aisa.android.data.repository.InterviewRepositoryImpl
import kotlinx.coroutines.flow.Flow

class SendVoiceQueryUseCase(private val repository: InterviewRepositoryImpl) {
    operator fun invoke(hostUrl: String, sessionId: String, question: String): Flow<SseEvent> {
        val request = InterviewRequest(pregunta = question, sessionId = sessionId)
        return repository.streamPregunta(hostUrl, request)
    }
}
