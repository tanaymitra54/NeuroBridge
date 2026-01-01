package com.neurobridge.app.network

import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface OpenRouterApiService {
    @POST("v1/chat/completions")
    suspend fun getChatCompletion(
        @Header("Authorization") apiKey: String,
        @Header("HTTP-Referer") referer: String,
        @Body request: OpenRouterRequest
    ): OpenRouterResponse
}
