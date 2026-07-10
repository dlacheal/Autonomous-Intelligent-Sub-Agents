package com.aisa.android.data.repository

import com.aisa.android.data.api.InterviewApiClient
import com.aisa.android.data.api.SseEvent
import com.aisa.android.data.api.request.InterviewRequest
import kotlinx.coroutines.flow.Flow

class InterviewRepositoryImpl {

    private var currentClient: InterviewApiClient? = null
    private var currentHostUrl: String? = null

    private fun getClient(hostUrl: String): InterviewApiClient {
        val normalizedUrl = if (hostUrl.endsWith("/")) hostUrl.substring(0, hostUrl.length - 1) else hostUrl
        if (currentClient == null || currentHostUrl != normalizedUrl) {
            currentClient = InterviewApiClient(normalizedUrl)
            currentHostUrl = normalizedUrl
        }
        return currentClient!!
    }

    fun streamPregunta(hostUrl: String, request: InterviewRequest): Flow<SseEvent> {
        return getClient(hostUrl).streamPregunta(request)
    }
}
